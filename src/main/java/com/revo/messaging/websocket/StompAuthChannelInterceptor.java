package com.revo.messaging.websocket;

import com.revo.security.JwtService;
import com.revo.user.entity.User;
import com.revo.user.repository.UserRepository;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private static final Set<String> ALLOWED_SUBSCRIPTIONS =
            Set.of("/user/queue/messages", "/user/queue/read-receipts", "/user/queue/errors");
    private static final Set<String> ALLOWED_SEND_DESTINATIONS =
            Set.of("/app/chat.send", "/app/chat.read");

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public StompAuthChannelInterceptor(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT.equals(command)) {
            authenticate(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            requireAuthenticated(accessor);
            requireAllowed(accessor.getDestination(), ALLOWED_SUBSCRIPTIONS, "subscribe to");
        } else if (StompCommand.SEND.equals(command)) {
            requireAuthenticated(accessor);
            requireAllowed(accessor.getDestination(), ALLOWED_SEND_DESTINATIONS, "send to");
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            throw new MessageDeliveryException("Authentication required");
        }
        User user = jwtService.parse(header.substring(BEARER_PREFIX.length()).trim())
                .flatMap(claims -> userRepository.findById(claims.userId()))
                .filter(User::canLogin)
                .orElseThrow(() -> new MessageDeliveryException("Invalid or expired token"));

        accessor.setUser(new StompPrincipal(user.getId().toString()));
    }

    private void requireAuthenticated(StompHeaderAccessor accessor) {
        if (accessor.getUser() == null) {
            throw new MessageDeliveryException("Authentication required");
        }
    }

    private void requireAllowed(String destination, Set<String> allowed, String verb) {
        if (destination == null || !allowed.contains(destination)) {
            throw new MessageDeliveryException("You may not " + verb + " this destination");
        }
    }
}