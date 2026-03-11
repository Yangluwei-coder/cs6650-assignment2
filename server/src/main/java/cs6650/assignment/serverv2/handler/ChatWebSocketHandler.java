package cs6650.assignment.serverv2.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.MessageProperties;
import cs6650.assignment.serverv2.model.ChatMessage;
import cs6650.assignment.serverv2.util.ChannelPool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final Map<String, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();

    @Autowired
    private ChannelPool channelPool;

    private static final String EXCHANGE_NAME = "chat.exchange";

    @PostConstruct
    public void initExchange() {
        Channel channel = null;
        try {
            channel = channelPool.borrowChannel();
            channel.exchangeDeclare(EXCHANGE_NAME, BuiltinExchangeType.TOPIC, true);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (channel != null) channelPool.returnChannel(channel);
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String roomId = extractRoomId(session);
        rooms.computeIfAbsent(roomId, k -> ConcurrentHashMap.newKeySet()).add(session);
        System.out.println("Session joined room: " + roomId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String roomId = extractRoomId(session);

        ChatMessage incoming = objectMapper.readValue(message.getPayload(), ChatMessage.class);

        ChatMessage finalMsg = ChatMessage.builder()
                .messageId(UUID.randomUUID().toString())
                .roomId(roomId)
                .userId(incoming.getUserId())
                .username(incoming.getUsername())
                .message(incoming.getMessage())
                .timestamp(Instant.now().toString())
                .messageType("TEXT")
                .serverId("EC2-Server-1")
                .clientIp(getClientIp(session))
                .build();

        String payload = objectMapper.writeValueAsString(finalMsg);

        Channel channel = null;
        try {
            channel = channelPool.borrowChannel();
            String routingKey = "room." + roomId;
            channel.basicPublish(
                    EXCHANGE_NAME,
                    routingKey,
                    MessageProperties.PERSISTENT_TEXT_PLAIN,
                    payload.getBytes()
            );
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (channel != null) channelPool.returnChannel(channel);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String roomId = extractRoomId(session);
        Set<WebSocketSession> sessions = rooms.get(roomId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) rooms.remove(roomId);
        }
    }

    public void broadcastToRoom(String roomId, String jsonPayload) {
        Set<WebSocketSession> sessions = rooms.get(roomId);
        if (sessions == null || sessions.isEmpty()) return;

        TextMessage textMessage = new TextMessage(jsonPayload);
        for (WebSocketSession s : sessions) {
            try {
                if (s != null && s.isOpen()) {
                    s.sendMessage(textMessage);
                }
            } catch (IOException e) {
            }
        }
    }

    private String extractRoomId(WebSocketSession session) {
        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        return parts[parts.length - 1];
    }

    private String getClientIp(WebSocketSession session) {
        InetSocketAddress addr = session.getRemoteAddress();
        return addr != null ? addr.getAddress().getHostAddress() : "unknown";
    }
}