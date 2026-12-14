package com.foro.user_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Recuperar contraseña, paso 2: codigo recibido y nueva contraseña
public record RestablecerRequest(
        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no tiene un formato valido")
        String email,
        @NotBlank(message = "El codigo es obligatorio")
        @Pattern(regexp = "^[0-9]{6}$", message = "El codigo debe tener 6 digitos")
        String codigo,
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 8, max = 64, message = "La contraseña debe tener entre 8 y 64 caracteres")
        String password
) {
}
