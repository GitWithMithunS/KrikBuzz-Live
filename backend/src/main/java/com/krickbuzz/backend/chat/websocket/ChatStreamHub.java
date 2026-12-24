package com.krickbuzz.backend.chat.websocket;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import com.krickbuzz.backend.chat.dto.ChatMessageView;
import com.krickbuzz.backend.chat.service.ChatService;
import com.krickbuzz.backend.chat.service.ChatWriter;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

/** Uses MySQL for replay and bounded in-memory wakeups for live chat. */
@Component
public class ChatStreamHub {
    private static final Logger log = LoggerFactory.getLogger(ChatStreamHub.class);
    private final ChatService chat;
    private final ObjectMapper json;
    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    public ChatStreamHub(ChatService chat, ObjectMapper json) { this.chat = chat; this.json = json; }

    /** Registers before the first database read so a concurrent commit is visible. */
    public void register(WebSocketSession session, String matchId, long since) {
        Client client = new Client(session, matchId, since);
        clients.put(session.getId(), client);
        workers.execute(client::run);
    }
    /** Stops a disconnected client's replay worker. */
    public void unregister(String id) {
        Client client = clients.remove(id);
        if (client != null) client.active.set(false);
    }
    /** Wakes matching clients after an accepted message commits. */
    @EventListener
    public void committed(ChatWriter.ChatCommitted event) {
        clients.values().stream().filter(c -> c.matchId.equals(event.matchId()))
                .forEach(c -> c.wakeup.offer(Boolean.TRUE));
    }
    /** Stops all workers when the application closes. */
    @PreDestroy public void stop() { workers.shutdownNow(); }

    private final class Client {
        private final WebSocketSession session;
        private final String matchId;
        private final LinkedBlockingQueue<Boolean> wakeup = new LinkedBlockingQueue<>(1);
        private final AtomicBoolean active = new AtomicBoolean(true);
        private long cursor;
        private Client(WebSocketSession session, String matchId, long since) {
            this.session = session; this.matchId = matchId; this.cursor = since;
        }
        /** Replays committed rows in order and waits for a new commit or recovery poll. */
        private void run() {
            try {
                while (active.get() && session.isOpen()) {
                    List<ChatMessageView> batch = chat.after(matchId, cursor, 128);
                    if (batch.isEmpty()) { wakeup.poll(2, TimeUnit.SECONDS); continue; }
                    for (ChatMessageView message : batch) {
                        if (!active.get() || !session.isOpen()) return;
                        session.sendMessage(new TextMessage(json.writeValueAsString(new ChatEvent("chat", message))));
                        cursor = message.seq();
                    }
                }
            } catch (InterruptedException error) { Thread.currentThread().interrupt(); }
            catch (Exception error) {
                log.warn("Chat socket delivery failed for match {}", matchId);
                try { session.close(CloseStatus.SERVER_ERROR); } catch (IOException ignored) { }
            } finally { unregister(session.getId()); }
        }
    }

    /** Typed realtime envelope for an accepted message. */
    public record ChatEvent(String type, ChatMessageView message) {}
}
