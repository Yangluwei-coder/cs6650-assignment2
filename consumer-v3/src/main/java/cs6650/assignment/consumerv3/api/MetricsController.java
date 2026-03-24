package cs6650.assignment.consumerv3.api;

import cs6650.assignment.consumerv3.stats.StatsAggregator;
import cs6650.assignment.consumerv3.writer.BatchDatabaseWriter;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    private final StatsAggregator stats;
    private final BatchDatabaseWriter writer;
    private final DataSource dataSource;

    public MetricsController(StatsAggregator stats, BatchDatabaseWriter writer, DataSource dataSource) {
        this.stats = stats;
        this.writer = writer;
        this.dataSource = dataSource;
    }

    @GetMapping
    public Map<String, Object> getMetrics() {
        Map<String, Object> result = new LinkedHashMap<>();

        // 内存统计（实时）
        result.put("totalMessagesProcessed", stats.getTotalMessages());
        result.put("messagesPerSecond",       stats.getMessagesPerSecond());
        result.put("activeUsers",             stats.getActiveUserCount());
        result.put("topUsers",                stats.getTopUsers(10));
        result.put("topRooms",                stats.getTopRooms(10));

        // 写入状态
        result.put("writeBufferSize",   writer.getBufferSize());
        result.put("totalWrittenToDB",  writer.totalWritten.get());
        result.put("totalFailedWrites", writer.totalFailed.get());
        result.put("deadLetterCount",   writer.getDeadLetterSize());

        // 数据库查询（核心query结果）
        result.put("dbStats", queryDbStats());

        return result;
    }

    // 从DB查analytics
    private Map<String, Object> queryDbStats() {
        Map<String, Object> db = new LinkedHashMap<>();
        try (Connection conn = dataSource.getConnection()) {

            // 1. 总消息数
            db.put("totalMessagesInDb", queryLong(conn,
                    "SELECT COUNT(*) FROM messages"));

            // 2. 活跃用户数（最近1小时）
            db.put("activeUsersLastHour", queryLong(conn,
                    "SELECT COUNT(DISTINCT user_id) FROM messages WHERE timestamp >= NOW() - INTERVAL 1 HOUR"));

            // 3. Top 10 活跃用户
            db.put("topUsersByMessages", queryList(conn,
                    "SELECT user_id, COUNT(*) AS cnt FROM messages GROUP BY user_id ORDER BY cnt DESC LIMIT 10",
                    "userId", "messageCount"));

            // 4. Top 10 活跃房间
            db.put("topRoomsByMessages", queryList(conn,
                    "SELECT room_id, COUNT(*) AS cnt FROM messages GROUP BY room_id ORDER BY cnt DESC LIMIT 10",
                    "roomId", "messageCount"));

            // 5. 每分钟消息数（最近10分钟）
            db.put("messagesPerMinute", queryList(conn,
                    "SELECT DATE_FORMAT(timestamp, '%Y-%m-%d %H:%i') AS minute, COUNT(*) AS cnt " +
                            "FROM messages WHERE timestamp >= NOW() - INTERVAL 10 MINUTE " +
                            "GROUP BY minute ORDER BY minute",
                    "minute", "count"));

        } catch (SQLException e) {
            db.put("error", e.getMessage());
        }
        return db;
    }

    private long queryLong(Connection conn, String sql) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    private List<Map<String, Object>> queryList(Connection conn, String sql, String k1, String k2) throws SQLException {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put(k1, rs.getString(1));
                row.put(k2, rs.getLong(2));
                list.add(row);
            }
        }
        return list;
    }
}