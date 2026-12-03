package com.example.usuario.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String cabeceraAuth = request.getHeader("Authorization");

        if (cabeceraAuth != null && cabeceraAuth.startsWith("Bearer ")) {
            String token = cabeceraAuth.substring(7).trim();

            if (jwtService.esTokenValido(token) && SecurityContextHolder.getContext().getAuthentication() == null) {
                Claims claims = jwtService.extraerClaims(token);
                String correo = claims.getSubject();
                Number idNumero = claims.get("idUsuario", Number.class);
                Long idUsuario = idNumero != null ? idNumero.longValue() : null;
                String rol = claims.get("rol", String.class);
                if (rol == null || rol.isBlank()) {
                    rol = "USER";
                }

                UsuarioAutenticado principal = new UsuarioAutenticado(idUsuario, correo, rol);
                List<SimpleGrantedAuthority> autoridades = List.of(new SimpleGrantedAuthority("ROLE_" + rol));

                UsernamePasswordAuthenticationToken autenticacion =
                        new UsernamePasswordAuthenticationToken(principal, null, autoridades);
                autenticacion.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                SecurityContextHolder.getContext().setAuthentication(autenticacion);
            }
        }

        filterChain.doFilter(request, response);
    }
}
