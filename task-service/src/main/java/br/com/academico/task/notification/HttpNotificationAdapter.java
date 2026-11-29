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
    private final Duration requestTimeout;

    public HttpNotificationAdapter(
            ObjectMapper objectMapper,
            @Value("${notification.service.url}") String notificationUrl,
            @Value("${notification.service.connect-timeout}") Duration connectTimeout,
            @Value("${notification.service.request-timeout}") Duration requestTimeout
    ) {
        this.objectMapper = objectMapper;
        this.notificationUri = URI.create(notificationUrl);
        this.requestTimeout = requestTimeout;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();
    }

    @Override
    public void send(Long taskId, String message) {
        try {
            String body = objectMapper.writeValueAsString(new NotificationRequest(taskId, message));
            HttpRequest request = HttpRequest.newBuilder(notificationUri)
                    .timeout(requestTimeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                logger.warn("Notificação da tarefa {} rejeitada: HTTP {} em {}",
                        taskId, response.statusCode(), notificationUri);
            }
        } catch (IOException exception) {
            logger.warn("Falha de comunicação ao enviar notificação da tarefa {} para {}",
                    taskId, notificationUri, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            logger.warn("Envio da notificação da tarefa {} para {} foi interrompido",
                    taskId, notificationUri, exception);
        }
    }

    private record NotificationRequest(Long taskId, String message) {
    }
}
