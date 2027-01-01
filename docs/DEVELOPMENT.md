# Desarrollo de Teclara

## Estructura

| Directorio | Responsabilidad |
|---|---|
| `app/src/main/kotlin/net/matasar/keyboard/ime` | Servicio de entrada y controlador |
| `input`, `layout`, `nlp` | Entrada de texto, distribución y sugerencias locales |
| `settings`, `ui`, `onboarding` | Configuración, interfaz Compose y activación |
| `backup`, `macro`, `autofill` | Copias locales, macros y gestores de contraseñas |
| `app/src/main/kotlin/es/koalasan/suite/update` | Actualizaciones HTTPS de releases del propio repositorio |
| `app/src/main/kotlin/es/koalasan/suite/report` | Informes voluntarios con revisión previa desde Ajustes |
| `app/src/test`, `app/src/androidTest` | Pruebas unitarias e instrumentadas |
| `scripts` | Mantenimiento de diccionarios, pruebas de contrato y empaquetado |
| `.github/workflows` | Validación CI y publicación firmada manual |

El namespace original `net.matasar.keyboard` se conserva para mantener las clases del IME; el identificador de instalación es `es.koalasan.teclara` y el debug añade `.debug`.

## Compilar

Usa JDK 17, SDK 37.0 y el Gradle Wrapper fijado. No rebajes compileSdk para evitar errores de dependencias.

```bash
python3 scripts/check-suite.py
./gradlew :app:checkDependencyLicences :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon
```

Si tienes un emulador Android o dispositivo autorizado:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest
```

Activa y selecciona Teclara desde la pantalla de bienvenida o los ajustes del sistema. Con el teclado visible, comprueba cambio de idiomas, autocorrección, modo oscuro y claro, gestos, macros, rotación y campos de contraseña. El script `scripts/enable-ime.sh` automatiza la selección del IME debug; úsalo solo sobre un dispositivo de prueba.

## Privacidad de cambios

No llames al actualizador desde `KeyboardService`, el controlador de entrada, diccionarios, macros o gestor de contraseñas. Los informes voluntarios excluyen contenido personal y no se publican automáticamente. Las credenciales y los certificados de firma no deben guardarse en el repositorio. Revisa [PRIVACY.md](PRIVACY.md), [RELEASES.md](RELEASES.md) y las comprobaciones estáticas.

## Matrices de pruebas

Las matrices técnicas se conservan de la base original y siguen siendo referencias útiles para las pruebas físicas de esta adaptación:

- [Accesibilidad (TalkBack)](talkback-matrix.md)
- [Deslizamiento](glide-matrix.md)
- [Combinaciones de teclas](combo-matrix.md)
- [Autorrelleno](autofill-matrix.md)
- [Procedencia y reconstrucción de diccionarios](wordlists.md)

Las notas de implementación detalladas de la base están en [ENGINE_NOTES.md](ENGINE_NOTES.md). No las interpretes como evidencia de pruebas realizadas en Teclara.
