package com.webox.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.webox.ai.model.LlmMessage;
import com.webox.ai.repo.LlmException;
import com.webox.ai.repo.impl.LlmRepoImpl;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class LlmRepoImplTest {

    @Test
    void streamsDeltaContentFromOpenAiCompatibleEndpoint() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        server.createContext("/v1/chat/completions", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] events = ("data: {\"choices\":[{\"delta\":{\"content\":\"Hel\"}}]}\n\n"
                    + "data: {\"choices\":[{\"delta\":{\"content\":\"lo\"}}]}\n\n"
                    + "data: [DONE]\n\n").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, events.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(events);
            }
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            LlmRepoImpl repo = new LlmRepoImpl(baseUrl, "test-model", "secret-key", 5, new ObjectMapper());
            StringBuilder received = new StringBuilder();
            repo.streamChat(List.of(new LlmMessage("user", "Hello")), received::append);

            assertEquals("Hello", received.toString());
            assertEquals("Bearer secret-key", authorization.get());
            assertTrue(requestBody.get().contains("\"stream\":true"));
            assertTrue(requestBody.get().contains("\"model\":\"test-model\""));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void upstreamErrorThrowsLlmException() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            exchange.sendResponseHeaders(401, -1);
            exchange.close();
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            LlmRepoImpl repo = new LlmRepoImpl(baseUrl, "test-model", "secret-key", 5, new ObjectMapper());
            LlmException e = assertThrows(LlmException.class,
                    () -> repo.streamChat(List.of(new LlmMessage("user", "Hi")), delta -> { }));
            assertEquals("AI_UPSTREAM_ERROR", e.getCode());
            assertFalse(e.getMessage().contains("secret-key"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void missingApiKeyThrowsWithoutCallingNetwork() {
        LlmRepoImpl repo = new LlmRepoImpl("http://127.0.0.1:1/v1", "test-model", "", 5, new ObjectMapper());
        LlmException e = assertThrows(LlmException.class,
                () -> repo.streamChat(List.of(new LlmMessage("user", "Hi")), delta -> { }));
        assertEquals("AI_NOT_CONFIGURED", e.getCode());
    }
}
