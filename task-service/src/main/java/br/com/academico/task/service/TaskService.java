package br.com.academico.task.service;

import br.com.academico.task.dto.TaskRequest;
import br.com.academico.task.model.Task;
import br.com.academico.task.notification.NotificationGateway;
import br.com.academico.task.repository.TaskRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class TaskService {

    private final TaskRepository repository;
    private final NotificationGateway notificationGateway;

    public TaskService(TaskRepository repository, NotificationGateway notificationGateway) {
        this.repository = repository;
        this.notificationGateway = notificationGateway;
    }

    public Task create(TaskRequest request) {
        Task task = repository.save(new Task(request.title(), request.description()));
        notificationGateway.send(task.getId(), "Tarefa criada: " + task.getTitle());
        return task;
    }

    public List<Task> findAll() {
        return repository.findAll();
    }

    public Task findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarefa não encontrada"));
    }

    public Task update(Long id, TaskRequest request) {
        Task task = findById(id);
        task.update(request.title(), request.description());
        return repository.save(task);
    }

    public Task complete(Long id) {
        Task task = findById(id);
        if (task.complete()) {
            task = repository.save(task);
            notificationGateway.send(task.getId(), "Tarefa concluída: " + task.getTitle());
        }
        return task;
    }

    public void delete(Long id) {
        Task task = findById(id);
        repository.delete(task);
    }
}
