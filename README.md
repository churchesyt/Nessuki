# Nessuki

Cliente Android para organizar tu biblioteca y reproducir anime. Derivado de [AniZen 0.6.3](https://github.com/salmanbappi/AniZen/tree/9af2dd2ce), con cambios propios para el reproductor, las descargas y las búsquedas.

## Funciones de Nessuki

- Búsqueda por categorías que oculta pestañas sin resultados y recupera la selección al salir.
- Acceso al catálogo desde la fuente de cada serie.
- Reindexado de descargas desde el menú de Biblioteca y compatibilidad con 1DM y ADM.
- Búsqueda de subtítulos de AnimeTosho desde el reproductor.
- Actualizaciones de biblioteca que esperan a que las extensiones estén disponibles.

## Desarrollo

Requiere JDK 17, Android SDK 36 y el NDK solicitado por Gradle. En Windows usa PowerShell desde la raíz del repositorio.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest "-Pandroid.injected.build.abi=arm64-v8a"
```

La aplicación de desarrollo usa `app.nessuki.dev`. La de distribución usa `app.nessuki`. El historial público comienza con una copia limpia de la versión 0.6.3-5012.

## Firma y publicación

En **Settings → Secrets and variables → Actions**, crea los secretos de repositorio `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` y `SIGNING_KEY_PASSWORD`. Guarda tu archivo de firma y una copia de seguridad fuera del repositorio. Base64 no cifra su contenido.

En **Actions → Nessuki Release → Run workflow**, selecciona `main` y deja vacío `reuse_run`. El flujo compila, verifica la firma y publica los APK y sus sumas SHA-256 en [Releases](https://github.com/churchesyt/Nessuki/releases). Para publicar una compilación anterior que todavía tenga su artefacto disponible, introduce su ID de ejecución en `reuse_run`. La etiqueta utiliza la versión del APK y el número de compilación original.

Para firmar localmente se usa `app/nessuki.jks` y las tres variables de firma o un archivo local `signing.properties`.

## Integraciones opcionales

Google Drive requiere una configuración OAuth propia en `app/src/main/assets/client_secrets.json`. Para los demás servicios, configura las variables correspondientes en tu entorno o en el archivo personal de Gradle.

- `NESSUKI_KLIPY_API_KEY`
- `NESSUKI_COMMENTS_APP_AUTH_KEY`
- `NESSUKI_BANGUMI_CLIENT_SECRET`
- `NESSUKI_SHIKIMORI_CLIENT_SECRET`
- `NESSUKI_SIMKL_CLIENT_SECRET`
- `NESSUKI_TRAKT_CLIENT_SECRET`
- `NESSUKI_KITSU_CLIENT_SECRET`

Los valores incluidos en un APK son recuperables. Usa solo credenciales aptas para clientes Android y registra los identificadores OAuth y redirecciones propios de tu aplicación. Nunca incluyas claves privadas de servidor.

## Créditos y licencia

Basado en [AniZen de salmanbappi](https://github.com/salmanbappi/AniZen), [Anikku](https://github.com/komikku-app/anikku), [Aniyomi](https://github.com/aniyomiorg/aniyomi) y sus colaboradores. Incluye integraciones de [Anime4K](https://github.com/bloc97/Anime4K) y [mpvEx](https://github.com/marlboro-advance/mpvEx). Se conserva la [licencia Apache 2.0](LICENSE) y las atribuciones originales.
