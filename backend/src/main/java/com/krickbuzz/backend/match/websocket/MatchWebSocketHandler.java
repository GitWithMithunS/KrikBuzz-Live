package com.krickbuzz.backend.match.websocket;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {
    private final MatchStreamHub streams;

    public MatchWebSocketHandler(MatchStreamHub streams) { this.streams = streams; }

    /** Starts replay from the client's last applied sequence. */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        streams.register(session, (String) session.getAttributes().get("matchId"),
                (Long) session.getAttributes().get("since"));
    }

    /** Rejects writes because the match stream is read-only. */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        streams.unregister(session.getId());
        session.close(CloseStatus.POLICY_VIOLATION.withReason("Read-only match stream"));
    }

    /** Records a heartbeat response from the client. */
    @Override
    protected void handlePongMessage(WebSocketSession session, PongMessage message) {
        streams.pong(session.getId());
    }

    /** Removes a connection after a transport failure. */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        streams.unregister(session.getId());
    }

    /** Removes a closed connection from the live hub. */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        streams.unregister(session.getId());
    }
}
