package com.example.usuario.security;

import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.example.usuario.models.entities.Usuario;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private final SecretKey claveSecreta;
    private final long tiempoExpiracionMs;

    public JwtService(
            @Value("${jwt.secret}") String secretoBase64,
            @Value("${jwt.expiration:86400000}") long tiempoExpiracionMs) {
        this.claveSecreta = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretoBase64));
        this.tiempoExpiracionMs = tiempoExpiracionMs;
    }

    public String generarToken(Usuario usuario) {
        Date ahora = new Date();
        Date expiracion = new Date(ahora.getTime() + tiempoExpiracionMs);

        return Jwts.builder()
                .subject(usuario.getCorreo())
                .claim("idUsuario", usuario.getId_usuario())
                .claim("apodo", usuario.getApodo())
                .claim("rol", usuario.getRol() != null ? usuario.getRol().name() : "USER")
                .issuedAt(ahora)
                .expiration(expiracion)
                .signWith(claveSecreta)
                .compact();
    }

    public Claims extraerClaims(String token) {
        return Jwts.parser()
                .verifyWith(claveSecreta)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean esTokenValido(String token) {
        try {
            Claims claims = extraerClaims(token);
            return claims.getExpiration() != null && claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}
