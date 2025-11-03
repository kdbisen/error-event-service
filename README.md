# Error Event Service

A complete Spring Boot service demonstrating MongoDB-based error event logging for APIs that orchestrate multiple implementation steps.

## Features

- **Minimal Event model** in MongoDB (`app_events` collection)
- **Unified EventLogger** for INFO/WARN/ERROR/AUDIT
- **Global exception capture** wired to EventLogger
- **Multi-step API** that emits start/complete/error events
- **Audit logging** for security and compliance (user actions, data changes)
- **OpenShift/Kubernetes cluster info** automatically captured (namespace, pod, cluster name)
- **Correlation ID support** via MDC or payload

## Architecture

### Multi-Step Process Flow

```
API Endpoint (/api/process/execute)
    ↓
OrchestrationService
    ↓
    ├── Step 1: ValidationStepService
    ├── Step 2: DataProcessingStepService  
    ├── Step 3: ExternalServiceStepService
    └── Step 4: PersistenceStepService
```

Each step is a separate implementation that can fail independently. When any step fails, the error is:
1. Captured with step context (which step failed, completed steps, etc.)
2. Stored in MongoDB with full details
3. The orchestration stops and returns error information

## Project Structure

```
src/main/java/com/example/errorevent/
├── ErrorEventServiceApplication.java      # Main application
├── model/
│   ├── ErrorEvent.java                    # MongoDB document model
│   └── ErrorSeverity.java                 # Severity enum
├── repository/
│   └── ErrorEventRepository.java          # MongoDB repository
├── service/
│   ├── ErrorEventService.java            # Error recording service
│   ├── OrchestrationService.java         # Multi-step orchestration
│   └── StepService.java                  # Step implementations
├── controller/
│   ├── MultiStepApiController.java       # Main API with multi-step process
│   ├── ErrorTestController.java          # Error testing endpoints
│   └── HealthController.java             # Health check
├── exception/
│   ├── GlobalExceptionHandler.java       # Global exception handler
│   └── ResourceNotFoundException.java    # Custom exception
├── aspect/
│   └── ExceptionLoggingAspect.java       # AOP for service layer errors
└── config/
    ├── AsyncConfig.java                   # Async executor configuration
    └── RequestContextFilter.java         # Request context filter
```

## Setup

### Prerequisites

- Java 17+
- Maven 3.6+
- MongoDB (local or remote)

### Configuration

1. **MongoDB Setup**:
   ```yaml
   # application.yml
   spring:
     data:
       mongodb:
         uri: mongodb://localhost:27017/error_events_db
   ```
   
   Or set environment variable:
   ```bash
   export MONGODB_URI=mongodb://localhost:27017/error_events_db
   ```

2. **Build and Run**:
   ```bash
   mvn clean install
   mvn spring-boot:run
   ```

3. **OpenShift/Kubernetes Detection** (Automatic):
   
   Cluster information is **automatically detected at runtime** when running in OpenShift/K8s.
   No configuration needed - it reads from:
   
   **Environment Variables** (set by K8s/OpenShift):
   - `HOSTNAME` → Pod name (always set by K8s)
   - `NAMESPACE` / `OPENSHIFT_BUILD_NAMESPACE` / `KUBERNETES_NAMESPACE` → Namespace
   - `CLUSTER_NAME` / `OPENSHIFT_CLUSTER_NAME` → Cluster name
   - `NODE_NAME` → Node name (if exposed via downward API)
   - `POD_NAME` → Pod name (alternative)
   
   **Service Account Files** (if env vars not available):
   - `/var/run/secrets/kubernetes.io/serviceaccount/namespace` → Namespace
   - `/etc/podinfo/name` → Pod name (downward API)
   - `/etc/podinfo/nodeName` → Node name (downward API)
   
   Detection happens automatically at app startup - you'll see a log message:
   ```
   Cluster info detected - Namespace: production, Pod: error-service-abc123, Cluster: prod-cluster-1, Node: worker-01
   ```

4. **Verify**:
   ```bash
   curl http://localhost:8080/health
   ```

## Usage

### 1. Execute Multi-Step Process (Success Case)

```bash
curl -X POST http://localhost:8080/api/process/execute \
  -H "Content-Type: application/json" \
  -d '{
    "input": "test123",
    "correlationId": "corr-12345"
  }'
```

**Response**:
```json
{
  "success": true,
  "correlationId": "corr-12345",
  "result": "VALIDATED: test123_PROCESSED_EXTERNAL_OK_SAVED",
  "steps": {
    "validation": { "success": true, "duration": 101 },
    "dataProcessing": { "success": true, "duration": 150 },
    "externalService": { "success": true, "duration": 155 },
    "persistence": { "success": true, "duration": 55 }
  },
  "totalDurationMs": 461
}
```

### 2. Test Step Failures

#### Fail at Data Processing Step
```bash
curl -X POST http://localhost:8080/api/process/execute \
  -H "Content-Type: application/json" \
  -d '{
    "input": "testFAIL_PROCESSING",
    "correlationId": "corr-67890"
  }'
```

The error will be captured with metadata:
```json
{
  "step": "dataProcessing",
  "stepNumber": 2,
  "failedAtStep": "dataProcessing",
  "completedSteps": ["validation"]
}
```

#### Fail at External Service Step
```bash
curl -X POST http://localhost:8080/api/process/execute \
  -H "Content-Type: application/json" \
  -d '{
    "input": "testTIMEOUT",
    "correlationId": "corr-timeout"
  }'
```

#### Fail at Database Step
```bash
curl -X POST http://localhost:8080/api/process/execute \
  -H "Content-Type: application/json" \
  -d '{
    "input": "testDB_ERROR",
    "correlationId": "corr-db-error"
  }'
```

### 3. Query Error Events

#### Get All Errors
```bash
curl http://localhost:8080/api/test/errors/all
```

#### Get Errors by Correlation ID (Track Multi-Step Process Errors)
```bash
curl http://localhost:8080/api/test/errors/correlation/corr-67890
```

#### Get Errors by Severity
```bash
curl http://localhost:8080/api/test/errors/severity/HIGH
curl http://localhost:8080/api/test/errors/severity/CRITICAL
```

#### Get Errors by Exception Type
```bash
curl http://localhost:8080/api/test/errors/exception/java.lang.RuntimeException
```

#### Get Errors in Time Range
```bash
curl "http://localhost:8080/api/test/errors?start=2024-01-01T00:00:00Z&end=2024-01-01T23:59:59Z"
```

### 4. Test Individual Error Scenarios

```bash
# Validation error
curl http://localhost:8080/api/test/validation-error?message=Invalid%20input

# Not found error
curl http://localhost:8080/api/test/not-found?resource=User123

# Security error
curl http://localhost:8080/api/test/security-error

# Database error
curl http://localhost:8080/api/test/database-error

# Timeout
curl http://localhost:8080/api/test/timeout
```

### 5. Test Audit Events

```bash
# Log user login
curl -X POST http://localhost:8080/api/audit/login \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user-123",
    "correlationId": "corr-login-123",
    "ipAddress": "192.168.1.100"
  }'

# Create resource (audited)
curl -X POST http://localhost:8080/api/audit/create \
  -H "Content-Type: application/json" \
  -d '{
    "resourceType": "ORDER",
    "resourceId": "order-456",
    "correlationId": "corr-create-456",
    "details": "New order created"
  }'

# Update resource (audited)
curl -X PUT http://localhost:8080/api/audit/update/order-456 \
  -H "Content-Type: application/json" \
  -d '{
    "resourceType": "ORDER",
    "correlationId": "corr-update-456",
    "changes": "Status changed to shipped"
  }'

# Delete resource (audited)
curl -X DELETE http://localhost:8080/api/audit/delete/order-456

# Query audit events
curl "http://localhost:8080/api/audit/events?actorId=user-123&action=CREATE"
curl "http://localhost:8080/api/audit/events?resourceType=ORDER"
```

## Event Model

All events (INFO, WARN, ERROR, AUDIT) stored in `app_events` collection:

**Error Event Example:**
```json
{
  "id": "65a1b2c3d4e5f6g7h8i9j0k1",
  "timestamp": "2024-01-15T10:30:00Z",
  "type": "ERROR",
  "severity": "HIGH",
  "subType": "process_failed",
  "service": "error-event-service",
  "environment": "development",
  "correlationId": "corr-67890",
  "message": "Data processing failed: Invalid data format",
  "ctx": {
    "method": "POST",
    "path": "/api/process/execute",
    "failedStep": "dataProcessing"
  },
  "exceptionType": "java.lang.RuntimeException",
  "exceptionMessage": "Data processing failed: Invalid data format",
  "stackTrace": "java.lang.RuntimeException: Data processing failed..."
}
```

**Info Event Example:**
```json
{
  "id": "65a1b2c3d4e5f6g7h8i9j0k2",
  "timestamp": "2024-01-15T10:25:00Z",
  "type": "INFO",
  "subType": "process_started",
  "service": "error-event-service",
  "environment": "development",
  "correlationId": "corr-67890",
  "message": "process_started",
  "ctx": {
    "inputLength": 15
  }
}
```

**Audit Event Example:**
```json
{
  "id": "65a1b2c3d4e5f6g7h8i9j0k3",
  "timestamp": "2024-01-15T10:35:00Z",
  "type": "AUDIT",
  "subType": "resource_created",
  "service": "error-event-service",
  "environment": "development",
  "clusterName": "prod-cluster-1",
  "namespace": "production",
  "podName": "error-event-service-abc123",
  "nodeName": "node-worker-01",
  "correlationId": "corr-67890",
  "message": "CREATE ORDER order-12345",
  "ctx": {
    "details": "New order placed"
  },
  "actorId": "user-123",
  "actorType": "USER",
  "action": "CREATE",
  "resourceType": "ORDER",
  "resourceId": "order-12345"
}
```

## Severity Classification

Errors are automatically classified:

- **CRITICAL**: OutOfMemoryError, StackOverflowError, VirtualMachineError
- **HIGH**: 
  - Database exceptions (SQLException, DataAccessException)
  - Security exceptions (AccessDeniedException, AuthenticationException)
  - Payment/Transaction related errors
  - Critical API endpoints (/api/admin, /api/payment)
- **MEDIUM**: Validation errors, IllegalArgumentException, IllegalStateException
- **LOW**: Default for other exceptions

## Configuration Options

```yaml
error-events:
  enabled: true
  async:
    enabled: true
    core-pool-size: 2
    max-pool-size: 4
    queue-capacity: 1000
  logging:
    max-stacktrace-length: 20000
    max-body-length: 4000
    include-request-body: true
    include-headers: true
```

## MongoDB Queries (Direct)

You can also query MongoDB directly:

```javascript
// Get all events
db.app_events.find().pretty()

// Get only errors
db.app_events.find({ type: "ERROR" }).pretty()

// Get errors by severity
db.app_events.find({ type: "ERROR", severity: "HIGH" }).pretty()

// Get events by correlation ID (useful for tracking multi-step processes)
db.app_events.find({ correlationId: "corr-67890" }).sort({ timestamp: 1 }).pretty()

// Get events by subType
db.app_events.find({ subType: "process_failed" }).pretty()

// Get events with step context
db.app_events.find({ "ctx.failedStep": { $exists: true } }).pretty()

// Get recent events (last hour)
db.app_events.find({
  timestamp: {
    $gte: ISODate("2024-01-15T09:00:00Z"),
    $lte: ISODate("2024-01-15T10:00:00Z")
  }
}).sort({ timestamp: -1 }).pretty()

// Get events by service and environment
db.app_events.find({ 
  service: "error-event-service", 
  environment: "production" 
}).sort({ timestamp: -1 }).limit(100).pretty()

// Audit event queries
// Get all audit events
db.app_events.find({ type: "AUDIT" }).sort({ timestamp: -1 }).pretty()

// Get audit events by actor (user)
db.app_events.find({ type: "AUDIT", actorId: "user-123" }).sort({ timestamp: -1 }).pretty()

// Get audit events by action
db.app_events.find({ type: "AUDIT", action: "CREATE" }).sort({ timestamp: -1 }).pretty()

// Get audit events for a specific resource
db.app_events.find({ type: "AUDIT", resourceType: "ORDER", resourceId: "order-456" }).sort({ timestamp: -1 }).pretty()

// Get all DELETE audit events (sensitive operations)
db.app_events.find({ type: "AUDIT", action: "DELETE" }).sort({ timestamp: -1 }).pretty()

// Get audit events by actor type
db.app_events.find({ type: "AUDIT", actorType: "USER" }).sort({ timestamp: -1 }).limit(50).pretty()

// Cluster/OpenShift queries
// Get events by namespace
db.app_events.find({ namespace: "production" }).sort({ timestamp: -1 }).pretty()

// Get events by pod
db.app_events.find({ podName: "error-event-service-abc123" }).sort({ timestamp: -1 }).pretty()

// Get events by cluster
db.app_events.find({ clusterName: "prod-cluster-1" }).sort({ timestamp: -1 }).pretty()

// Get errors in specific namespace
db.app_events.find({ namespace: "production", type: "ERROR" }).sort({ timestamp: -1 }).pretty()
```

## Testing

### Run the Service
```bash
mvn spring-boot:run
```

### Test Success Flow
```bash
curl -X POST http://localhost:8080/api/process/execute \
  -H "Content-Type: application/json" \
  -d '{"input": "success123"}'
```

### Test Each Step Failure
1. **Validation fails**: Send empty input
2. **Processing fails**: Include "FAIL_PROCESSING" in input
3. **External service fails**: Include "TIMEOUT" or "EXTERNAL_ERROR" in input
4. **Database fails**: Include "DB_ERROR" or "DUPLICATE" in input

## Key Features Demonstrated

1. **Multi-Step Orchestration**: API calls multiple service implementations sequentially
2. **Error Context Enrichment**: Each error includes which step failed and which steps completed
3. **Correlation Tracking**: Errors are linked via correlationId for process tracing
4. **Automatic Capture**: All exceptions automatically captured without code changes
5. **Rich Metadata**: Error events include HTTP context, security context, and custom metadata
6. **Query Interface**: Easy querying of error events via REST API

## Integration with Your Services

To integrate this pattern into your existing services:

1. Copy `ErrorEvent`, `ErrorSeverity`, and `ErrorEventRepository`
2. Copy `ErrorEventService` and configure MongoDB connection
3. Add `GlobalExceptionHandler` to your controllers
4. Add `ExceptionLoggingAspect` for service layer errors
5. Use `errorEventService.record()` in your orchestration logic

## License

MIT

