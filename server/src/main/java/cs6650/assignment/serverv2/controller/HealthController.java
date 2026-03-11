package cs6650.assignment.serverv2.controller;

import cs6650.assignment.serverv2.util.ChannelPool;
import com.rabbitmq.client.Channel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
public class HealthController {

    @Autowired
    private ChannelPool channelPool; // 注入你写的通道池

    @GetMapping("/health")
    public String health() {
        return "OK";
    }

    // 新增一个 POST 接口，用于压力测试
    @PostMapping("/chat")
    public String postMessage(@RequestBody String message) {
        Channel channel = null;
        try {
            channel = channelPool.borrowChannel(); // 从池中借出 Channel

            // 发送到随机一个 room 队列（例如 room.1）进行测试
            channel.basicPublish("", "room.1", null, message.getBytes());

            return "Message Sent";
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        } finally {
            if (channel != null) {
                channelPool.returnChannel(channel); // 务必归还 Channel
            }
        }
    }
}