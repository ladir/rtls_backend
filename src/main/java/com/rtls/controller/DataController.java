package com.rtls.controller;

import com.rtls.dto.MrpResponse;
import com.rtls.service.MrpService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api")
public class DataController {

    private final MrpService mrpService;

    public DataController(MrpService mrpService) {
        this.mrpService = mrpService;
    }

    @GetMapping("/data")
    public MrpResponse data(@RequestParam String start, @RequestParam String end) {
        // 프론트 값: 2025-09-24T07:00 형태
        LocalDateTime s = LocalDateTime.parse(start);
        LocalDateTime e = LocalDateTime.parse(end);
        return mrpService.run(s, e);
    }
}
