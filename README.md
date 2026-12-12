# Nessuki

Cliente Android para organizar tu biblioteca y reproducir anime. Derivado de [AniZen 0.6.3](https://github.com/salmanbappi/AniZen/tree/9af2dd2ce), con cambios propios para el reproductor, las descargas y las b?squedas.

## Funciones de Nessuki

- B?squeda por categor?as que oculta pesta?as sin resultados y recupera la selecci?n al salir.
- Acceso al cat?logo desde la fuente de cada serie.
- Reindexado de descargas desde el men? de Biblioteca y compatibilidad con 1DM y ADM.
- B?squeda de subt?tulos de AnimeTosho desde el reproductor.
- Actualizaciones de biblioteca que esperan a que las extensiones est?n disponibles.

## Desarrollo

Requiere JDK 17, Android SDK 36 y el NDK solicitado por Gradle. En Windows usa PowerShell desde la ra?z del repositorio.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest "-Pandroid.injected.build.abi=arm64-v8a"
```

La aplicaci?n de desarrollo usa `app.nessuki.dev`. La de distribuci?n usa `app.nessuki`. El historial p?blico comienza con una copia limpia de la versi?n 0.6.3-5012.

## Firma y publicaci?n

En **Settings ? Secrets and variables ? Actions**, crea los secretos de repositorio `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` y `SIGNING_KEY_PASSWORD`. Guarda tu archivo de firma y una copia de seguridad fuera del repositorio. Base64 no cifra su contenido.

En **Actions ? Nessuki Release ? Run workflow**, selecciona `main`. El flujo genera APK firmados como artefactos de la ejecuci?n. La publicaci?n en GitHub Releases es independiente. Para firmar localmente se usa `app/nessuki.jks` y las tres variables de firma o un archivo local `signing.properties`.

## Integraciones opcionales

Google Drive requiere una configuraci?n OAuth propia en `app/src/main/assets/client_secrets.json`. Para los dem?s servicios, configura las variables correspondientes en tu entorno o en el archivo personal de Gradle.

- `NESSUKI_KLIPY_API_KEY`
- `NESSUKI_COMMENTS_APP_AUTH_KEY`
- `NESSUKI_BANGUMI_CLIENT_SECRET`
- `NESSUKI_SHIKIMORI_CLIENT_SECRET`
- `NESSUKI_SIMKL_CLIENT_SECRET`
- `NESSUKI_TRAKT_CLIENT_SECRET`
- `NESSUKI_KITSU_CLIENT_SECRET`

Los valores incluidos en un APK son recuperables. Usa solo credenciales aptas para clientes Android y registra los identificadores OAuth y redirecciones propios de tu aplicaci?n. Nunca incluyas claves privadas de servidor.

## Cr?ditos y licencia

Basado en [AniZen de salmanbappi](https://github.com/salmanbappi/AniZen), [Anikku](https://github.com/komikku-app/anikku), [Aniyomi](https://github.com/aniyomiorg/aniyomi) y sus colaboradores. Incluye integraciones de [Anime4K](https://github.com/bloc97/Anime4K) y [mpvEx](https://github.com/marlboro-advance/mpvEx). Se conserva la [licencia Apache 2.0](LICENSE) y las atribuciones originales.
