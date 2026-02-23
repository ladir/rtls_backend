package com.rtls.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class BgController {

    @Value("${app.factoryWidth}")
    private int factoryWidth;

    @Value("${app.factoryHeight}")
    private int factoryHeight;

    @Value("${app.dbYIsBottomLeft:true}")
    private boolean dbYIsBottomLeft;

    @Value("${app.backgroundImage}")
    private String backgroundImagePath;

    @GetMapping("/bg")
    public Map<String, Object> bg() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("factoryWidth", factoryWidth);
        res.put("factoryHeight", factoryHeight);
        res.put("invertY", dbYIsBottomLeft);
        res.put("backgroundUrl", "/api/bg/image");
        return res;
    }

    @GetMapping("/bg/image")
    public ResponseEntity<ByteArrayResource> bgImage() throws Exception {
        Path p = Path.of(backgroundImagePath);
        if (!Files.exists(p)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        byte[] bytes = Files.readAllBytes(p);
        ByteArrayResource body = new ByteArrayResource(bytes);

        String lower = p.getFileName().toString().toLowerCase();
        MediaType mt = (lower.endsWith(".jpg") || lower.endsWith(".jpeg"))
                ? MediaType.IMAGE_JPEG
                : MediaType.IMAGE_PNG;

        return ResponseEntity.ok()
                .contentType(mt)
                .contentLength(bytes.length)
                .cacheControl(CacheControl.noCache())
                .body(body);
    }
}
