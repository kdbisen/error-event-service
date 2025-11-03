package com.example.errorevent.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Async configuration for error event logging
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig {
    
    @Value("${error-events.async.core-pool-size:2}")
    private int corePoolSize;
    
    @Value("${error-events.async.max-pool-size:4}")
    private int maxPoolSize;
    
    @Value("${error-events.async.queue-capacity:1000}")
    private int queueCapacity;
    
    @Bean(name = "errorEventExecutor")
    public Executor errorEventExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("error-event-");
        executor.setRejectedExecutionHandler((r, executor1) -> {
            log.warn("Error event logging queue is full, dropping task");
        });
        executor.initialize();
        
        log.info("Error Event Executor configured - Core: {}, Max: {}, Queue: {}", 
                corePoolSize, maxPoolSize, queueCapacity);
        
        return executor;
    }
}

