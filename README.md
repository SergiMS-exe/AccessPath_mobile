# AccessPath — Mobile

App movil para la plataforma AccessPath: busca y valora la accesibilidad de lugares publicos.

Desarrollada con **Kotlin Multiplatform** y **Compose Multiplatform**. Codigo compartido en Android e iOS.

## Stack

| Componente         | Tecnologia                              |
|--------------------|-----------------------------------------|
| Lenguaje           | Kotlin 2.1.0                            |
| UI                 | Compose Multiplatform 1.7.3             |
| HTTP               | Ktor 3.1.3                              |
| Serializacion      | kotlinx.serialization 1.7.3             |
| Persistencia local | multiplatform-settings 1.3.0            |
| Mapas (Android)    | MapLibre Android SDK 13.0.0             |
| Min Android SDK    | 24                                      |

## Estructura

```
composeApp/src/
  commonMain/         # Codigo compartido
    App.kt            # Navegacion (stack de pantallas)
    data/
      api/            # Cliente HTTP y endpoints
      auth/           # Estado de autenticacion y persistencia
    ui/
      auth/           # Pantalla de login y registro
      components/     # Componentes reutilizables (drawer, mapa, busqueda...)
      theme/          # AccessPathTheme con colores y modo oscuro
  androidMain/        # Implementaciones Android (mapa, ubicacion)
  iosMain/            # Implementaciones iOS
iosApp/               # Wrapper nativo iOS (SwiftUI)
```

## Configuracion

### Android

1. Abre el proyecto en Android Studio
2. Sincroniza Gradle
3. Define `API_BASE_URL` en `local.properties` (no se versiona). Para el
   emulador Android contra el backend local:
   ```
   API_BASE_URL=http://10.0.2.2:8080
   ```
   El mapa usa MapLibre con tiles publicos de OpenFreeMap: no necesita clave
   de API de Google Maps.
4. Opcional: define `BUY_ME_A_COFFEE_URL` como variable de entorno (o en
   `local.properties`) para la URL del boton «Apóyame». Si se deja vacia, el
   boton no se muestra.

### iOS

1. Abre `iosApp/iosApp.xcodeproj` en Xcode
2. Configura `TEAM_ID` en `iosApp/Configuration/Config.xcconfig`

## Auth

El flujo de autenticacion es transparente para el usuario:

- Login → guarda `token` (1h) + `refresh_token` (30 dias) en almacenamiento local
- Al relanzar la app → restaura sesion automaticamente desde almacenamiento
- Si el token expira → Ktor lo renueva en silencio con el refresh token
- Solo vuelve al login si han pasado mas de 30 dias sin abrir la app

## Compilar con make (Android + iOS)

El `flake.nix` incluye el mismo flujo que SplitApp: JDK 21 (para xcross),
Android SDK 35, xcross (Swift/LLVM/Darwin SDK) y `make`. En NixOS los targets
entran solos en el shell necesario (`NIX_AUTO=0` desactiva el salto).

```bash
make help          # todos los targets
make versions      # JDK, Gradle, Kotlin, AGP, Compose MP y SDK
make build         # APK debug (composeApp-debug.apk)
make build-release # APK release (firmada si hay firma configurada)
make test          # testDebugUnitTest
make emulator      # crea/arranca el AVD ap35
make run           # build + install + launch en el dispositivo/emulador
make ios-ipa       # IPA unsigned en Linux/NixOS con xcross
make ios-build     # build de simulador iOS en macOS con Xcode
make ios-sim       # abre el simulador/proyecto iOS en macOS
```

`local.properties` se crea con `make env` (o automáticamente al compilar) y
debe contener `API_BASE_URL`; es imprescindible también para compilar iOS.

### Firma de release

`make build-release` admite firma mediante variables de entorno
`SIGNING_STORE_FILE(_BASE64)`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` y
`SIGNING_KEY_PASSWORD`, mediante `composeApp/signing.properties` (ignorado por
git) o con las claves `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`,
`RELEASE_KEY_ALIAS` y `RELEASE_KEY_PASSWORD` de `local.properties`. Sin firma se
genera un APK release `-unsigned`.

### APK de release en GitHub Actions

`.github/workflows/release-apk.yml` compila la APK firmada en cada push a
`main`, que incluye fusionar una PR, y la publica en Releases. Se configura en
Settings > Secrets and variables > Actions:

- Variable `API_BASE_URL` (obligatoria): URL https del backend.
- Secretos `SIGNING_STORE_FILE_BASE64` (el keystore en base64),
  `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` y `SIGNING_KEY_PASSWORD`. Sin
  ellos el workflow falla: una APK sin firmar no se puede instalar.

### iOS en Linux/NixOS (xcross)

En macOS con Xcode se abre `iosApp/iosApp.xcodeproj` (o se usa `make ios-build`
/ `make ios-sim`). En Linux/NixOS se compila un `.ipa` **unsigned** con xcross
(no requiere cuenta de Apple; sí un `Xcode.xip`):

```bash
# El Xcode.xip se pasa como argumento o con XCODE_XIP=/ruta/Xcode.xip
make ios-ipa XCODE_XIP=/ruta/a/Xcode_27.1.xip

# Equivalente con nix run (acepta --debug o --configuration debug)
nix run .#ios-ipa -- /ruta/a/Xcode_27.1.xip
nix run .#ios-ipa -- --debug /ruta/a/Xcode_27.1.xip
```

El resultado queda en `build/xcross-ios/` (`AccessPath.ipa`). Los estados
mutables de xcross (Darwin SDK y Kotlin/Native) se guardan bajo `.cache/` del
repo. También hay shell solo iOS: `nix develop .#ios` (con
`xcross compose doctor/build`).

## Desarrollo

No se necesita compilar el backend para trabajar en la UI: hay datos mock en `data/MockPlaces.kt`.

Para pruebas end-to-end con el backend real ver [AccessPath_backend](../AccessPath_backend/README.md).

Ver `.claude/CLAUDE.md` para convenciones de trabajo y arquitectura detallada.

## Documentación

- [`../docs/REGLAS_UI.md`](../docs/REGLAS_UI.md) — reglas de UI compartidas
  entre web y móvil: tokens de color, contraste WCAG AA, componentes,
  animaciones, accesibilidad y modo demo.
- [`docs/ACCESSIBILITY_AUDIT.md`](docs/ACCESSIBILITY_AUDIT.md) — auditoría de
  accesibilidad y plan de remediación.
- [`../docs/AUDITORIA_ACCESIBILIDAD.md`](../docs/AUDITORIA_ACCESIBILIDAD.md) —
  revisión WCAG web + móvil del 2026-12-18.
- [`docs/TEST_PLAN.md`](docs/TEST_PLAN.md) — plan de pruebas y cobertura.
