package com.platform.api.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP over WebSocket with an in-memory broker (enableSimpleBroker), not
 * an external broker like RabbitMQ — correct for one api-server instance
 * broadcasting to connected dashboard clients. Scaling the API server
 * horizontally would need a real STOMP relay so events published on one
 * instance reach clients connected to another; this is a known limitation,
 * not something this configuration silently assumes away.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("http://localhost:*") // tightened per environment in production
                .withSockJS(); // fallback for browsers/proxies that block raw WebSocket
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }
}
