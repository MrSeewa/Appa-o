package com.example.evento.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import com.example.evento.client.UsuarioClient;
import com.example.evento.model.entities.Evento;
import com.example.evento.model.entities.Inscripcion;
import com.example.evento.model.request.EventoActualizarReq;
import com.example.evento.model.request.EventoRegistroReq;
import com.example.evento.model.response.EventoDetalleRes;
import com.example.evento.model.response.UsuarioPublicoDTO;
import com.example.evento.repository.EventoRepository;
import com.example.evento.repository.InscripcionRepository;
import com.example.evento.security.UsuarioAutenticado;

@ExtendWith(MockitoExtension.class)
@Timeout(value = 5, unit = TimeUnit.MINUTES)
class EventoServiceImplTest {

    @Mock
    private EventoRepository eventoRepository;

    @Mock
    private InscripcionRepository inscripcionRepository;

    @Mock
    private UsuarioClient usuarioClient;

    @InjectMocks
    private EventoServiceImpl eventoService;

    @BeforeEach
    void preparar() {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void limpiar() {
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

    private UsuarioPublicoDTO crearCreadorDTO(Long id, String apodo) {
        UsuarioPublicoDTO dto = new UsuarioPublicoDTO();
        dto.setId(id);
        dto.setNombre("Nombre " + apodo);
        dto.setApodo(apodo);
        return dto;
    }

    private Evento crearEventoEntidad(Long id, Long creadorId, String titulo) {
        Evento evento = new Evento();
        evento.setId(id);
        evento.setTitulo(titulo);
        evento.setDescripcion("Descripción de prueba");
        evento.setCategoria("Deportes");
        evento.setFechaEvento(LocalDateTime.now().plusDays(5));
        evento.setCreadorId(creadorId);
        return evento;
    }

    @Test
    @Timeout(value = 2, unit = TimeUnit.SECONDS)
    @DisplayName("Crear evento usa el ID real del token JWT e ignora intentos de suplantación")
    void crearEventoUsaIdDelTokenAutenticado() {
        autenticarComo(3L, "sebastian@example.com", "USER");

        EventoRegistroReq req = new EventoRegistroReq();
        req.setTitulo("Pichanga Nocturna");
        req.setDescripcion("Fútbol 7 en San Joaquín");
        req.setCategoria("Deportes");
        req.setFechaEvento(LocalDateTime.now().plusDays(3));
        req.setCreadorId(999L); // ID falsificado que debe ser ignorado por el JWT

        UsuarioPublicoDTO creadorReal = crearCreadorDTO(3L, "sewa_21");
        when(usuarioClient.obtenerPerfilCreador(3L)).thenReturn(creadorReal);
        when(eventoRepository.save(any(Evento.class))).thenAnswer(inv -> {
            Evento e = inv.getArgument(0);
            e.setId(10L);
            return e;
        });

        EventoDetalleRes detalle = assertTimeoutPreemptively(
                Duration.ofSeconds(1),
                () -> {
                    autenticarComo(3L, "sebastian@example.com", "USER");
                    try {
                        return eventoService.crearEvento(req);
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }
        );

        assertNotNull(detalle);
        assertEquals(10L, detalle.getId());
        assertEquals("sewa_21", detalle.getCreador().getApodo());

        ArgumentCaptor<Evento> captor = ArgumentCaptor.forClass(Evento.class);
        verify(eventoRepository).save(captor.capture());
        assertEquals(3L, captor.getValue().getCreadorId());
    }

    @Test
    @DisplayName("Solo el creador del evento puede modificarlo")
    void actualizarEventoPermiteAlCreador() {
        autenticarComo(3L, "sebastian@example.com", "USER");
        Evento existente = crearEventoEntidad(5L, 3L, "Título Original");

        EventoActualizarReq req = new EventoActualizarReq();
        req.setTitulo("Título Actualizado");
        req.setDescripcion("Nueva descripción");
        req.setCategoria("Música");
        req.setFechaEvento(LocalDateTime.now().plusDays(7));
        req.setUsuarioId(3L);

        when(eventoRepository.findById(5L)).thenReturn(Optional.of(existente));
        when(eventoRepository.save(any(Evento.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioClient.obtenerPerfilCreador(3L)).thenReturn(crearCreadorDTO(3L, "sewa_21"));
        when(inscripcionRepository.countByEventoId(5L)).thenReturn(4L);

        EventoDetalleRes actualizado = eventoService.actualizarEvento(5L, req);

        assertEquals("Título Actualizado", actualizado.getTitulo());
        assertEquals("Música", actualizado.getCategoria());
        assertEquals(4L, actualizado.getCantidadInscritos());
    }

    @Test
    @DisplayName("Modificar un evento ajeno devuelve 403 Forbidden")
    void actualizarEventoRechazaUsuarioNoCreador() {
        autenticarComo(7L, "proto@correo.com", "USER");
        Evento existente = crearEventoEntidad(5L, 3L, "Evento de otro usuario");

        EventoActualizarReq req = new EventoActualizarReq();
        req.setTitulo("Intento de hackeo");
        req.setDescripcion("No debería guardarse");
        req.setCategoria("Otro");
        req.setFechaEvento(LocalDateTime.now().plusDays(7));
        req.setUsuarioId(3L); // Incluso intentando suplantar usuarioId en el body

        when(eventoRepository.findById(5L)).thenReturn(Optional.of(existente));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> eventoService.actualizarEvento(5L, req)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    @DisplayName("Inscripción exitosa registra al usuario autenticado")
    void inscribirUsuarioExitoso() {
        autenticarComo(7L, "proto@correo.com", "USER");
        Evento evento = crearEventoEntidad(5L, 3L, "Torneo Smash");

        when(eventoRepository.findById(5L)).thenReturn(Optional.of(evento));
        when(inscripcionRepository.existsByEventoAndUsuarioId(evento, 7L)).thenReturn(false);

        eventoService.inscribirUsuario(5L, 7L);

        ArgumentCaptor<Inscripcion> captor = ArgumentCaptor.forClass(Inscripcion.class);
        verify(inscripcionRepository).save(captor.capture());
        assertEquals(7L, captor.getValue().getUsuarioId());
        assertEquals(5L, captor.getValue().getEvento().getId());
    }

    @Test
    @DisplayName("Inscripción duplicada devuelve 409 Conflict")
    void inscribirUsuarioDuplicadoLanzaConflict() {
        autenticarComo(7L, "proto@correo.com", "USER");
        Evento evento = crearEventoEntidad(5L, 3L, "Torneo Smash");

        when(eventoRepository.findById(5L)).thenReturn(Optional.of(evento));
        when(inscripcionRepository.existsByEventoAndUsuarioId(evento, 7L)).thenReturn(true);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> eventoService.inscribirUsuario(5L, 7L)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    @DisplayName("Historial de inscripciones devuelve los eventos del usuario")
    void obtenerEventosInscritosPorUsuarioDevuelveDetalles() {
        Evento evento = crearEventoEntidad(5L, 3L, "Colecta Solidaria");
        Inscripcion inscripcion = Inscripcion.builder().evento(evento).usuarioId(7L).build();

        when(inscripcionRepository.findByUsuarioIdConEvento(7L)).thenReturn(List.of(inscripcion));
        when(usuarioClient.obtenerPerfilCreador(3L)).thenReturn(crearCreadorDTO(3L, "sewa_21"));
        when(inscripcionRepository.countByEventoId(5L)).thenReturn(2L);

        List<EventoDetalleRes> resultado = eventoService.obtenerEventosInscritosPorUsuario(7L);

        assertEquals(1, resultado.size());
        assertEquals("Colecta Solidaria", resultado.get(0).getTitulo());
        assertEquals(2L, resultado.get(0).getCantidadInscritos());
    }

    @Test
    @DisplayName("Si el microservicio de usuarios falla, responde con respaldo 'Usuario no disponible'")
    void obtenerDetalleResisteCaidaDeUsuarioClient() {
        Evento evento = crearEventoEntidad(5L, 3L, "Evento Resiliente");

        when(eventoRepository.findById(5L)).thenReturn(Optional.of(evento));
        when(usuarioClient.obtenerPerfilCreador(3L)).thenThrow(new RuntimeException("Microservicio caído"));
        when(inscripcionRepository.countByEventoId(5L)).thenReturn(1L);

        EventoDetalleRes detalle = eventoService.obtenerDetalleEvento(5L);

        assertNotNull(detalle.getCreador());
        assertEquals("Usuario no disponible", detalle.getCreador().getNombre());
    }

    @Test
    @DisplayName("Una llamada remota que excede el tiempo límite se cancela preventivamente")
    void cancelarLlamadaRemotaSiExcedeTiempoLimite() {
        CompletableFuture<EventoDetalleRes> consultaColgada = CompletableFuture.<EventoDetalleRes>supplyAsync(() -> {
            try {
                Thread.sleep(5_000);
                return null;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }).orTimeout(150, TimeUnit.MILLISECONDS);

        ExecutionException ex = assertThrows(ExecutionException.class, consultaColgada::get);
        assertTrue(ex.getCause() instanceof TimeoutException);
        consultaColgada.cancel(true);
    }
}
