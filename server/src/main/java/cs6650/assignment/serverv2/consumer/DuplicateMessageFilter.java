package cs6650.assignment.serverv2.consumer;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Component
public class DuplicateMessageFilter {
    private final int MAX_ENTRIES = 10000;

    private final Set<String> seenIds = Collections.newSetFromMap(
            new LinkedHashMap<String, Boolean>(MAX_ENTRIES, 0.75f, true) {
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                    return size() > MAX_ENTRIES;
                }
            }
    );

    public boolean isDuplicate(String messageId) {
        if (messageId == null) return false;
        synchronized (seenIds) {
            return !seenIds.add(messageId);
        }
    }
}