package com.krickbuzz.backend.chat.websocket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/** Registers the separate, read-only match chat stream. */
@Configuration
public class ChatWebSocketConfiguration implements WebSocketConfigurer {
    private final ChatWebSocketHandler handler;
    private final ChatHandshakeInterceptor handshake;
    private final String origin;
    public ChatWebSocketConfiguration(ChatWebSocketHandler handler, ChatHandshakeInterceptor handshake,
                                      @Value("${FRONTEND_ORIGIN:http://localhost:5173}") String origin) {
        this.handler = handler; this.handshake = handshake; this.origin = origin;
    }
    /** Binds the chat socket without changing the ball stream. */
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/chat").addInterceptors(handshake).setAllowedOrigins(origin);
    }
}
