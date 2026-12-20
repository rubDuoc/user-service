package com.foro.user_service;

import com.foro.user_service.controller.UsuarioController;
import com.foro.user_service.dto.LoginRequest;
import com.foro.user_service.dto.RecuperacionResponse;
import com.foro.user_service.dto.RestablecerRequest;
import com.foro.user_service.dto.UsuarioRequest;
import com.foro.user_service.dto.UsuarioResponse;
import com.foro.user_service.exception.AccesoDenegadoException;
import com.foro.user_service.exception.ConflictoException;
import com.foro.user_service.exception.CredencialesInvalidasException;
import com.foro.user_service.exception.DatoInvalidoException;
import com.foro.user_service.exception.RecursoNoEncontradoException;
import com.foro.user_service.model.Rol;
import com.foro.user_service.service.RecuperacionService;
import com.foro.user_service.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Capa web de usuarios sin base de datos: los servicios son mocks y se prueba cada endpoint y cada error
@WebMvcTest(UsuarioController.class)
@TestPropertySource(properties = "cors.origenes-permitidos=http://localhost:4200")
class UsuarioControllerTest {

    private static final String JSON_USUARIO = """
            {"username":"juan_gamer","email":"juan@correo.cl","password":"Clave1234","nombre":"Juan"}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UsuarioService usuarioService;

    @MockitoBean
    private RecuperacionService recuperacionService;

    private final UsuarioResponse juan = new UsuarioResponse(4L, "juan_gamer", "juan@correo.cl", "Juan",
            Rol.USUARIO, LocalDateTime.of(2026, 12, 1, 10, 0));

    @Test
    void listaBuscaYFiltraUsuarios() throws Exception {
        when(usuarioService.obtenerTodos()).thenReturn(List.of(juan));
        when(usuarioService.obtenerPorId(4L)).thenReturn(juan);
        when(usuarioService.obtenerPorRol(Rol.USUARIO)).thenReturn(List.of(juan));
        when(usuarioService.buscarPorNombre("ju")).thenReturn(List.of(juan));

        mvc.perform(get("/api/usuarios")).andExpect(status().isOk()).andExpect(jsonPath("$[0].username").value("juan_gamer"));
        mvc.perform(get("/api/usuarios/4")).andExpect(status().isOk()).andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(get("/api/usuarios/rol/USUARIO")).andExpect(status().isOk()).andExpect(jsonPath("$[0].rol").value("USUARIO"));
        mvc.perform(get("/api/usuarios/buscar").param("nombre", "ju")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void registroPublicoRespondeCreated() throws Exception {
        when(usuarioService.crear(any(UsuarioRequest.class), isNull())).thenReturn(juan);
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(JSON_USUARIO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4));
    }

    @Test
    void actualizaYEliminaConElHeaderDelActor() throws Exception {
        when(usuarioService.actualizar(eq(4L), any(UsuarioRequest.class), eq(4L))).thenReturn(juan);
        mvc.perform(put("/api/usuarios/4").header(UsuarioController.USUARIO_HEADER, "4")
                        .contentType(MediaType.APPLICATION_JSON).content(JSON_USUARIO))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/usuarios/4").header(UsuarioController.USUARIO_HEADER, "1"))
                .andExpect(status().isNoContent());
        verify(usuarioService).eliminar(4L, 1L);
    }

    @Test
    void loginCorrectoEIncorrecto() throws Exception {
        when(usuarioService.login(new LoginRequest("juan_gamer", "Clave1234"))).thenReturn(juan);
        when(usuarioService.login(new LoginRequest("juan_gamer", "mala"))).thenThrow(new CredencialesInvalidasException());

        mvc.perform(post("/api/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"juan_gamer\",\"password\":\"Clave1234\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"juan_gamer\",\"password\":\"mala\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void recuperaYRestableceLaContrasena() throws Exception {
        when(recuperacionService.generarCodigo("juan@correo.cl"))
                .thenReturn(RecuperacionResponse.builder().mensaje("ok").codigo("123456").minutosValidez(10).build());

        mvc.perform(post("/api/usuarios/recuperar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"juan@correo.cl\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("123456"));
        mvc.perform(post("/api/usuarios/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"juan@correo.cl\",\"codigo\":\"123456\",\"password\":\"Nueva1234\"}"))
                .andExpect(status().isNoContent());
        verify(recuperacionService).restablecer(new RestablecerRequest("juan@correo.cl", "123456", "Nueva1234"));
    }

    @Test
    void erroresDeNegocioSeTraducenAlCodigoHttp() throws Exception {
        when(usuarioService.obtenerPorId(9L)).thenThrow(new RecursoNoEncontradoException("No existe"));
        when(usuarioService.crear(any(UsuarioRequest.class), isNull())).thenThrow(new ConflictoException("Repetido"));
        doThrow(new AccesoDenegadoException("Sin permiso")).when(usuarioService).eliminar(4L, 4L);
        doThrow(new DatoInvalidoException("Codigo incorrecto")).when(recuperacionService).restablecer(any());

        mvc.perform(get("/api/usuarios/9")).andExpect(status().isNotFound()).andExpect(jsonPath("$.mensaje").value("No existe"));
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(JSON_USUARIO))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/usuarios/4").header(UsuarioController.USUARIO_HEADER, "4"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/usuarios/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"juan@correo.cl\",\"codigo\":\"000000\",\"password\":\"Nueva1234\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Codigo incorrecto"));
    }

    @Test
    void validacionDevuelveElCampoQueFallo() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"x\",\"email\":\"no-es-correo\",\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.username").exists())
                .andExpect(jsonPath("$.detalles.email").value("El email no tiene un formato valido"))
                .andExpect(jsonPath("$.detalles.nombre").exists());
        mvc.perform(post("/api/usuarios/recuperar").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void solicitudesMalFormadas() throws Exception {
        mvc.perform(delete("/api/usuarios/4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Falta el header X-Usuario-Id"));
        mvc.perform(get("/api/usuarios/buscar"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Falta el parametro nombre"));
        mvc.perform(get("/api/usuarios/abc"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/usuarios/login").contentType(MediaType.APPLICATION_JSON).content("{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La solicitud tiene un formato o valor invalido"));
    }

    @Test
    void errorInesperadoRespondeSinDetallesInternos() throws Exception {
        when(usuarioService.obtenerTodos()).thenThrow(new IllegalStateException("detalle interno"));
        mvc.perform(get("/api/usuarios"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.mensaje").value("Ocurrio un error interno"));
    }

    @Test
    void corsPermiteSoloElFrontendConfigurado() throws Exception {
        mvc.perform(get("/api/usuarios").header("Origin", "http://localhost:4200"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
        mvc.perform(get("/api/usuarios").header("Origin", "http://malicioso.com"))
                .andExpect(status().isForbidden());
    }
}
