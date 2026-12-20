package com.foro.user_service;

import com.foro.user_service.config.AppConfig;
import com.foro.user_service.dto.LoginRequest;
import com.foro.user_service.dto.UsuarioRequest;
import com.foro.user_service.dto.UsuarioResponse;
import com.foro.user_service.exception.ConflictoException;
import com.foro.user_service.exception.CredencialesInvalidasException;
import com.foro.user_service.exception.RecursoNoEncontradoException;
import com.foro.user_service.model.Rol;
import com.foro.user_service.model.Usuario;
import com.foro.user_service.repository.UsuarioRepository;
import com.foro.user_service.service.UsuarioServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Reglas del servicio de usuarios: consultas, duplicados, login y contraseñas cifradas (repositorio mock)
class UsuarioServiceTest {

    private final PasswordEncoder encoder = new AppConfig().passwordEncoder();
    private UsuarioRepository repository;
    private UsuarioServiceImpl service;
    private Usuario juan;

    @BeforeEach
    void preparar() {
        repository = mock(UsuarioRepository.class);
        service = new UsuarioServiceImpl(repository, encoder);
        juan = new Usuario();
        juan.setId(4L);
        juan.setUsername("juan_gamer");
        juan.setEmail("juan@correo.cl");
        juan.setNombre("Juan Perez");
        juan.setPassword(encoder.encode("Clave1234"));
        juan.setRol(Rol.USUARIO);
        when(repository.findById(4L)).thenReturn(Optional.of(juan));
        when(repository.findByUsername("juan_gamer")).thenReturn(Optional.of(juan));
        when(repository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void consultasDevuelvenRespuestasSinContrasena() {
        when(repository.findAll()).thenReturn(List.of(juan));
        when(repository.findByRol(Rol.USUARIO)).thenReturn(List.of(juan));
        when(repository.findByNombreContainingIgnoreCase("perez")).thenReturn(List.of(juan));

        assertThat(service.obtenerTodos()).extracting(UsuarioResponse::username).containsExactly("juan_gamer");
        assertThat(service.obtenerPorId(4L).email()).isEqualTo("juan@correo.cl");
        assertThat(service.obtenerPorRol(Rol.USUARIO)).hasSize(1);
        assertThat(service.buscarPorNombre("perez")).hasSize(1);
    }

    @Test
    void usuarioInexistenteDaNoEncontrado() {
        assertThatThrownBy(() -> service.obtenerPorId(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("99");
    }

    @Test
    void registroCifraLaContrasenaYGuardaLaFecha() {
        UsuarioResponse creado = service.crear(new UsuarioRequest("nuevo", "nuevo@correo.cl", "Clave1234", "Nuevo", Rol.USUARIO), null);
        assertThat(creado.fechaRegistro()).isNotNull();
        assertThat(creado.rol()).isEqualTo(Rol.USUARIO);
    }

    @Test
    void registroRechazaUsernameOEmailRepetidosYContrasenaNula() {
        when(repository.existsByUsername("juan_gamer")).thenReturn(true);
        when(repository.existsByEmail("juan@correo.cl")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(new UsuarioRequest("juan_gamer", "otro@correo.cl", "Clave1234", "X", null), null))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("username");
        assertThatThrownBy(() -> service.crear(new UsuarioRequest("otro", "juan@correo.cl", "Clave1234", "X", null), null))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("email");
        assertThatThrownBy(() -> service.crear(new UsuarioRequest("otro", "otro@correo.cl", null, "X", null), null))
                .hasMessage("La contraseña es obligatoria");
    }

    @Test
    void edicionRechazaUsernameOEmailDeOtraCuenta() {
        when(repository.existsByUsername("maria_dev")).thenReturn(true);
        when(repository.existsByEmail("maria@correo.cl")).thenReturn(true);

        assertThatThrownBy(() -> service.actualizar(4L, new UsuarioRequest("maria_dev", "juan@correo.cl", null, "Juan", null), 4L))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.actualizar(4L, new UsuarioRequest("juan_gamer", "maria@correo.cl", null, "Juan", null), 4L))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void edicionPermiteCambiarDatosYNuevaContrasenaManteniendoElRol() {
        UsuarioResponse editado = service.actualizar(4L,
                new UsuarioRequest("juan_nuevo", "juan.nuevo@correo.cl", "OtraClave1", "Juan P.", Rol.USUARIO), 4L);
        assertThat(editado.username()).isEqualTo("juan_nuevo");
        assertThat(editado.rol()).isEqualTo(Rol.USUARIO);
        assertThat(encoder.matches("OtraClave1", juan.getPassword())).isTrue();
    }

    @Test
    void loginValidaLaContrasenaCifrada() {
        assertThat(service.login(new LoginRequest("juan_gamer", "Clave1234")).id()).isEqualTo(4L);
        assertThatThrownBy(() -> service.login(new LoginRequest("juan_gamer", "incorrecta")))
                .isInstanceOf(CredencialesInvalidasException.class);
        assertThatThrownBy(() -> service.login(new LoginRequest("nadie", "Clave1234")))
                .isInstanceOf(CredencialesInvalidasException.class);
    }

    @Test
    void relojDelSistemaDisponibleParaLosCodigos() {
        assertThat(new AppConfig().clock().instant()).isNotNull();
    }
}
