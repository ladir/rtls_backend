package com.rtls.service;

import com.rtls.config.AppProps;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class GeoJsonService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    // ✅ KST임이 확실히 보이도록 +09:00 오프셋 포함 권장
    // 예: 2026-02-11 13:50:12 +09:00
    private static final DateTimeFormatter KST_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX");

    private final AppProps props;
    private final InfluxQueryService influx;

    private static final int TRACE_MAX_POINTS = 200;

    private static final Map<String, String> COLOR_MAP = Map.of(
            "T1", "red", "T2", "blue", "T3", "green",
            "T4", "orange", "T5", "purple", "T6", "black"
    );

    public GeoJsonService(AppProps props, InfluxQueryService influx) {
        this.props = props;
        this.influx = influx;
    }

    private String toKstString(Instant utcInstant) {
        if (utcInstant == null) return "-";
        return ZonedDateTime.ofInstant(utcInstant, KST).format(KST_FMT);
    }

    // 좌하단(원본) -> Leaflet(Simple) 좌표 변환
    private double[] toLeafletXY(double xRaw, double yRaw) {
        double x = xRaw;
        double y = props.getFactoryHeight() - yRaw;
        return new double[]{x, y};
    }

    // unit -> m (X/Y scale 다름)
    private double scaleXM() { return props.getRealWidthM() / (double) props.getFactoryWidth(); }
    private double scaleYM() { return props.getRealHeightM() / (double) props.getFactoryHeight(); }

    private double totalDistanceM(List<double[]> coordsLeafletXY) {
        if (coordsLeafletXY == null || coordsLeafletXY.size() < 2) return 0.0;

        double dist = 0.0;
        double px = coordsLeafletXY.get(0)[0];
        double py = coordsLeafletXY.get(0)[1];

        for (int i = 1; i < coordsLeafletXY.size(); i++) {
            double x = coordsLeafletXY.get(i)[0];
            double y = coordsLeafletXY.get(i)[1];

            double dxM = (x - px) * scaleXM();
            double dyM = (y - py) * scaleYM();
            dist += Math.hypot(dxM, dyM);

            px = x;
            py = y;
        }
        return dist;
    }

    /**
     * ✅ TracingSmallTrain(경로)용
     * - time을 KST 문자열로 내려줌
     */
    public Map<String, Object> buildGeoJson(String start, String end, String mode) {
        List<InfluxQueryService.PointRow> rows = influx.queryXY(start, end);

        List<Map<String, Object>> features = new ArrayList<>();

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("factoryW", props.getFactoryWidth());
        meta.put("factoryH", props.getFactoryHeight());
        meta.put("realW_m", props.getRealWidthM());
        meta.put("realH_m", props.getRealHeightM());
        meta.put("scaleX_m_per_unit", scaleXM());
        meta.put("scaleY_m_per_unit", scaleYM());
        meta.put("queryStart", start);
        meta.put("queryEnd", end);
        meta.put("mode", mode);
        meta.put("serverTime", ZonedDateTime.now(KST).format(KST_FMT)); // ✅ KST
        meta.put("stale", false);

        if (rows == null || rows.isEmpty()) {
            return Map.of(
                    "type", "FeatureCollection",
                    "features", features,
                    "meta", meta
            );
        }

        Map<String, List<InfluxQueryService.PointRow>> byTag =
                rows.stream().collect(Collectors.groupingBy(r -> r.tagId, LinkedHashMap::new, Collectors.toList()));

        for (var e : byTag.entrySet()) {
            String tagId = e.getKey();
            List<InfluxQueryService.PointRow> sub = e.getValue();
            if (sub == null || sub.isEmpty()) continue;

            sub.sort(Comparator.comparing(r -> r.time));
            String color = COLOR_MAP.getOrDefault(tagId, "gray");

            List<double[]> coords = new ArrayList<>();
            for (var r : sub) coords.add(toLeafletXY(r.x, r.y));

            double totalM = totalDistanceM(coords);

            // 1) path
            features.add(featureLineString(
                    "path_" + tagId,
                    coords,
                    Map.of(
                            "tag_id", tagId,
                            "color", color,
                            "type", "path",
                            "total_distance", totalM
                    )
            ));

            // 2) start
            var startRow = sub.get(0);
            features.add(featurePoint(
                    "start_" + tagId,
                    toLeafletXY(startRow.x, startRow.y),
                    Map.of(
                            "tag_id", tagId,
                            "color", color,
                            "type", "start",
                            "time", toKstString(startRow.time), // ✅ KST
                            "x", startRow.x,
                            "y", startRow.y
                    )
            ));

            // 3) trace (마지막 current 제외)
            int endIdx = Math.max(0, sub.size() - 1);
            List<InfluxQueryService.PointRow> traceBase = sub.subList(0, endIdx);
            int from = Math.max(0, traceBase.size() - TRACE_MAX_POINTS);
            List<InfluxQueryService.PointRow> trace = traceBase.subList(from, traceBase.size());

            for (var tr : trace) {
                features.add(featurePoint(
                        "trace_" + tagId + "_" + tr.time.toEpochMilli(),
                        toLeafletXY(tr.x, tr.y),
                        Map.of(
                                "tag_id", tagId,
                                "color", color,
                                "type", "trace",
                                "time", toKstString(tr.time), // ✅ KST
                                "x", tr.x,
                                "y", tr.y
                        )
                ));
            }

            // 4) current (마지막)
            var curRow = sub.get(sub.size() - 1);
            features.add(featurePoint(
                    "current_" + tagId,
                    toLeafletXY(curRow.x, curRow.y),
                    Map.of(
                            "tag_id", tagId,
                            "color", color,
                            "type", "current",
                            "time", toKstString(curRow.time), // ✅ KST
                            "x", curRow.x,
                            "y", curRow.y,
                            "total_distance", totalM
                    )
            ));
        }

        meta.put("bounds", calcBounds(features));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("type", "FeatureCollection");
        res.put("features", features);
        res.put("meta", meta);
        return res;
    }

    /**
     * ✅ CurrentPosition(현재 위치)용
     * - InfluxQueryService.queryCurrentXY(rangeStart) 사용 (tag별 마지막 1개)
     * - Feature는 current Point만 생성
     */
    public Map<String, Object> buildCurrentGeoJson(String rangeStart) {
        String rs = (rangeStart == null || rangeStart.isBlank()) ? "-6h" : rangeStart.trim();

        List<InfluxQueryService.PointRow> rows = influx.queryCurrentXY(rs);

        List<Map<String, Object>> features = new ArrayList<>();

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("factoryW", props.getFactoryWidth());
        meta.put("factoryH", props.getFactoryHeight());
        meta.put("realW_m", props.getRealWidthM());
        meta.put("realH_m", props.getRealHeightM());
        meta.put("scaleX_m_per_unit", scaleXM());
        meta.put("scaleY_m_per_unit", scaleYM());
        meta.put("queryStart", rs);
        meta.put("queryEnd", "now()");
        meta.put("mode", "current");
        meta.put("serverTime", ZonedDateTime.now(KST).format(KST_FMT)); // ✅ KST
        meta.put("stale", false);

        if (rows == null || rows.isEmpty()) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("type", "FeatureCollection");
            res.put("features", features);
            res.put("meta", meta);
            return res;
        }

        rows.sort(Comparator.comparing(r -> r.tagId));

        for (InfluxQueryService.PointRow r : rows) {
            String tagId = r.tagId;
            String color = COLOR_MAP.getOrDefault(tagId, "gray");
            double[] xy = toLeafletXY(r.x, r.y);

            features.add(featurePoint(
                    "current_" + tagId,
                    xy,
                    Map.of(
                            "tag_id", tagId,
                            "color", color,
                            "type", "current",
                            "time", toKstString(r.time), // ✅ KST
                            "x", r.x,
                            "y", r.y
                    )
            ));
        }

        meta.put("bounds", calcBounds(features));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("type", "FeatureCollection");
        res.put("features", features);
        res.put("meta", meta);
        return res;
    }

    private Map<String, Object> featurePoint(String id, double[] xy, Map<String, Object> props) {
        Map<String, Object> geom = new LinkedHashMap<>();
        geom.put("type", "Point");
        geom.put("coordinates", List.of(xy[0], xy[1]));

        Map<String, Object> f = new LinkedHashMap<>();
        f.put("type", "Feature");
        f.put("id", id);
        f.put("geometry", geom);
        f.put("properties", new LinkedHashMap<>(props));
        return f;
    }

    private Map<String, Object> featureLineString(String id, List<double[]> coords, Map<String, Object> props) {
        List<List<Double>> arr = coords.stream()
                .map(c -> List.of(c[0], c[1]))
                .collect(Collectors.toList());

        Map<String, Object> geom = new LinkedHashMap<>();
        geom.put("type", "LineString");
        geom.put("coordinates", arr);

        Map<String, Object> f = new LinkedHashMap<>();
        f.put("type", "Feature");
        f.put("id", id);
        f.put("geometry", geom);
        f.put("properties", new LinkedHashMap<>(props));
        return f;
    }

    private Map<String, Object> calcBounds(List<Map<String, Object>> features) {
        Double minx = null, maxx = null, miny = null, maxy = null;

        for (var f : features) {
            @SuppressWarnings("unchecked")
            var geom = (Map<String, Object>) f.get("geometry");
            if (geom == null) continue;

            String t = String.valueOf(geom.get("type"));
            Object coordsObj = geom.get("coordinates");
            if (coordsObj == null) continue;

            if ("Point".equals(t)) {
                List<?> c = (List<?>) coordsObj;
                if (c.size() < 2) continue;

                double x = ((Number) c.get(0)).doubleValue();
                double y = ((Number) c.get(1)).doubleValue();

                minx = (minx == null) ? x : Math.min(minx, x);
                maxx = (maxx == null) ? x : Math.max(maxx, x);
                miny = (miny == null) ? y : Math.min(miny, y);
                maxy = (maxy == null) ? y : Math.max(maxy, y);

            } else if ("LineString".equals(t)) {
                List<?> list = (List<?>) coordsObj;
                for (Object o : list) {
                    List<?> c = (List<?>) o;
                    if (c.size() < 2) continue;

                    double x = ((Number) c.get(0)).doubleValue();
                    double y = ((Number) c.get(1)).doubleValue();

                    minx = (minx == null) ? x : Math.min(minx, x);
                    maxx = (maxx == null) ? x : Math.max(maxx, x);
                    miny = (miny == null) ? y : Math.min(miny, y);
                    maxy = (maxy == null) ? y : Math.max(maxy, y);
                }
            }
        }

        if (minx == null) return null;

        Map<String, Object> b = new LinkedHashMap<>();
        b.put("minx", minx);
        b.put("maxx", maxx);
        b.put("miny", miny);
        b.put("maxy", maxy);
        return b;
    }
}
