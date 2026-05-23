package com.edupulse.config;

import org.springframework.http.server.ServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.util.Map;
import java.util.UUID;

/**
 * Assigns a stable UUID Principal to every WebSocket session so that
 * @SendToUser and convertAndSendToUser work without authentication.
 */
public class SessionHandshakeHandler extends DefaultHandshakeHandler {

    @Override
    protected Principal determineUser(ServerHttpRequest request,
                                      WebSocketHandler wsHandler,
                                      Map<String, Object> attributes) {
        String id = UUID.randomUUID().toString();
        return () -> id;
    }
}
