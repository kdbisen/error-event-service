package com.example.errorevent.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * MongoDB document representing an error event
 * @deprecated Use Event model with EventType.ERROR instead. This is kept for backward compatibility.
 */
@Deprecated
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "app_error_events")
public class ErrorEvent {
    
    @Id
    private String id;
    
    @CreatedDate
    private Instant timestamp;
    
    // Service metadata
    private String serviceName;
    private String environment;
    
    // Exception details
    private String exceptionType;
    private String exceptionMessage;
    private String stackTrace;  // Truncated stack trace
    
    // Classification
    private ErrorSeverity severity;
    private String impact;  // Impact description (e.g., "security_access_denied", "validation_error")
    
    // HTTP context (if applicable)
    private String httpMethod;
    private String path;
    private String queryString;
    private Integer statusCode;
    private String clientIp;
    private Map<String, String> headers;
    private String requestBodySnippet;  // Truncated request body
    
    // Security context
    private String principal;  // Username if authenticated
    private List<String> roles;
    
    // Source code location
    private String sourceClass;
    private String sourceMethod;
    
    // Correlation IDs
    private String requestId;
    private String correlationId;
    
    // Additional metadata
    private Map<String, Object> metadata;
}

