package com.foro.user_service;

import com.foro.user_service.dto.RecuperacionResponse;
import com.foro.user_service.dto.RestablecerRequest;
import com.foro.user_service.exception.DatoInvalidoException;
import com.foro.user_service.exception.RecursoNoEncontradoException;
import com.foro.user_service.model.Rol;
import com.foro.user_service.model.Usuario;
import com.foro.user_service.repository.UsuarioRepository;
import com.foro.user_service.service.RecuperacionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Recuperacion de contraseña con codigo de 6 digitos (sin base de datos: el repositorio es un mock)
class RecuperacionTest {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Instant ahora = Instant.parse("2026-12-13T12:00:00Z");
    private UsuarioRepository repository;
    private Usuario juan;

    @BeforeEach
    void preparar() {
        repository = mock(UsuarioRepository.class);
        juan = new Usuario();
        juan.setId(4L);
        juan.setUsername("juan_gamer");
        juan.setEmail("juan@correo.cl");
        juan.setPassword(encoder.encode("Usuario1234"));
        juan.setRol(Rol.USUARIO);
        when(repository.findByEmailIgnoreCase("juan@correo.cl")).thenReturn(Optional.of(juan));
        when(repository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
    }

    private RecuperacionServiceImpl servicio(Instant instante) {
        return new RecuperacionServiceImpl(repository, encoder, Clock.fixed(instante, ZoneOffset.UTC));
    }

    @Test
    void generaUnCodigoDeSeisDigitosYRestableceLaContrasena() {
        RecuperacionServiceImpl service = servicio(ahora);
        RecuperacionResponse respuesta = service.generarCodigo("juan@correo.cl");
        assertThat(respuesta.codigo()).matches("[0-9]{6}");

        service.restablecer(new RestablecerRequest("juan@correo.cl", respuesta.codigo(), "Nueva#2026"));
        assertThat(encoder.matches("Nueva#2026", juan.getPassword())).isTrue();

        // El codigo se usa una sola vez
        assertThatThrownBy(() -> service.restablecer(new RestablecerRequest("juan@correo.cl", respuesta.codigo(), "Otra#2026")))
                .isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void correoInexistenteDevuelve404() {
        assertThatThrownBy(() -> servicio(ahora).generarCodigo("nadie@correo.cl"))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void codigoIncorrectoNoCambiaLaContrasena() {
        RecuperacionServiceImpl service = servicio(ahora);
        String codigo = service.generarCodigo("juan@correo.cl").codigo();
        String otro = codigo.equals("111111") ? "222222" : "111111";
        assertThatThrownBy(() -> service.restablecer(new RestablecerRequest("juan@correo.cl", otro, "Nueva#2026")))
                .isInstanceOf(DatoInvalidoException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void codigoExpiradoNoSirve() {
        RelojAjustable reloj = new RelojAjustable(ahora);
        RecuperacionServiceImpl service = new RecuperacionServiceImpl(repository, encoder, reloj);
        String codigo = service.generarCodigo("juan@correo.cl").codigo();
        reloj.avanzar(Duration.ofMinutes(11));
        assertThatThrownBy(() -> service.restablecer(new RestablecerRequest("juan@correo.cl", codigo, "Nueva#2026")))
                .isInstanceOf(DatoInvalidoException.class);
    }

    // Reloj que se puede adelantar para simular el paso del tiempo
    private static final class RelojAjustable extends Clock {
        private Instant instante;

        RelojAjustable(Instant instante) {
            this.instante = instante;
        }

        void avanzar(Duration duracion) {
            instante = instante.plus(duracion);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instante;
        }
    }
}
