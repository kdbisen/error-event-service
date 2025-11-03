package com.example.errorevent.repository;

import com.example.errorevent.model.Event;
import com.example.errorevent.model.EventType;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface EventRepository extends MongoRepository<Event, String> {
    List<Event> findByTypeOrderByTimestampDesc(EventType type);
    List<Event> findByCorrelationIdOrderByTimestampAsc(String correlationId);
    List<Event> findByServiceAndEnvironmentAndTimestampBetweenOrderByTimestampAsc(String service, String environment, Instant start, Instant end);
}


