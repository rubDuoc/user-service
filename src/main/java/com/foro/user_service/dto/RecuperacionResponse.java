package com.foro.user_service.dto;

import lombok.Builder;

// Como el sistema no tiene servidor de correo, el codigo se devuelve en la respuesta (simula el correo enviado)
@Builder
public record RecuperacionResponse(String mensaje, String codigo, int minutosValidez) {
}
