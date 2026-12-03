package com.example.evento.service.impl;

import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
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
import com.example.evento.service.CorreoEventoService;
import com.example.evento.service.EventoService;

@Service
public class EventoServiceImpl implements EventoService {

    private final EventoRepository eventoRepository;
    private final InscripcionRepository inscripcionRepository;
    private final UsuarioClient usuarioClient;

    @Autowired(required = false)
    private CorreoEventoService correoEventoService;

    public EventoServiceImpl(EventoRepository eventoRepository,
                             InscripcionRepository inscripcionRepository,
                             UsuarioClient usuarioClient) {
        this.eventoRepository = eventoRepository;
        this.inscripcionRepository = inscripcionRepository;
        this.usuarioClient = usuarioClient;
    }

    @Override
    public void inscribirUsuario(Long eventoId, Long usuarioId) {
        UsuarioAutenticado auth = obtenerUsuarioAutenticado();
        Long idRealUsuario = auth != null ? auth.idUsuario() : usuarioId;

        Evento evento = eventoRepository.findById(eventoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado"));

        if (inscripcionRepository.existsByEventoAndUsuarioId(evento, idRealUsuario)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario ya está inscrito en este evento");
        }

        Inscripcion nuevaInscripcion = Inscripcion.builder()
                .evento(evento)
                .usuarioId(idRealUsuario)
                .build();

        inscripcionRepository.save(nuevaInscripcion);

        // Enviar notificaciones por correo de forma asincrona (sin bloquear ni afectar la inscripcion)
        if (correoEventoService != null) {
            try {
                UsuarioPublicoDTO asistente = usuarioClient.obtenerPerfilCreador(idRealUsuario);
                UsuarioPublicoDTO creador = usuarioClient.obtenerPerfilCreador(evento.getCreadorId());

                if (creador != null && !Boolean.FALSE.equals(creador.getNotificacionesCorreo())) {
                    correoEventoService.enviarNotificacionCreador(
                            creador.getCorreo(),
                            creador.getNombre(),
                            asistente != null ? asistente.getNombre() : null,
                            asistente != null ? asistente.getApodo() : null,
                            evento
                    );
                }

                if (asistente != null && !Boolean.FALSE.equals(asistente.getNotificacionesCorreo())) {
                    correoEventoService.enviarConfirmacionAsistente(
                            asistente.getCorreo(),
                            asistente.getNombre(),
                            evento
                    );
                }
            } catch (Exception e) {
                // Si falla la consulta de perfiles o correo, la inscripcion sigue valida
            }
        }
    }

    @Override
    public EventoDetalleRes obtenerDetalleEvento(Long eventoId) {
        Evento evento = eventoRepository.findById(eventoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado"));

        return construirDetalleEvento(evento);
    }

    @Override
    public EventoDetalleRes crearEvento(EventoRegistroReq request) {
        UsuarioAutenticado auth = obtenerUsuarioAutenticado();
        Long idCreadorReal = auth != null ? auth.idUsuario() : request.getCreadorId();

        UsuarioPublicoDTO creador;
        try {
            creador = usuarioClient.obtenerPerfilCreador(idCreadorReal);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo verificar el creador: usuario no encontrado en el microservicio de usuarios");
        }

        if (creador == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El usuario creador no existe");
        }

        Evento evento = new Evento();
        evento.setTitulo(request.getTitulo());
        evento.setDescripcion(request.getDescripcion());
        evento.setCategoria(request.getCategoria());
        evento.setFechaEvento(request.getFechaEvento());
        evento.setDireccion(request.getDireccion());
        evento.setLatitud(request.getLatitud());
        evento.setLongitud(request.getLongitud());
        evento.setCreadorId(idCreadorReal);

        Evento guardado = eventoRepository.save(evento);

        return EventoDetalleRes.builder()
                .id(guardado.getId())
                .titulo(guardado.getTitulo())
                .descripcion(guardado.getDescripcion())
                .categoria(guardado.getCategoria())
                .fechaEvento(guardado.getFechaEvento())
                .direccion(guardado.getDireccion())
                .latitud(guardado.getLatitud())
                .longitud(guardado.getLongitud())
                .creador(creador)
                .cantidadInscritos(0L)
                .build();
    }

    @Override
    public EventoDetalleRes actualizarEvento(Long eventoId, EventoActualizarReq request) {
        Evento evento = eventoRepository.findById(eventoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado"));

        UsuarioAutenticado auth = obtenerUsuarioAutenticado();
        Long idSolicitante = auth != null ? auth.idUsuario() : request.getUsuarioId();
        boolean esAdmin = auth != null && "ADMIN".equalsIgnoreCase(auth.rol());

        // Validar que únicamente el creador del evento (o un ADMIN) pueda modificarlo
        if (!esAdmin && !Objects.equals(evento.getCreadorId(), idSolicitante)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo el creador del evento puede modificarlo");
        }

        evento.setTitulo(request.getTitulo());
        evento.setDescripcion(request.getDescripcion());
        evento.setCategoria(request.getCategoria());
        evento.setFechaEvento(request.getFechaEvento());
        evento.setDireccion(request.getDireccion());
        evento.setLatitud(request.getLatitud());
        evento.setLongitud(request.getLongitud());

        Evento actualizado = eventoRepository.save(evento);
        return construirDetalleEvento(actualizado);
    }

    private UsuarioAutenticado obtenerUsuarioAutenticado() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.getPrincipal() instanceof UsuarioAutenticado usuarioAuth) {
            return usuarioAuth;
        }
        return null;
    }

    @Override
    public List<EventoDetalleRes> obtenerTodosLosEventos() {
        return eventoRepository.findAll().stream()
                .map(this::construirDetalleEvento)
                .toList();
    }

    @Override
    public List<EventoDetalleRes> obtenerEventosInscritosPorUsuario(Long usuarioId) {
        List<Inscripcion> inscripciones = inscripcionRepository.findByUsuarioIdConEvento(usuarioId);
        return inscripciones.stream()
                .map(Inscripcion::getEvento)
                .filter(Objects::nonNull)
                .map(this::construirDetalleEvento)
                .toList();
    }

    private EventoDetalleRes construirDetalleEvento(Evento evento) {
        UsuarioPublicoDTO creador;
        try {
            creador = usuarioClient.obtenerPerfilCreador(evento.getCreadorId());
        } catch (Exception e) {
            creador = new UsuarioPublicoDTO();
            creador.setId(evento.getCreadorId());
            creador.setNombre("Usuario no disponible");
        }

        long cantidadInscritos = inscripcionRepository.countByEventoId(evento.getId());

        return EventoDetalleRes.builder()
                .id(evento.getId())
                .titulo(evento.getTitulo())
                .descripcion(evento.getDescripcion())
                .categoria(evento.getCategoria())
                .fechaEvento(evento.getFechaEvento())
                .direccion(evento.getDireccion())
                .latitud(evento.getLatitud())
                .longitud(evento.getLongitud())
                .creador(creador)
                .cantidadInscritos(cantidadInscritos)
                .build();
    }
}
