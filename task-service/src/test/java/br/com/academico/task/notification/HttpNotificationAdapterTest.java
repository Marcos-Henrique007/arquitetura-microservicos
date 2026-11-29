package br.com.academico.task.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class HttpNotificationAdapterTest {

    private HttpServer server;
    private AtomicReference<String> requestBody;
    private AtomicReference<String> requestPath;
    private AtomicReference<String> requestMethod;
    private AtomicReference<String> requestContentType;

    @BeforeEach
    void startHttpServer() throws IOException {
        requestBody = new AtomicReference<>();
        requestPath = new AtomicReference<>();
        requestMethod = new AtomicReference<>();
        requestContentType = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/notificacoes", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            requestMethod.set(exchange.getRequestMethod());
            requestContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(201, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopHttpServer() {
        server.stop(0);
    }

    @Test
    void sendsNotificationOverHttp() {
        HttpNotificationAdapter adapter = new HttpNotificationAdapter(
                new ObjectMapper(),
                "http://127.0.0.1:" + server.getAddress().getPort() + "/api/notificacoes",
                Duration.ofSeconds(2),
                Duration.ofSeconds(5)
        );

        adapter.send(42L, "Tarefa criada");

        assertEquals("/api/notificacoes", requestPath.get());
        assertEquals("POST", requestMethod.get());
        assertEquals("application/json", requestContentType.get());
        org.junit.jupiter.api.Assertions.assertNotNull(requestBody.get());
        org.junit.jupiter.api.Assertions.assertTrue(requestBody.get().contains("\"taskId\":42"));
        org.junit.jupiter.api.Assertions.assertTrue(requestBody.get().contains("\"message\":\"Tarefa criada\""));
    }

    @Test
    void doesNotThrowWhenNotificationServiceIsUnavailable() {
        HttpNotificationAdapter adapter = new HttpNotificationAdapter(
                new ObjectMapper(),
                "http://127.0.0.1:1/api/notificacoes",
                Duration.ofSeconds(2),
                Duration.ofSeconds(5)
        );

        assertDoesNotThrow(() -> adapter.send(42L, "Tarefa criada"));
    }
}
