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

    private EventType type;          // ERROR, INFO, ...
    private ErrorSeverity severity;  // for ERROR/WARN
    private String subType;          // e.g., validation_error, db_timeout

    @Indexed
    private String service;          // service name
    private String environment;      // env

    @Indexed
    private String correlationId;

    private String message;          // short text

    // Optional minimal context
    private Map<String, Object> ctx;

    // Optional exception snapshot for ERROR
    private String exceptionType;
    private String exceptionMessage;
    private String stackTrace;       // truncated
}


