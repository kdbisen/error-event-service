package com.example.errorevent.service;

import com.example.errorevent.config.ClusterInfo;
import com.example.errorevent.model.*;
import com.example.errorevent.repository.EventRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EventLogger {

    private static final int MAX_STACK = 16000;

    private final EventRepository repository;
    private final ClusterInfo clusterInfo;

    @Value("${service.name:error-event-service}")
    private String serviceName;

    @Value("${service.environment:development}")
    private String environment;

    @Async
    public void info(String message, String subType, String correlationId, Map<String, Object> ctx) {
        Event event = buildEvent(EventType.INFO, null, subType, message, correlationId, ctx);
        repository.save(event);
    }

    @Async
    public void warn(String message, String subType, String correlationId, Map<String, Object> ctx) {
        Event event = buildEvent(EventType.WARN, ErrorSeverity.LOW, subType, message, correlationId, ctx);
        repository.save(event);
    }

    @Async
    public void error(Exception ex, String subType, String correlationId, HttpServletRequest request, Map<String, Object> ctx) {
        Map<String, Object> context = ctx != null ? new HashMap<>(ctx) : new HashMap<>();
        if (request != null) {
            context.put("method", request.getMethod());
            context.put("path", request.getRequestURI());
        }

        Event event = buildEvent(EventType.ERROR, classify(ex), subType, ex.getMessage(), correlationId, context);
        event.setExceptionType(ex.getClass().getName());
        event.setExceptionMessage(ex.getMessage());
        event.setStackTrace(truncate(stack(ex)));

        repository.save(event);
    }

    @Async
    public void audit(String action, String resourceType, String resourceId, String actorId, String subType, String correlationId, Map<String, Object> ctx) {
        String message = String.format("%s %s %s", action, resourceType, resourceId != null ? resourceId : "");
        Event event = buildEvent(EventType.AUDIT, null, subType, message, correlationId, ctx);
        
        event.setActorId(actorId);
        event.setActorType(actorId != null && actorId.startsWith("system:") ? "SYSTEM" : "USER");
        event.setAction(action);
        event.setResourceType(resourceType);
        event.setResourceId(resourceId);

        repository.save(event);
    }

    private Event buildEvent(EventType type, ErrorSeverity severity, String subType, String message, 
                             String correlationId, Map<String, Object> ctx) {
        Event.EventBuilder builder = Event.builder()
                .timestamp(Instant.now())
                .type(type)
                .severity(severity)
                .subType(subType)
                .service(serviceName)
                .environment(environment)
                .correlationId(correlationId != null ? correlationId : MDC.get("correlationId"))
                .message(message)
                .ctx(ctx);

        // Add cluster info if running in OpenShift/K8s
        if (clusterInfo.isRunningInCluster()) {
            builder.clusterName(clusterInfo.getClusterName())
                   .namespace(clusterInfo.getNamespace())
                   .podName(clusterInfo.getPodName())
                   .nodeName(clusterInfo.getNodeName());
        }

        return builder.build();
    }

    private String stack(Throwable t) {
        try {
            StringWriter sw = new StringWriter();
            t.printStackTrace(new PrintWriter(sw));
            return sw.toString();
        } catch (Exception e) {
            return t.toString();
        }
    }

    private String truncate(String s) {
        if (s == null) return null;
        return s.length() <= MAX_STACK ? s : s.substring(0, MAX_STACK) + "...[TRUNCATED]";
    }

    private ErrorSeverity classify(Exception ex) {
        String type = ex.getClass().getName();
        if (type.contains("OutOfMemoryError") || type.contains("StackOverflowError")) {
            return ErrorSeverity.CRITICAL;
        }
        if (type.contains("SQLException") || type.contains("DataAccess")) {
            return ErrorSeverity.HIGH;
        }
        return ErrorSeverity.MEDIUM;
    }
}
