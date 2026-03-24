CREATE DATABASE IF NOT EXISTS chatdb CHARACTER SET utf8mb4;

CREATE USER IF NOT EXISTS 'chatuser'@'%' IDENTIFIED BY 'password6650';
GRANT ALL PRIVILEGES ON chatdb.* TO 'chatuser'@'%';
FLUSH PRIVILEGES;

USE chatdb;

CREATE TABLE IF NOT EXISTS messages (
    message_id   VARCHAR(36)  NOT NULL,
    room_id      VARCHAR(50)  NOT NULL,
    user_id      VARCHAR(50)  NOT NULL,
    username     VARCHAR(100),
    message      TEXT,
    message_type ENUM('TEXT','JOIN','LEAVE') DEFAULT 'TEXT',
    timestamp    DATETIME(3)  NOT NULL,
    server_id    VARCHAR(50),
    client_ip    VARCHAR(45),
    PRIMARY KEY (message_id),
    INDEX idx_room_time (room_id, timestamp),
    INDEX idx_user_time (user_id, timestamp),
    INDEX idx_timestamp (timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;