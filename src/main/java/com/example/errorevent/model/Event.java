package com.example.errorevent.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "app_events")
public class Event {
    @Id
    private String id;

    @CreatedDate
    @Indexed
    private Instant timestamp;

    private EventType type;          // ERROR, INFO, WARN, AUDIT, DOMAIN
    private ErrorSeverity severity;   // for ERROR/WARN
    
    @Indexed
    private String subType;           // e.g., validation_error, user_login, data_created

    @Indexed
    private String service;
    private String environment;

    // OpenShift/Kubernetes cluster info
    private String clusterName;      // cluster name
    @Indexed
    private String namespace;        // namespace/project
    private String podName;          // pod name
    private String nodeName;         // node name (if available)

    @Indexed
    private String correlationId;

    private String message;           // short description

    // Optional context (HTTP, user, resource, etc.)
    private Map<String, Object> ctx;

    // For ERROR events only
    private String exceptionType;
    private String exceptionMessage;
    private String stackTrace;        // truncated

    // For AUDIT events - who, what, resource
    private String actorId;           // user who performed action
    private String actorType;         // USER, SYSTEM, SERVICE
    private String action;             // CREATE, UPDATE, DELETE, LOGIN, etc.
    private String resourceType;      // ORDER, USER, PAYMENT, etc.
    private String resourceId;        // ID of the resource
}
