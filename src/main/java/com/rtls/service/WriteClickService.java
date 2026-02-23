package com.rtls.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.WriteApiBlocking;
import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;
import com.rtls.dto.WriteClickRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Objects;

@Service
public class WriteClickService {

    private final InfluxDBClient influx;
    private final String bucket;
    private final String org;
    private final String measurement;

    public WriteClickService(
            InfluxDBClient influx,
            @Value("${app.influx.bucket}") String bucket,
            @Value("${app.influx.org}") String org,
            @Value("${app.influx.measurement}") String measurement
    ) {
        this.influx = influx;
        this.bucket = bucket;
        this.org = org;
        this.measurement = measurement;
    }

    public void write(WriteClickRequest req) {

        if (req == null) throw new IllegalArgumentException("body is null");
        if (req.tag_id == null || req.tag_id.isBlank())
            throw new IllegalArgumentException("tag_id is required");
        if (req.x == null || req.y == null)
            throw new IllegalArgumentException("x,y are required");

        Instant ts = (req.client_ts_ms != null)
                ? Instant.ofEpochMilli(req.client_ts_ms)
                : Instant.now();

        Point point = Point
                .measurement(measurement)
                .addTag("tag_id", req.tag_id)
                .addTag("status", Objects.toString(req.status, ""))
                .addField("x", req.x)
                .addField("y", req.y)
                .addField("client_ts_ms",
                        req.client_ts_ms == null ? 0L : req.client_ts_ms)
                .time(ts, WritePrecision.MS);

        WriteApiBlocking writeApi = influx.getWriteApiBlocking();
        writeApi.writePoint(bucket, org, point);
    }
}
