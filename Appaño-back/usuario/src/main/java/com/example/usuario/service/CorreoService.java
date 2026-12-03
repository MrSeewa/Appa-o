package com.example.usuario.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String remitente;

    @Value("${spring.mail.password:}")
    private String claveCorreo;

    @Async
    public void enviarCorreoBienvenida(String destinatario, String nombre, String apodo) {
        if (mailSender == null || remitente == null || remitente.isBlank() || claveCorreo == null || claveCorreo.isBlank()) {
            log.info("Correo SMTP no configurado (MAIL_USERNAME / MAIL_PASSWORD vacíos). Omitiendo correo de bienvenida para {}", destinatario);
            return;
        }

        if (destinatario == null || destinatario.isBlank()) {
            return;
        }

        try {
            SimpleMailMessage mensaje = new SimpleMailMessage();
            mensaje.setFrom(remitente);
            mensaje.setTo(destinatario);
            mensaje.setSubject("Bienvenido a Yo Appaño");
            mensaje.setText(
                "Hola " + (nombre != null ? nombre : apodo) + ",\n\n"
                + "Tu cuenta @" + apodo + " en Yo Appaño ha sido creada exitosamente.\n"
                + "Ya puedes explorar próximos eventos, inscribirte y organizar tus propias actividades con la comunidad.\n\n"
                + "Saludos,\nEl equipo de Yo Appaño"
            );
            mailSender.send(mensaje);
            log.info("Correo de bienvenida enviado a {}", destinatario);
        } catch (Exception e) {
            log.error("No se pudo enviar el correo de bienvenida a {}: {}", destinatario, e.getMessage());
        }
    }
}
