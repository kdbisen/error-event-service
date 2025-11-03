package com.example.errorevent.exception;

import com.example.errorevent.service.EventLogger;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {
    
    private final EventLogger eventLogger;
    
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest req) {
        return handle(ex, "validation_error", HttpStatus.BAD_REQUEST, req);
    }
    
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(ResourceNotFoundException ex, HttpServletRequest req) {
        return handle(ex, "resource_not_found", HttpStatus.NOT_FOUND, req);
    }
    
    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<Map<String, Object>> handleSecurity(SecurityException ex, HttpServletRequest req) {
        return handle(ex, "security_error", HttpStatus.FORBIDDEN, req);
    }
    
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> handleRuntime(RuntimeException ex, HttpServletRequest req) {
        return handle(ex, "runtime_error", HttpStatus.INTERNAL_SERVER_ERROR, req);
    }
    
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception ex, HttpServletRequest req) {
        return handle(ex, "unhandled", HttpStatus.INTERNAL_SERVER_ERROR, req);
    }
    
    private ResponseEntity<Map<String, Object>> handle(Exception ex, String subType, HttpStatus status, HttpServletRequest req) {
        log.error("Exception: {}", ex.getMessage(), ex);
        eventLogger.error(ex, subType, null, req, Map.of());
        return ResponseEntity.status(status).body(Map.of(
                "timestamp", LocalDateTime.now(),
                "status", status.value(),
                "error", ex.getClass().getSimpleName(),
                "message", ex.getMessage(),
                "path", req.getRequestURI()
        ));
    }
}
