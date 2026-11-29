package br.com.academico.task.notification;

public interface NotificationGateway {

    void send(Long taskId, String message);
}
