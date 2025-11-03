package com.example.errorevent.controller;

import com.example.errorevent.service.EodReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class EodReportController {

    private final EodReportService eodReportService;

    @PostMapping("/eod/trigger")
    public ResponseEntity<Map<String, Object>> triggerReport() {
        try {
            eodReportService.triggerReport();
            return ResponseEntity.ok(Map.of("success", true, "message", "EOD report generation triggered"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "error", e.getMessage()));
        }
    }
}

