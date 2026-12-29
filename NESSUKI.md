# Nessuki

Fork local de [AniZen](https://github.com/salmanbappi/AniZen) basado en 9af2dd2ce. Se mantiene el historial, las licencias y las atribuciones del proyecto original. El remoto upstream apunta a AniZen. No se publica desde este espacio de trabajo.

## Primera compilación ARM64

- Identidad Android independiente app.nessuki.dev en depuración. El icono adaptativo y la pantalla inicial usan una N propia. La app considera las versiones de AniZen como distribuciones de terceros.
- La ficha muestra el nombre de la fuente, también en vista amplia. Se conservan las fuentes fusionadas.
- En los ajustes de descargas externas se puede seleccionar 1DM o ADM. Automático prioriza 1DM+. La entrega comprueba actividades exportadas compatibles con vídeo, enlace o texto. Si no hay un destino compatible, o si la fuente necesita el servidor temporal del reproductor, se usa el motor interno. El envío a otra app no confirma que esta haya terminado la descarga.
- En el reproductor abre Subtítulos y luego Buscar subtítulos en AnimeTosho. Solo al abrir esa opción se envía el título a animetosho.net. Se puede editar la búsqueda. Elige la publicación y, si contiene una temporada, el archivo del episodio. Selecciona una pista de texto para cargarla en MPV. Los nombres de episodios y los idiomas se priorizan por coincidencias, con selección manual para evitar errores entre temporadas. Los tiempos dependen del montaje de la publicación.
- Se aceptan ASS, SRT y VTT, incluidos adjuntos XZ. La descarga usa HTTPS, restringe los servidores de redirección, limita el tamaño y guarda la pista en caché privada. No extrae paquetes completos ni instala fuentes tipográficas.

## Escalado en el reproductor

En Filters → Upscaling, activa el interruptor y elige Auto, Anime4K, FSR 1.0 o CAS. La opción manual de Anime4K conserva el perfil y la calidad anteriores. CAS aplica nitidez suave sin ampliar. FSR se usa al ampliar en ambos ejes.

Auto considera el lado corto del vídeo y el área de salida de MPV. Para ampliaciones superiores al 20 % usa Anime4K C Balanced hasta 480p y C Fast hasta 540p. Las demás ampliaciones de más del 5 % usan FSR. Cerca del tamaño nativo aplica CAS. Al reducir o por encima de 1080p usa el escalado normal. Con gpu-next evita Anime4K. La protección opcional baja un nivel tras tres intervalos consecutivos de dos segundos con al menos tres fotogramas perdidos por intervalo. Se reinicia al cambiar de vídeo o de dimensiones.

Los shaders conservan sus licencias MIT. [FSR 1.0 para MPV](https://github.com/navik677/mpv-upscaler/blob/master/shaders/FSR.glsl) usa RCAS suavizado y [CAS de AMD](https://github.com/GPUOpen-Effects/FidelityFX-CAS/blob/master/ffx-cas/ffx_cas.h) está adaptado a la variante sin escalado.

## Samsung y DLNA

En el reproductor abre Cast y elige el dispositivo identificado con DLNA. Si el router filtra SSDP, usa TV by IP con la IPv4 privada del televisor en la misma subred. Google Cast sigue disponible. Screen Cast abre el selector de Android cuando el sistema lo ofrece.

El reproductor envía al televisor el vídeo seleccionado y ofrece el SRT externo seleccionado al conectar. Para probar usa un MP4 local H.264/AAC. También se admiten enlaces HTTP directos con soporte de rangos sin redirecciones. La reproducción depende del contenedor, del códec y de las funciones del televisor. Los manifiestos adaptativos y las pistas incrustadas no se convierten. Los controles de pausa y salto usan AVTransport. El volumen usa RenderingControl. El progreso confirmado se guarda mediante el historial habitual. Para desconectar elige Stop casting. Cambiar de archivo o cerrar el reproductor termina la sesión.

El servidor escucha en la interfaz local, genera rutas aleatorias por sesión y solo acepta la IP del dispositivo elegido. DLNA funciona sobre HTTP sin cifrar. Úsalo en una red privada de confianza. Para comprobar la descripción y el estado sin reproducir contenido, define NESSUKI_RENDERER_IP en el entorno y ejecuta DlnaProtocolTest. La prueba de red se omite sin esa variable.

## Compilación local

Usa JDK 17 y Android SDK 36. Desde PowerShell en la raíz del proyecto ejecuta lo siguiente.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:NESSUKI_LIVE = "1"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest "-Pandroid.injected.build.abi=arm64-v8a" --max-workers=3
```

Sin NESSUKI_LIVE la prueba que consulta el catálogo público se omite. Con ella activa se prueba una pista de Frieren de la publicación 687355. La prueba depende de su disponibilidad. El APK se genera en app/build/intermediates/apk/debug/.

El chequeo global Spotless detecta problemas pendientes de formato en el código base. Se actualizó ktlint para que entienda los parámetros de contexto de Kotlin. La tarea raíz detekt informa NO-SOURCE. Las pruebas de comentarios ahora esperan el resultado de la subida simulada en lugar de asumir que el reloj virtual cubre el trabajo de IO.

Queda pendiente comprobar con un episodio en el teléfono el ajuste de tiempos, la visualización de la fuente y la entrega efectiva de una descarga a 1DM+.

Verificación de la versión 0.6.3-5003 en el Infinix. Se comprobaron la firma de desarrollo, la instalación independiente de AniZen, una actividad de inicio y la ABI arm64-v8a. Se ejecutaron 75 pruebas de la app con la consulta en vivo habilitada, sin fallos ni omisiones.

## Integración de AniZen v1.2.1

La base de contenido anterior fue v1.1.7 (1fccdc5dc), integrada en d457e53b2. Para la siguiente actualización se debe comparar con v1.2.1 (cab18fdbb). El historial de Nessuki registra integraciones de contenido y no comparte una rama de Git con AniZen.

Se omiten la activación de Firebase (2fc9caedc016d90c4816933c81b6453aaac1db12), el ajuste de telemetría (a79c2334d y cd7335ede) y la automatización de publicación propia de AniZen. No se configura Google Services, Analytics ni Crashlytics. Google Cast conserva únicamente sus tres dependencias transitivas de serialización firebase-encoders, firebase-encoders-json y firebase-encoders-proto.

La migración 150 reemplaza libraryView y agrupa las categorías por serie. La migración 149 conserva los campos memo. La preferencia concurrent_downloads_per_source es nueva y pref_audio_config conserva sus claves con la corrección de Auto y AutoSafe.
