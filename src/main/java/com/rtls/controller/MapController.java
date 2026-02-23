package com.rtls.controller;

import com.rtls.dto.WriteClickRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/map")
public class MapController {

    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> info() {
        Map<String, Object> res = new HashMap<>();
        res.put("width", 2000);
        res.put("height", 900);
        res.put("unit", "px");
        return ResponseEntity.ok(res);
    }

    @PostMapping("/click")
    public ResponseEntity<Map<String, Object>> mapClick(@RequestBody WriteClickRequest req) {
        Map<String, Object> res = new HashMap<>();
        res.put("message", "Map clicked");
        res.put("tag_id", req.tag_id);
        res.put("status", req.status);
        res.put("x", req.x);
        res.put("y", req.y);
        res.put("client_ts_ms", req.client_ts_ms);
        return ResponseEntity.ok(res);
    }
}
