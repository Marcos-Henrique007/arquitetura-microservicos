package br.com.academico.task.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class FrontendConfigController {

    private final String notificationServiceUrl;

    public FrontendConfigController(
            @Value("${notification.service.url}") String notificationServiceUrl
    ) {
        this.notificationServiceUrl = notificationServiceUrl;
    }

    @GetMapping("/api/config")
    public Map<String, String> getConfig() {
        return Map.of("notificationServiceUrl", notificationServiceUrl);
    }
}
