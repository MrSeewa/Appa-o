import axios from 'axios';

export const URL_BASE_AUTH = 'http://localhost:8080/api/auth';
export const URL_BASE_USUARIOS = 'http://localhost:8080/api/usuarios';
export const URL_BASE_EVENTOS = 'http://localhost:8081/api/eventos';

export const apiAuth = axios.create({
  baseURL: URL_BASE_AUTH,
  headers: {
    'Content-Type': 'application/json',
  },
});

export const apiUsuario = axios.create({
  baseURL: URL_BASE_USUARIOS,
  headers: {
    'Content-Type': 'application/json',
  },
});

export const apiEvento = axios.create({
  baseURL: URL_BASE_EVENTOS,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Adjuntar automaticamente el JWT en cada peticion autenticada
const adjuntarTokenJwt = (config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers = config.headers || {};
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
};

// Manejar tokens expirados o invalidos (401)
const manejarErrorAutorizacion = (error) => {
  if (error.response?.status === 401) {
    localStorage.removeItem('token');
    localStorage.removeItem('usuarioActualId');
    window.dispatchEvent(new Event('sesion-expirada'));
  }
  return Promise.reject(error);
};

apiUsuario.interceptors.request.use(adjuntarTokenJwt);
apiEvento.interceptors.request.use(adjuntarTokenJwt);

apiUsuario.interceptors.response.use((respuesta) => respuesta, manejarErrorAutorizacion);
apiEvento.interceptors.response.use((respuesta) => respuesta, manejarErrorAutorizacion);

// Alias compatibles para mantener coherencia
export const usuarioApi = apiUsuario;
export const eventoApi = apiEvento;
export const USUARIOS_BASE_URL = URL_BASE_USUARIOS;
export const EVENTOS_BASE_URL = URL_BASE_EVENTOS;
