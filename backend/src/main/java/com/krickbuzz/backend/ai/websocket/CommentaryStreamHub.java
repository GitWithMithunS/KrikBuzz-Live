package com.krickbuzz.backend.ai.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import com.krickbuzz.backend.ai.dto.CommentaryView;
import com.krickbuzz.backend.ai.service.CommentaryStore;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

/** Replays completed commentary from MySQL and coalesces live wakeups. */
@Component
public class CommentaryStreamHub {
    private static final Logger log = LoggerFactory.getLogger(CommentaryStreamHub.class);
    private final CommentaryStore store;
    private final ObjectMapper json;
    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    public CommentaryStreamHub(CommentaryStore store, ObjectMapper json) { this.store = store; this.json = json; }

    /** Registers a client before its first database read. */
    public void register(WebSocketSession session, String matchId, long since) {
        Client client = new Client(session, matchId, since);
        clients.put(session.getId(), client);
        workers.execute(client::run);
    }
    /** Removes a disconnected client and wakes its worker. */
    public void unregister(String sessionId) {
        Client client = clients.remove(sessionId);
        if (client != null) { client.active.set(false); client.wakeup.offer(Boolean.TRUE); }
    }
    /** Wakes readers after a commentary completion commits. */
    @EventListener public void onCommentary(CommentaryStore.CommentaryCommitted event) {
        for (Client client : clients.values())
            if (client.matchId.equals(event.matchId())) client.wakeup.offer(Boolean.TRUE);
    }
    /** Stops workers during application shutdown. */
    @PreDestroy public void stop() { workers.shutdownNow(); }

    private final class Client {
        private final WebSocketSession session;
        private final String matchId;
        private final ArrayBlockingQueue<Boolean> wakeup = new ArrayBlockingQueue<>(1);
        private final AtomicBoolean active = new AtomicBoolean(true);
        private long cursor;
        private Client(WebSocketSession session, String matchId, long since) {
            this.session = session; this.matchId = matchId; this.cursor = since;
        }
        /** Sends ordered completed rows and polls to recover missed wakeups. */
        private void run() {
            try {
                while (active.get() && session.isOpen()) {
                    var page = store.after(matchId, cursor, 128).commentary();
                    if (page.isEmpty()) { wakeup.poll(2, TimeUnit.SECONDS); continue; }
                    for (CommentaryView item : page) {
                        if (!active.get() || !session.isOpen()) return;
                        session.sendMessage(new TextMessage(json.writeValueAsString(item)));
                        cursor = item.eventSeq();
                    }
                }
            } catch (InterruptedException error) { Thread.currentThread().interrupt(); }
            catch (Exception error) {
                log.warn("Commentary socket failed for match {}", matchId);
                try { session.close(CloseStatus.SERVER_ERROR); } catch (IOException ignored) { }
            } finally { unregister(session.getId()); }
        }
    }
}
