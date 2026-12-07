package com.example.quarkuskafkademo;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;

@ApplicationScoped
public class KafkaConsumerBean {

    private static final Logger LOG = Logger.getLogger(KafkaConsumerBean.class);
    public static final int DEFAULT_CAPACITY = 1000;
    private static final Object QUEUE_LOCK = new Object();
    // Per-instance queue used by tests to assert received messages. Production can ignore it.
    private static volatile BlockingQueue<String> received = new LinkedBlockingQueue<>(DEFAULT_CAPACITY);

    /** Retains the received message for polling, discarding the oldest message when full. */
    @Incoming("demo-in")
    public void receive(String message) {
        LOG.infof("Received: %s", message);
        synchronized (QUEUE_LOCK) {
            BlockingQueue<String> queue = received;
            if (!queue.offer(message)) {
                queue.poll();
                queue.offer(message);
            }
        }
    }

    /**
     * Poll a received message for tests.
     *
     * @param timeout timeout amount
     * @param unit    time unit
     * @return message or null if none received in time
     */
    public static String pollMessage(long timeout, TimeUnit unit) {
        try {
            return received.poll(timeout, unit);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** Returns the number of received messages currently retained for polling. */
    public static int getReceivedCount() {
        return received.size();
    }

    public static void setCapacityForTesting(int capacity) {
        synchronized (QUEUE_LOCK) {
            received = new LinkedBlockingQueue<>(capacity);
        }
    }
}
