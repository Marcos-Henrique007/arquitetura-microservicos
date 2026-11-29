package br.com.academico.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record NotificationRequest(
        @NotNull @Positive Long taskId,
        @NotBlank @Size(max = 500) String message
) {
}
