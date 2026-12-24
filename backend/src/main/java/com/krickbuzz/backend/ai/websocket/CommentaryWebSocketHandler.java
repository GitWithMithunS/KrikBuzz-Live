package com.krickbuzz.backend.ai.websocket;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** Adapts commentary socket lifecycle to database replay. */
@Component
public class CommentaryWebSocketHandler extends TextWebSocketHandler {
    private final CommentaryStreamHub hub;
    public CommentaryWebSocketHandler(CommentaryStreamHub hub) { this.hub = hub; }
    /** Starts replay from the client's completion cursor. */
    @Override public void afterConnectionEstablished(WebSocketSession session) {
        hub.register(session, (String) session.getAttributes().get("matchId"),
                (Long) session.getAttributes().get("since"));
    }
    /** Rejects client writes because commentary comes only from stored balls. */
    @Override protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        hub.unregister(session.getId());
        session.close(CloseStatus.POLICY_VIOLATION.withReason("Read-only commentary stream"));
    }
    /** Detaches a failed connection. */
    @Override public void handleTransportError(WebSocketSession session, Throwable exception) {
        hub.unregister(session.getId());
    }
    /** Detaches a closed connection. */
    @Override public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        hub.unregister(session.getId());
    }
}
