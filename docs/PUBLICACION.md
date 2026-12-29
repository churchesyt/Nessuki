# Publicar una versión de Nessuki

En **Settings → Secrets and variables → Actions**, crea los secretos de repositorio `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` y `SIGNING_KEY_PASSWORD`. Guarda tu archivo de firma y una copia de seguridad fuera del repositorio. Base64 no cifra su contenido.

En **Actions → Nessuki Release → Run workflow**, selecciona `main` y deja vacío `reuse_run`. El flujo compila, verifica la firma y publica los APK y sus sumas SHA-256 en [Releases](https://github.com/churchesyt/Nessuki/releases). Para publicar una compilación anterior que todavía tenga su artefacto disponible, introduce su ID de ejecución en `reuse_run`. La etiqueta utiliza la versión del APK y el número de compilación original.

Para firmar localmente se usa `app/nessuki.jks` y las tres variables de firma o un archivo local `signing.properties`.
