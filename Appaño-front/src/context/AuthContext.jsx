import React, { createContext, useContext, useState, useEffect } from 'react';
import { servicioUsuario } from '../services/usuarioService';

const ContextoAutenticacion = createContext();

export const ProveedorAutenticacion = ({ children }) => {
  const [usuariosDisponibles, setUsuariosDisponibles] = useState([]);
  const [usuarioActual, setUsuarioActual] = useState(null);
  const [cargando, setCargando] = useState(true);

  // Verificar sesion activa con el token JWT almacenado
  const verificarSesionActiva = async () => {
    setCargando(true);
    try {
      const token = localStorage.getItem('token');
      const idGuardado = localStorage.getItem('usuarioActualId');

      if (!token || !idGuardado) {
        setUsuarioActual(null);
        return;
      }

      const usuario = await servicioUsuario.obtenerPorId(idGuardado);
      if (usuario && usuario.activo !== false) {
        setUsuarioActual(usuario);
      } else {
        localStorage.removeItem('token');
        localStorage.removeItem('usuarioActualId');
        setUsuarioActual(null);
      }
    } catch (error) {
      console.error('Sesión inválida o expirada:', error);
      localStorage.removeItem('token');
      localStorage.removeItem('usuarioActualId');
      setUsuarioActual(null);
    } finally {
      setCargando(false);
    }
  };

  useEffect(() => {
    verificarSesionActiva();

    const manejarSesionExpirada = () => {
      setUsuarioActual(null);
    };

    window.addEventListener('sesion-expirada', manejarSesionExpirada);
    return () => {
      window.removeEventListener('sesion-expirada', manejarSesionExpirada);
    };
  }, []);

  const iniciarSesion = async (correo, contrasena) => {
    const respuestaAuth = await servicioUsuario.iniciarSesion(correo.trim(), contrasena);
    const { token, usuario } = respuestaAuth;

    const idUsuario = usuario.id || usuario.id_usuario;
    localStorage.setItem('token', token);
    localStorage.setItem('usuarioActualId', idUsuario);
    setUsuarioActual(usuario);
    return usuario;
  };

  const cerrarSesion = () => {
    setUsuarioActual(null);
    setUsuariosDisponibles([]);
    localStorage.removeItem('usuarioActualId');
    localStorage.removeItem('token');
  };

  const actualizarDatosSesion = (usuarioActualizado) => {
    setUsuarioActual(usuarioActualizado);
  };

  const registrarUsuario = async (datosNuevoUsuario) => {
    const respuestaAuth = await servicioUsuario.registrar(datosNuevoUsuario);
    const { token, usuario } = respuestaAuth;

    const idUsuario = usuario.id || usuario.id_usuario;
    localStorage.setItem('token', token);
    localStorage.setItem('usuarioActualId', idUsuario);
    setUsuarioActual(usuario);
    return usuario;
  };

  const eliminarCuenta = async (idUsuario) => {
    const idObjetivo = idUsuario || usuarioActual?.id || usuarioActual?.id_usuario;
    if (!idObjetivo) {
      throw new Error('No se encontró un usuario activo para eliminar.');
    }

    await servicioUsuario.eliminar(idObjetivo);
    cerrarSesion();
  };

  return (
    <ContextoAutenticacion.Provider
      value={{
        usuarioActual,
        usuariosDisponibles,
        refrescarUsuarios: verificarSesionActiva,
        actualizarDatosSesion,
        registrarUsuario,
        eliminarCuenta,
        iniciarSesion,
        cerrarSesion,
        // Alias de compatibilidad
        login: iniciarSesion,
        logout: cerrarSesion,
        registro: registrarUsuario,
        cargando,
      }}
    >
      {children}
    </ContextoAutenticacion.Provider>
  );
};

export const useAutenticacion = () => {
  const contexto = useContext(ContextoAutenticacion);
  if (!contexto) {
    throw new Error('useAutenticacion debe ser utilizado dentro de un ProveedorAutenticacion');
  }
  return contexto;
};

// Alias compatibles
export const AuthProvider = ProveedorAutenticacion;
export const useAuth = useAutenticacion;
export const AuthContext = ContextoAutenticacion;
