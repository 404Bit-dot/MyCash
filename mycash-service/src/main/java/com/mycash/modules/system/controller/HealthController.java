package com.mycash.modules.system.controller;

import java.time.Instant;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "系统", description = "健康检查")
public class HealthController {

    @GetMapping("/ping")
    @Operation(summary = "探活")
    public Map<String, Object> ping() {
        return Map.of(
                "ok", true,
                "app", "mycash",
                "time", Instant.now().toString());
    }
}
