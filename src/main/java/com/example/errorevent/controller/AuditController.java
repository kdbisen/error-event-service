package com.example.errorevent.controller;

import com.example.errorevent.model.Event;
import com.example.errorevent.model.EventType;
import com.example.errorevent.repository.EventRepository;
import com.example.errorevent.service.EventLogger;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final EventLogger eventLogger;
    private final EventRepository eventRepository;

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> req) {
        String userId = req.get("userId");
        String corrId = req.getOrDefault("correlationId", UUID.randomUUID().toString());
        
        eventLogger.audit("LOGIN", "USER", userId, userId, "user_login", corrId,
                Map.of("ipAddress", req.getOrDefault("ipAddress", "unknown")));

        return ResponseEntity.ok(Map.of(
                "success", true,
                "userId", userId,
                "correlationId", corrId
        ));
    }

    @PostMapping("/create")
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> req) {
        String actorId = getCurrentUser();
        String resourceType = req.getOrDefault("resourceType", "RESOURCE").toString();
        String resourceId = req.getOrDefault("resourceId", UUID.randomUUID().toString()).toString();
        String corrId = req.getOrDefault("correlationId", UUID.randomUUID().toString()).toString();

        eventLogger.audit("CREATE", resourceType, resourceId, actorId, "resource_created", corrId,
                Map.of("details", req.getOrDefault("details", "")));

        return ResponseEntity.ok(Map.of("success", true, "resourceId", resourceId));
    }

    @PutMapping("/update/{resourceId}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable String resourceId, 
                                                       @RequestBody Map<String, Object> req) {
        String actorId = getCurrentUser();
        String resourceType = req.getOrDefault("resourceType", "RESOURCE").toString();
        String corrId = req.getOrDefault("correlationId", UUID.randomUUID().toString()).toString();

        eventLogger.audit("UPDATE", resourceType, resourceId, actorId, "resource_updated", corrId,
                Map.of("changes", req.getOrDefault("changes", "")));

        return ResponseEntity.ok(Map.of("success", true, "resourceId", resourceId));
    }

    @DeleteMapping("/delete/{resourceId}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable String resourceId) {
        String actorId = getCurrentUser();
        eventLogger.audit("DELETE", "RESOURCE", resourceId, actorId, "resource_deleted",
                UUID.randomUUID().toString(), Map.of());
        return ResponseEntity.ok(Map.of("success", true));
    }

    @GetMapping("/events")
    public ResponseEntity<List<Event>> getAudits(@RequestParam(required = false) String actorId,
                                                  @RequestParam(required = false) String action,
                                                  @RequestParam(required = false) String resourceType) {
        List<Event> all = eventRepository.findByTypeOrderByTimestampDesc(EventType.AUDIT);
        
        List<Event> filtered = all.stream()
                .filter(e -> actorId == null || actorId.equals(e.getActorId()))
                .filter(e -> action == null || action.equals(e.getAction()))
                .filter(e -> resourceType == null || resourceType.equals(e.getResourceType()))
                .limit(100)
                .toList();

        return ResponseEntity.ok(filtered);
    }

    private String getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.isAuthenticated()) ? auth.getName() : "system:anonymous";
    }
}
