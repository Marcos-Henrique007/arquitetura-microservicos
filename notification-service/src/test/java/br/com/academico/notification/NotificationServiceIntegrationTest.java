package br.com.academico.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notifications-test;DB_CLOSE_DELAY=-1",
        "task.service.origin=http://localhost:8081"
})
@AutoConfigureMockMvc
class NotificationServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void registersAndQueriesNotifications() throws Exception {
        String notification = mockMvc.perform(post("/api/notificacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"taskId": 27, "message": "Tarefa criada"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value(27))
                .andExpect(jsonPath("$.message").value("Tarefa criada"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        mockMvc.perform(get("/api/notificacoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskId").value(27));

        long id = new ObjectMapper()
                .readTree(notification)
                .get("id")
                .asLong();
        mockMvc.perform(get("/api/notificacoes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.message").value("Tarefa criada"));

        mockMvc.perform(get("/api/notificacoes/{id}", id + 1))
                .andExpect(status().isNotFound());
    }

    @Test
    void allowsRequestsFromConfiguredTaskServiceOrigin() throws Exception {
        mockMvc.perform(options("/api/notificacoes")
                        .header("Origin", "http://localhost:8081")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8081"));
    }

    @Test
    void rejectsRequestsFromUnconfiguredOrigins() throws Exception {
        mockMvc.perform(options("/api/notificacoes")
                        .header("Origin", "https://untrusted.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void rejectsInvalidNotificationData() throws Exception {
        mockMvc.perform(post("/api/notificacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"taskId": 0, "message": "Tarefa criada"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/notificacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"taskId": 27, "message": "   "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/notificacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"taskId": 27, "message": "%s"}
                                """.formatted("M".repeat(501))))
                .andExpect(status().isBadRequest());
    }
}
