#!/bin/bash
# CS6650 Assignment 3 - Database Metrics Collection Script
# Collects MySQL performance metrics during load testing

DB_HOST="3.210.106.98"
DB_PORT="3306"
DB_USER="chatuser"
DB_PASS="password6650"
DB_NAME="chatdb"

MYSQL_CMD="mysql -h $DB_HOST -P $DB_PORT -u $DB_USER -p$DB_PASS $DB_NAME -se"

echo "======================================"
echo "  CS6650 Database Metrics Collection"
echo "  $(date)"
echo "======================================"

echo ""
echo "--- Queries Per Second ---"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Queries';"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Questions';"

echo ""
echo "--- Active Connections ---"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Threads_connected';"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Threads_running';"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Max_used_connections';"

echo ""
echo "--- Lock Wait Time ---"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Innodb_row_lock_waits';"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Innodb_row_lock_time_avg';"

echo ""
echo "--- Buffer Pool Hit Ratio ---"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Innodb_buffer_pool_reads';"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Innodb_buffer_pool_read_requests';"
$MYSQL_CMD "SELECT
    ROUND(
        (1 - (
            (SELECT VARIABLE_VALUE FROM information_schema.GLOBAL_STATUS WHERE VARIABLE_NAME = 'Innodb_buffer_pool_reads') /
            (SELECT VARIABLE_VALUE FROM information_schema.GLOBAL_STATUS WHERE VARIABLE_NAME = 'Innodb_buffer_pool_read_requests')
        )) * 100, 2
    ) AS buffer_pool_hit_ratio_pct;"

echo ""
echo "--- Disk I/O Statistics ---"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Innodb_data_reads';"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Innodb_data_writes';"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Innodb_data_read';"
$MYSQL_CMD "SHOW GLOBAL STATUS LIKE 'Innodb_data_written';"

echo ""
echo "--- Total Messages in DB ---"
$MYSQL_CMD "SELECT COUNT(*) AS total_messages FROM messages;"

echo ""
echo "--- Messages Per Minute (Last 10 minutes) ---"
$MYSQL_CMD "SELECT
    DATE_FORMAT(timestamp, '%Y-%m-%d %H:%i') AS minute,
    COUNT(*) AS message_count
FROM messages
WHERE timestamp >= NOW() - INTERVAL 10 MINUTE
GROUP BY minute
ORDER BY minute DESC;"

echo ""
echo "--- Top 5 Active Rooms ---"
$MYSQL_CMD "SELECT room_id, COUNT(*) AS message_count
FROM messages
GROUP BY room_id
ORDER BY message_count DESC
LIMIT 5;"

echo ""
echo "--- Top 5 Active Users ---"
$MYSQL_CMD "SELECT user_id, COUNT(*) AS message_count
FROM messages
GROUP BY user_id
ORDER BY message_count DESC
LIMIT 5;"

echo ""
echo "======================================"
echo "  Metrics collection complete"
echo "======================================"