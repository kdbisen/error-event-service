package com.example.errorevent.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Interface for step implementations
 */
public interface StepService {
    String execute(String input, String correlationId) throws Exception;
    String getStepName();
}

/**
 * Step 1: Validation
 */
@Slf4j
@Service("validationStep")
@RequiredArgsConstructor
class ValidationStepService implements StepService {
    
    @Override
    public String execute(String input, String correlationId) throws Exception {
        log.info("[Step 1 - Validation] Processing with correlationId: {}", correlationId);
        
        if (input == null || input.trim().isEmpty()) {
            throw new IllegalArgumentException("Input cannot be empty");
        }
        
        if (input.length() < 3) {
            throw new IllegalArgumentException("Input must be at least 3 characters long");
        }
        
        log.info("[Step 1 - Validation] Validation successful for: {}", input);
        return "VALIDATED: " + input;
    }
    
    @Override
    public String getStepName() {
        return "validation";
    }
}

/**
 * Step 2: Data Processing
 */
@Slf4j
@Service("dataProcessingStep")
@RequiredArgsConstructor
class DataProcessingStepService implements StepService {
    
    @Override
    public String execute(String input, String correlationId) throws Exception {
        log.info("[Step 2 - Data Processing] Processing with correlationId: {}", correlationId);
        
        // Simulate processing delay
        Thread.sleep(100);
        
        // Simulate processing error for certain inputs
        if (input.contains("FAIL_PROCESSING")) {
            throw new RuntimeException("Data processing failed: Invalid data format detected");
        }
        
        String processed = input.toUpperCase() + "_PROCESSED";
        log.info("[Step 2 - Data Processing] Processing successful: {}", processed);
        return processed;
    }
    
    @Override
    public String getStepName() {
        return "dataProcessing";
    }
}

/**
 * Step 3: External Service Call (simulated)
 */
@Slf4j
@Service("externalServiceStep")
@RequiredArgsConstructor
class ExternalServiceStepService implements StepService {
    
    @Override
    public String execute(String input, String correlationId) throws Exception {
        log.info("[Step 3 - External Service] Calling external service with correlationId: {}", correlationId);
        
        // Simulate external service call
        Thread.sleep(150);
        
        // Simulate timeout or external service failure
        if (input.contains("TIMEOUT")) {
            throw new RuntimeException("External service timeout after 30 seconds");
        }
        
        if (input.contains("EXTERNAL_ERROR")) {
            throw new RuntimeException("External service returned error: 500 Internal Server Error");
        }
        
        String result = input + "_EXTERNAL_OK";
        log.info("[Step 3 - External Service] External service call successful: {}", result);
        return result;
    }
    
    @Override
    public String getStepName() {
        return "externalService";
    }
}

/**
 * Step 4: Database Persistence (simulated)
 */
@Slf4j
@Service("persistenceStep")
@RequiredArgsConstructor
class PersistenceStepService implements StepService {
    
    @Override
    public String execute(String input, String correlationId) throws Exception {
        log.info("[Step 4 - Persistence] Saving to database with correlationId: {}", correlationId);
        
        // Simulate database operation
        Thread.sleep(50);
        
        // Simulate database connection error
        if (input.contains("DB_ERROR")) {
            throw new RuntimeException("Database connection failed: Connection timeout");
        }
        
        // Simulate constraint violation
        if (input.contains("DUPLICATE")) {
            throw new RuntimeException("Database constraint violation: Duplicate entry");
        }
        
        String saved = input + "_SAVED";
        log.info("[Step 4 - Persistence] Data persisted successfully: {}", saved);
        return saved;
    }
    
    @Override
    public String getStepName() {
        return "persistence";
    }
}

