package cs6650.assignment.chatclient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;

public class LoadTestClient1 {

    private static final String BASE_WS_URL =
            "ws://LoadBalancer-892292294.us-east-1.elb.amazonaws.com/chat-server/chat/";

    private static final int TOTAL_MESSAGES = 500000;
    private static final int MAX_RETRIES = 3;

    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(10))
            .build();

    // 指标统计器
    private static final LongAdder successfulMessages = new LongAdder();
    private static final LongAdder connectionFailures = new LongAdder();
    private static final LongAdder retryCounts = new LongAdder();

    public static void main(String[] args) throws Exception {
        // 根据场景要求，你可以分别运行 1, 2, 4 实例测试
        int[] threadConfigs = {64, 128, 256, 512};
        for (int threads : threadConfigs) {
            runTest(threads);
            successfulMessages.reset();
            connectionFailures.reset();
            retryCounts.reset();
        }
    }

    private static void runTest(int numThreads) throws Exception {
        System.out.println("\n>>> Starting Scenario: " + numThreads + " threads, Total " + TOTAL_MESSAGES + " messages");
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        int messagesPerThread = TOTAL_MESSAGES / numThreads;
        CountDownLatch latch = new CountDownLatch(numThreads);
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>());

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < numThreads; i++) {
            executor.submit(() -> {
                WebSocket webSocket = null;
                try {
                    int roomId = ThreadLocalRandom.current().nextInt(1, 21);
                    String wsUrl = BASE_WS_URL + roomId;

                    // 1. Connection with Failure Tracking
                    try {
                        webSocket = client.newWebSocketBuilder()
                                .buildAsync(URI.create(wsUrl), new WebSocket.Listener() {})
                                .join();
                    } catch (Exception e) {
                        connectionFailures.increment();
                        return;
                    }

                    for (int j = 0; j < messagesPerThread; j++) {
                        String payload = String.format(
                                "{\"messageId\":\"%s\",\"roomId\":\"%d\",\"userId\":%d,\"username\":\"test\",\"message\":\"hello\",\"timestamp\":\"%s\",\"messageType\":\"TEXT\"}",
                                UUID.randomUUID(), roomId, ThreadLocalRandom.current().nextInt(1, 1000), Instant.now().toString()
                        );

                        // 2. Send with Retry Logic
                        boolean sent = false;
                        int attempts = 0;
                        while (!sent && attempts <= MAX_RETRIES) {
                            long start = System.currentTimeMillis();
                            try {
                                webSocket.sendText(payload, true).join();
                                long end = System.currentTimeMillis();
                                latencies.add(end - start);
                                successfulMessages.increment();
                                sent = true;
                            } catch (Exception e) {
                                attempts++;
                                retryCounts.increment();
                                if (attempts > MAX_RETRIES) break;
                            }
                        }
                    }
                    webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
                } catch (Exception e) {
                    // 记录静默错误
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        long endTime = System.currentTimeMillis();
        executor.shutdown();
        calculateMetrics(numThreads, latencies, startTime, endTime);
    }

    private static void calculateMetrics(int threads, List<Long> latencies, long start, long end) {
        if (latencies.isEmpty()) {
            System.out.println("No data collected for " + threads + " threads.");
            return;
        }
        Collections.sort(latencies);
        int size = latencies.size();
        double duration = (end - start) / 1000.0;
        double throughput = size / duration;

        System.out.println("\n--- Client Metrics (" + threads + " threads) ---");
        System.out.println("Total Runtime: " + String.format("%.2f", duration) + " s");
        System.out.println("Messages per second (Throughput): " + String.format("%.2f", throughput) + " msg/sec");
        System.out.println("Total Successful Messages: " + successfulMessages.sum());
        System.out.println("Connection Failures: " + connectionFailures.sum());
        System.out.println("Total Retries: " + retryCounts.sum());
        System.out.println("Mean Latency: " + (latencies.stream().mapToLong(Long::longValue).sum() / size) + " ms");
        System.out.println("P99 Latency: " + latencies.get((int) (size * 0.99)) + " ms");
        System.out.println("----------------------------------------------");
    }
}