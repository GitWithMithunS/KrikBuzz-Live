package com.krickbuzz.backend.match.websocket;

import com.krickbuzz.backend.match.service.MatchService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class MatchHandshakeInterceptor implements HandshakeInterceptor {
    private final MatchService matches;

    public MatchHandshakeInterceptor(MatchService matches) { this.matches = matches; }

    /** Validates match ID and replay cursor before accepting a socket. */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler handler, Map<String, Object> attributes) {
        MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
        String matchId = query.getFirst("matchId");
        if (query.get("matchId") == null || query.get("matchId").size() != 1
                || matchId == null || matchId.isBlank()
                || query.get("since") == null || query.get("since").size() != 1
                || query.getFirst("since") == null) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }
        long since;
        try {
            since = Long.parseLong(query.getFirst("since"));
            if (since < 0) throw new NumberFormatException();
        } catch (NumberFormatException error) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }
        try {
            matches.highWater(matchId);
        } catch (MatchService.MatchNotFound error) {
            response.setStatusCode(HttpStatus.NOT_FOUND);
            return false;
        }
        attributes.put("matchId", matchId);
        attributes.put("since", since);
        return true;
    }

    /** No post-handshake mutation is required. */
    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler handler, Exception exception) {}
}
