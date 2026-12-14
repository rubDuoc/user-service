package com.foro.user_service.exception;

// 400: un dato de la solicitud no es valido para la operacion (por ejemplo, un codigo de recuperacion incorrecto)
public class DatoInvalidoException extends RuntimeException {

    public DatoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
