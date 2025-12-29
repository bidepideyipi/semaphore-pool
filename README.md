# Semaphore Pool - Multi-threaded Rate Limiting Library

A Java library for controlling message queue consumption rates using semaphore-based token bucket mechanism.

## Features

- 🚀 **Thread-Safe Rate Limiting**: Control consumption rate across multiple threads
- 🔄 **Auto Token Reset**: Automatically refresh tokens every second
- 📊 **Multi-Topic Support**: Distribute tokens across different MQ topics with configurable ratios
- ⚙️ **Dynamic Configuration**: Monitor and apply configuration changes without restart (standalone mode)
- 🎯 **JDK 1.8 Compatible**: Works with Java 8 and above
- 🌱 **Spring Boot Auto-Configuration**: Seamless integration with Spring Boot applications

## Quick Start

### 1. Add Dependency

Add the JAR to your project classpath or install to local Maven repository.

### 2. Configuration

Create `application.yml` in your resources directory:

#### Single Topic Mode
```yaml
application:
  semaphore:
    pool:
      depth: 100        # Maximum number of tokens
      blockTime: 900    # Block time in milliseconds when tokens exhausted
```

#### Multi-Topic Mode
```yaml
application:
  semaphore:
    pool:
      depth: 100
      blockTime: 900
      topics:
        - MQ           # Topic names
        - CNCCQ
      ratio:
        - 0.1          # Traffic ratio (must sum to 1.0)
        - 0.9
```

### 3. Usage

#### Single Topic Example

```java
import com.github.semaphore.pool.SemaphorePool;
import java.util.concurrent.TimeUnit;

public class MQConsumer {
    private SemaphorePool semaphorePool;
    
    public void init() throws Exception {
        semaphorePool = new SemaphorePool();
    }
    
    public void consumeMessage() {
        // Try to acquire permit before consuming
        if (semaphorePool.tryAcquire()) {
            try {
                // Process your message here
                processMessage();
            } finally {
                // Always release permit
                semaphorePool.release();
            }
        } else {
            // Failed to acquire permit - rate limit exceeded
            System.out.println("Rate limit exceeded");
        }
    }
    
    public void shutdown() {
        semaphorePool.shutdown();
    }
}
```

#### Multi-Topic Example

```java
import com.github.semaphore.pool.SemaphorePool;
import java.util.concurrent.TimeUnit;

public class MultiTopicConsumer {
    private SemaphorePool semaphorePool;
    
    public void init() throws Exception {
        semaphorePool = new SemaphorePool();
    }
    
    public void consumeFromTopic(String topic) {
        // Try to acquire permit for specific topic
        if (semaphorePool.tryAcquire(topic)) {
            try {
                // Process message from specific topic
                processMessage(topic);
            } finally {
                // Release permit for specific topic
                semaphorePool.release(topic);
            }
        } else {
            System.out.println("Rate limit exceeded for topic: " + topic);
        }
    }
    
    public void shutdown() {
        semaphorePool.shutdown();
    }
}
```

## Configuration Properties

| Property | Type | Required | Description | Default |
|----------|------|----------|-------------|---------|
| `application.semaphore.pool.depth` | Integer | No | Maximum number of tokens | 100 |
| `application.semaphore.pool.blockTime` | Long | No | Block time in milliseconds | 900 |
| `application.semaphore.pool.topics` | List<String> | No | MQ topic names | [] |
| `application.semaphore.pool.ratio` | List<Double> | No | Traffic ratio per topic (must sum to 1.0) | [] |

## How It Works

### Token Bucket Algorithm

1. **Initialization**: Create a semaphore pool with configured depth (e.g., 100 tokens)
2. **Token Acquisition**: Threads try to acquire a token before processing messages
   - If available: Acquire token and process message
   - If exhausted: Block for configured time or fail
3. **Token Reset**: Every 1 second, all tokens are reset to maximum depth
4. **Configuration Monitoring**: Check for config changes every 1 second

### Multi-Topic Distribution

When multiple topics are configured, the total token pool is distributed according to ratios:

```
Total Depth: 100
Topics: [MQ, CNCCQ]
Ratio: [0.1, 0.9]

Result:
- MQ gets 10 tokens (100 * 0.1)
- CNCCQ gets 90 tokens (100 * 0.9)
```

## API Reference

### SemaphorePool

#### Constructor
```java
// Use default configuration (application.yml)
SemaphorePool pool = new SemaphorePool();

// Use custom configuration path
SemaphorePool pool = new SemaphorePool("config/custom.yml");
```

#### Methods

| Method | Description | Returns |
|--------|-------------|---------|  
| `tryAcquire()` | Try to acquire permit (uses blockTime from config) | boolean |
| `tryAcquire(topic)` | Try to acquire permit for specific topic | boolean |
| `release()` | Release permit (single topic) | void |
| `release(topic)` | Release permit for specific topic | void |
| `availablePermits()` | Get available permits (single topic) | int |
| `availablePermits(topic)` | Get available permits for topic | int |
| `getConfig()` | Get current configuration | SemaphorePoolConfig |
| `shutdown()` | Stop background tasks | void |
| `isRunning()` | Check if pool is running | boolean |

## Building from Source

```bash
# Compile
mvn clean compile

# Run tests
mvn test

# Package JAR
mvn package

# The JAR will be created at: target/semaphore-pool-1.0.0.jar
```

## Running Examples

```bash
# Single topic example
mvn exec:java -Dexec.mainClass="com.github.semaphore.pool.example.SingleTopicExample"

# Multi-topic example
mvn exec:java -Dexec.mainClass="com.github.semaphore.pool.example.MultiTopicExample"
```

## Requirements

- JDK 1.8 or higher
- Maven 3.x (for building)

## Thread Safety

All public methods are thread-safe and can be called concurrently from multiple threads.

## Best Practices

1. **Always Release Permits**: Use try-finally blocks to ensure permits are released
2. **Configure Appropriate Depth**: Set depth based on downstream service capacity
3. **Monitor Available Permits**: Track permit availability to detect bottlenecks
4. **Graceful Shutdown**: Call `shutdown()` when application terminates
5. **Validate Configuration**: Ensure ratios sum to 1.0 in multi-topic mode

## License

MIT License

## Author

Semaphore Pool Development Team
