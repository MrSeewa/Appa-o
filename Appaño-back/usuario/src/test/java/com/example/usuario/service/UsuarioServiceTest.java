package com.example.usuario.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.example.usuario.dto.request.CambioPasswordReq;
import com.example.usuario.dto.request.LoginReq;
import com.example.usuario.dto.response.AuthRes;
import com.example.usuario.models.entities.Usuario;
import com.example.usuario.models.enums.RolUsuario;
import com.example.usuario.repository.UsuarioRepository;
import com.example.usuario.security.JwtService;
import com.example.usuario.security.UsuarioAutenticado;

@ExtendWith(MockitoExtension.class)
@Timeout(value = 5, unit = TimeUnit.MINUTES)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private UsuarioService usuarioService;

    @TempDir
    Path directorioTemporal;

    @BeforeEach
    void configurar() {
        ReflectionTestUtils.setField(usuarioService, "uploadDir", directorioTemporal.toString());
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void limpiarContextoSeguridad() {
        SecurityContextHolder.clearContext();
    }

    private void autenticarComo(Long idUsuario, String correo, String rol) {
        UsuarioAutenticado principal = new UsuarioAutenticado(idUsuario, correo, rol);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private Usuario crearUsuarioActivo(Long id, String apodo, String correo) {
        Usuario usuario = new Usuario();
        usuario.setId_usuario(id);
        usuario.setNombre("Usuario " + apodo);
        usuario.setApodo(apodo);
        usuario.setCorreo(correo);
        usuario.setPassword("$2a$10$hashDePruebaSimulado");
        usuario.setBiografia("Biografía de prueba");
        usuario.setRol(RolUsuario.USER);
        usuario.setActivo(true);
        return usuario;
    }

    @Test
    @Timeout(value = 2, unit = TimeUnit.SECONDS)
    @DisplayName("Login exitoso devuelve JWT y datos del usuario dentro del tiempo límite")
    void iniciarSesionExitoso() {
        Usuario usuario = crearUsuarioActivo(3L, "sewa_21", "sebastian@example.com");
        LoginReq req = new LoginReq();
        req.setCorreo("sebastian@example.com");
        req.setPassword("clave123");

        when(usuarioRepository.findByCorreoIgnoreCase("sebastian@example.com")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("clave123", usuario.getPassword())).thenReturn(true);
        when(jwtService.generarToken(usuario)).thenReturn("jwt-token-valido");

        AuthRes respuesta = assertTimeoutPreemptively(Duration.ofSeconds(1), () -> usuarioService.iniciarSesion(req));

        assertNotNull(respuesta);
        assertEquals("jwt-token-valido", respuesta.getToken());
        assertEquals("sewa_21", respuesta.getUsuario().getApodo());
    }

    @Test
    @DisplayName("Login rechaza con 401 si la cuenta fue eliminada (activo = false)")
    void iniciarSesionRechazaCuentaEliminada() {
        Usuario usuario = crearUsuarioActivo(4L, "eliminado_4", "eliminado_4@deleted.local");
        usuario.setActivo(false);

        LoginReq req = new LoginReq();
        req.setCorreo("eliminado_4@deleted.local");
        req.setPassword("clave123");

        when(usuarioRepository.findByCorreoIgnoreCase("eliminado_4@deleted.local")).thenReturn(Optional.of(usuario));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> usuarioService.iniciarSesion(req));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    @DisplayName("Login rechaza con 401 si la contraseña no coincide")
    void iniciarSesionRechazaPasswordIncorrecta() {
        Usuario usuario = crearUsuarioActivo(3L, "sewa_21", "sebastian@example.com");
        LoginReq req = new LoginReq();
        req.setCorreo("sebastian@example.com");
        req.setPassword("incorrecta");

        when(usuarioRepository.findByCorreoIgnoreCase("sebastian@example.com")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("incorrecta", usuario.getPassword())).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> usuarioService.iniciarSesion(req));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    @DisplayName("Eliminar cuenta aplica Soft Delete y anonimiza datos personales")
    void eliminarUsuarioRealizaSoftDeleteYAnonimizacion() {
        autenticarComo(7L, "proto@correo.com", "USER");
        Usuario usuario = crearUsuarioActivo(7L, "Proto", "proto@correo.com");

        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.encode(any(CharSequence.class))).thenReturn("$2a$10$hashAleatorioInutilizable");

        String resultado = usuarioService.eliminarusuario(7L);

        assertEquals("Cuenta eliminada y anonimizada correctamente", resultado);
        assertFalse(usuario.getActivo());
        assertNotNull(usuario.getFechaEliminacion());
        assertEquals("Usuario eliminado", usuario.getNombre());
        assertEquals("eliminado_7", usuario.getApodo());
        assertEquals("eliminado_7@deleted.local", usuario.getCorreo());
        assertNull(usuario.getBiografia());
        assertNull(usuario.getFotoPerfil());
        verify(usuarioRepository).save(usuario);
    }

    @Test
    @DisplayName("Un usuario no puede eliminar la cuenta de otro usuario (403 Forbidden)")
    void eliminarUsuarioRechazaOtroUsuario() {
        autenticarComo(3L, "sebastian@example.com", "USER");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> usuarioService.eliminarusuario(7L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    @DisplayName("Cambio de contraseña valida la actual y guarda el nuevo hash BCrypt")
    void cambiarPasswordExitoso() {
        autenticarComo(7L, "proto@correo.com", "USER");
        Usuario usuario = crearUsuarioActivo(7L, "Proto", "proto@correo.com");

        CambioPasswordReq req = new CambioPasswordReq();
        req.setPasswordActual("actual123");
        req.setPasswordNueva("nueva456");

        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("actual123", usuario.getPassword())).thenReturn(true);
        when(passwordEncoder.encode("nueva456")).thenReturn("$2a$10$nuevoHash");

        String mensaje = usuarioService.cambiarPassword(7L, req);

        assertEquals("Contraseña actualizada correctamente", mensaje);
        assertEquals("$2a$10$nuevoHash", usuario.getPassword());
        verify(usuarioRepository).save(usuario);
    }

    @Test
    @DisplayName("Cambio de contraseña falla con 400 si la contraseña actual es incorrecta")
    void cambiarPasswordRechazaActualIncorrecta() {
        autenticarComo(7L, "proto@correo.com", "USER");
        Usuario usuario = crearUsuarioActivo(7L, "Proto", "proto@correo.com");

        CambioPasswordReq req = new CambioPasswordReq();
        req.setPasswordActual("equivocada");
        req.setPasswordNueva("nueva456");

        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("equivocada", usuario.getPassword())).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> usuarioService.cambiarPassword(7L, req));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    @DisplayName("Una acción bloqueada que supera el tiempo límite se cancela automáticamente")
    void cancelarAccionSiExcedeTiempoLimite() {
        // Simula una operación lenta (ej. consulta colgada) y valida que se cancele al superar el límite
        CompletableFuture<String> tareaLenta = CompletableFuture.supplyAsync(() -> {
            try {
                Thread.sleep(5_000);
                return "completado";
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "interrumpido";
            }
        }).orTimeout(150, TimeUnit.MILLISECONDS);

        ExecutionException ex = assertThrows(ExecutionException.class, tareaLenta::get);
        assertTrue(ex.getCause() instanceof TimeoutException);
        tareaLenta.cancel(true);
    }
}
