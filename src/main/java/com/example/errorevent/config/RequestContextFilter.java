package com.example.errorevent.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.util.UUID;

/**
 * Filter to capture request body and set correlation IDs in MDC
 */
@Slf4j
@Component
@Order(1)
public class RequestContextFilter implements Filter {
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, 
                        FilterChain chain) throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        
        // Generate correlation IDs
        String requestId = UUID.randomUUID().toString();
        String correlationId = httpRequest.getHeader("X-Correlation-ID");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        
        // Set MDC for logging
        MDC.put("requestId", requestId);
        MDC.put("correlationId", correlationId);
        
        // Wrap request to cache body
        ContentCachingRequestWrapper wrappedRequest = 
            new ContentCachingRequestWrapper(httpRequest);
        
        try {
            chain.doFilter(wrappedRequest, response);
            
            // Cache request body for error event logging
            byte[] content = wrappedRequest.getContentAsByteArray();
            if (content.length > 0) {
                String body = new String(content);
                wrappedRequest.setAttribute("cachedRequestBody", body);
            }
        } finally {
            MDC.clear();
        }
    }
}

