package com.example.evento.model.request;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class EventoRegistroReq {

    public EventoRegistroReq() {
    }

    @NotBlank(message = "El título es obligatorio")
    @Size(max = 150, message = "El título no puede superar los 150 caracteres")
    private String titulo;

    @NotBlank(message = "La descripción es obligatoria")
    @Size(max = 2000, message = "La descripción no puede superar los 2000 caracteres")
    private String descripcion;

    @NotBlank(message = "La categoría es obligatoria")
    @Size(max = 50, message = "La categoría no puede superar los 50 caracteres")
    private String categoria;

    @NotNull(message = "La fecha del evento es obligatoria")
    @Future(message = "La fecha del evento debe ser una fecha futura")
    private LocalDateTime fechaEvento;

    @Size(max = 255, message = "La dirección no puede superar los 255 caracteres")
    private String direccion;

    private Double latitud;

    private Double longitud;

    @NotNull(message = "El ID del creador es obligatorio")
    private Long creadorId;
}

