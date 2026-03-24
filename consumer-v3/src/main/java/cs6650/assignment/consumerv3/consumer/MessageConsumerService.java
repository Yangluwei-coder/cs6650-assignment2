package cs6650.assignment.consumerv3.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.*;
import cs6650.assignment.consumerv3.filter.DuplicateMessageFilter;
import cs6650.assignment.consumerv3.model.ChatMessage;
import cs6650.assignment.consumerv3.stats.StatsAggregator;
import cs6650.assignment.consumerv3.writer.BatchDatabaseWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class MessageConsumerService {

    private static final String QUEUE_PREFIX = "room.";
    private static final int ROOM_COUNT = 20;

    @Value("${rabbitmq.host}")
    private String rabbitHost;

    @Value("${rabbitmq.username}")
    private String rabbitUser;

    @Value("${rabbitmq.password}")
    private String rabbitPass;

    @Value("${consumer.threads.per.room:2}")
    private int threadsPerRoom;

    @Value("${consumer.prefetch:300}")
    private int prefetch;

    private final BatchDatabaseWriter dbWriter;
    private final DuplicateMessageFilter dupFilter;
    private final StatsAggregator stats;
    private final ObjectMapper mapper = new ObjectMapper();

    // 独立的Consumer线程池（与Writer线程池分离）
    private ExecutorService consumerPool;

    public MessageConsumerService(BatchDatabaseWriter dbWriter,
                                  DuplicateMessageFilter dupFilter,
                                  StatsAggregator stats) {
        this.dbWriter = dbWriter;
        this.dupFilter = dupFilter;
        this.stats = stats;
    }

    @PostConstruct
    public void start() throws Exception {
        int totalThreads = ROOM_COUNT * threadsPerRoom;
        consumerPool = Executors.newFixedThreadPool(totalThreads,
                r -> new Thread(r, "mq-consumer-" + System.nanoTime()));

        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(rabbitHost);
        factory.setUsername(rabbitUser);
        factory.setPassword(rabbitPass);
        factory.setAutomaticRecoveryEnabled(true);

        Connection connection = factory.newConnection();

        for (int i = 1; i <= ROOM_COUNT; i++) {
            final String roomId = String.valueOf(i);
            final String queueName = QUEUE_PREFIX + i;

            for (int t = 0; t < threadsPerRoom; t++) {
                consumerPool.submit(() -> startConsumerThread(connection, queueName, roomId));
            }
        }
        System.out.println("MessageConsumerService started: " + totalThreads + " consumer threads");
    }

    private void startConsumerThread(Connection connection, String queueName, String roomId) {
        try {
            Channel channel = connection.createChannel();
            channel.basicQos(prefetch);

            DeliverCallback deliverCallback = (tag, delivery) -> {
                long deliveryTag = delivery.getEnvelope().getDeliveryTag();
                String payload = new String(delivery.getBody(), StandardCharsets.UTF_8);
                try {
                    ChatMessage msg = mapper.readValue(payload, ChatMessage.class);

                    // 去重
                    if (dupFilter.isDuplicate(msg.getMessageId())) {
                        channel.basicAck(deliveryTag, false);
                        return;
                    }

                    // 放入Write-Behind缓冲队列（不直接写库）
                    dbWriter.enqueue(msg);

                    // 更新统计
                    stats.record(msg);

                    // ACK
                    channel.basicAck(deliveryTag, false);

                } catch (Exception e) {
                    System.err.println("Failed to process message: " + e.getMessage());
                    channel.basicNack(deliveryTag, false, true);
                }
            };

            channel.basicConsume(queueName, false, deliverCallback, t -> {});
            System.out.println("Consumer started: " + queueName);

        } catch (Exception e) {
            System.err.println("Consumer thread error for " + queueName + ": " + e.getMessage());
        }
    }
}