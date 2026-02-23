package com.rtls.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.QueryApi;
import com.influxdb.query.FluxRecord;
import com.influxdb.query.FluxTable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class RtlsClickLogService {

    private final InfluxDBClient influx;
    private final String org;
    private final String bucket;
    private final String measurement;

    public RtlsClickLogService(
            InfluxDBClient influx,
            @Value("${app.influx.org}") String org,
            @Value("${app.influx.bucket}") String bucket,
            @Value("${app.influx.measurement}") String measurement
    ) {
        this.influx = influx;
        this.org = org;
        this.bucket = bucket;
        this.measurement = measurement;
    }

    public List<Map<String, Object>> latestClicks(String tagId, int limit) {
        int safeLimit = Math.max(1, Math.min(100, limit));

        String flux =
                "from(bucket: \"" + bucket + "\")\n" +
                        "  |> range(start: -30d)\n" +
                        "  |> filter(fn: (r) => r._measurement == \"" + measurement + "\")\n" +
                        "  |> filter(fn: (r) => r.tag_id == \"" + tagId + "\")\n" +
                        "  |> filter(fn: (r) => r._field == \"x\" or r._field == \"y\" or r._field == \"client_ts_ms\")\n" +
                        "  |> sort(columns:[\"_time\"], desc:true)\n" +
                        "  |> limit(n:" + safeLimit + ")\n" +
                        "  |> pivot(rowKey:[\"_time\"], columnKey:[\"_field\"], valueColumn:\"_value\")\n" +
                        "  |> keep(columns:[\"_time\",\"tag_id\",\"x\",\"y\",\"client_ts_ms\"])";

        QueryApi queryApi = influx.getQueryApi();
        List<FluxTable> tables = queryApi.query(flux, org);

        List<Map<String, Object>> out = new ArrayList<>();
        for (FluxTable t : tables) {
            for (FluxRecord r : t.getRecords()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("time", r.getTime() != null ? r.getTime().toString() : null);
                m.put("tag_id", r.getValueByKey("tag_id"));
                m.put("x", r.getValueByKey("x"));
                m.put("y", r.getValueByKey("y"));
                m.put("client_ts_ms", r.getValueByKey("client_ts_ms"));
                out.add(m);
            }
        }
        return out;
    }
}
