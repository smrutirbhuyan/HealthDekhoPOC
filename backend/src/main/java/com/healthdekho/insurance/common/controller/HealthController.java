package com.healthdekho.insurance.common.controller;

import java.time.OffsetDateTime;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    @GetMapping
    public HealthStatus status() {
        return new HealthStatus("UP", OffsetDateTime.now());
    }

    public record HealthStatus(String status, OffsetDateTime checkedAt) {}
}
