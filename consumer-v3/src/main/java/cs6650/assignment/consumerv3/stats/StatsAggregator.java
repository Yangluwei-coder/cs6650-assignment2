package cs6650.assignment.consumerv3.stats;

import cs6650.assignment.consumerv3.model.ChatMessage;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Component
public class StatsAggregator {

    // 独立的统计数据结构（不依赖数据库）
    private final ConcurrentHashMap<String, AtomicLong> roomCounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicLong> userCounts  = new ConcurrentHashMap<>();
    private final AtomicLong totalMessages = new AtomicLong(0);

    private final long startTime = System.currentTimeMillis();

    public void record(ChatMessage msg) {
        totalMessages.incrementAndGet();
        roomCounts.computeIfAbsent(msg.getRoomId(), k -> new AtomicLong()).incrementAndGet();
        userCounts.computeIfAbsent(msg.getUserId(), k -> new AtomicLong()).incrementAndGet();
    }

    public long getTotalMessages() { return totalMessages.get(); }

    public double getMessagesPerSecond() {
        long elapsed = (System.currentTimeMillis() - startTime) / 1000;
        return elapsed > 0 ? (double) totalMessages.get() / elapsed : 0;
    }

    public long getActiveUserCount() { return userCounts.size(); }

    // Top N 最活跃用户
    public List<Map<String, Object>> getTopUsers(int n) {
        return userCounts.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().get(), a.getValue().get()))
                .limit(n)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("userId", e.getKey());
                    m.put("messageCount", e.getValue().get());
                    return m;
                })
                .collect(Collectors.toList());
    }

    // Top N 最活跃房间
    public List<Map<String, Object>> getTopRooms(int n) {
        return roomCounts.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().get(), a.getValue().get()))
                .limit(n)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("roomId", e.getKey());
                    m.put("messageCount", e.getValue().get());
                    return m;
                })
                .collect(Collectors.toList());
    }

    public Map<String, Long> getRoomCounts() {
        Map<String, Long> result = new LinkedHashMap<>();
        roomCounts.forEach((k, v) -> result.put(k, v.get()));
        return result;
    }
}