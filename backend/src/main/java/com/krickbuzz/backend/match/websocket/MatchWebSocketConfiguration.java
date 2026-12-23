package com.krickbuzz.backend.match.websocket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class MatchWebSocketConfiguration implements WebSocketConfigurer {
    private final MatchWebSocketHandler handler;
    private final MatchHandshakeInterceptor handshake;
    private final String frontendOrigin;

    public MatchWebSocketConfiguration(MatchWebSocketHandler handler, MatchHandshakeInterceptor handshake,
                                       @Value("${FRONTEND_ORIGIN:http://localhost:5173}") String frontendOrigin) {
        this.handler = handler;
        this.handshake = handshake;
        this.frontendOrigin = frontendOrigin;
    }

    /** Binds the read-only match stream and its handshake validator. */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws").addInterceptors(handshake).setAllowedOrigins(frontendOrigin);
    }
}
