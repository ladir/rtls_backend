package com.rtls.controller;

import com.rtls.service.RtlsClickLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rtls")
public class RtlsClickLogController {

    private final RtlsClickLogService service;

    public RtlsClickLogController(RtlsClickLogService service) {
        this.service = service;
    }

    @GetMapping("/clicks")
    public ResponseEntity<List<Map<String, Object>>> clicks(
            @RequestParam(defaultValue = "T6") String tag_id,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return ResponseEntity.ok(service.latestClicks(tag_id, limit));
    }
}
