package com.example.usuario.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.usuario.dto.request.LoginReq;
import com.example.usuario.dto.request.UsuarioRegistroReq;
import com.example.usuario.dto.response.AuthRes;
import com.example.usuario.service.UsuarioService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class AuthController {

    private final UsuarioService usuarioService;

    public AuthController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthRes> iniciarSesion(@Valid @RequestBody LoginReq loginReq) {
        return ResponseEntity.ok(usuarioService.iniciarSesion(loginReq));
    }

    @PostMapping("/registro")
    public ResponseEntity<AuthRes> registrar(@Valid @RequestBody UsuarioRegistroReq registroReq) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.registrarConToken(registroReq));
    }
}
