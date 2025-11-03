package com.example.errorevent.aspect;

import com.example.errorevent.service.ErrorEventService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Aspect to capture exceptions from service layer and background jobs
 * This acts as a safety net for exceptions not caught by the global exception handler
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class ExceptionLoggingAspect {
    
    private final ErrorEventService errorEventService;
    
    /**
     * Capture exceptions from all methods in the service package
     * Excludes controllers (handled by GlobalExceptionHandler)
     */
    @AfterThrowing(
            pointcut = "execution(* com.example.errorevent.service..*(..)) || " +
                      "execution(* com.example.errorevent..*Service.*(..))",
            throwing = "ex"
    )
    public void logServiceException(JoinPoint joinPoint, Throwable ex) {
        try {
            HttpServletRequest request = resolveCurrentRequest();
            if (ex instanceof Exception exception) {
                Map<String, Object> metadata = Map.of(
                    "joinPoint", joinPoint.getSignature().toShortString(),
                    "argsCount", joinPoint.getArgs().length
                );
                errorEventService.record(exception, request, metadata);
            }
        } catch (Exception e) {
            // Never block business flow due to logging failures
            log.warn("Failed to log exception in aspect: {}", e.getMessage());
        }
    }
    
    /**
     * Capture exceptions from scheduled tasks and background jobs
     */
    @AfterThrowing(
            pointcut = "@annotation(org.springframework.scheduling.annotation.Scheduled)",
            throwing = "ex"
    )
    public void logScheduledTaskException(JoinPoint joinPoint, Throwable ex) {
        try {
            if (ex instanceof Exception exception) {
                Map<String, Object> metadata = Map.of(
                    "taskType", "scheduled",
                    "method", joinPoint.getSignature().toShortString()
                );
                errorEventService.record(exception, null, metadata);
            }
        } catch (Exception e) {
            log.warn("Failed to log scheduled task exception: {}", e.getMessage());
        }
    }
    
    private HttpServletRequest resolveCurrentRequest() {
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (requestAttributes instanceof ServletRequestAttributes servletRequestAttributes) {
            return servletRequestAttributes.getRequest();
        }
        return null;
    }
}

