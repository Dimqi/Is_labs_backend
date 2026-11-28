package com.example.is_lab1.controllers;

import com.example.is_lab1.config.cache.CacheStatisticsAspect;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/cache-statistics")
@RequiredArgsConstructor
public class CacheStatisticsController {
    private final CacheStatisticsAspect statistics;

    @GetMapping
    public Map<String, Boolean> get() {
        return Map.of("enabled", statistics.isEnabled());
    }

    @PutMapping
    public Map<String, Boolean> set(@RequestParam boolean enabled) {
        statistics.setEnabled(enabled);
        return get();
    }
}
