package com.foro.user_service.service;

import com.foro.user_service.dto.RecuperacionResponse;
import com.foro.user_service.dto.RestablecerRequest;

// Recuperacion de contraseña en dos pasos: generar un codigo para el correo y restablecer con ese codigo
public interface RecuperacionService {

    RecuperacionResponse generarCodigo(String email);

    void restablecer(RestablecerRequest request);
}
