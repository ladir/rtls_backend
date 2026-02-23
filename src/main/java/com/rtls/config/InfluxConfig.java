package com.rtls.config;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InfluxConfig {

    @Bean
    public InfluxDBClient influxDBClient(
            @Value("${app.influx.url}") String url,
            @Value("${app.influx.token}") String token,
            @Value("${app.influx.org}") String org
    ) {
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("INFLUX_TOKEN is empty");
        }
        return InfluxDBClientFactory.create(
                url,
                token.toCharArray(),
                org
        );
    }
}
