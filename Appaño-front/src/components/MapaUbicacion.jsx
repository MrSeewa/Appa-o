import React, { useEffect, useRef, useState } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';

// Centro por defecto: Santiago de Chile
const COORDENADAS_DEFECTO = {
  latitud: -33.4489,
  longitud: -70.6693,
};

// Icono vectorial personalizado estilo Frutiger Metro (evita problemas de PNG en Vite)
const crearIconoPinMetro = () =>
  L.divIcon({
    className: 'mapa-pin-metro-wrapper',
    html: `<div class="mapa-pin-metro"><div class="mapa-pin-nucleo"></div></div>`,
    iconSize: [28, 28],
    iconAnchor: [14, 28],
    popupAnchor: [0, -28],
  });

export const MapaUbicacion = ({
  direccion = '',
  latitud = null,
  longitud = null,
  editable = false,
  alCambiarUbicacion,
}) => {
  const contenedorMapaRef = useRef(null);
  const instanciaMapaRef = useRef(null);
  const marcadorRef = useRef(null);

  const [consultaBusqueda, setConsultaBusqueda] = useState('');
  const [buscando, setBuscando] = useState(false);
  const [sugerencias, setSugerencias] = useState([]);
  const [mensajeMapa, setMensajeMapa] = useState(null);

  const tieneCoordenadas =
    latitud !== null &&
    latitud !== undefined &&
    latitud !== '' &&
    longitud !== null &&
    longitud !== undefined &&
    longitud !== '';

  // Geocodificacion inversa gratuita (Nominatim OpenStreetMap) al hacer clic o arrastrar el pin
  const obtenerDireccionDesdeCoordenadas = async (lat, lng) => {
    try {
      const respuesta = await fetch(
        `https://nominatim.openstreetmap.org/reverse?format=json&lat=${lat}&lon=${lng}&accept-language=es`
      );
      if (!respuesta.ok) return null;
      const datos = await respuesta.json();
      if (datos && datos.display_name) {
        return datos.display_name.substring(0, 250);
      }
    } catch (error) {
      console.error('Error en geocodificación inversa:', error);
    }
    return null;
  };

  // Actualizar posicion del marcador y notificar al formulario padre
  const fijarMarcador = async (lat, lng, direccionExplicita = null) => {
    const mapa = instanciaMapaRef.current;
    if (!mapa) return;

    const latRedondeada = Number(Number(lat).toFixed(6));
    const lngRedondeada = Number(Number(lng).toFixed(6));

    if (marcadorRef.current) {
      marcadorRef.current.setLatLng([latRedondeada, lngRedondeada]);
    } else {
      const nuevoMarcador = L.marker([latRedondeada, lngRedondeada], {
        icon: crearIconoPinMetro(),
        draggable: editable,
      }).addTo(mapa);

      if (editable) {
        nuevoMarcador.on('dragend', async (eventoArrastre) => {
          const posicion = eventoArrastre.target.getLatLng();
          const latFinal = Number(posicion.lat.toFixed(6));
          const lngFinal = Number(posicion.lng.toFixed(6));
          const direccionDetectada = await obtenerDireccionDesdeCoordenadas(latFinal, lngFinal);
          if (alCambiarUbicacion) {
            alCambiarUbicacion({
              latitud: latFinal,
              longitud: lngFinal,
              direccion: direccionDetectada || direccion,
            });
          }
        });
      }

      marcadorRef.current = nuevoMarcador;
    }

    mapa.setView([latRedondeada, lngRedondeada], 15, { animate: true });

    if (editable && alCambiarUbicacion) {
      let direccionFinal = direccionExplicita;
      if (direccionFinal === null) {
        direccionFinal = await obtenerDireccionDesdeCoordenadas(latRedondeada, lngRedondeada);
      }
      alCambiarUbicacion({
        latitud: latRedondeada,
        longitud: lngRedondeada,
        direccion: direccionFinal || direccion,
      });
    }
  };

  // Inicializar mapa Leaflet una sola vez
  useEffect(() => {
    if (!contenedorMapaRef.current || instanciaMapaRef.current) return;

    const latInicial = tieneCoordenadas ? Number(latitud) : COORDENADAS_DEFECTO.latitud;
    const lngInicial = tieneCoordenadas ? Number(longitud) : COORDENADAS_DEFECTO.longitud;
    const zoomInicial = tieneCoordenadas ? 15 : 12;

    const mapa = L.map(contenedorMapaRef.current, {
      center: [latInicial, lngInicial],
      zoom: zoomInicial,
      scrollWheelZoom: true,
    });

    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
      maxZoom: 19,
    }).addTo(mapa);

    instanciaMapaRef.current = mapa;

    if (tieneCoordenadas) {
      const marcadorInicial = L.marker([latInicial, lngInicial], {
        icon: crearIconoPinMetro(),
        draggable: editable,
      }).addTo(mapa);

      if (direccion && !editable) {
        marcadorInicial.bindPopup(direccion).openPopup();
      }

      if (editable) {
        marcadorInicial.on('dragend', async (eventoArrastre) => {
          const posicion = eventoArrastre.target.getLatLng();
          const latFinal = Number(posicion.lat.toFixed(6));
          const lngFinal = Number(posicion.lng.toFixed(6));
          const direccionDetectada = await obtenerDireccionDesdeCoordenadas(latFinal, lngFinal);
          if (alCambiarUbicacion) {
            alCambiarUbicacion({
              latitud: latFinal,
              longitud: lngFinal,
              direccion: direccionDetectada || direccion,
            });
          }
        });
      }

      marcadorRef.current = marcadorInicial;
    }

    if (editable) {
      mapa.on('click', (eventoClic) => {
        setMensajeMapa(null);
        fijarMarcador(eventoClic.latlng.lat, eventoClic.latlng.lng, null);
      });
    }

    // Asegurar recalculo de dimensiones tras render inicial
    setTimeout(() => {
      mapa.invalidateSize();
    }, 150);

    return () => {
      mapa.remove();
      instanciaMapaRef.current = null;
      marcadorRef.current = null;
    };
  }, []);

  // Sincronizar si las coordenadas cambian desde afuera (ej. carga en EditarEvento)
  useEffect(() => {
    const mapa = instanciaMapaRef.current;
    if (!mapa || !tieneCoordenadas) return;

    const latNum = Number(latitud);
    const lngNum = Number(longitud);

    if (marcadorRef.current) {
      const actual = marcadorRef.current.getLatLng();
      if (Math.abs(actual.lat - latNum) > 0.00001 || Math.abs(actual.lng - lngNum) > 0.00001) {
        marcadorRef.current.setLatLng([latNum, lngNum]);
        mapa.setView([latNum, lngNum], 15);
      }
    } else {
      const marcador = L.marker([latNum, lngNum], {
        icon: crearIconoPinMetro(),
        draggable: editable,
      }).addTo(mapa);
      if (direccion && !editable) {
        marcador.bindPopup(direccion);
      }
      marcadorRef.current = marcador;
      mapa.setView([latNum, lngNum], 15);
    }
  }, [latitud, longitud]);

  // Buscar direccion en Nominatim (OpenStreetMap)
  const manejarBuscarDireccion = async () => {
    const texto = (consultaBusqueda || direccion || '').trim();
    if (!texto) {
      setMensajeMapa('Escribe una dirección o lugar para buscar en el mapa.');
      return;
    }

    setBuscando(true);
    setMensajeMapa(null);
    setSugerencias([]);

    try {
      const respuesta = await fetch(
        `https://nominatim.openstreetmap.org/search?format=json&q=${encodeURIComponent(texto)}&limit=4&accept-language=es`
      );
      if (!respuesta.ok) {
        throw new Error('Error al consultar el servicio de mapas');
      }
      const resultados = await respuesta.json();

      if (!resultados || resultados.length === 0) {
        setMensajeMapa('No se encontraron resultados. Puedes hacer clic directamente en el mapa para fijar el pin.');
        return;
      }

      if (resultados.length === 1) {
        const unico = resultados[0];
        await fijarMarcador(unico.lat, unico.lon, unico.display_name.substring(0, 250));
      } else {
        setSugerencias(resultados);
      }
    } catch (error) {
      console.error('Error buscando dirección:', error);
      setMensajeMapa('No se pudo buscar la dirección en este momento. Puedes marcar el punto haciendo clic en el mapa.');
    } finally {
      setBuscando(false);
    }
  };

  const seleccionarSugerencia = async (item) => {
    setSugerencias([]);
    setConsultaBusqueda(item.display_name);
    await fijarMarcador(item.lat, item.lon, item.display_name.substring(0, 250));
  };

  const usarUbicacionActual = () => {
    if (!navigator.geolocation) {
      setMensajeMapa('Tu navegador no soporta geolocalización.');
      return;
    }
    setMensajeMapa('Obteniendo tu ubicación actual...');
    navigator.geolocation.getCurrentPosition(
      async (posicion) => {
        setMensajeMapa(null);
        await fijarMarcador(posicion.coords.latitude, posicion.coords.longitude, null);
      },
      () => {
        setMensajeMapa('No se pudo obtener tu ubicación. Revisa los permisos del navegador o marca el punto manualmente.');
      }
    );
  };

  const enlaceGoogleMaps = tieneCoordenadas
    ? `https://www.google.com/maps/search/?api=1&query=${latitud},${longitud}`
    : direccion
    ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(direccion)}`
    : null;

  return (
    <div className="mapa-ubicacion-modulo">
      {editable && (
        <div className="mapa-controles-busqueda">
          <div className="mapa-buscador-fila">
            <input
              type="text"
              value={consultaBusqueda}
              onChange={(e) => setConsultaBusqueda(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  manejarBuscarDireccion();
                }
              }}
              placeholder="Buscar lugar en el mapa (ej. Parque O'Higgins, Santiago)..."
              className="mapa-buscador-input"
            />
            <button
              type="button"
              onClick={manejarBuscarDireccion}
              disabled={buscando}
              className="btn-mapa-accion"
            >
              {buscando ? 'Buscando...' : 'Buscar'}
            </button>
            <button
              type="button"
              onClick={usarUbicacionActual}
              className="btn-mapa-secundario"
              title="Centrar en mi ubicación actual"
            >
              Mi ubicación
            </button>
          </div>

          <p className="mapa-ayuda-texto">
            Haz clic en cualquier punto del mapa (o arrastra el marcador) para fijar la ubicación exacta del evento.
          </p>

          {mensajeMapa && <div className="mapa-aviso">{mensajeMapa}</div>}

          {sugerencias.length > 0 && (
            <ul className="mapa-sugerencias-lista">
              {sugerencias.map((item) => (
                <li key={item.place_id}>
                  <button
                    type="button"
                    className="mapa-sugerencia-btn"
                    onClick={() => seleccionarSugerencia(item)}
                  >
                    {item.display_name}
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      <div
        ref={contenedorMapaRef}
        className={`mapa-leaflet-contenedor ${editable ? 'editable' : 'lectura'}`}
      />

      <div className="mapa-pie-info">
        <div className="mapa-coords-texto">
          {tieneCoordenadas ? (
            <span>
              Coordenadas: {Number(latitud).toFixed(5)}, {Number(longitud).toFixed(5)}
            </span>
          ) : (
            <span>Ubicación en mapa aún no marcada</span>
          )}
        </div>

        {enlaceGoogleMaps && (
          <a
            href={enlaceGoogleMaps}
            target="_blank"
            rel="noopener noreferrer"
            className="btn-abrir-google-maps"
          >
            Cómo llegar en Google Maps →
          </a>
        )}
      </div>
    </div>
  );
};

export default MapaUbicacion;
