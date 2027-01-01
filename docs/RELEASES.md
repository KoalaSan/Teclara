# Publicación y actualizaciones

**Canal estable:** `es.koalasan.teclara`, repositorio público `KoalaSan/Teclara`. Los APK debug (`es.koalasan.teclara.debug`) son instalaciones separadas y nunca alimentan el canal estable.

## Firma persistente, una clave por aplicación

La clave estable de Teclara debe mantenerse durante todas sus actualizaciones. No uses la clave de pruebas, la del proyecto original hcboard ni la de otra aplicación. El propietario conserva una copia protegida de la clave y su recuperación, fuera del repositorio. La clave no se genera en CI ni se incluye en el APK o el código fuente.

En los ajustes de GitHub, configura de manera segura estos secretos de **este repositorio** (no copiarlos en archivos, mensajes, terminales compartidos ni perfiles de shell):

| Secreto | Valor |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | Keystore de Teclara codificado de forma segura |
| `RELEASE_KEYSTORE_PASSWORD` | Contraseña del almacén |
| `RELEASE_KEY_ALIAS` | Alias de la clave estable |
| `RELEASE_KEY_PASSWORD` | Contraseña de la clave |
| Variable `RELEASE_SIGNER_SHA256` | SHA-256 del certificado de firma autorizado, público y no secreto |

No se imprime la clave ni ninguna contraseña. Se crea una copia temporal de la clave en el runner con permisos restrictivos, se firma únicamente la build estable y se elimina antes de subir artefactos.

## Flujo de entrega

1. Incrementa `versionCode` y `versionName` en `app/build.gradle.kts`.
2. Ejecuta las pruebas, lint y compilación. Haz las comprobaciones físicas de [DEVELOPMENT.md](DEVELOPMENT.md) con datos ficticios.
3. Revisa el commit exacto y crea la etiqueta `v<versionName>` sobre ese commit de `main`. Crear una etiqueta no publica nada.
4. Ejecuta manualmente **Signed GitHub release** indicando la etiqueta y el SHA completo del commit revisado. El campo `publish` es **false** por defecto: genera únicamente un artefacto firmado.
5. Tras verificar y aprobar la build, el propietario puede ejecutar el flujo con `publish=true`. Para mayor control, configura revisores requeridos en el entorno de GitHub `teclara-production` antes de usarlo. El flujo vuelve a verificar certificado, paquete, versión, digest y que la etiqueta no haya cambiado. Si hay una release estable previa, exige metadatos compatibles y un `versionCode` estrictamente superior. No sobrescribe una release existente.

No se publicarán versiones si faltan secretos de firma, el certificado no coincide, el tag no apunta al código revisado o las pruebas fallan. Nunca se cambia el certificado para resolver un error de instalación; se recupera la clave autorizada.

## Contrato de descarga

Cada release estable publica un APK, `update.json`, `SHA256SUMS.txt` y `source-commit.txt`. El manifiesto de actualización se genera desde el APK real: `packageName`, `versionCode`, `versionName`, `apkName`, `sha256`.

Desde Ajustes → Actualizaciones, la app solicita instalaciones de versiones nuevas del mismo paquete y certificado, verifica su SHA-256 y requiere confirmación del instalador Android. No incorpora tokens de GitHub y no instala versiones preliminares. La versión de prueba no actualiza la estable.

## Estado

Los artefactos debug de CI están verificados, pero una primera versión estable todavía requiere la configuración de firma persistente y una revisión física. Configuración de secretos y publicación quedan bajo control del propietario.

**Entornos de firma y publicación:** configurar los secretos de la clave únicamente en el entorno `teclara-signing`, limitado a `main`. Mantener `RELEASE_SIGNER_SHA256` como variable no secreta del repositorio para ambas fases. El trabajo de publicación se ejecuta en `teclara-production`, igualmente limitado a `main`. Ejecutar manualmente desde `main` indicando el tag/commit revisado.
