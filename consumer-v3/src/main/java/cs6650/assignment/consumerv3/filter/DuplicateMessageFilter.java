package cs6650.assignment.consumerv3.filter;

import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class DuplicateMessageFilter {

    private static final int MAX_ENTRIES = 10000;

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