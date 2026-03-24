package cs6650.assignment.consumerv3.writer;

import cs6650.assignment.consumerv3.model.ChatMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class BatchDatabaseWriter {

    private static final String UPSERT_SQL =
            "INSERT INTO messages (message_id, room_id, user_id, username, message, message_type, timestamp, server_id, client_ip) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                    "ON DUPLICATE KEY UPDATE message_id = message_id"; // 幂等：重复消息直接忽略

    @Value("${writer.batch.size:500}")
    private int batchSize;

    @Value("${writer.flush.interval.ms:500}")
    private long flushIntervalMs;

    private final DataSource dataSource;

    // Write-Behind 缓冲队列：Consumer放消息进来，Writer线程取出批量写
    private final BlockingQueue<ChatMessage> writeBuffer = new LinkedBlockingQueue<>(100000);

    // 独立的Writer线程池
    private final ExecutorService writerPool = Executors.newFixedThreadPool(4,
            r -> new Thread(r, "db-writer-" + System.nanoTime()));

    // 统计
    public final AtomicLong totalWritten = new AtomicLong(0);
    public final AtomicLong totalFailed = new AtomicLong(0);

    // 死信队列：写失败的消息放这里
    private final BlockingQueue<ChatMessage> deadLetterQueue = new LinkedBlockingQueue<>();

    public BatchDatabaseWriter(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @PostConstruct
    public void start() {
        // 启动多个Writer线程，每个线程独立从buffer取消息批量写
        for (int i = 0; i < 4; i++) {
            writerPool.submit(this::writerLoop);
        }
        System.out.println("BatchDatabaseWriter started with batchSize=" + batchSize
                + ", flushInterval=" + flushIntervalMs + "ms");
    }

    // 供Consumer调用：把消息放入缓冲队列
    public void enqueue(ChatMessage msg) {
        if (!writeBuffer.offer(msg)) {
            // 队列满了，直接记录死信
            deadLetterQueue.offer(msg);
            totalFailed.incrementAndGet();
        }
    }

    private void writerLoop() {
        List<ChatMessage> batch = new ArrayList<>(batchSize);
        while (!Thread.currentThread().isInterrupted()) {
            try {
                // 阻塞等待第一条消息（最多等flushIntervalMs）
                ChatMessage first = writeBuffer.poll(flushIntervalMs, TimeUnit.MILLISECONDS);
                if (first == null) continue; // 超时没消息，继续等

                batch.add(first);
                // 再尽量多取，凑满一个batch
                writeBuffer.drainTo(batch, batchSize - 1);

                writeBatch(batch);
                batch.clear();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void writeBatch(List<ChatMessage> batch) {
        int retries = 0;
        while (retries < 3) {
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(UPSERT_SQL)) {

                for (ChatMessage msg : batch) {
                    ps.setString(1, msg.getMessageId());
                    ps.setString(2, msg.getRoomId());
                    ps.setString(3, msg.getUserId());
                    ps.setString(4, msg.getUsername());
                    ps.setString(5, msg.getMessage());
                    ps.setString(6, msg.getMessageType() != null ? msg.getMessageType() : "TEXT");
                    // timestamp字符串转成SQL DATETIME
                    ps.setTimestamp(7, Timestamp.from(java.time.Instant.parse(msg.getTimestamp())));
                    ps.setString(8, msg.getServerId());
                    ps.setString(9, msg.getClientIp());
                    ps.addBatch();
                }

                ps.executeBatch();
                totalWritten.addAndGet(batch.size());
                return; // 成功直接返回

            } catch (SQLException e) {
                retries++;
                long backoff = (long) Math.pow(2, retries) * 100; // 指数退避: 200ms, 400ms, 800ms
                System.err.println("DB write failed, retry " + retries + " after " + backoff + "ms: " + e.getMessage());
                try { Thread.sleep(backoff); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return; }
            }
        }
        // 3次重试都失败，放入死信队列
        deadLetterQueue.addAll(batch);
        totalFailed.addAndGet(batch.size());
        System.err.println("Dead letter: " + batch.size() + " messages moved to DLQ");
    }

    public int getBufferSize() { return writeBuffer.size(); }
    public int getDeadLetterSize() { return deadLetterQueue.size(); }
}