import { apiAuth, apiUsuario } from './api';

export const servicioUsuario = {
  // Iniciar sesion con correo y contrasena (devuelve { token, usuario })
  iniciarSesion: async (correo, password) => {
    const respuesta = await apiAuth.post('/login', { correo, password });
    return respuesta.data;
  },

  // Registrar un nuevo usuario y obtener JWT inmediato (devuelve { token, usuario })
  registrar: async (datosUsuario) => {
    const respuesta = await apiAuth.post('/registro', datosUsuario);
    return respuesta.data;
  },

  // Obtener todos los usuarios activos
  obtenerTodos: async () => {
    const respuesta = await apiUsuario.get('');
    return respuesta.data;
  },

  // Obtener un usuario por su ID
  obtenerPorId: async (id) => {
    const respuesta = await apiUsuario.get(`/${id}`);
    return respuesta.data;
  },

  // Registrar un nuevo usuario (endpoint directo)
  crear: async (datosUsuario) => {
    const respuesta = await apiUsuario.post('', datosUsuario);
    return respuesta.data;
  },

  // Actualizar datos de un usuario
  actualizar: async (id, datosActualizar) => {
    const respuesta = await apiUsuario.put(`/${id}`, datosActualizar);
    return respuesta.data;
  },

  // Cambiar contrasena validando la contrasena actual
  cambiarPassword: async (id, passwordActual, passwordNueva) => {
    const respuesta = await apiUsuario.put(`/${id}/password`, {
      passwordActual,
      passwordNueva,
    });
    return respuesta.data;
  },

  // Activar o desactivar notificaciones por correo
  actualizarNotificacionesCorreo: async (id, notificacionesCorreo) => {
    const respuesta = await apiUsuario.put(`/${id}/notificaciones`, {
      notificacionesCorreo,
    });
    return respuesta.data;
  },

  // Eliminar/desactivar cuenta (Soft Delete + anonimizacion)
  eliminar: async (id) => {
    const respuesta = await apiUsuario.delete(`/${id}`);
    return respuesta.data;
  },

  // Subir foto de perfil como archivo fisico (Multipart FormData)
  subirFotoPerfil: async (id, archivo) => {
    const formularioDatos = new FormData();
    formularioDatos.append('file', archivo);

    const respuesta = await apiUsuario.post(`/${id}/subir-foto`, formularioDatos, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return respuesta.data;
  },
};

// Alias compatible
export const usuarioService = servicioUsuario;
