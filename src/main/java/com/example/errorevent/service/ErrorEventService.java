package com.example.errorevent.service;

import com.example.errorevent.model.ErrorEvent;
import com.example.errorevent.model.ErrorSeverity;
import com.example.errorevent.repository.ErrorEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service for recording error events to MongoDB
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ErrorEventService {
    
    private static final int DEFAULT_MAX_STACKTRACE_LENGTH = 20000;
    private static final int DEFAULT_MAX_BODY_LENGTH = 4000;
    
    private final ErrorEventRepository repository;
    private final ObjectMapper objectMapper;
    
    @Value("${service.name:error-event-service}")
    private String serviceName;
    
    @Value("${service.environment:development}")
    private String environment;
    
    @Value("${error-events.logging.max-stacktrace-length:20000}")
    private int maxStacktraceLength;
    
    @Value("${error-events.logging.max-body-length:4000}")
    private int maxBodyLength;
    
    @Value("${error-events.logging.include-request-body:true}")
    private boolean includeRequestBody;
    
    @Value("${error-events.logging.include-headers:true}")
    private boolean includeHeaders;
    
    /**
     * Record an error event asynchronously (non-blocking)
     */
    @Async
    public void record(Exception exception, HttpServletRequest request, Map<String, Object> extraMetadata) {
        try {
            ErrorEvent event = buildErrorEvent(exception, request, extraMetadata);
            repository.save(event);
            log.debug("Error event recorded: {}", event.getId());
        } catch (Exception e) {
            log.error("Failed to persist error event: {}", e.getMessage(), e);
        }
    }
    
    /**
     * Record an error event synchronously (blocking)
     * Use when you need to ensure the event is saved before proceeding
     */
    public void recordSync(Exception exception, HttpServletRequest request, Map<String, Object> extraMetadata) {
        try {
            ErrorEvent event = buildErrorEvent(exception, request, extraMetadata);
            repository.save(event);
            log.debug("Error event recorded synchronously: {}", event.getId());
        } catch (Exception e) {
            log.error("Failed to persist error event: {}", e.getMessage(), e);
        }
    }
    
    /**
     * Record an error event without HTTP request context
     * Useful for background jobs, schedulers, etc.
     */
    @Async
    public void record(Exception exception, Map<String, Object> extraMetadata) {
        record(exception, null, extraMetadata);
    }
    
    private ErrorEvent buildErrorEvent(Exception exception, HttpServletRequest request, 
                                      Map<String, Object> extraMetadata) {
        String exceptionType = exception.getClass().getName();
        String exceptionMessage = truncate(exception.getMessage(), 1000);
        String stackTrace = getStackTrace(exception);
        
        // Extract source class and method from stack trace
        String sourceClass = null;
        String sourceMethod = null;
        if (exception.getStackTrace() != null && exception.getStackTrace().length > 0) {
            StackTraceElement ste = exception.getStackTrace()[0];
            sourceClass = ste.getClassName();
            sourceMethod = ste.getMethodName();
        }
        
        // Extract security context
        String principal = null;
        List<String> roles = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            principal = auth.getName();
            if (auth.getAuthorities() != null) {
                roles = auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .collect(Collectors.toList());
            }
        }
        
        // Extract correlation IDs from MDC
        String requestId = MDC.get("requestId");
        String correlationId = MDC.get("correlationId");
        
        // Extract HTTP context
        String httpMethod = null;
        String path = null;
        String queryString = null;
        String clientIp = null;
        Map<String, String> headers = null;
        String requestBodySnippet = null;
        
        if (request != null) {
            httpMethod = request.getMethod();
            path = request.getRequestURI();
            queryString = request.getQueryString();
            clientIp = getClientIpAddress(request);
            
            if (includeHeaders) {
                headers = extractHeaders(request);
            }
            
            if (includeRequestBody && hasBody(request)) {
                requestBodySnippet = extractRequestBody(request);
            }
        }
        
        // Classify severity and impact
        ErrorSeverity severity = classifySeverity(exceptionType, request, sourceClass);
        String impact = classifyImpact(exceptionType, request, path);
        
        // Build the error event
        ErrorEvent.ErrorEventBuilder builder = ErrorEvent.builder()
                .timestamp(Instant.now())
                .serviceName(serviceName)
                .environment(environment)
                .exceptionType(exceptionType)
                .exceptionMessage(exceptionMessage)
                .stackTrace(truncate(stackTrace, maxStacktraceLength))
                .severity(severity)
                .impact(impact)
                .httpMethod(httpMethod)
                .path(path)
                .queryString(queryString)
                .statusCode(null)  // Set by exception handler
                .clientIp(clientIp)
                .headers(headers)
                .requestBodySnippet(requestBodySnippet)
                .principal(principal)
                .roles(roles)
                .sourceClass(sourceClass)
                .sourceMethod(sourceMethod)
                .requestId(requestId)
                .correlationId(correlationId)
                .metadata(extraMetadata);
        
        return builder.build();
    }
    
    private String getStackTrace(Throwable throwable) {
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            throwable.printStackTrace(pw);
            return sw.toString();
        } catch (Exception e) {
            return throwable.toString();
        }
    }
    
    private String truncate(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...[TRUNCATED]";
    }
    
    private ErrorSeverity classifySeverity(String exceptionType, HttpServletRequest request, String sourceClass) {
        if (exceptionType == null) {
            return ErrorSeverity.MEDIUM;
        }
        
        // Critical: System-level failures
        if (exceptionType.contains("OutOfMemoryError") || 
            exceptionType.contains("StackOverflowError") ||
            exceptionType.contains("VirtualMachineError")) {
            return ErrorSeverity.CRITICAL;
        }
        
        // High: Database, security, payment-related
        if (exceptionType.contains("SQLException") || 
            exceptionType.contains("DataAccessException") ||
            exceptionType.contains("DatabaseException")) {
            return ErrorSeverity.HIGH;
        }
        
        if (exceptionType.contains("AccessDeniedException") ||
            exceptionType.contains("AuthenticationException") ||
            exceptionType.contains("SecurityException")) {
            return ErrorSeverity.HIGH;
        }
        
        if (sourceClass != null && 
            (sourceClass.contains("Payment") || sourceClass.contains("Transaction"))) {
            return ErrorSeverity.HIGH;
        }
        
        // High: Critical API endpoints
        if (request != null && request.getRequestURI() != null) {
            String uri = request.getRequestURI();
            if (uri.startsWith("/api/admin") || 
                uri.startsWith("/api/payment") ||
                uri.contains("/secure")) {
                return ErrorSeverity.HIGH;
            }
        }
        
        // Medium: Validation, business logic
        if (exceptionType.contains("ValidationException") ||
            exceptionType.contains("IllegalArgumentException") ||
            exceptionType.contains("IllegalStateException")) {
            return ErrorSeverity.MEDIUM;
        }
        
        // Default to medium
        return ErrorSeverity.MEDIUM;
    }
    
    private String classifyImpact(String exceptionType, HttpServletRequest request, String path) {
        if (exceptionType == null) {
            return "unknown";
        }
        
        if (exceptionType.contains("AccessDenied") || exceptionType.contains("AuthorizationDenied")) {
            return "security_access_denied";
        }
        
        if (exceptionType.contains("Authentication")) {
            return "authentication_failure";
        }
        
        if (exceptionType.contains("Validation")) {
            return "validation_error";
        }
        
        if (exceptionType.contains("Timeout") || exceptionType.contains("TimedOut")) {
            return "timeout";
        }
        
        if (exceptionType.contains("NotFoundException")) {
            return "resource_not_found";
        }
        
        if (path != null) {
            if (path.contains("/payment") || path.contains("/transaction")) {
                return "payment_error";
            }
            if (path.contains("/user") || path.contains("/account")) {
                return "user_data_error";
            }
        }
        
        return "general_failure";
    }
    
    private Map<String, String> extractHeaders(HttpServletRequest request) {
        Map<String, String> headers = new HashMap<>();
        Enumeration<String> headerNames = request.getHeaderNames();
        if (headerNames != null) {
            while (headerNames.hasMoreElements()) {
                String headerName = headerNames.nextElement();
                // Skip sensitive headers
                if (!isSensitiveHeader(headerName)) {
                    headers.put(headerName, request.getHeader(headerName));
                } else {
                    headers.put(headerName, "***REDACTED***");
                }
            }
        }
        return headers.isEmpty() ? null : headers;
    }
    
    private boolean isSensitiveHeader(String headerName) {
        String lower = headerName.toLowerCase();
        return lower.contains("authorization") ||
               lower.contains("cookie") ||
               lower.contains("x-api-key") ||
               lower.contains("token");
    }
    
    private String extractRequestBody(HttpServletRequest request) {
        try {
            Object bodyObj = request.getAttribute("cachedRequestBody");
            if (bodyObj instanceof String body && StringUtils.hasText(body)) {
                return truncate(body, maxBodyLength);
            }
        } catch (Exception e) {
            log.debug("Could not extract request body: {}", e.getMessage());
        }
        return null;
    }
    
    private boolean hasBody(HttpServletRequest request) {
        String method = request.getMethod();
        return "POST".equals(method) || "PUT".equals(method) || 
               "PATCH".equals(method) || "DELETE".equals(method);
    }
    
    private String getClientIpAddress(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(xForwardedFor)) {
            return xForwardedFor.split(",")[0].trim();
        }
        
        String xRealIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(xRealIp)) {
            return xRealIp;
        }
        
        return request.getRemoteAddr();
    }
    
    /**
     * Get error events by severity
     */
    public List<ErrorEvent> getBySeverity(ErrorSeverity severity) {
        return repository.findBySeverity(severity);
    }
    
    /**
     * Get error events by exception type
     */
    public List<ErrorEvent> getByExceptionType(String exceptionType) {
        return repository.findByExceptionType(exceptionType);
    }
    
    /**
     * Get error events in time range
     */
    public List<ErrorEvent> getByTimeRange(Instant start, Instant end) {
        return repository.findByTimestampBetween(start, end);
    }
}

