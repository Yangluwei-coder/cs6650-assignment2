package cs6650.assignment.serverv2.util;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.BuiltinExchangeType;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeoutException;

@Component
public class ChannelPool {

    private final BlockingQueue<Channel> pool;
    private Connection connection;
    private final int poolSize = 20;
    private static final String EXCHANGE_NAME = "chat.exchange";
    private static final int ROOM_COUNT = 20;

    public ChannelPool() {
        this.pool = new LinkedBlockingQueue<>(poolSize);
    }

    @PostConstruct
    public void init() throws IOException, TimeoutException {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("44.218.121.105");
        factory.setPort(5672);
        factory.setVirtualHost("/");
        factory.setAutomaticRecoveryEnabled(true);
        factory.setUsername("admin");
        factory.setPassword("6650");

        this.connection = factory.newConnection();

        for (int i = 0; i < poolSize; i++) {
            Channel ch = connection.createChannel();

            ch.exchangeDeclare(EXCHANGE_NAME, BuiltinExchangeType.TOPIC, true);

            for (int roomId = 1; roomId <= ROOM_COUNT; roomId++) {
                String queueName = "room." + roomId;
                ch.queueDeclare(queueName, true, false, false, null);
                ch.queueBind(queueName, EXCHANGE_NAME, queueName);
            }

            pool.add(ch);
        }
    }

    public Channel borrowChannel() throws InterruptedException, IOException {
        Channel ch = pool.take();
        if (ch == null || !ch.isOpen()) {
            ch = connection.createChannel();
        }
        return ch;
    }

    public void returnChannel(Channel channel) {
        if (channel != null && channel.isOpen()) {
            pool.offer(channel);
        } else {
            try {
                pool.offer(connection.createChannel());
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void close() {
        try {
            for (Channel ch : pool) {
                if (ch.isOpen()) ch.close();
            }
            if (connection != null && connection.isOpen()) connection.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}