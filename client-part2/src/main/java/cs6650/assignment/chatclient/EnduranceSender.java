package cs6650.assignment.chatclient;

import com.fasterxml.jackson.databind.ObjectMapper;
import javax.websocket.ClientEndpoint;
import javax.websocket.ContainerProvider;
import javax.websocket.Session;
import javax.websocket.WebSocketContainer;

import java.net.URI;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

@ClientEndpoint
public class EnduranceSender implements Runnable {
    private final String serverUri;
    private final BlockingQueue<ChatMessage> queue;
    private final MetricsCollector metrics;
    private final long endTimeMs;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EnduranceSender(String serverUri, BlockingQueue<ChatMessage> queue,
                           MetricsCollector metrics, long endTimeMs) {
        this.serverUri = serverUri;
        this.queue = queue;
        this.metrics = metrics;
        this.endTimeMs = endTimeMs;
    }

    @Override
    public void run() {
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();

        while (System.currentTimeMillis() < endTimeMs) {
            try {
                try (Session session = container.connectToServer(this, new URI(serverUri))) {
                    // Send messages until time is up or connection drops
                    while (System.currentTimeMillis() < endTimeMs) {
                        ChatMessage msg = queue.poll(1, TimeUnit.SECONDS);
                        if (msg == null) continue; // keep waiting, don't disconnect

                        long startTime = System.nanoTime();
                        boolean success = false;
                        try {
                            String payload = objectMapper.writeValueAsString(msg);
                            session.getAsyncRemote().sendText(payload);
                            success = true;
                        } catch (Exception e) {
                            System.err.println("Send Error: " + e.getMessage());
                            break; // reconnect
                        } finally {
                            metrics.record(
                                    System.currentTimeMillis(),
                                    System.nanoTime() - startTime,
                                    success,
                                    msg.getMessageType(),
                                    msg.getRoomId()
                            );
                        }
                    }
                }
            } catch (Exception e) {
                if (System.currentTimeMillis() < endTimeMs) {
                    // Reconnect after brief pause
                    try { Thread.sleep(500); } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
    }
}