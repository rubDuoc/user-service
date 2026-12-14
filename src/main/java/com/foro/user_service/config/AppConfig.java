package com.foro.user_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration
public class AppConfig {

    // BCrypt: las contraseñas se guardan cifradas, nunca en texto plano
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Reloj del sistema: permite probar la expiracion de los codigos de recuperacion
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
