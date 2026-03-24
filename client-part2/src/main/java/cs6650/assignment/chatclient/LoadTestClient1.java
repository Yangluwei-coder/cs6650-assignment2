package cs6650.assignment.chatclient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.*;

public class LoadTestClient1 {

    private static final String BASE_WS_URL = "ws://44.218.121.105:8080/chat/";
    private static final String METRICS_API_URL = "http://44.218.121.105:8081/api/metrics";
    private static final int TOTAL_MESSAGES = 50000;

    public static void main(String[] args) throws Exception {
        runTest(128);
        fetchAndLogMetrics();
    }

    private static void runTest(int numThreads) throws Exception {
        System.out.println("\n>>> Starting Scenario: " + numThreads + " threads, Total " + TOTAL_MESSAGES + " messages");

        MetricsCollector metrics = new MetricsCollector("results/metrics.csv");
        metrics.enable(true);

        BlockingQueue<ChatMessage> queue = new LinkedBlockingQueue<>(100000);
        new Thread(new MessageGenerator(queue, TOTAL_MESSAGES)).start();

        ExecutorService pool = Executors.newFixedThreadPool(numThreads);
        long startTime = System.currentTimeMillis();

        for (int i = 0; i < numThreads; i++) {
            final int roomId = (i % 20) + 1;
            String wsUrl = BASE_WS_URL + roomId;
            metrics.recordConnection();
            pool.submit(new ChatSender(wsUrl, queue, metrics));
        }

        pool.shutdown();
        pool.awaitTermination(60, TimeUnit.MINUTES);
        long endTime = System.currentTimeMillis();

        metrics.printSummary(endTime - startTime, numThreads, 0);
    }

    private static void fetchAndLogMetrics() {
        System.out.println("\n========================================");
        System.out.println(">>> Fetching Metrics from consumer-v3...");
        System.out.println("========================================");
        try {
            Thread.sleep(10000);

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(METRICS_API_URL))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                System.out.println(">>> Metrics API Response:");
                String json = response.body()
                        .replace(",\"", ",\n  \"")
                        .replace("{\"", "{\n  \"")
                        .replace("}", "\n}");
                System.out.println(json);
            } else {
                System.out.println("Metrics API returned status: " + response.statusCode());
            }
        } catch (Exception e) {
            System.err.println("Failed to fetch metrics: " + e.getMessage());
        }
        System.out.println("========================================");
    }
}