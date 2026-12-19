package com.revo.messaging;

import com.revo.support.MarketplaceTestBase;
import com.revo.user.entity.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatWebSocketTest extends MarketplaceTestBase {

    @Value("${local.server.port}")
    private int serverPort;

    private WebSocketStompClient stompClient;
    private final List<StompSession> sessions = new ArrayList<>();


    @BeforeEach
    void startStompClient() {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new JacksonJsonMessageConverter());
    }


    @AfterEach
    void stopStompClient() {
        sessions.forEach(s -> {
            if (s.isConnected()) {
                s.disconnect();
            }
        });
        stompClient.stop();
    }

    @Test
    void messagesReachBothParticipantsButNotStrangers() throws Exception {
        User seller = createUser("seller@example.com");
        User buyer = createUser("buyer@example.com");
        createUser("stranger@example.com");
        String sellerToken = token("seller@example.com");
        String buyerToken = token("buyer@example.com");
        String strangerToken = token("stranger@example.com");
        String conversationId = selectedConversation(sellerToken, buyerToken);

        Client sellerClient = connect(sellerToken);
        Client buyerClient = connect(buyerToken);
        Client strangerClient = connect(strangerToken);
        Thread.sleep(500);   // let the subscriptions register

        sellerClient.send("/app/chat.send", json(conversationId, "Hello from the seller", buyer));

        assertThat(String.valueOf(
                buyerClient.messages.poll(5, TimeUnit.SECONDS)
        )).contains("Hello from the seller");

        assertThat(String.valueOf(
                sellerClient.messages.poll(5, TimeUnit.SECONDS)
        )).contains("Hello from the seller");

        assertThat(strangerClient.messages.poll(1, TimeUnit.SECONDS)).isNull();

        // Saved before it was pushed, with the sender taken from the token (the payload tried to spoof the buyer)
        assertThat(countOf("SELECT count(*) FROM messages")).isEqualTo(1);
        String sender = jdbc.queryForObject("SELECT sender_id::text FROM messages", String.class);
        assertThat(sender).isEqualTo(seller.getId().toString());
        assertThat(notifications(buyer, "NEW_MESSAGE")).isEqualTo(1);
    }

    @Test
    void invalidSendsAreRejectedAndNothingIsSaved() throws Exception {
        createUser("seller@example.com");
        createUser("buyer@example.com");
        createUser("stranger@example.com");
        String sellerToken = token("seller@example.com");
        String buyerToken = token("buyer@example.com");
        String strangerToken = token("stranger@example.com");
        String conversationId = selectedConversation(sellerToken, buyerToken);

        Client sellerClient = connect(sellerToken);
        Client strangerClient = connect(strangerToken);
        Thread.sleep(500);


        strangerClient.send(
                "/app/chat.send",
                json(conversationId, "I should not be here", null)
        );

        Object strangerError = strangerClient.errors.poll(5, TimeUnit.SECONDS);
        assertThat(strangerError).isNotNull();
        assertThat(strangerError.toString()).contains("Conversation not found");


        sellerClient.send("/app/chat.send", json(conversationId, "   ", null));

        Object emptyMessageError = sellerClient.errors.poll(5, TimeUnit.SECONDS);
        assertThat(emptyMessageError).isNotNull();
        assertThat(emptyMessageError.toString()).contains("Message cannot be empty");


        sellerClient.send(
                "/app/chat.send",
                json(conversationId, "x".repeat(2001), null)
        );

        Object longMessageError = sellerClient.errors.poll(5, TimeUnit.SECONDS);
        assertThat(longMessageError).isNotNull();
        assertThat(longMessageError.toString()).contains("at most 2000");


// After the seller releases the buyer, the chat is read-only
        String requestId = jdbc.queryForObject(
                "SELECT id::text FROM purchase_requests",
                String.class
        );

        assertThat(release(sellerToken, requestId).status()).isEqualTo(200);

        sellerClient.send(
                "/app/chat.send",
                json(conversationId, "Anyone there?", null)
        );

        Object readOnlyError = sellerClient.errors.poll(5, TimeUnit.SECONDS);
        assertThat(readOnlyError).isNotNull();
        assertThat(readOnlyError.toString()).contains("read-only");

        assertThat(countOf("SELECT count(*) FROM messages")).isZero();

    }

    @Test
    void connectingNeedsAValidToken() {
        assertThatThrownBy(() -> connect(null)).isInstanceOf(Exception.class);
        assertThatThrownBy(() -> connect("abc.def.ghi")).isInstanceOf(Exception.class);
    }

    // ---------- Helpers ----------

    private String selectedConversation(String sellerToken, String buyerToken) {
        String product = createListing(sellerToken);
        String request = requestId(buyerToken, product);
        assertThat(select(sellerToken, request).status()).isEqualTo(200);
        return api.get("/conversations", sellerToken).str("data.content.0.id");
    }

    /** spoofedSender is added to the payload to prove it is ignored. May be null. */
    private static Map<String, Object> json(
            String conversationId,
            String content,
            User spoofedSender
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();

        payload.put("conversationId", conversationId);
        payload.put("content", content);

        if (spoofedSender != null) {
            payload.put("senderId", spoofedSender.getId().toString());
        }

        return payload;
    }

    private Client connect(String token) throws Exception {
        StompHeaders connectHeaders = new StompHeaders();
        if (token != null) {
            connectHeaders.add("Authorization", "Bearer " + token);
        }
        StompSession session = stompClient.connectAsync(
                "ws://localhost:" + serverPort + "/ws",
                new WebSocketHttpHeaders(),
                connectHeaders,
                new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
        sessions.add(session);

        Client client = new Client(session);
        client.listen("/user/queue/messages", client.messages);
        client.listen("/user/queue/errors", client.errors);
        return client;
    }

    private static final class Client {
        final StompSession session;
        final BlockingQueue<Object> messages = new LinkedBlockingQueue<>();
        final BlockingQueue<Object> errors = new LinkedBlockingQueue<>();
        Client(StompSession session) {
            this.session = session;
        }

        void listen(String destination, BlockingQueue<Object> queue) {
            session.subscribe(destination, new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return Map.class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    queue.add(payload);
                }
            });
        }


        void send(String destination, Object payload) {
            StompHeaders headers = new StompHeaders();
            headers.setDestination(destination);
            headers.setContentType(MimeTypeUtils.APPLICATION_JSON);

            session.send(headers, payload);
        }

    }
}