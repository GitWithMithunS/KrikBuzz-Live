package com.krickbuzz.backend.chat.websocket;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** Adapts chat socket lifecycle events to the room stream. */
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {
    private final ChatStreamHub hub;
    public ChatWebSocketHandler(ChatStreamHub hub) { this.hub = hub; }
    /** Starts ordered replay from the caller's last applied message sequence. */
    @Override public void afterConnectionEstablished(WebSocketSession session) {
        hub.register(session, (String) session.getAttributes().get("matchId"),
                (Long) session.getAttributes().get("since"));
    }
    /** Rejects client writes; posts must use authenticated REST. */
    @Override protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        hub.unregister(session.getId());
        session.close(CloseStatus.POLICY_VIOLATION.withReason("Read-only chat stream"));
    }
    /** Detaches a failed socket from the room. */
    @Override public void handleTransportError(WebSocketSession session, Throwable error) {
        hub.unregister(session.getId());
    }
    /** Detaches a closed socket from the room. */
    @Override public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        hub.unregister(session.getId());
    }
}
