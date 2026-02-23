// src/main/java/.../service/InfluxWriteService.java
package com.rtls.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.WriteApiBlocking;
import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

@Service
public class InfluxWriteService {

    private final InfluxDBClient client;

    @Value("${app.influx.bucket}") private String bucket;
    @Value("${app.influx.measurement}") private String measurement;

    public InfluxWriteService(InfluxDBClient client) {
        this.client = client;
    }

    public void writePoint(String tagId, String status, double x, double y, long clientTsMs) {
        String tsIso = DateTimeFormatter.ISO_INSTANT
                .format(Instant.ofEpochMilli(clientTsMs).atOffset(ZoneOffset.UTC))
                .replace("+00:00", "Z");

        Point p = Point
                .measurement(measurement)
                .addTag("tag_id", tagId)
                .addField("status", status)
                .addField("x", x)
                .addField("y", y)
                .addField("ts_iso", tsIso)
                .time(clientTsMs, WritePrecision.MS);

        WriteApiBlocking write = client.getWriteApiBlocking();
        write.writePoint(bucket, null, p);
    }
}
