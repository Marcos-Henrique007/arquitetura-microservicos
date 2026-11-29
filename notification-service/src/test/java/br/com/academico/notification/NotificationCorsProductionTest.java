package br.com.academico.notification;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notifications-production-cors-test;DB_CLOSE_DELAY=-1",
        "task.service.origin=https://task-service-91x8.onrender.com"
})
@AutoConfigureMockMvc
class NotificationCorsProductionTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void allowsOnlyTheConfiguredProductionOrigin() throws Exception {
        mockMvc.perform(options("/api/notificacoes")
                        .header("Origin", "https://task-service-91x8.onrender.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "https://task-service-91x8.onrender.com"));

        mockMvc.perform(options("/api/notificacoes")
                        .header("Origin", "http://localhost:8081")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
