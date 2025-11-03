package com.example.errorevent.controller;

import com.example.errorevent.exception.ResourceNotFoundException;
import com.example.errorevent.model.ErrorEvent;
import com.example.errorevent.model.ErrorSeverity;
import com.example.errorevent.repository.ErrorEventRepository;
import com.example.errorevent.service.ErrorEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Controller for testing error event logging
 * These endpoints intentionally throw exceptions to demonstrate the error event system
 */
@RestController
@RequestMapping("/api/test")
@RequiredArgsConstructor
public class ErrorTestController {
    
    private final ErrorEventService errorEventService;
    private final ErrorEventRepository errorEventRepository;
    
    /**
     * Test endpoint: Throw IllegalArgumentException
     * GET /api/test/validation-error
     */
    @GetMapping("/validation-error")
    public ResponseEntity<String> testValidationError(@RequestParam(required = false) String message) {
        throw new IllegalArgumentException(message != null ? message : "Invalid input parameter");
    }
    
    /**
     * Test endpoint: Throw ResourceNotFoundException
     * GET /api/test/not-found
     */
    @GetMapping("/not-found")
    public ResponseEntity<String> testNotFound(@RequestParam(required = false) String resource) {
        throw new ResourceNotFoundException(
            resource != null ? resource + " not found" : "Resource not found"
        );
    }
    
    /**
     * Test endpoint: Throw SecurityException
     * GET /api/test/security-error
     */
    @GetMapping("/security-error")
    public ResponseEntity<String> testSecurityError() {
        throw new SecurityException("Unauthorized access attempt");
    }
    
    /**
     * Test endpoint: Throw NullPointerException
     * GET /api/test/null-pointer
     */
    @GetMapping("/null-pointer")
    public ResponseEntity<String> testNullPointer() {
        String nullString = null;
        return ResponseEntity.ok(nullString.length() + "");  // Intentional NPE
    }
    
    /**
     * Test endpoint: Throw RuntimeException with custom message
     * POST /api/test/runtime-error
     */
    @PostMapping("/runtime-error")
    public ResponseEntity<String> testRuntimeError(@RequestBody Map<String, Object> payload) {
        String errorMessage = payload.getOrDefault("message", "Runtime error occurred").toString();
        throw new RuntimeException(errorMessage);
    }
    
    /**
     * Test endpoint: Simulate database error
     * GET /api/test/database-error
     */
    @GetMapping("/database-error")
    public ResponseEntity<String> testDatabaseError() {
        throw new RuntimeException("Database connection failed: Connection timeout");
    }
    
    /**
     * Test endpoint: Simulate timeout
     * GET /api/test/timeout
     */
    @GetMapping("/timeout")
    public ResponseEntity<String> testTimeout() {
        throw new RuntimeException("Request timeout after 30 seconds");
    }
    
    /**
     * Query error events by severity
     * GET /api/test/errors/severity/{severity}
     */
    @GetMapping("/errors/severity/{severity}")
    public ResponseEntity<List<ErrorEvent>> getErrorsBySeverity(@PathVariable String severity) {
        try {
            ErrorSeverity errorSeverity = ErrorSeverity.valueOf(severity.toUpperCase());
            List<ErrorEvent> events = errorEventService.getBySeverity(errorSeverity);
            return ResponseEntity.ok(events);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }
    
    /**
     * Query error events by exception type
     * GET /api/test/errors/exception/{exceptionType}
     */
    @GetMapping("/errors/exception/{exceptionType}")
    public ResponseEntity<List<ErrorEvent>> getErrorsByExceptionType(@PathVariable String exceptionType) {
        List<ErrorEvent> events = errorEventService.getByExceptionType(exceptionType);
        return ResponseEntity.ok(events);
    }
    
    /**
     * Query error events by time range
     * GET /api/test/errors?start={timestamp}&end={timestamp}
     */
    @GetMapping("/errors")
    public ResponseEntity<List<ErrorEvent>> getErrorsByTimeRange(
            @RequestParam(required = false) Instant start,
            @RequestParam(required = false) Instant end) {
        
        if (start == null) {
            start = Instant.now().minusSeconds(3600);  // Last hour
        }
        if (end == null) {
            end = Instant.now();
        }
        
        List<ErrorEvent> events = errorEventService.getByTimeRange(start, end);
        return ResponseEntity.ok(events);
    }
    
    /**
     * Query error events by correlation ID (useful for tracking multi-step process errors)
     * GET /api/test/errors/correlation/{correlationId}
     */
    @GetMapping("/errors/correlation/{correlationId}")
    public ResponseEntity<List<ErrorEvent>> getErrorsByCorrelationId(@PathVariable String correlationId) {
        // Query MongoDB using repository (you may need to add this method to repository)
        List<ErrorEvent> events = errorEventRepository.findAll().stream()
            .filter(event -> correlationId.equals(event.getCorrelationId()))
            .toList();
        return ResponseEntity.ok(events);
    }
    
    /**
     * Get all error events (for testing)
     * GET /api/test/errors/all
     */
    @GetMapping("/errors/all")
    public ResponseEntity<List<ErrorEvent>> getAllErrors() {
        List<ErrorEvent> events = errorEventRepository.findAll();
        return ResponseEntity.ok(events);
    }
}

