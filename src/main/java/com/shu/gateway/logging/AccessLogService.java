package com.shu.gateway.logging;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccessLogService {

    private final AccessLogQueue accessLogQueue;

    public void record(AccessLogEvent event) {
        accessLogQueue.offer(event);
    }

    public long droppedCount() {
        return accessLogQueue.droppedCount();
    }

    public int queueSize() {
        return accessLogQueue.size();
    }
}
