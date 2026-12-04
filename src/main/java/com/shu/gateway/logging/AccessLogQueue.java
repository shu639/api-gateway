package com.shu.gateway.logging;

import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

import com.shu.gateway.config.GatewayProperties;
import org.springframework.stereotype.Component;

@Component
public class AccessLogQueue {

    private final BlockingQueue<AccessLogEvent> queue;
    private final LongAdder accepted = new LongAdder();
    private final LongAdder dropped = new LongAdder();

    public AccessLogQueue(GatewayProperties properties) {
        this.queue = new ArrayBlockingQueue<>(
                Math.max(1, properties.getLogging().getQueueCapacity()));
    }

    public boolean offer(AccessLogEvent event) {
        if (queue.offer(event)) {
            accepted.increment();
            return true;
        }
        dropped.increment();
        return false;
    }

    public AccessLogEvent poll(long timeoutMs) throws InterruptedException {
        return queue.poll(timeoutMs, TimeUnit.MILLISECONDS);
    }

    public int drain(List<AccessLogEvent> target, int maxElements) {
        return queue.drainTo(target, maxElements);
    }

    public int drain(List<AccessLogEvent> target) {
        return queue.drainTo(target);
    }

    public int size() {
        return queue.size();
    }

    public long acceptedCount() {
        return accepted.sum();
    }

    public long droppedCount() {
        return dropped.sum();
    }
}
