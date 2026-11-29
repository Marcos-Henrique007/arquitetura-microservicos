package br.com.academico.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:tasks-test;DB_CLOSE_DELAY=-1",
        "notification.service.url=http://127.0.0.1:1/api/notificacoes"
})
@AutoConfigureMockMvc
class TaskServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void exposesConfiguredNotificationServiceUrlToFrontend() throws Exception {
        mockMvc.perform(get("/api/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationServiceUrl")
                        .value("http://127.0.0.1:1/api/notificacoes"));
    }

    @Test
    void supportsCrudAndKeepsTasksWhenNotificationServiceIsUnavailable() throws Exception {
        String task = mockMvc.perform(post("/api/tarefas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Preparar apresentação", "description": "Revisar arquitetura"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Preparar apresentação"))
                .andExpect(jsonPath("$.completed").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = new ObjectMapper()
                .readTree(task)
                .get("id")
                .asLong();

        mockMvc.perform(get("/api/tarefas/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Revisar arquitetura"));

        mockMvc.perform(put("/api/tarefas/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Apresentação pronta", "description": "Revisada"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Apresentação pronta"));

        mockMvc.perform(patch("/api/tarefas/{id}/concluir", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));

        mockMvc.perform(get("/api/tarefas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].completed").value(true));

        mockMvc.perform(delete("/api/tarefas/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tarefas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rejectsInvalidTaskDataAndReturnsNotFoundForUnknownTask() throws Exception {
        mockMvc.perform(post("/api/tarefas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "   ", "description": "Descrição"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/tarefas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "%s"}
                                """.formatted("T".repeat(121))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/tarefas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Tarefa", "description": "%s"}
                                """.formatted("D".repeat(1001))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/tarefas/{id}", 999999))
                .andExpect(status().isNotFound());
    }
}
