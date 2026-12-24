package com.krickbuzz.backend.ai.websocket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/** Registers a separate read-only commentary completion stream. */
@Configuration
public class CommentaryWebSocketConfiguration implements WebSocketConfigurer {
    private final CommentaryWebSocketHandler handler;
    private final CommentaryHandshakeInterceptor handshake;
    private final String origin;
    public CommentaryWebSocketConfiguration(CommentaryWebSocketHandler handler, CommentaryHandshakeInterceptor handshake,
                                            @Value("${FRONTEND_ORIGIN:http://localhost:5173}") String origin) {
        this.handler = handler; this.handshake = handshake; this.origin = origin;
    }
    /** Binds commentary separately from authoritative ball delivery. */
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/commentary").addInterceptors(handshake).setAllowedOrigins(origin);
    }
}
