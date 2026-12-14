package com.foro.user_service.service;

import com.foro.user_service.dto.RecuperacionResponse;
import com.foro.user_service.dto.RestablecerRequest;
import com.foro.user_service.exception.DatoInvalidoException;
import com.foro.user_service.exception.RecursoNoEncontradoException;
import com.foro.user_service.model.Usuario;
import com.foro.user_service.repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class RecuperacionServiceImpl implements RecuperacionService {

    static final int MINUTOS_VALIDEZ = 10;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    // Codigos vigentes por correo (en memoria: duran pocos minutos y se borran al usarse)
    private final Map<String, CodigoRecuperacion> codigos = new ConcurrentHashMap<>();

    private record CodigoRecuperacion(String codigo, Instant expira) {
    }

    public RecuperacionServiceImpl(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    public RecuperacionResponse generarCodigo(String email) {
        Usuario usuario = buscarPorEmail(email)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe una cuenta con ese correo"));
        String codigo = String.valueOf(100000 + random.nextInt(900000));
        codigos.put(usuario.getEmail(), new CodigoRecuperacion(codigo, clock.instant().plus(MINUTOS_VALIDEZ, ChronoUnit.MINUTES)));
        log.info("Codigo de recuperacion generado para usuario id={}", usuario.getId());
        return RecuperacionResponse.builder()
                .mensaje("Codigo de recuperacion enviado a " + usuario.getEmail())
                .codigo(codigo)
                .minutosValidez(MINUTOS_VALIDEZ)
                .build();
    }

    @Override
    public void restablecer(RestablecerRequest request) {
        Usuario usuario = buscarPorEmail(request.email())
                .orElseThrow(() -> new DatoInvalidoException("El codigo ingresado no es correcto o ya expiro"));
        CodigoRecuperacion vigente = codigos.get(usuario.getEmail());
        if (vigente == null || vigente.expira().isBefore(clock.instant()) || !vigente.codigo().equals(request.codigo())) {
            throw new DatoInvalidoException("El codigo ingresado no es correcto o ya expiro");
        }
        codigos.remove(usuario.getEmail());
        usuario.setPassword(passwordEncoder.encode(request.password()));
        usuarioRepository.save(usuario);
        log.info("Contraseña restablecida para usuario id={}", usuario.getId());
    }

    private Optional<Usuario> buscarPorEmail(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email.trim());
    }
}
