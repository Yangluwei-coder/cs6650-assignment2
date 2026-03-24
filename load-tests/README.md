# Load Test Configurations and Results

## Test Environment
- **Client:** MacBook Air (local machine)
- **Server:** AWS EC2 t2.micro (44.218.121.105)
- **Consumer:** AWS EC2 t2.micro (same instance as server)
- **Database:** AWS EC2 t3.micro MySQL 8.0 (separate instance)
- **RabbitMQ:** AWS EC2 t3.micro (separate instance)
- **Client threads:** 128
- **WebSocket rooms:** 20

---

## Batch Size Optimization Tests

All tests run with 50,000 messages, 128 threads.

| Test | Batch Size | Flush Interval | Throughput (msg/s) | P99 Latency | Failed Writes |
|------|-----------|---------------|-------------------|-------------|---------------|
| 1    | 100       | 100ms         | 6,186.59          | 17.18ms     | 0             |
| 2    | 500       | 500ms         | 6,239.86          | 16.42ms     | 0             |
| 3    | 1000      | 1000ms        | 6,198.86          | 18.44ms     | 398           |
| 4    | 5000      | 1000ms        | 6,195.79          | 16.14ms     | 398           |
| 5    | 1000      | 100ms         | 6,225.10          | 14.20ms     | 0             |

**Optimal configuration selected: Batch Size = 1000, Flush Interval = 100ms**

---

## Test 1: Baseline (500,000 messages)

**Configuration:**
- Messages: 500,000
- Threads: 128
- Batch size: 1000
- Flush interval: 100ms

**Results:**
- Successful messages: 500,000
- Failed messages: 0
- Wall time: 46,912 ms
- Throughput: 10,658.25 msg/s
- Mean latency: 3.09 ms
- P50 latency: 2.84 ms
- P95 latency: 3.98 ms
- P99 latency: 7.85 ms

---

## Test 2: Stress Test (1,000,000 messages)

**Configuration:**
- Messages: 1,000,000
- Threads: 128
- Batch size: 1000
- Flush interval: 100ms

**Results:**
- Successful messages: 1,000,000
- Failed messages: 0
- Wall time: 62,014 ms
- Throughput: 16,125.39 msg/s
- Mean latency: 3.15 ms
- P50 latency: 2.91 ms
- P95 latency: 4.11 ms
- P99 latency: 7.75 ms

---

## Test 3: Endurance Test (30 minutes)

**Configuration:**
- Duration: 30 minutes (actual: 32 minutes)
- Threads: 128
- Target rate: ~80% of maximum throughput
- Batch size: 1000
- Flush interval: 100ms

**Memory Usage Over Time:**

| Time (s) | Queue Size | Memory (MB) |
|----------|-----------|-------------|
| 60       | 50,000    | 69          |
| 120      | 50,000    | 90          |
| 180      | 50,000    | 126         |
| 240      | 50,000    | 68          |
| 600      | 50,000    | 147         |
| 1200     | 50,000    | 70          |
| 1800     | 50,000    | 99          |

**Observations:**
- Memory oscillated between 42MB and 171MB due to JVM GC cycles — no memory leak detected
- Queue size remained stable at 50,000 throughout the test
- No connection pool exhaustion observed
- System remained stable for the full 32-minute duration