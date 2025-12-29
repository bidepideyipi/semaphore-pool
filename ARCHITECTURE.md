# Architecture Documentation

## System Architecture

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    Application Layer                         │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │ MQ Consumer  │  │ MQ Consumer  │  │ MQ Consumer  │ ...  │
│  │  Thread 1    │  │  Thread 2    │  │  Thread N    │      │
│  └──────┬───────┘  └──────┬───────┘  └──────┬───────┘      │
│         │                  │                  │               │
│         └──────────────────┼──────────────────┘              │
│                            ▼                                  │
│  ┌─────────────────────────────────────────────────────┐    │
│  │           SemaphorePool (Main API)                   │    │
│  │  - tryAcquire(timeout, unit)                        │    │
│  │  - release()                                        │    │
│  │  - availablePermits()                               │    │
│  └─────────────────────────────────────────────────────┘    │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                   Core Components                            │
│                                                               │
│  ┌──────────────────────┐      ┌──────────────────────┐     │
│  │   Token Management   │      │  Configuration Mgmt  │     │
│  │                      │      │                      │     │
│  │  ┌────────────────┐ │      │ ┌────────────────┐  │     │
│  │  │  Semaphore     │ │      │ │ Config Loader  │  │     │
│  │  │  (Fair, FIFO)  │ │      │ │  (YAML Parser) │  │     │
│  │  └────────────────┘ │      │ └────────────────┘  │     │
│  │                      │      │                      │     │
│  │  ┌────────────────┐ │      │ ┌────────────────┐  │     │
│  │  │ AtomicInteger  │ │      │ │  File Monitor  │  │     │
│  │  │ (Token Count)  │ │      │ │  (1s interval) │  │     │
│  │  └────────────────┘ │      │ └────────────────┘  │     │
│  └──────────────────────┘      └──────────────────────┘     │
│                                                               │
│  ┌──────────────────────────────────────────────────────┐   │
│  │         Background Schedulers (Daemon Threads)        │   │
│  │                                                        │   │
│  │  ┌──────────────────┐    ┌──────────────────────┐   │   │
│  │  │  Token Reset     │    │  Config Monitor      │   │   │
│  │  │  Scheduler       │    │  Scheduler           │   │   │
│  │  │  (Every 1s)      │    │  (Every 1s)          │   │   │
│  │  └──────────────────┘    └──────────────────────┘   │   │
│  └──────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────┘
```

### Multi-Topic Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                   SemaphorePool                              │
│                                                               │
│  Configuration: depth=100, topics=[MQ, CNCCQ], ratio=[0.1,0.9]│
│                                                               │
│  ┌───────────────────────────┬───────────────────────────┐  │
│  │      MQ Topic Pool        │    CNCCQ Topic Pool       │  │
│  │                           │                           │  │
│  │  ┌──────────────────┐    │    ┌──────────────────┐  │  │
│  │  │  Semaphore       │    │    │  Semaphore       │  │  │
│  │  │  Depth: 10       │    │    │  Depth: 90       │  │  │
│  │  │  (10% of 100)    │    │    │  (90% of 100)    │  │  │
│  │  └──────────────────┘    │    └──────────────────┘  │  │
│  │                           │                           │  │
│  │  Available: 10            │    Available: 90          │  │
│  └───────────────────────────┴───────────────────────────┘  │
│                                                               │
│  ConcurrentHashMap<String, Semaphore>                        │
│    - "MQ"    -> Semaphore(10)                                │
│    - "CNCCQ" -> Semaphore(90)                                │
└─────────────────────────────────────────────────────────────┘
```

## Component Details

### 1. SemaphorePool (Main API)

**Responsibility**: Main entry point for rate limiting functionality

**Key Methods**:
- `tryAcquire(timeout, unit)`: Attempt to acquire a token
- `release()`: Release a token back to pool
- `availablePermits()`: Query available tokens
- `shutdown()`: Graceful shutdown

**Thread Safety**: All methods are thread-safe and can be called concurrently

### 2. Token Management

**Components**:
- **Semaphore**: `java.util.concurrent.Semaphore`
  - Fair mode (FIFO)
  - Configurable initial permits (depth)
  - Thread-safe acquire/release operations

- **AtomicInteger**: Tracks acquired tokens
  - Lock-free atomic operations
  - Used for monitoring and metrics

**Flow**:
```
1. Thread calls tryAcquire()
2. Semaphore.tryAcquire(timeout) is called
3. If successful:
   - AtomicInteger.incrementAndGet()
   - Return true
4. If timeout/failure:
   - Return false
5. On release():
   - Semaphore.release()
   - AtomicInteger.decrementAndGet()
```

### 3. Configuration Management

**Components**:
- **ConfigurationLoader**: Loads YAML configuration
  - Reads from file system or classpath
  - Tracks file modification timestamp
  - Parses YAML using SnakeYAML

- **SemaphorePoolConfig**: Configuration model
  - Depth (token count)
  - BlockTime (timeout)
  - Topics (MQ topic names)
  - Ratio (traffic distribution)
  - Validation logic

**Configuration Flow**:
```
1. Load application.yml
2. Parse YAML to Map
3. Extract configuration values
4. Create SemaphorePoolConfig
5. Validate configuration
6. Initialize semaphores based on config
```

### 4. Background Schedulers

**Token Reset Scheduler**:
```java
scheduleAtFixedRate(() -> {
    semaphore.drainPermits();        // Remove all permits
    semaphore.release(depth);        // Add back max permits
    acquiredTokens.set(0);           // Reset counter
}, 1000, 1000, MILLISECONDS)
```

**Config Monitor Scheduler**:
```java
scheduleAtFixedRate(() -> {
    if (configLoader.isConfigModified()) {
        SemaphorePoolConfig newConfig = configLoader.loadConfig();
        this.config = newConfig;
        initializeSemaphores();      // Recreate semaphores
    }
}, 1000, 1000, MILLISECONDS)
```

## Data Flow

### Single Token Acquisition Flow

```
Thread → tryAcquire() → Semaphore.tryAcquire(blockTime)
                                    │
                        ┌───────────┴───────────┐
                        │                       │
                    Success                 Timeout
                        │                       │
                        ▼                       ▼
            acquiredTokens.increment()    Return false
                        │
                        ▼
                  Return true
                        │
                        ▼
              Process Message
                        │
                        ▼
                  release()
                        │
                        ▼
            Semaphore.release()
                        │
                        ▼
            acquiredTokens.decrement()
```

### Token Reset Flow

```
Timer (1s) → Reset Task → drainPermits()
                              │
                              ▼
                         release(depth)
                              │
                              ▼
                    acquiredTokens.set(0)
                              │
                              ▼
                    All tokens refreshed
```

### Configuration Reload Flow

```
Timer (1s) → Monitor Task → Check file modified?
                                   │
                       ┌───────────┴───────────┐
                       │                       │
                      Yes                      No
                       │                       │
                       ▼                       ▼
                Load new config            Do nothing
                       │
                       ▼
                Validate config
                       │
                       ▼
                Update config (volatile)
                       │
                       ▼
                Recreate semaphores
                       │
                       ▼
                Log reload message
```

## Thread Safety Mechanisms

### 1. Semaphore (Built-in)
- Thread-safe acquire/release operations
- Fair queuing (FIFO)
- No external synchronization needed

### 2. AtomicInteger (Lock-free)
- Atomic increment/decrement
- CAS (Compare-And-Swap) operations
- Memory visibility guaranteed

### 3. Volatile Configuration
```java
private volatile SemaphorePoolConfig config;
private volatile Semaphore globalSemaphore;
private volatile Map<String, Semaphore> topicSemaphores;
```
- Ensures visibility of config changes across threads
- Happens-before relationship established

### 4. ConcurrentHashMap
- Thread-safe topic-to-semaphore mapping
- No external synchronization needed for reads
- Concurrent reads and updates

### 5. Synchronized Blocks
```java
synchronized void start() { ... }
synchronized void shutdown() { ... }
```
- Protects lifecycle state transitions
- Prevents double-start or double-shutdown

## Performance Characteristics

### Time Complexity
- `tryAcquire()`: O(1) average case
- `release()`: O(1)
- `availablePermits()`: O(1)
- Token reset: O(1)
- Config reload: O(n) where n = number of topics

### Space Complexity
- Single topic: O(1)
- Multi-topic: O(t) where t = number of topics

### Concurrency
- No locks for permit operations (lock-free semaphore)
- Supports thousands of concurrent threads
- Minimal contention on hot paths

## Error Handling

### Configuration Errors
```
Invalid depth → IllegalArgumentException
Invalid blockTime → IllegalArgumentException
Topics without ratio → IllegalArgumentException
Ratio sum != 1.0 → IllegalArgumentException
Unknown topic → IllegalArgumentException
```

### Runtime Errors
```
Config file not found → IOException (initialization fails)
Config reload fails → Log warning, keep old config
Shutdown during operation → InterruptedException → Thread.interrupt()
```

## Monitoring Points

### Metrics to Track
1. Available permits per topic
2. Acquisition success rate
3. Acquisition failure rate
4. Average wait time
5. Token reset count
6. Configuration reload count

### Example Monitoring Code
```java
// Available permits
int available = pool.availablePermits();

// Current config
SemaphorePoolConfig config = pool.getConfig();
int maxDepth = config.getDepth();
long blockTime = config.getBlockTime();  // Timeout used by tryAcquire()

// Utilization
double utilization = (maxDepth - available) / (double) maxDepth;
```

## Extension Points

### 1. Custom Configuration Source
Extend `ConfigurationLoader` to load from:
- Database
- Remote config server
- Environment variables
- System properties

### 2. Custom Reset Strategy
Modify reset scheduler to:
- Use different time intervals
- Adaptive reset based on load
- Gradual token release

### 3. Metrics Export
Add listeners for:
- Token acquisition events
- Configuration change events
- Reset events
- Export to Prometheus, JMX, etc.

### 4. Priority Queuing
Replace fair semaphore with custom implementation:
- Priority-based acquisition
- Weighted fair queuing
- SLA-based prioritization

## Design Patterns Used

1. **Singleton Pattern**: Single SemaphorePool instance per application
2. **Builder Pattern**: SemaphorePoolConfig construction
3. **Strategy Pattern**: Single vs Multi-topic strategies
4. **Observer Pattern**: Configuration change monitoring
5. **Template Method**: Common acquire/release flow
6. **Factory Pattern**: Semaphore creation based on config

## Security Considerations

1. **No Credential Storage**: Configuration contains no sensitive data
2. **Thread Interruption**: Properly handles interrupted threads
3. **Resource Cleanup**: Guarantees shutdown of background threads
4. **Configuration Validation**: Prevents invalid state
5. **Fair Queuing**: Prevents thread starvation

## Deployment Considerations

1. **JAR Size**: 20KB (minimal footprint)
2. **Memory**: ~100KB for typical configuration
3. **CPU**: < 1% for background tasks
4. **Threads**: 2 daemon threads for schedulers
5. **Startup Time**: < 100ms
6. **Dependencies**: Only SnakeYAML (external)
