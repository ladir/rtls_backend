package com.rtls.controller;

import com.rtls.dto.WriteClickRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/rtls")
public class RtlsController {

	@GetMapping("/health")
	public ResponseEntity<Map<String, Object>> health() {
		Map<String, Object> res = new HashMap<>();
		res.put("status", "OK");
		res.put("service", "RTLS");
		return ResponseEntity.ok(res);
	}

	@PostMapping("/click")
	public ResponseEntity<Map<String, Object>> click(@RequestBody WriteClickRequest req) {
		Map<String, Object> res = new HashMap<>();
		res.put("result", "SUCCESS");
		res.put("tag_id", req.tag_id);
		res.put("status", req.status);
		res.put("x", req.x);
		res.put("y", req.y);
		res.put("client_ts_ms", req.client_ts_ms);
		return ResponseEntity.ok(res);
	}
}
