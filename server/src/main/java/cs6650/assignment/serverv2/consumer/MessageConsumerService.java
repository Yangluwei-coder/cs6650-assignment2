package cs6650.assignment.serverv2.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.*;
import cs6650.assignment.serverv2.handler.ChatWebSocketHandler;
import cs6650.assignment.serverv2.model.ChatMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class MessageConsumerService {

    private static final String QUEUE_NAME_PREFIX = "room.";
    private static final String RABBITMQ_HOST = "44.218.121.105";
    private static final int ROOM_COUNT = 20;

    // --- 调优参数 1: 线程数配置 ---
    // 10 线程: 每个房间 0.5 (需改逻辑) | 20 线程: 1 | 40 线程: 2 | 80 线程: 4
    private static final int THREADS_PER_ROOM = 2;

    // --- 调优参数 2: 批量确认大小 ---
    private static final int BATCH_SIZE = 50;

    // --- 调优参数 3: 预取数量 ---
    private static final int PREFETCH_COUNT = 300;

    @Autowired
    private ChatWebSocketHandler chatWebSocketHandler;

    @Autowired
    private DuplicateMessageFilter duplicateMessageFilter;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicLong totalLatency = new AtomicLong(0);
    private final AtomicLong messageCount = new AtomicLong(0);

    @PostConstruct
    public void startConsumers() throws Exception {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(RABBITMQ_HOST);
        factory.setUsername("admin");
        factory.setPassword("6650");
        factory.setAutomaticRecoveryEnabled(true);

        // 整个应用共享一个物理连接
        Connection connection = factory.newConnection();

        for (int i = 1; i <= ROOM_COUNT; i++) {
            final String roomId = String.valueOf(i);
            final String queueName = QUEUE_NAME_PREFIX + i;

            // 为每个房间启动指定数量的消费者线程
            for (int t = 0; t < THREADS_PER_ROOM; t++) {
                final int threadId = t;
                new Thread(() -> {
                    try {
                        // 每个线程拥有独立的 Channel
                        Channel channel = connection.createChannel();
                        channel.basicQos(PREFETCH_COUNT);

                        // 局部变量，用于记录当前线程未确认的消息数
                        final AtomicLong unackedCount = new AtomicLong(0);

                        DeliverCallback deliverCallback = (consumerTag, delivery) -> {
                            String payload = new String(delivery.getBody(), StandardCharsets.UTF_8);
                            long deliveryTag = delivery.getEnvelope().getDeliveryTag();

                            try {
                                ChatMessage msg = objectMapper.readValue(payload, ChatMessage.class);

                                // 1. 去重检查
                                if (duplicateMessageFilter.isDuplicate(msg.getMessageId())) {
                                    channel.basicAck(deliveryTag, false);
                                    return;
                                }

                                // 2. 延迟计算
                                long startTime = Instant.parse(msg.getTimestamp()).toEpochMilli();
                                long latency = System.currentTimeMillis() - startTime;
                                totalLatency.addAndGet(latency);
                                long currentCount = messageCount.incrementAndGet();

                                // 3. 性能广播
                                chatWebSocketHandler.broadcastToRoom(roomId, payload);

                                // 4. 指标打印
                                if (currentCount % 500 == 0) {
                                    printMetrics(currentCount);
                                }

                                // --- 核心改进: 批量确认逻辑 ---
                                if (unackedCount.incrementAndGet() >= BATCH_SIZE) {
                                    // multiple = true: 确认所有小于等于此 tag 的消息
                                    channel.basicAck(deliveryTag, true);
                                    unackedCount.set(0);
                                }

                            } catch (Exception e) {
                                // 发生错误时，将单条消息重新入队
                                channel.basicNack(deliveryTag, false, true);
                                unackedCount.set(0);
                            }
                        };

                        channel.basicConsume(queueName, false, deliverCallback, consumerTag -> {});
                        System.out.println("Started Consumer: " + queueName + " [Thread " + threadId + "]");

                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }, "Consumer-" + queueName + "-" + threadId).start();
            }
        }
    }

    private void printMetrics(long count) {
        long avgLatency = totalLatency.get() / count;
        System.out.println("\n--- Consumer Metrics ---");
        System.out.println("Processed Messages: " + count);
        System.out.println("Average End-to-End Latency: " + avgLatency + " ms");
        System.out.println("Current Strategy: BatchAck(" + BATCH_SIZE + "), Threads(" + (ROOM_COUNT * THREADS_PER_ROOM) + ")");
        System.out.println("------------------------\n");
    }
}