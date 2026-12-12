# Nessuki

Fork local de [AniZen](https://github.com/salmanbappi/AniZen) basado en 9af2dd2ce. Se mantiene el historial, las licencias y las atribuciones del proyecto original. El remoto upstream apunta a AniZen. No se publica desde este espacio de trabajo.

## Primera compilaci?n ARM64

- Identidad Android independiente app.nessuki.dev en depuraci?n. El icono adaptativo y la pantalla inicial usan una N propia. La app considera las versiones de AniZen como distribuciones de terceros.
- La ficha muestra el nombre de la fuente, tambi?n en vista amplia. Se conservan las fuentes fusionadas.
- En los ajustes de descargas externas se puede seleccionar 1DM o ADM. Autom?tico prioriza 1DM+. La entrega comprueba actividades exportadas compatibles con v?deo, enlace o texto. Si no hay un destino compatible, o si la fuente necesita el servidor temporal del reproductor, se usa el motor interno. El env?o a otra app no confirma que esta haya terminado la descarga.
- En el reproductor abre Subt?tulos y luego Buscar subt?tulos en AnimeTosho. Solo al abrir esa opci?n se env?a el t?tulo a animetosho.net. Se puede editar la b?squeda. Elige la publicaci?n y, si contiene una temporada, el archivo del episodio. Selecciona una pista de texto para cargarla en MPV. Los nombres de episodios y los idiomas se priorizan por coincidencias, con selecci?n manual para evitar errores entre temporadas. Los tiempos dependen del montaje de la publicaci?n.
- Se aceptan ASS, SRT y VTT, incluidos adjuntos XZ. La descarga usa HTTPS, restringe los servidores de redirecci?n, limita el tama?o y guarda la pista en cach? privada. No extrae paquetes completos ni instala fuentes tipogr?ficas.

## Compilaci?n local

Usa JDK 17 y Android SDK 36. Desde PowerShell en la ra?z del proyecto ejecuta lo siguiente.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:NESSUKI_LIVE = "1"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest "-Pandroid.injected.build.abi=arm64-v8a" --max-workers=3
```

Sin NESSUKI_LIVE la prueba que consulta el cat?logo p?blico se omite. Con ella activa se prueba una pista de Frieren de la publicaci?n 687355. La prueba depende de su disponibilidad. El APK se genera en app/build/intermediates/apk/debug/.

El chequeo global Spotless detecta problemas pendientes de formato en el c?digo base. Se actualiz? ktlint para que entienda los par?metros de contexto de Kotlin. La tarea ra?z detekt informa NO-SOURCE. Las pruebas de comentarios ahora esperan el resultado de la subida simulada en lugar de asumir que el reloj virtual cubre el trabajo de IO.

Queda pendiente comprobar con un episodio en el tel?fono el ajuste de tiempos, la visualizaci?n de la fuente y la entrega efectiva de una descarga a 1DM+.

Verificaci?n de la versi?n 0.6.3-5003 en el Infinix. Se comprobaron la firma de desarrollo, la instalaci?n independiente de AniZen, una actividad de inicio y la ABI arm64-v8a. Se ejecutaron 75 pruebas de la app con la consulta en vivo habilitada, sin fallos ni omisiones.
