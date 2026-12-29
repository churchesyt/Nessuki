<p align="center">
  <img src="docs/nessuki.svg" width="136" height="136" alt="Logo de Nessuki">
</p>

<h1 align="center">Nessuki</h1>

<p align="center">
  Organiza tus series, reproduce tus propios vídeos y continúa en la TV desde tu Android.
</p>

<p align="center">
  <a href="https://github.com/churchesyt/Nessuki/releases/latest"><strong>Descargar el último APK</strong></a>
  · <a href="https://github.com/churchesyt/Nessuki/releases">Historial de versiones</a>
  · <a href="https://github.com/churchesyt/Nessuki/issues">Reportar un problema</a>
</p>

<p align="center">
  Android 8.0 o posterior · Basado en <a href="https://github.com/salmanbappi/AniZen">AniZen</a> · <a href="LICENSE">Apache 2.0</a>
</p>

Nessuki reúne en una biblioteca las series de tus fuentes y los vídeos que guardas en el dispositivo. Puedes crear una ficha antes de tener los capítulos, ver cuáles te faltan y añadirlos a medida que los consigues. El reproductor recuerda los subtítulos externos de cada episodio y permite controlar televisores compatibles desde el celular.

[Instalación](#instalación) · [Biblioteca](#biblioteca) · [Descargas](#descargas) · [Reproductor](#reproductor) · [Televisión](#televisión) · [Respaldos](#respaldos) · [Créditos](#créditos)

## Instalación

1. Abre [la última versión de Nessuki](https://github.com/churchesyt/Nessuki/releases/latest) y despliega **Assets**.
2. Descarga el APK **arm64-v8a** para la mayoría de los celulares actuales. Si desconoces la arquitectura de tu dispositivo, elige **universal**. También hay compilaciones para `armeabi-v7a`, `x86` y `x86_64`.
3. Abre el APK. Si Android lo solicita, autoriza la instalación desde el navegador o gestor de archivos que estés usando.
4. Al iniciar, elige la carpeta de almacenamiento. Puedes empezar con una entrada local o configurar tus fuentes desde **Explorar → Extensiones**.

Para actualizar, entra en **Acerca de → Check for new updates**. Si hay una versión compatible, Nessuki descarga el APK y Android te pide confirmar la instalación. En cada publicación encontrarás `SHA256SUMS.txt` para verificar los archivos.

## Biblioteca

| Quiero… | Cómo hacerlo |
|---|---|
| Encontrar una serie sin perder mis categorías | Busca desde la biblioteca. Se ocultan las pestañas sin coincidencias y al salir se recupera la selección anterior. |
| Ver qué puedo reproducir sin conexión | Activa **Downloaded** o el modo global de solo descargados. Las categorías vacías se ocultan mientras dure el filtro y conservan su orden. |
| Explorar el catálogo de una fuente | Toca el nombre de la fuente en la ficha de la serie. |
| Cambiar de fuente | En la búsqueda de migración puedes limitar los resultados a las extensiones fijadas. Mantén pulsada una serie para consultar su ficha o tócala una vez para elegirla. |
| Revisar actualizaciones fallidas | Abre **Library update errors**. Al actualizar una serie correctamente se retira su error anterior. |

### Crea una serie con tus propios archivos

En **Biblioteca → ⋮ → Create local entry**, añade título y portada. Puedes completar la ficha con autor, estudio, géneros, descripción, estado, títulos alternativos, formato, temporada, año y valoración.

Si indicas el total de episodios, puedes asignarles títulos y fechas de emisión. Los que aún no tienen vídeo aparecen como **Pending download**. Toca un episodio pendiente para importar un vídeo del dispositivo o pegar un enlace HTTPS directo. Si el enlace abre una página de un proveedor, descarga primero el archivo e impórtalo después. También puedes copiar los vídeos numerados en la carpeta `localanime` que indica la ficha y actualizarla.

Por ejemplo, para una serie de cuatro capítulos con dos vídeos disponibles, esta sería la estructura de la carpeta.

```text
localanime/
└── Mi serie/
    ├── 01.mp4
    └── 03.mkv
```

Los episodios 2 y 4 seguirán pendientes. Conserva la carpeta si cambias de dispositivo, ya que contiene tus archivos locales.

## Descargas

- **Descargador externo.** Puedes elegir 1DM, 1DM+ o ADM según las aplicaciones instaladas. Nessuki también puede entregar enlaces magnet de Torrentio a un gestor compatible. Los enlaces temporales que dependen del servidor de una extensión pueden requerir el descargador interno.
- **Archivos añadidos a mano.** En una serie de una fuente, abre el menú del episodio y elige **Create episode folder**. Copia allí el vídeo. Puedes eliminar una carpeta vacía desde **Delete**.
- **Reindexado.** Si copiaste o moviste archivos fuera de la app, pulsa **Biblioteca → ⋮ → Reindex downloads** para actualizar el índice.
- **Identificación de capítulos.** Nessuki distingue temporada y episodio en nombres como `T1 - Episodio 2`, `S01E02` y `1x02`. El borrado exige un nombre válido para ese capítulo. Una coincidencia aproximada por número no autoriza a eliminar un archivo.

## Reproductor

### Subtítulos, intros y controles

- Abre **Subtítulos** para importar un archivo o buscar en **AnimeTosho** y **Subtitle Cat**. La búsqueda de AnimeTosho tiene en cuenta la temporada y el episodio, incluidos los paquetes de varios capítulos.
- Las pistas externas se guardan por episodio. Para mantener los subtítulos visibles al estirar la imagen, activa **Keep subtitles on screen when zooming**. Algunos letreros con posición fija en formato ASS pueden quedar recortados.
- Los capítulos del vídeo llamados `Intro`, `Opening` u `OP` tienen prioridad. El salto termina al comenzar el capítulo siguiente. Si falta una intro válida, puedes usar **AniSkip** con la serie vinculada a MyAnimeList o AniList.
- Al abrir el menú de captura con una pulsación larga, el vídeo se pausa. En imagen en imagen, los saltos respetan el intervalo configurado para el doble toque. Al terminar un episodio, pulsa reproducir para verlo desde el principio.

### Escalado automático y fluidez

En **Filters → Upscaling** puedes elegir **Auto**, **Anime4K**, **FSR 1.0** o **CAS**. Auto compara la resolución del vídeo con el espacio que ocupa en la pantalla. Esta es la selección habitual al reproducir en un área de 1920 × 1080 con el renderizador estándar.

| Vídeo de origen | Selección automática |
|---|---|
| 360p–480p | Anime4K C · Balanced |
| 540p | Anime4K C · Fast |
| 720p | FSR 1.0 |
| 1080p | CAS, nitidez suave a tamaño nativo |
| Superior a 1080p | Reducción convencional |

La protección opcional reduce el procesamiento si se pierden fotogramas de forma sostenida. **Smooth Motion** usa la interpolación temporal de MPV para suavizar el movimiento. El reproductor puede suspenderla a velocidades altas o con vídeos exigentes.

Para comprobar qué está funcionando, abre **Default statistics page → Page 6 · Upscaling**. Verás el filtro elegido, la resolución de entrada y salida, los FPS del vídeo, la frecuencia de pantalla, el decodificador, los fotogramas perdidos y el estado de la interpolación.

## Televisión

Nessuki conserva **Google Cast** y añade **DLNA/UPnP AV** al selector del reproductor. La integración DLNA se probó con un Samsung Crystal UHD BU8200 con Tizen.

1. Conecta el celular y la TV a la misma red local de confianza.
2. Abre un vídeo y selecciona el SRT externo antes de transmitir si quieres enviarlo al televisor.
3. Pulsa **Cast** y elige el equipo identificado como **DLNA**. Si no aparece, usa **TV by IP** con la dirección local del televisor.
4. Usa el reproductor para pausar, avanzar, retroceder o ajustar el volumen. El progreso se guarda en el historial. Para finalizar, elige **Stop casting**.

La reproducción directa depende de los formatos y controles que acepte la TV. Para empezar, prueba un MP4 local con vídeo H.264 y audio AAC. También se admiten enlaces directos compatibles con peticiones de rango. Para HLS o DASH, utiliza una descarga local compatible.

Durante la sesión, el celular sirve el vídeo por HTTP local mediante una ruta temporal restringida a la IP del televisor. Mantén abierto el reproductor. Si Android ofrece duplicación de pantalla, **Screen Cast** abre el selector del sistema.

## Respaldos

La sincronización de Google Drive y la copia de seguridad tienen funciones distintas.

| Archivo | Para qué sirve |
|---|---|
| `.proto.gz` en el espacio privado de la aplicación | Mantiene los datos de sincronización entre instalaciones. |
| `Nessuki-backup.tachibk` en **Mi unidad** | Permite descargar y restaurar el último respaldo automático válido. Se actualiza la misma copia después de sincronizar. |

Activa los respaldos automáticos y revisa qué datos incluyes. Si todavía no hay un respaldo válido o falla la subida, se conserva la copia visible anterior. Guarda tus vídeos por separado.

> **Privacidad.** Si incluyes el seguimiento de series, el respaldo automático puede contener tokens y credenciales de tus trackers. Mantén el archivo privado y evita adjuntarlo a reportes de errores.

## Desarrollo

La versión oficial usa `app.nessuki` y la de pruebas `app.nessuki.dev`. Pueden instalarse juntas y mantienen datos internos independientes.

- [Compilación local, pruebas y notas de integración](NESSUKI.md)
- [Firma y publicación de APK](docs/PUBLICACION.md)
- [Código fuente y cambios recientes](https://github.com/churchesyt/Nessuki/commits/main/)

Para [reportar un problema](https://github.com/churchesyt/Nessuki/issues), incluye la versión de Nessuki, el modelo del dispositivo, la versión de Android y los pasos para reproducirlo. Oculta cookies, tokens y enlaces privados.

## Créditos

Nessuki es un fork mantenido por [churchesyt](https://github.com/churchesyt) a partir de [AniZen](https://github.com/salmanbappi/AniZen), de [salmanbappi](https://github.com/salmanbappi). Agradecemos el trabajo de sus colaboradores y de los proyectos que hicieron posible esta base.

| Área | Proyectos y colaboradores |
|---|---|
| Cliente Android y biblioteca | [Anikku](https://github.com/komikku-app/anikku), [Aniyomi](https://github.com/aniyomiorg/aniyomi), [Komikku](https://github.com/komikku-app/komikku), [Mihon](https://github.com/mihonapp/mihon) y [Tachiyomi](https://github.com/tachiyomiorg) |
| Reproducción e interfaz | [mpv](https://github.com/mpv-player/mpv), [FFmpeg](https://ffmpeg.org/), [mpvKt](https://github.com/abdallahmehiz/mpvKt) y [mpvEx](https://github.com/marlboro-advance/mpvEx) |
| Imagen y escalado | [Anime4K](https://github.com/bloc97/Anime4K) de bloc97, [FidelityFX CAS](https://github.com/GPUOpen-Effects/FidelityFX-CAS) de AMD y [adaptación de FSR 1.0 para MPV](https://github.com/navik677/mpv-upscaler) |
| Subtítulos e intros | [AnimeTosho](https://animetosho.net/), [Subtitle Cat](https://www.subtitlecat.com/) y [AniSkip](https://github.com/aniskip/aniskip-extension) |

Nessuki se distribuye bajo la [licencia Apache 2.0](LICENSE). Las bibliotecas y los shaders de terceros conservan sus respectivas licencias y atribuciones.
