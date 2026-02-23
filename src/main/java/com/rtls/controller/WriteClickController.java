// src/main/java/com/rtls/controller/WriteClickController.java
package com.rtls.controller;

import com.rtls.dto.WriteClickRequest;
import com.rtls.service.WriteClickService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class WriteClickController {

    private final WriteClickService service;

    public WriteClickController(WriteClickService service) {
        this.service = service;
    }

    /**
     * ✅ 프론트(시뮬)에서 호출:
     * - Vite proxy 사용 시:  /api/write-click
     * - 혹시 기존 코드가 남아있으면: /api/rtls/write-click
     */
    @PostMapping({"/write-click", "/rtls/write-click"})
    public ResponseEntity<Map<String, Object>> writeClick(@RequestBody WriteClickRequest req) {
        // 서비스에서 InfluxDB write
        service.write(req);

        Map<String, Object> res = new HashMap<>();
        res.put("result", "SUCCESS");
        res.put("tag_id", req.tag_id);
        res.put("status", req.status);
        res.put("x", req.x);
        res.put("y", req.y);
        res.put("client_ts_ms", req.client_ts_ms);
        res.put("server_time", Instant.now().toString());
        return ResponseEntity.ok(res);
    }
}
