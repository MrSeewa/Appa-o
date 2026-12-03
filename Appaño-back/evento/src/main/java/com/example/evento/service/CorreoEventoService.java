package com.example.evento.service;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.example.evento.model.entities.Evento;

@Service
public class CorreoEventoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoEventoService.class);
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm", Locale.forLanguageTag("es-CL"));

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String remitente;

    @Value("${spring.mail.password:}")
    private String claveCorreo;

    private boolean estaConfigurado() {
        return mailSender != null
                && remitente != null && !remitente.isBlank()
                && claveCorreo != null && !claveCorreo.isBlank();
    }

    @Async
    public void enviarNotificacionCreador(
            String correoCreador,
            String nombreCreador,
            String nombreInscrito,
            String apodoInscrito,
            Evento evento) {
        if (!estaConfigurado()) {
            log.info("Correo SMTP no configurado. Omitiendo notificación de inscripción para {}", correoCreador);
            return;
        }
        if (correoCreador == null || correoCreador.isBlank()) {
            return;
        }

        try {
            String fechaTexto = evento.getFechaEvento() != null
                    ? evento.getFechaEvento().format(FORMATO_FECHA)
                    : "Por definir";

            SimpleMailMessage mensaje = new SimpleMailMessage();
            mensaje.setFrom(remitente);
            mensaje.setTo(correoCreador);
            mensaje.setSubject("Nueva inscripción en tu evento: " + evento.getTitulo());
            mensaje.setText(
                "Hola " + (nombreCreador != null ? nombreCreador : "organizador") + ",\n\n"
                + (nombreInscrito != null ? nombreInscrito : "Un usuario")
                + (apodoInscrito != null ? " (@" + apodoInscrito + ")" : "")
                + " se acaba de inscribir en tu evento \"" + evento.getTitulo() + "\".\n\n"
                + "Fecha: " + fechaTexto + "\n"
                + (evento.getDireccion() != null && !evento.getDireccion().isBlank()
                    ? "Lugar: " + evento.getDireccion() + "\n"
                    : "")
                + "\nRevisa los detalles en Yo Appaño.\n\n"
                + "Saludos,\nEl equipo de Yo Appaño"
            );
            mailSender.send(mensaje);
            log.info("Notificación de nueva inscripción enviada al creador {}", correoCreador);
        } catch (Exception e) {
            log.error("Error enviando correo de nueva inscripción a {}: {}", correoCreador, e.getMessage());
        }
    }

    @Async
    public void enviarConfirmacionAsistente(
            String correoAsistente,
            String nombreAsistente,
            Evento evento) {
        if (!estaConfigurado()) {
            log.info("Correo SMTP no configurado. Omitiendo confirmación de inscripción para {}", correoAsistente);
            return;
        }
        if (correoAsistente == null || correoAsistente.isBlank()) {
            return;
        }

        try {
            String fechaTexto = evento.getFechaEvento() != null
                    ? evento.getFechaEvento().format(FORMATO_FECHA)
                    : "Por definir";

            StringBuilder cuerpo = new StringBuilder();
            cuerpo.append("Hola ").append(nombreAsistente != null ? nombreAsistente : "participante").append(",\n\n");
            cuerpo.append("Confirmamos tu inscripción al evento \"").append(evento.getTitulo()).append("\".\n\n");
            cuerpo.append("Fecha: ").append(fechaTexto).append("\n");
            if (evento.getDireccion() != null && !evento.getDireccion().isBlank()) {
                cuerpo.append("Lugar: ").append(evento.getDireccion()).append("\n");
            }
            if (evento.getLatitud() != null && evento.getLongitud() != null) {
                cuerpo.append("Mapa: https://www.google.com/maps/search/?api=1&query=")
                      .append(evento.getLatitud()).append(",").append(evento.getLongitud()).append("\n");
            }
            cuerpo.append("\n¡Nos vemos allá!\nEl equipo de Yo Appaño");

            SimpleMailMessage mensaje = new SimpleMailMessage();
            mensaje.setFrom(remitente);
            mensaje.setTo(correoAsistente);
            mensaje.setSubject("Inscripción confirmada: " + evento.getTitulo());
            mensaje.setText(cuerpo.toString());

            mailSender.send(mensaje);
            log.info("Confirmación de inscripción enviada al asistente {}", correoAsistente);
        } catch (Exception e) {
            log.error("Error enviando confirmación de inscripción a {}: {}", correoAsistente, e.getMessage());
        }
    }
}
