package com.rtls.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import com.influxdb.query.FluxRecord;
import com.influxdb.query.FluxTable;
import com.rtls.config.AppProps;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class InfluxQueryService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter LOCAL_FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final AppProps props;

    public InfluxQueryService(AppProps props) {
        this.props = props;
    }

    public static class PointRow {
        public final Instant time;
        public final String tagId;
        public final double x;
        public final double y;

        public PointRow(Instant time, String tagId, double x, double y) {
            this.time = time;
            this.tagId = tagId;
            this.x = x;
            this.y = y;
        }
    }

    /** 기간 조회(경로 등) - 기존 유지 */
    public List<PointRow> queryXY(String start, String end) {
        String every = "1s";

        String startExpr = toFluxTimeExprKstToUtc(start);
        String endExpr   = toFluxTimeExprKstToUtc(end);

        String q = ""
                + "from(bucket: \"" + props.getInflux().getBucket() + "\")\n"
                + "  |> range(start: " + startExpr + ", stop: " + endExpr + ")\n"
                + "  |> filter(fn: (r) => r._measurement == \"" + props.getInflux().getMeasurement() + "\")\n"
                + "  |> filter(fn: (r) => r._field == \"x\" or r._field == \"y\")\n"
                + "  |> aggregateWindow(every: " + every + ", fn: last, createEmpty: false)\n"
                + "  |> pivot(rowKey: [\"_time\", \"tag_id\"], columnKey: [\"_field\"], valueColumn: \"_value\")\n"
                + "  |> keep(columns: [\"_time\", \"tag_id\", \"x\", \"y\"])\n"
                + "  |> sort(columns: [\"_time\"])";

        return runQueryToPointRows(q);
    }

    /** 현재 위치(태그별 마지막 1개) */
    public List<PointRow> queryCurrentXY(String rangeStart) {
        String startExpr;
        if (rangeStart == null || rangeStart.isBlank()) startExpr = "-6h";
        else {
            rangeStart = rangeStart.trim();
            if (rangeStart.startsWith("-") || "now()".equalsIgnoreCase(rangeStart) || "now".equalsIgnoreCase(rangeStart)) {
                startExpr = rangeStart.startsWith("now") ? "now()" : rangeStart;
            } else {
                startExpr = toFluxTimeExprKstToUtc(rangeStart);
            }
        }

        String every = "1s";

        String q = ""
                + "from(bucket: \"" + props.getInflux().getBucket() + "\")\n"
                + "  |> range(start: " + startExpr + ", stop: now())\n"
                + "  |> filter(fn: (r) => r._measurement == \"" + props.getInflux().getMeasurement() + "\")\n"
                + "  |> filter(fn: (r) => r._field == \"x\" or r._field == \"y\")\n"
                + "  |> aggregateWindow(every: " + every + ", fn: last, createEmpty: false)\n"
                + "  |> pivot(rowKey: [\"_time\", \"tag_id\"], columnKey: [\"_field\"], valueColumn: \"_value\")\n"
                + "  |> keep(columns: [\"_time\", \"tag_id\", \"x\", \"y\"])\n"
                + "  |> sort(columns: [\"_time\"])";

        List<PointRow> all = runQueryToPointRows(q);

        Map<String, PointRow> latest = new HashMap<>();
        for (PointRow r : all) {
            PointRow prev = latest.get(r.tagId);
            if (prev == null || r.time.isAfter(prev.time)) latest.put(r.tagId, r);
        }

        List<PointRow> out = new ArrayList<>(latest.values());
        out.sort(Comparator.comparing(a -> a.tagId));
        return out;
    }

    private List<PointRow> runQueryToPointRows(String flux) {
        try (InfluxDBClient client = InfluxDBClientFactory.create(
                props.getInflux().getUrl(),
                props.getInflux().getToken().toCharArray(),
                props.getInflux().getOrg()
        )) {
            List<FluxTable> tables = client.getQueryApi().query(flux);

            List<PointRow> out = new ArrayList<>();
            for (FluxTable t : tables) {
                for (FluxRecord r : t.getRecords()) {
                    Object tagObj = r.getValueByKey("tag_id");
                    Object xObj = r.getValueByKey("x");
                    Object yObj = r.getValueByKey("y");
                    if (tagObj == null || xObj == null || yObj == null) continue;

                    String tagId = String.valueOf(tagObj);
                    double x = ((Number) xObj).doubleValue();
                    double y = ((Number) yObj).doubleValue();

                    Instant time = r.getTime();
                    if (time == null) time = Instant.now();

                    out.add(new PointRow(time, tagId, x, y));
                }
            }
            return out;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    /** 프론트 datetime-local(KST) -> UTC time(v:"...Z") */
    private String toFluxTimeExprKstToUtc(String v) {
        if (v == null || v.isBlank()) return "now()";
        v = v.trim();

        if ("now()".equalsIgnoreCase(v) || "now".equalsIgnoreCase(v)
                || "current".equalsIgnoreCase(v) || "today".equalsIgnoreCase(v)) return "now()";
        if (v.startsWith("-")) return v;

        try {
            Instant utc;
            if (v.length() == 16 && v.charAt(10) == 'T') {
                LocalDateTime ldt = LocalDateTime.parse(v, LOCAL_FMT);
                utc = ldt.atZone(KST).toInstant();
            } else {
                OffsetDateTime odt = OffsetDateTime.parse(v);
                utc = odt.toInstant();
            }
            return "time(v: \"" + utc.toString() + "\")";
        } catch (Exception e) {
            return "time(v: \"" + v + "\")";
        }
    }
}
