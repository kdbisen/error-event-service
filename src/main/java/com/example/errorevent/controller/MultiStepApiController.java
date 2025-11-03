package com.example.errorevent.controller;

import com.example.errorevent.service.EventLogger;
import com.example.errorevent.service.OrchestrationService;
import com.example.errorevent.service.OrchestrationService.OrchestrationResult;
import com.example.errorevent.service.OrchestrationService.StepExecutionException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/process")
@RequiredArgsConstructor
public class MultiStepApiController {
    
    private final OrchestrationService orchestrationService;
    private final EventLogger eventLogger;
    
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> execute(@RequestBody Map<String, String> req, 
                                                       HttpServletRequest httpRequest) {
        String input = req.get("input");
        String corrId = req.getOrDefault("correlationId", UUID.randomUUID().toString());
        
        try {
            eventLogger.info("process_started", "process_started", corrId, 
                    Map.of("inputLength", input != null ? input.length() : 0));
            
            OrchestrationResult result = orchestrationService.executeSteps(input, corrId, httpRequest);
            
            eventLogger.info("process_completed", "process_completed", corrId, 
                    Map.of("totalDurationMs", result.getTotalDuration()));
            
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "correlationId", corrId,
                    "result", result.getFinalResult(),
                    "steps", result.getStepResults(),
                    "totalDurationMs", result.getTotalDuration()
            ));
            
        } catch (StepExecutionException e) {
            log.error("Process failed at step {}: {}", e.getFailedStep(), e.getMessage());
            eventLogger.error(e, "process_failed", corrId, httpRequest, 
                    Map.of("failedStep", e.getFailedStep()));
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "success", false,
                    "correlationId", corrId,
                    "failedStep", e.getFailedStep(),
                    "error", e.getMessage()
            ));
            
        } catch (Exception e) {
            log.error("Unexpected error: {}", e.getMessage(), e);
            eventLogger.error(e, "unexpected_error", corrId, httpRequest, Map.of());
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "success", false,
                    "correlationId", corrId,
                    "error", e.getMessage()
            ));
        }
    }
    
    @GetMapping("/status/{correlationId}")
    public ResponseEntity<Map<String, Object>> status(@PathVariable String correlationId) {
        return ResponseEntity.ok(Map.of(
                "correlationId", correlationId,
                "status", "completed"
        ));
    }
    
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }
}
