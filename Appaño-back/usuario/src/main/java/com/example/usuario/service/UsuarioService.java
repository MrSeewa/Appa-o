package com.example.usuario.service;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.example.usuario.dto.request.CambioPasswordReq;
import com.example.usuario.dto.request.LoginReq;
import com.example.usuario.dto.request.UsuarioActualizarReq;
import com.example.usuario.dto.request.UsuarioRegistroReq;
import com.example.usuario.dto.response.AuthRes;
import com.example.usuario.dto.response.UsuarioRes;
import com.example.usuario.models.entities.Usuario;
import com.example.usuario.models.enums.RolUsuario;
import com.example.usuario.repository.UsuarioRepository;
import com.example.usuario.security.JwtService;
import com.example.usuario.security.UsuarioAutenticado;

@Service
public class UsuarioService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired(required = false)
    private CorreoService correoService;

    @Value("${storage.location}")
    private String uploadDir;

    public AuthRes iniciarSesion(LoginReq loginReq) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(loginReq.getCorreo().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas"));

        if (Boolean.FALSE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Esta cuenta fue eliminada y ya no está activa");
        }

        if (!passwordEncoder.matches(loginReq.getPassword(), usuario.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas");
        }

        String token = jwtService.generarToken(usuario);
        return new AuthRes(token, UsuarioRes.fromEntity(usuario));
    }

    public AuthRes registrarConToken(UsuarioRegistroReq nuevoUsuario) {
        Usuario usuarioGuardado = crearEntidadUsuario(nuevoUsuario);
        String token = jwtService.generarToken(usuarioGuardado);
        return new AuthRes(token, UsuarioRes.fromEntity(usuarioGuardado));
    }

    public List<UsuarioRes> obtenerTodosLosUsuarios() {
        return usuarioRepository.findByActivoTrue()
                .stream()
                .map(UsuarioRes::fromEntity)
                .toList();
    }

    public UsuarioRes obtenerUsuariosPorId(Long id_usuario) {
        Usuario usuario = usuarioRepository.findById(id_usuario).orElse(null);
        if (usuario == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado con esa id");
        }
        return UsuarioRes.fromEntity(usuario);
    }

    public UsuarioRes agregarUsuario(UsuarioRegistroReq nuevoUsuario) {
        Usuario usuarioGuardado = crearEntidadUsuario(nuevoUsuario);
        return UsuarioRes.fromEntity(usuarioGuardado);
    }

    private Usuario crearEntidadUsuario(UsuarioRegistroReq nuevoUsuario) {
        Usuario usuario = new Usuario();
        String nombre = nuevoUsuario.getNombre();
        if (nuevoUsuario.getApellido() != null && !nuevoUsuario.getApellido().isBlank()) {
            nombre = (nombre != null ? nombre + " " : "") + nuevoUsuario.getApellido().trim();
        }
        usuario.setNombre(nombre);
        usuario.setApodo(nuevoUsuario.getApodo());
        usuario.setCorreo(nuevoUsuario.getCorreo());
        usuario.setPassword(passwordEncoder.encode(nuevoUsuario.getPassword()));
        usuario.setFotoPerfil(nuevoUsuario.getFotoPerfil());
        usuario.setBiografia(nuevoUsuario.getBiografia());
        usuario.setRol(nuevoUsuario.getRol() != null ? nuevoUsuario.getRol() : RolUsuario.USER);
        usuario.setActivo(true);
        usuario.setNotificacionesCorreo(true);

        Usuario guardado = usuarioRepository.save(usuario);
        if (correoService != null) {
            correoService.enviarCorreoBienvenida(guardado.getCorreo(), guardado.getNombre(), guardado.getApodo());
        }
        return guardado;
    }

    public String eliminarusuario(Long id_usuario) {
        verificarPropietarioOAdmin(id_usuario);

        Usuario usuario = usuarioRepository.findById(id_usuario)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado con esa id"));

        if (Boolean.FALSE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La cuenta ya se encuentra eliminada");
        }

        eliminarFotoLocalSiExiste(usuario.getFotoPerfil());

        usuario.setActivo(false);
        usuario.setFechaEliminacion(LocalDateTime.now());
        usuario.setNombre("Usuario eliminado");
        usuario.setApodo("eliminado_" + id_usuario);
        usuario.setCorreo("eliminado_" + id_usuario + "@deleted.local");
        usuario.setPassword(passwordEncoder.encode(UUID.randomUUID().toString() + UUID.randomUUID().toString()));
        usuario.setFotoPerfil(null);
        usuario.setBiografia(null);

        usuarioRepository.save(usuario);
        return "Cuenta eliminada y anonimizada correctamente";
    }

    public String cambiarPassword(Long id_usuario, CambioPasswordReq request) {
        verificarPropietarioOAdmin(id_usuario);

        Usuario usuario = usuarioRepository.findById(id_usuario)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado con esa id"));

        if (Boolean.FALSE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No es posible modificar una cuenta eliminada");
        }

        if (!passwordEncoder.matches(request.getPasswordActual(), usuario.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual es incorrecta");
        }

        usuario.setPassword(passwordEncoder.encode(request.getPasswordNueva()));
        usuarioRepository.save(usuario);
        return "Contraseña actualizada correctamente";
    }

    public UsuarioRes actualizarNotificacionesCorreo(Long id_usuario, Boolean habilitadas) {
        verificarPropietarioOAdmin(id_usuario);

        Usuario usuario = usuarioRepository.findById(id_usuario)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado con esa id"));

        if (Boolean.FALSE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No es posible modificar una cuenta eliminada");
        }

        usuario.setNotificacionesCorreo(habilitadas != null ? habilitadas : true);
        Usuario actualizado = usuarioRepository.save(usuario);
        return UsuarioRes.fromEntity(actualizado);
    }

    private void eliminarFotoLocalSiExiste(String urlFoto) {
        if (urlFoto == null || urlFoto.isBlank()) {
            return;
        }
        String marcador = "/uploads/";
        int indice = urlFoto.indexOf(marcador);
        if (indice == -1) {
            return;
        }
        String nombreArchivo = urlFoto.substring(indice + marcador.length());
        if (nombreArchivo.isBlank() || nombreArchivo.contains("..") || nombreArchivo.contains("/") || nombreArchivo.contains("\\")) {
            return;
        }
        try {
            Path rutaArchivo = Paths.get(uploadDir).resolve(nombreArchivo).normalize();
            Files.deleteIfExists(rutaArchivo);
        } catch (IOException e) {
            // No bloquear la eliminacion de la cuenta si el archivo ya no existe
        }
    }

    public UsuarioRes actualizarUsuario(Long id_usuario, UsuarioActualizarReq datosActualizar) {
        verificarPropietarioOAdmin(id_usuario);

        Usuario usuario = usuarioRepository.findById(id_usuario).orElse(null);
        if (usuario == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado con esa id");
        }
        if (Boolean.FALSE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No es posible modificar una cuenta eliminada");
        }
        usuario.setNombre(datosActualizar.getNombre());
        usuario.setApodo(datosActualizar.getApodo());
        usuario.setCorreo(datosActualizar.getCorreo());
        if (datosActualizar.getPassword() != null && !datosActualizar.getPassword().isBlank()) {
            if (datosActualizar.getPassword().length() < 6) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña debe tener al menos 6 caracteres");
            }
            usuario.setPassword(passwordEncoder.encode(datosActualizar.getPassword()));
        }
        usuario.setFotoPerfil(datosActualizar.getFotoPerfil());
        usuario.setBiografia(datosActualizar.getBiografia());
        if (datosActualizar.getRol() != null) {
            usuario.setRol(datosActualizar.getRol());
        }

        Usuario usuarioActualizado = usuarioRepository.save(usuario);
        return UsuarioRes.fromEntity(usuarioActualizado);
    }

    public UsuarioRes actualizarUsuario(Long id_usuario, UsuarioRegistroReq datosActualizar) {
        verificarPropietarioOAdmin(id_usuario);

        Usuario usuario = usuarioRepository.findById(id_usuario).orElse(null);
        if (usuario == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado con esa id");
        }
        if (Boolean.FALSE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No es posible modificar una cuenta eliminada");
        }
        usuario.setNombre(datosActualizar.getNombre());
        usuario.setApodo(datosActualizar.getApodo());
        usuario.setCorreo(datosActualizar.getCorreo());
        if (datosActualizar.getPassword() != null && !datosActualizar.getPassword().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(datosActualizar.getPassword()));
        }
        usuario.setFotoPerfil(datosActualizar.getFotoPerfil());
        usuario.setBiografia(datosActualizar.getBiografia());
        if (datosActualizar.getRol() != null) {
            usuario.setRol(datosActualizar.getRol());
        }

        Usuario usuarioActualizado = usuarioRepository.save(usuario);
        return UsuarioRes.fromEntity(usuarioActualizado);
    }

    public String guardarFotoPerfil(Long id_usuario, MultipartFile file) throws IOException {
        verificarPropietarioOAdmin(id_usuario);

        Usuario usuario = usuarioRepository.findById(id_usuario).orElse(null);
        if (usuario == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado con esa id");
        }
        if (Boolean.FALSE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No es posible modificar una cuenta eliminada");
        }
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo está vacío");
        }

        Path pathDir = Paths.get(uploadDir);
        if (!Files.exists(pathDir)) {
            Files.createDirectories(pathDir);
        }

        String nombreOriginal = file.getOriginalFilename();
        String extension = "";
        if (nombreOriginal != null && nombreOriginal.contains(".")) {
            extension = nombreOriginal.substring(nombreOriginal.lastIndexOf("."));
        } else {
            extension = ".jpg";
        }
        String nuevoNombre = UUID.randomUUID().toString() + extension;

        Path pathFinal = pathDir.resolve(nuevoNombre);
        Files.copy(file.getInputStream(), pathFinal, StandardCopyOption.REPLACE_EXISTING);

        String urlFoto = "http://localhost:8080/api/usuarios/uploads/" + nuevoNombre;
        usuario.setFotoPerfil(urlFoto);
        usuarioRepository.save(usuario);

        return urlFoto;
    }

    public Resource cargarFotoComoRecurso(String nombreArchivo) {
        try {
            Path pathArchivo = Paths.get(uploadDir).resolve(nombreArchivo).normalize();
            Resource recurso = new UrlResource(pathArchivo.toUri());
            if (recurso.exists() && recurso.isReadable()) {
                return recurso;
            } else {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Foto no encontrada: " + nombreArchivo);
            }
        } catch (MalformedURLException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ruta de archivo inválida", e);
        }
    }

    private void verificarPropietarioOAdmin(Long idObjetivo) {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !(autenticacion.getPrincipal() instanceof UsuarioAutenticado usuarioAuth)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Debes iniciar sesión para realizar esta acción");
        }
        boolean esAdmin = "ADMIN".equalsIgnoreCase(usuarioAuth.rol());
        if (!esAdmin && !Objects.equals(usuarioAuth.idUsuario(), idObjetivo)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permisos para modificar esta cuenta");
        }
    }
}
