<div align="center">
  <img src="docs/assets/logo.svg" width="100" height="100" alt="Logotipo de Teclara">
  <h1>Teclara</h1>
  <p><strong>Teclado Android personalizable, con escritura local y herramientas para usuarios avanzados.</strong></p>
  <a href="https://github.com/KoalaSan/Teclara/actions/workflows/build.yml"><img src="https://github.com/KoalaSan/Teclara/actions/workflows/build.yml/badge.svg?branch=main" alt="Compilación"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/licencia-Apache--2.0-green" alt="Licencia Apache 2.0"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/escritura-local-7950C4" alt="Escritura local">
</div>

## Qué ofrece

- **Escritura diaria:** sugerencias, autocorrección, deslizamiento, acentos y 21 idiomas con diccionarios incluidos, entre ellos español.
- **Material 3:** identidad verde y morada, temas claro, oscuro y AMOLED; colores del teléfono opcionales. Controles de altura, ancho, posición, vibración y barra de herramientas.
- **Productividad:** macros configurables, modificadores Ctrl/Alt/Shift/Fn/Meta, portapapeles de Android, fila numérica, escritura de voz mediante el teclado de voz elegido por el usuario y soporte para gestores de contraseñas.
- **Teléfonos, tablets y plegables:** distribución adaptable y dividida en pantallas anchas.
- **Accesibilidad y control:** TalkBack, palabras personalizadas, exportación e importación local y encriptación de secretos de macros.

## Estado del proyecto

| Canal | Paquete | Estado |
|---|---|---|
| Desarrollo | `es.koalasan.teclara.debug` | Validación de CI, solo pruebas |
| Estable | `es.koalasan.teclara` | Pendiente de firma persistente autorizada y prueba física |

La [validación de prueba 53130700513](https://github.com/KoalaSan/Teclara/actions/runs/53130700513) superó 716 pruebas unitarias, compiló el APK debug y verificó su paquete y certificado. No equivale a una release estable ni a haber probado el teclado en un teléfono. Publicaremos capturas propias cuando se haya validado la interfaz real.

## Instalación y actualizaciones

1. Si existe una versión estable firmada, descárgala de [GitHub Releases](https://github.com/KoalaSan/Teclara/releases).
2. Instálala y abre Teclara. Actívala en los ajustes de entrada de Android y elígela como teclado.
3. En **Ajustes → Actualizaciones**, consulta nuevas versiones sin abrir GitHub. El actualizador comprueba nombre de paquete, versión, certificado y SHA-256 antes de solicitar la autorización de instalación de Android.

El APK debug es una instalación independiente y no se actualiza al paquete estable. No desinstales hcboard ni otra aplicación para migrar a Teclara; las copias manuales mantienen el formato original.

## Privacidad e informes

La escritura, los diccionarios, las sugerencias y las macros se procesan en el dispositivo. Las actualizaciones de APK consultan exclusivamente GitHub desde Ajustes; no se llama al actualizador desde el servicio de teclado. El traductor opcional tiene conexión independiente para descargar los modelos de idioma. No requiere cuenta ni analítica propia. El traductor opcional ML Kit procesa el texto localmente y descarga modelos por Wi-Fi; Google puede recibir métricas técnicas. El historial de portapapeles es opcional, cifrado y local, con 30 entradas y caducidad de 24 horas.

Desde **Ajustes → Acerca de → Reportar un problema** puedes preparar y revisar un informe voluntario. Los resúmenes técnicos locales son opcionales; no se incluyen texto escrito, contraseñas, contenidos del portapapeles ni mensajes de excepciones. El usuario decide si abre y publica un informe de GitHub, que puede ser público. Nada se envía automáticamente.

Consulta la [política de privacidad](docs/PRIVACY.md) y cómo [reportar una vulnerabilidad](SECURITY.md).

## Desarrollo

Requisitos: JDK 17, Android SDK 37.0 y Gradle Wrapper del proyecto.

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
python3 scripts/check-suite.py
```

- [Guía de desarrollo](docs/DEVELOPMENT.md): estructura y notas técnicas.
- [Contribuir](CONTRIBUTING.md): comprobaciones, pruebas y revisión.
- [Diccionarios](docs/wordlists.md) y [matrices de pruebas](docs/DEVELOPMENT.md#matrices-de-pruebas).
- [Publicación y firma](docs/RELEASES.md): claves persistentes por app y actualizaciones verificables.
- [Historial de cambios](CHANGELOG.md).

Los APK de prueba y sus informes se conservan como artefactos de CI, no en el árbol Git.

## Licencia y procedencia

Teclara es una adaptación independiente de [hcboard](https://github.com/matasarei/hcboard), a partir del commit [8f545b8](https://github.com/matasarei/hcboard/commit/8f545b8ddedbfe4f2907fb5e4f6704ad18579c36), mantenido por Yevhen Matasar. Se conserva el historial, la licencia [Apache-2.0](LICENSE), el [NOTICE](NOTICE), los avisos del clasificador de FlorisBoard y las atribuciones de los diccionarios AOSP y del vocabulario ucraniano CC BY 4.0. También están disponibles dentro de la aplicación en las licencias de código abierto.

No es una distribución oficial de hcboard y no comparte identidad de paquete, certificado ni canal de actualizaciones con el original.
