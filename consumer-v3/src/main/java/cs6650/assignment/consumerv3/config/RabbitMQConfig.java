package cs6650.assignment.consumerv3.config;

import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ连接配置
 * 连接参数在 application.properties 里，
 * MessageConsumerService 直接用 ConnectionFactory 连接。
 * 这里不需要额外配置，保留作扩展用。
 */
@Configuration
public class RabbitMQConfig {
    // 连接参数通过 @Value 注入到 MessageConsumerService
    // 如果后续需要添加 Bean（如 ConnectionFactory Bean），在这里添加
}