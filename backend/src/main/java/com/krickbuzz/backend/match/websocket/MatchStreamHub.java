package com.krickbuzz.backend.match.websocket;

import com.krickbuzz.backend.match.service.MatchService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

/** In-memory notification only; every frame is read from committed MySQL deliveries. */
@Component
public class MatchStreamHub {
    private static final Logger log = LoggerFactory.getLogger(MatchStreamHub.class);
    private final MatchService matches;
    private final ObjectMapper json;
    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor();
    private final Counter sendFailures;
    private final Counter slowConsumers;
    private final Timer deliveryLatency;
    private final int batchSize;
    private final long sendTimeoutMillis;
    private final long heartbeatMillis;
    private final long pongTimeoutMillis;

    public MatchStreamHub(MatchService matches, ObjectMapper json, MeterRegistry registry,
                          @Value("${match.websocket.batch-size:256}") int batchSize,
                          @Value("${match.websocket.send-timeout-ms:2000}") long sendTimeoutMillis,
                          @Value("${match.websocket.heartbeat-ms:30000}") long heartbeatMillis,
                          @Value("${match.websocket.pong-timeout-ms:10000}") long pongTimeoutMillis) {
        if (batchSize < 1 || sendTimeoutMillis < 1 || heartbeatMillis < 1 || pongTimeoutMillis < 1)
            throw new IllegalArgumentException("WebSocket limits must be positive");
        this.matches = matches;
        this.json = json;
        this.batchSize = batchSize;
        this.sendTimeoutMillis = sendTimeoutMillis;
        this.heartbeatMillis = heartbeatMillis;
        this.pongTimeoutMillis = pongTimeoutMillis;
        this.sendFailures = registry.counter("match.websocket.send.failures");
        this.slowConsumers = registry.counter("match.websocket.slow.consumers");
        this.deliveryLatency = registry.timer("match.websocket.delivery.latency");
        Gauge.builder("match.websocket.connections", clients, Map::size).register(registry);
        watchdog.scheduleAtFixedRate(this::closeSlowSenders, 1, 1, TimeUnit.SECONDS);
    }

    /** Registers a client before reading its replay high-water mark. */
    public void register(WebSocketSession session, String matchId, long since) {
        Client client = new Client(session, matchId, since);
        clients.put(session.getId(), client);
        workers.execute(client::run);
    }

    /** Removes a disconnected client and stops its worker. */
    public void unregister(String sessionId) {
        Client client = clients.remove(sessionId);
        if (client != null) client.detach();
    }

    /** Updates the client's last heartbeat response. */
    public void pong(String sessionId) {
        Client client = clients.get(sessionId);
        if (client != null) client.lastPongNanos = System.nanoTime();
    }

    /** Wakes workers after a delivery commits. */
    @EventListener
    public void onBall(MatchService.BallCommitted event) {
        for (Client client : clients.values()) {
            if (client.matchId.equals(event.matchId())) client.wake.offer(Boolean.TRUE);
        }
    }

    /** Disconnects stalled senders so they can replay later. */
    private void closeSlowSenders() {
        long now = System.nanoTime();
        for (Client client : clients.values()) {
            long began = client.sendBeganNanos;
            if (began != 0 && TimeUnit.NANOSECONDS.toMillis(now - began) > sendTimeoutMillis)
                client.slow();
        }
    }

    /** Closes clients and worker pools on application shutdown. */
    @PreDestroy
    public void shutdown() {
        clients.values().forEach(Client::stop);
        clients.clear();
        watchdog.shutdownNow();
        workers.shutdownNow();
    }

    private final class Client {
        private final WebSocketSession session;
        private final String matchId;
        private final ArrayBlockingQueue<Boolean> wake = new ArrayBlockingQueue<>(1);
        private final AtomicBoolean closed = new AtomicBoolean();
        private final AtomicBoolean slowMarked = new AtomicBoolean();
        private long lastSentSeq;
        private volatile long sendBeganNanos;
        private volatile long lastPongNanos = System.nanoTime();
        private long lastPingNanos;

        private Client(WebSocketSession session, String matchId, long since) {
            this.session = session;
            this.matchId = matchId;
            this.lastSentSeq = since;
        }

        private void run() {
            try {
                // Registration precedes this read. Any later commit leaves a bounded wakeup.
                sendThrough(matches.highWater(matchId), false);
                while (!closed.get() && session.isOpen()) {
                    Boolean notified = wake.poll(heartbeatMillis, TimeUnit.MILLISECONDS);
                    if (closed.get() || !session.isOpen()) break;
                    if (notified != null) {
                        sendThrough(matches.highWater(matchId), true);
                    } else {
                        long now = System.nanoTime();
                        if (lastPingNanos > lastPongNanos
                                && TimeUnit.NANOSECONDS.toMillis(now - lastPingNanos) > pongTimeoutMillis)
                            throw new IOException("WebSocket pong timeout");
                        send(new PingMessage());
                        lastPingNanos = System.nanoTime();
                    }
                }
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            } catch (Exception error) {
                if (!closed.get()) {
                    sendFailures.increment();
                    log.debug("Closing match stream {} after send/replay error", session.getId(), error);
                }
            } finally {
                clients.remove(session.getId(), this);
                stop();
            }
        }

        private void sendThrough(long highWater, boolean live) throws IOException {
            while (!closed.get() && session.isOpen() && lastSentSeq < highWater) {
                List<Map<String, Object>> batch = matches.ballRange(matchId, lastSentSeq, highWater, batchSize);
                if (batch.isEmpty()) throw new IOException("Committed delivery missing from replay range");
                for (Map<String, Object> ball : batch) {
                    if (closed.get() || !session.isOpen()) return;
                    long seq = ((Number) ball.get("seq")).longValue();
                    if (seq != lastSentSeq + 1) throw new IOException("Delivery sequence gap");
                    send(new TextMessage(json.writeValueAsString(ball)));
                    lastSentSeq = seq;
                    if (live) {
                        Duration latency = Duration.between(Instant.parse((String) ball.get("occurredAt")), Instant.now());
                        deliveryLatency.record(latency.isNegative() ? Duration.ZERO : latency);
                    }
                }
            }
        }

        private void send(org.springframework.web.socket.WebSocketMessage<?> message) throws IOException {
            sendBeganNanos = System.nanoTime();
            try {
                session.sendMessage(message);
            } finally {
                long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - sendBeganNanos);
                sendBeganNanos = 0;
                if (elapsed > sendTimeoutMillis) slow();
            }
        }

        private void slow() {
            if (slowMarked.compareAndSet(false, true)) slowConsumers.increment();
            stop();
        }

        private void stop() {
            if (closed.compareAndSet(false, true)) {
                wake.offer(Boolean.TRUE);
                if (session.isOpen()) {
                    try { workers.execute(this::closeSession); }
                    catch (RejectedExecutionException error) { closeSession(); }
                }
            }
        }

        private void detach() {
            if (closed.compareAndSet(false, true)) wake.offer(Boolean.TRUE);
        }

        private void closeSession() {
            try { session.close(CloseStatus.SESSION_NOT_RELIABLE); }
            catch (IOException error) { log.debug("Could not close match stream {}", session.getId(), error); }
        }
    }
}
