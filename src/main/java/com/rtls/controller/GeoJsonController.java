// src/main/java/com/rtls/controller/GeoJsonController.java
package com.rtls.controller;

import com.rtls.service.GeoJsonService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class GeoJsonController {

    private final GeoJsonService service;

    public GeoJsonController(GeoJsonService service) {
        this.service = service;
    }

    // ✅ 기존 (경로/트레이스 포함)
    @GetMapping("/geojson")
    public Map<String, Object> geojson(
            @RequestParam(required = false, defaultValue = "-10d") String start,
            @RequestParam(required = false, defaultValue = "now()") String end,
            @RequestParam(required = false, defaultValue = "") String mode
    ) {
        return service.buildGeoJson(start, end, mode);
    }

    // ✅ 추가: 현재 위치 전용 (S/T)
    @GetMapping("/current/geojson")
    public Map<String, Object> currentGeojson(
            @RequestParam(required = false, defaultValue = "-6d") String rangeStart
    ) {
        return service.buildCurrentGeoJson(rangeStart);
    }
}
