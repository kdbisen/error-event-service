package com.example.errorevent.repository;

import com.example.errorevent.model.ErrorEvent;
import com.example.errorevent.model.ErrorSeverity;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * MongoDB repository for ErrorEvent documents
 */
@Repository
public interface ErrorEventRepository extends MongoRepository<ErrorEvent, String> {
    
    List<ErrorEvent> findBySeverity(ErrorSeverity severity);
    
    List<ErrorEvent> findByExceptionType(String exceptionType);
    
    List<ErrorEvent> findByPath(String path);
    
    @Query("{ 'timestamp': { $gte: ?0, $lte: ?1 } }")
    List<ErrorEvent> findByTimestampBetween(Instant start, Instant end);
    
    @Query("{ 'severity': ?0, 'timestamp': { $gte: ?1 } }")
    List<ErrorEvent> findBySeverityAndTimestampAfter(ErrorSeverity severity, Instant timestamp);
    
    List<ErrorEvent> findByCorrelationId(String correlationId);
}

