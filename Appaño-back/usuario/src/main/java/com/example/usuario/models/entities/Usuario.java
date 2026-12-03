package com.example.usuario.models.entities;

import java.time.LocalDateTime;

import com.example.usuario.models.enums.RolUsuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Data
@Table(name = "usuarios")
public class Usuario {

    public Usuario() {
    }

    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id_usuario;

    @Column 
    private String nombre;

    @Column(nullable = false, unique = true, length = 50)
    private String apodo;

    @Column(nullable = false, unique = true, length = 100)
    private String correo;

    //se guardará el hash cifrado jojo
    @Column(nullable = false)
    private String password;

    @Column(name = "foto_perfil")
    private String fotoPerfil;

    @Column(length = 500)
    private String biografia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RolUsuario rol;

    @Column(name = "fecha_registro", updatable = false)
    private LocalDateTime fechaRegistro;

    @Column(nullable = false)
    private Boolean activo = true;

    @Column(name = "notificaciones_correo", nullable = false)
    private Boolean notificacionesCorreo = true;

    @Column(name = "fecha_eliminacion")
    private LocalDateTime fechaEliminacion;

    @PrePersist
    protected void onCreate() {
        this.fechaRegistro = LocalDateTime.now();
        if (this.activo == null) {
            this.activo = true;
        }
        if (this.notificacionesCorreo == null) {
            this.notificacionesCorreo = true;
        }
    }
}