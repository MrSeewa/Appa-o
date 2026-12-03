package com.example.usuario.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.example.usuario.models.entities.Usuario;
import com.example.usuario.models.enums.RolUsuario;

import io.jsonwebtoken.Claims;

@Timeout(value = 5, unit = TimeUnit.MINUTES)
class JwtServiceTest {

    private static final String SECRETO_PRUEBA =
            "WW9BcHBhbm9TdXBlclNlY3JldEtleTIwMjZNaWNyb3NlcnZpY2lvc0pXVFNlZ3VyYTI1NkJpdHM=";

    private Usuario crearUsuarioEjemplo() {
        Usuario usuario = new Usuario();
        usuario.setId_usuario(7L);
        usuario.setNombre("Proto Prueba");
        usuario.setApodo("Proto");
        usuario.setCorreo("proto@correo.com");
        usuario.setRol(RolUsuario.USER);
        usuario.setActivo(true);
        return usuario;
    }

    @Test
    @DisplayName("Debe generar un JWT válido y extraer sus claims dentro del tiempo límite")
    void generarYValidarTokenExitoso() {
        JwtService jwtService = new JwtService(SECRETO_PRUEBA, 60_000L);
        Usuario usuario = crearUsuarioEjemplo();

        String token = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> jwtService.generarToken(usuario));

        assertNotNull(token);
        assertTrue(jwtService.esTokenValido(token));

        Claims claims = jwtService.extraerClaims(token);
        assertEquals("proto@correo.com", claims.getSubject());
        assertEquals(7L, claims.get("idUsuario", Number.class).longValue());
        assertEquals("Proto", claims.get("apodo", String.class));
        assertEquals("USER", claims.get("rol", String.class));
    }

    @Test
    @DisplayName("Debe rechazar un token expirado")
    void rechazarTokenExpirado() {
        // Expiración negativa (-1000ms) para simular un token ya vencido
        JwtService jwtService = new JwtService(SECRETO_PRUEBA, -1000L);
        String tokenExpirado = jwtService.generarToken(crearUsuarioEjemplo());

        assertFalse(jwtService.esTokenValido(tokenExpirado));
    }

    @Test
    @DisplayName("Debe rechazar un token alterado o con firma inválida")
    void rechazarTokenAlterado() {
        JwtService jwtService = new JwtService(SECRETO_PRUEBA, 60_000L);
        String tokenValido = jwtService.generarToken(crearUsuarioEjemplo());
        String tokenAlterado = tokenValido + "alterado";

        assertFalse(jwtService.esTokenValido(tokenAlterado));
        assertFalse(jwtService.esTokenValido("token.invalido.cualquiera"));
    }
}
