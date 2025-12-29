# Product Requirements Document - Semaphore Pool

## 1. Overview

### 1.1 Product Name
Semaphore Pool - Multi-threaded Rate Limiting Library

### 1.2 Purpose
A Java library that provides thread-safe rate limiting for message queue consumers using semaphore-based token bucket mechanism to prevent downstream service overload.

### 1.3 Target Environment
- Java Development Kit: 1.8+
- Package Type: JAR library
- Configuration: YAML-based

## 2. Business Requirements

### 2.1 Problem Statement
When multiple threads consume messages from MQ concurrently, uncontrolled consumption rates can overwhelm downstream services, causing system failures or performance degradation.

### 2.2 Solution
Implement a centralized semaphore pool that:
- Controls the rate of message consumption across multiple threads
- Automatically refreshes tokens per second
- Supports dynamic configuration updates
- Handles multiple MQ topics with different traffic ratios

## 3. Functional Requirements

### 3.1 Core Features

#### 3.1.1 Token Management
- **Initial Token Pool**: System initializes with configurable token count (depth)
- **Token Acquisition**: Threads acquire tokens before processing messages
- **Token Release**: Automatic token management with periodic reset
- **Blocking Behavior**: Configurable block time when tokens are exhausted

#### 3.1.2 Configuration Properties

| Property | Type | Description | Example |
|----------|------|-------------|---------|
| `application.semaphore.pool.depth` | Integer | Maximum number of tokens in pool | 100 |
| `application.semaphore.pool.blockTime` | Long | Block time in milliseconds when tokens exhausted | 900 |
| `application.semaphore.pool.topics` | List<String> | MQ topic names | [MQ, CNCCQ] |
| `application.semaphore.pool.ratio` | List<Double> | Traffic ratio for each topic (must sum to 1.0) | [0.1, 0.9] |

#### 3.1.3 Multi-Topic Support
- Support multiple MQ topics with independent semaphore pools
- Distribute total token depth according to configured ratios
- Example: depth=100, topics=[MQ, CNCCQ], ratio=[0.1, 0.9]
  - MQ topic gets 10 tokens
  - CNCCQ topic gets 90 tokens

### 3.2 Dynamic Configuration

#### 3.2.1 Configuration Monitoring
- Monitor configuration changes every 1 second
- Automatically apply new configuration without restart
- Thread-safe configuration updates

#### 3.2.2 Token Reset Scheduler
- Reset all tokens to maximum depth every 1 second
- Maintains consistent consumption rate
- Independent scheduler thread

### 3.3 API Design

#### 3.3.1 Primary API
```java
public interface SemaphorePool {
    /**
     * Try to acquire a semaphore permit
     * Uses blockTime from configuration as timeout
     * @return true if permit acquired, false if timeout
     */
    boolean tryAcquire();
    
    /**
     * Try to acquire a semaphore permit for specific topic
     * Uses blockTime from configuration as timeout
     * @param topic MQ topic name
     * @return true if permit acquired, false if timeout
     */
    boolean tryAcquire(String topic);
    
    /**
     * Release a semaphore permit
     */
    void release();
    
    /**
     * Release a semaphore permit for specific topic
     * @param topic MQ topic name
     */
    void release(String topic);
}
```

#### 3.3.2 Usage Pattern
```java
// Single topic usage
if (getSemaphore().tryAcquire()) {
    try {
        // Process message from MQ
    } finally {
        getSemaphore().release();
    }
}

// Multi-topic usage
if (getSemaphore().tryAcquire("MQ")) {
    try {
        // Process message from MQ topic
    } finally {
        getSemaphore().release("MQ");
    }
}
```

## 4. Technical Requirements

### 4.1 Concurrency Implementation
- **Semaphore**: Java `java.util.concurrent.Semaphore` for permit management
- **AtomicInteger**: `java.util.concurrent.atomic.AtomicInteger` for thread-safe counter operations
- **Thread Safety**: All public methods must be thread-safe

### 4.2 Performance Requirements
- Low latency for token acquisition (< 1ms under normal conditions)
- Support 1000+ concurrent threads
- Minimal CPU overhead for monitoring and reset operations

### 4.3 Reliability Requirements
- Graceful handling of configuration errors
- Automatic recovery from transient failures
- Proper thread cleanup on shutdown

## 5. Non-Functional Requirements

### 5.1 Compatibility
- JDK 1.8 compatibility
- No external dependencies beyond standard library and YAML parser
- Compatible with Spring Boot and standalone Java applications

### 5.2 Configurability
- All parameters configurable via YAML
- Support for environment-specific configurations
- Validation of configuration values

### 5.3 Monitoring
- Expose metrics for token availability
- Track acquisition success/failure rates
- Support JMX or custom monitoring integration

## 6. Configuration Example

### 6.1 Single Topic Configuration
```yaml
application:
  semaphore:
    pool:
      depth: 100
      blockTime: 900
```

### 6.2 Multi-Topic Configuration
```yaml
application:
  semaphore:
    pool:
      depth: 100
      blockTime: 900
      topics:
        - MQ
        - CNCCQ
      ratio:
        - 0.1
        - 0.9
```

## 7. Design Constraints

### 7.1 Technical Constraints
- Must work with JDK 1.8
- Must package as standalone JAR
- No heavy framework dependencies

### 7.2 Operational Constraints
- Configuration changes take effect within 1 second
- Token reset occurs exactly every 1 second
- Block time is per-acquisition attempt

## 8. Success Criteria

### 8.1 Functional Success
- ✓ Threads can acquire tokens (blockTime from config)
- ✓ Token pool resets every second
- ✓ Configuration changes detected and applied automatically
- ✓ Multi-topic support with correct ratio distribution

### 8.2 Performance Success
- ✓ Handle 1000+ threads without deadlock
- ✓ Token acquisition completes in < 1ms (95th percentile)
- ✓ CPU overhead < 1% for monitoring/reset operations

### 8.3 Quality Success
- ✓ No resource leaks
- ✓ Proper shutdown handling
- ✓ Comprehensive error handling
- ✓ Code coverage > 80%

## 9. Future Enhancements

### 9.1 Potential Features
- Adaptive rate limiting based on downstream health
- Distributed semaphore pool across multiple JVM instances
- Metrics export to monitoring systems (Prometheus, etc.)
- Token burst allowance for temporary spikes
- Priority-based token acquisition

### 9.2 Extensibility Points
- Pluggable configuration sources (beyond YAML)
- Custom token reset strategies
- Event listeners for token state changes

## 10. Appendix

### 10.1 Terminology
- **Token**: A permit that allows a thread to proceed with message processing
- **Depth**: Maximum number of tokens available in the pool
- **Block Time**: Maximum wait time when attempting to acquire a token
- **Ratio**: Proportional distribution of tokens across multiple topics

### 10.2 References
- Java Concurrency in Practice (Brian Goetz)
- Java Semaphore Documentation: https://docs.oracle.com/javase/8/docs/api/java/util/concurrent/Semaphore.html
- Token Bucket Algorithm: https://en.wikipedia.org/wiki/Token_bucket
