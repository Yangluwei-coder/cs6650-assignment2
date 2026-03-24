-- setup.sql

SOURCE schema.sql;

-- Optional test data
INSERT INTO messages (message_id, room_id, user_id, username, message, timestamp)
VALUES (UUID(), 'room1', 'user1', 'test', 'hello world', NOW());