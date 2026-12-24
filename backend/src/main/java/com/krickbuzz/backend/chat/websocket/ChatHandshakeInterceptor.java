package com.krickbuzz.backend.chat.websocket;

import java.util.Map;
import com.krickbuzz.backend.chat.service.ChatService;
import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

/** Validates the room and replay cursor before accepting a chat socket. */
@Component
public class ChatHandshakeInterceptor implements HandshakeInterceptor {
    private final ChatService chat;
    public ChatHandshakeInterceptor(ChatService chat) { this.chat = chat; }

    /** Accepts one match ID and one nonnegative sequence cursor. */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler handler, Map<String, Object> attributes) {
        MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
        if (query.get("matchId") == null || query.get("matchId").size() != 1
                || query.get("since") == null || query.get("since").size() != 1
                || query.getFirst("matchId") == null || query.getFirst("matchId").isBlank()) {
            response.setStatusCode(HttpStatus.BAD_REQUEST); return false;
        }
        long since;
        try {
            since = Long.parseLong(query.getFirst("since"));
            if (since < 0) throw new NumberFormatException();
        } catch (NumberFormatException error) {
            response.setStatusCode(HttpStatus.BAD_REQUEST); return false;
        }
        String matchId = query.getFirst("matchId");
        try { chat.highWater(matchId); }
        catch (MatchService.MatchNotFound error) {
            response.setStatusCode(HttpStatus.NOT_FOUND); return false;
        }
        attributes.put("matchId", matchId);
        attributes.put("since", since);
        return true;
    }

    /** No cleanup is required after the handshake. */
    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler handler, Exception exception) {}
}
