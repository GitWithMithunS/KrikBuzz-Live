package com.krickbuzz.backend.ai.websocket;

import java.util.Map;
import com.krickbuzz.backend.ai.service.CommentaryStore;
import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

/** Validates the commentary room and completion cursor. */
@Component
public class CommentaryHandshakeInterceptor implements HandshakeInterceptor {
    private final CommentaryStore store;
    public CommentaryHandshakeInterceptor(CommentaryStore store) { this.store = store; }

    /** Rejects malformed or unknown room subscriptions before upgrade. */
    @Override public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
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
        try { store.highWater(matchId); }
        catch (MatchService.MatchNotFound error) {
            response.setStatusCode(HttpStatus.NOT_FOUND); return false;
        }
        attributes.put("matchId", matchId); attributes.put("since", since);
        return true;
    }
    /** No post-upgrade mutation is needed. */
    @Override public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                         WebSocketHandler handler, Exception exception) {}
}
