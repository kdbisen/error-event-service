package com.example.errorevent.service;

import com.example.errorevent.service.ErrorEventService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Orchestration service that coordinates multiple steps
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrchestrationService {
    
    private final List<StepService> stepServices;
    private final ErrorEventService errorEventService;
    
    /**
     * Execute all steps in sequence
     * @param input Input data
     * @param correlationId Correlation ID for tracking
     * @param request HTTP request (for error context)
     * @return Final result
     * @throws Exception if any step fails
     */
    public OrchestrationResult executeSteps(String input, String correlationId, HttpServletRequest request) throws Exception {
        log.info("[Orchestration] Starting execution with correlationId: {}", correlationId);
        
        OrchestrationResult result = new OrchestrationResult(correlationId);
        String currentInput = input;
        
        try {
            for (StepService step : stepServices) {
                String stepName = step.getStepName();
                log.info("[Orchestration] Executing step: {}", stepName);
                
                try {
                    long startTime = System.currentTimeMillis();
                    currentInput = step.execute(currentInput, correlationId);
                    long duration = System.currentTimeMillis() - startTime;
                    
                    result.addStepResult(stepName, StepResult.success(currentInput, duration));
                    log.info("[Orchestration] Step {} completed successfully in {}ms", stepName, duration);
                    
                } catch (Exception e) {
                    // Record error with step context
                    Map<String, Object> metadata = new HashMap<>();
                    metadata.put("step", stepName);
                    metadata.put("stepNumber", result.getStepResults().size() + 1);
                    metadata.put("correlationId", correlationId);
                    metadata.put("failedAtStep", stepName);
                    metadata.put("completedSteps", result.getStepResults().keySet());
                    
                    // Record the error event
                    errorEventService.record(e, request, metadata);
                    
                    // Add failed step to result
                    result.addStepResult(stepName, StepResult.failure(e.getMessage(), 
                        System.currentTimeMillis() - result.getTotalDuration()));
                    
                    log.error("[Orchestration] Step {} failed: {}", stepName, e.getMessage());
                    
                    // Re-throw to stop execution
                    throw new StepExecutionException("Step '" + stepName + "' failed: " + e.getMessage(), e, stepName);
                }
            }
            
            result.setSuccess(true);
            result.setFinalResult(currentInput);
            log.info("[Orchestration] All steps completed successfully. Final result: {}", currentInput);
            
            return result;
            
        } catch (StepExecutionException e) {
            result.setSuccess(false);
            result.setFailureReason(e.getMessage());
            throw e;
        }
    }
    
    /**
     * Result of orchestration execution
     */
    @lombok.Data
    public static class OrchestrationResult {
        private String correlationId;
        private boolean success;
        private String finalResult;
        private String failureReason;
        private Map<String, StepResult> stepResults = new HashMap<>();
        private long totalDuration;
        
        public OrchestrationResult(String correlationId) {
            this.correlationId = correlationId;
        }
        
        public void addStepResult(String stepName, StepResult result) {
            stepResults.put(stepName, result);
            if (result.getDuration() > 0) {
                totalDuration += result.getDuration();
            }
        }
    }
    
    /**
     * Result of individual step execution
     */
    @lombok.Data
    public static class StepResult {
        private boolean success;
        private String result;
        private String error;
        private long duration;
        
        public static StepResult success(String result, long duration) {
            StepResult sr = new StepResult();
            sr.success = true;
            sr.result = result;
            sr.duration = duration;
            return sr;
        }
        
        public static StepResult failure(String error, long duration) {
            StepResult sr = new StepResult();
            sr.success = false;
            sr.error = error;
            sr.duration = duration;
            return sr;
        }
    }
    
    /**
     * Custom exception for step execution failures
     */
    public static class StepExecutionException extends Exception {
        private final String failedStep;
        
        public StepExecutionException(String message, Throwable cause, String failedStep) {
            super(message, cause);
            this.failedStep = failedStep;
        }
        
        public String getFailedStep() {
            return failedStep;
        }
    }
}

