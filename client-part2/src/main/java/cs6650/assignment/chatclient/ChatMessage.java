package cs6650.assignment.chatclient;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {
    private int userId;
    private String username;
    private String message;
    private String messageId;
    private String timestamp;
    private String messageType;
    private String roomId;
}