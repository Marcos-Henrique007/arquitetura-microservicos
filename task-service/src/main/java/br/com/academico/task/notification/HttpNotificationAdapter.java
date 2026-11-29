package br.com.academico.task.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class HttpNotificationAdapter implements NotificationGateway {

    private static final Logger logger = LoggerFactory.getLogger(HttpNotificationAdapter.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final URI notificationUri;

    public HttpNotificationAdapter(
            ObjectMapper objectMapper,
            @Value("${notification.service.url}") String notificationUrl
    ) {
        this.objectMapper = objectMapper;
        this.notificationUri = URI.create(notificationUrl);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @Override
    public void send(Long taskId, String message) {
        try {
            String body = objectMapper.writeValueAsString(new NotificationRequest(taskId, message));
            HttpRequest request = HttpRequest.newBuilder(notificationUri)
                    .timeout(Duration.ofSeconds(2))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                logger.warn("Notificação da tarefa {} rejeitada: HTTP {}", taskId, response.statusCode());
            }
        } catch (IOException exception) {
            logger.warn("Não foi possível enviar notificação da tarefa {}", taskId, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            logger.warn("Envio da notificação da tarefa {} foi interrompido", taskId, exception);
        }
    }

    private record NotificationRequest(Long taskId, String message) {
    }
}
