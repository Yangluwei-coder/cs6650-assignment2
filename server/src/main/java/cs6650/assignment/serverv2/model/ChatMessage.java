package cs6650.assignment.serverv2.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {
    private String messageId;   // UUID
    private String roomId;
    private String userId;
    private String username;
    private String message;
    private String timestamp;
    private String messageType; // TEXT|JOIN|LEAVE
    private String serverId;
    private String clientIp;
}