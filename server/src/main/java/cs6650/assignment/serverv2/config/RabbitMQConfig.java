package cs6650.assignment.serverv2.config;

import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Bean
    public Connection rabbitConnection() throws Exception {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("44.218.121.105"); // 你的 EC2 公网 IP
        factory.setUsername("admin");     // 账号
        factory.setPassword("6650");      // 密码

        // 返回一个单例的连接，供所有 Consumer 使用
        return factory.newConnection();
    }
}