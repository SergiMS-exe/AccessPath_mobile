{
  description = "AccessPath mobile: Kotlin Multiplatform / Android (SDK + emulador + Android Studio)";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
    flake-utils.url = "github:numtide/flake-utils";
  };

  outputs =
    {
      self,
      nixpkgs,
      flake-utils,
    }:
    flake-utils.lib.eachDefaultSystem (
      system:
      let
        pkgs = import nixpkgs {
          inherit system;
          config = {
            # La SDK de Android exige aceptar la licencia a nivel de Nix y sus
            # cmdline-tools / android-studio estan marcadas como unfree.
            android_sdk.accept_license = true;
            allowUnfree = true;
          };
        };

        # Base comun a los tres shells.
        common = with pkgs; [
          git
          curl
          jq
          unzip
          gnumake
        ];

        androidLicenses = [
          "android-sdk-license"
          "android-sdk-preview-license"
          "android-googletv-license"
          "android-sdk-arm-dbt-license"
        ];

        androidCommon = {
          platformVersions = [ "35" ];
          buildToolsVersions = [ "35.0.0" ];
          includeNDK = false;
          includeCmake = false;
          includeSources = false;
          extraLicenses = androidLicenses;
        };

        # SDK de compilacion: platform-tools (adb), build-tools 35, platform 35
        # y cmdline-tools (sdkmanager/avdmanager). Sin emulador ni imagenes.
        androidBase = pkgs.androidenv.composeAndroidPackages (
          androidCommon
          // {
            includeEmulator = false;
            includeSystemImages = false;
          }
        );

        # SDK con emulador + imagen del sistema. Pesa varios GB, por eso vive
        # en los shells `emulator` y `studio`, no en el `default`.
        androidFull = pkgs.androidenv.composeAndroidPackages (
          androidCommon
          // {
            includeEmulator = true;
            includeSystemImages = true;
            systemImageTypes = [ "google_apis" ];
            abiVersions = [ "x86_64" ];
          }
        );

        androidSdkPath = sdk: "${sdk.androidsdk}/libexec/android-sdk";

        # AVDs y preferencias van a $HOME, nunca al store de Nix
        # (que es de solo lectura).
        androidHook = sdk: ''
          export ANDROID_HOME="${androidSdkPath sdk}"
          export ANDROID_SDK_ROOT="$ANDROID_HOME"
          export ANDROID_USER_HOME="''${ANDROID_USER_HOME:-$HOME/.android}"
          export ANDROID_AVD_HOME="''${ANDROID_AVD_HOME:-$ANDROID_USER_HOME/avd}"
          mkdir -p "$ANDROID_USER_HOME" "$ANDROID_AVD_HOME"
          export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"

          # El emulador usa Qt: en Wayland funciona por XWayland.
          export QT_QPA_PLATFORM="''${QT_QPA_PLATFORM:-xcb}"
        '';

        # AVD + emulador + Android Studio, como comandos reales en PATH para
        # que funcionen tambien con direnv/zsh (no solo en `nix develop`).
        androidHelpers = [
          (pkgs.writeShellScriptBin "ap-avd" ''
            set -euo pipefail
            name="''${1:-ap35}"
            if ! avdmanager list avd 2>/dev/null | grep -q "Name: $name"; then
              echo "Creando AVD '$name' (android-35 google_apis x86_64, Pixel 6)..."
              echo "no" | avdmanager create avd -n "$name" \
                -k "system-images;android-35;google_apis;x86_64" -d pixel_6
            fi
            # El perfil pixel_6 trae hw.keyboard=no; activar el teclado del host.
            sed -i 's/^hw\.keyboard=.*/hw.keyboard=yes/' "$ANDROID_AVD_HOME/$name.avd/config.ini"
            echo "AVD listo: $name"
          '')
          (pkgs.writeShellScriptBin "ap-emulator" ''
            set -euo pipefail
            name="''${1:-ap35}"
            if [ "$#" -gt 0 ]; then shift; fi
            ap-avd "$name" >/dev/null
            exec emulator -avd "$name" -gpu "''${AP_EMULATOR_GPU:-host}" "$@"
          '')
          (pkgs.writeShellScriptBin "ap-studio" ''
            set -euo pipefail
            if ! command -v android-studio >/dev/null 2>&1; then
              echo "android-studio no esta en este shell; usa: nix develop .#studio"
              exit 1
            fi
            exec android-studio "$@"
          '')
        ];

        tmpHook = ''
          export TMPDIR="$PWD/.cache/tmp"
          mkdir -p "$TMPDIR"
        '';

        mkShell =
          name: packages: hook:
          pkgs.mkShell {
            inherit name packages;
            shellHook = tmpHook + hook;
          };
      in
      {
        devShells = {
          # Compilar/instalar APK y conectar un movil por adb.
          default =
            mkShell "accesspath-mobile"
              (
                common
                ++ [
                  pkgs.jdk17
                  pkgs.gradle
                  pkgs.scrcpy
                  androidBase.androidsdk
                ]
              )
              ''
                ${androidHook androidBase}
                export JAVA_HOME="${pkgs.jdk17.home}"

                echo "accesspath-mobile: JDK $(java -version 2>&1 | head -1)"
                echo "  local.properties: MAPS_API_KEY=... y API_BASE_URL=..."
                echo "  ./gradlew :composeApp:assembleDebug"
                echo "  adb install -r composeApp/build/outputs/apk/debug/composeApp-debug.apk"
                echo "  sin cable: adb pair IP:PUERTO && adb connect IP:PUERTO"
                echo "  IDE + emulador: nix develop .#studio"
              '';

          # Emulador por linea de comandos (sin IDE).
          emulator =
            mkShell "accesspath-emulator"
              (
                common
                ++ androidHelpers
                ++ [
                  pkgs.jdk17
                  pkgs.scrcpy
                  androidFull.androidsdk
                ]
              )
              ''
                ${androidHook androidFull}
                export JAVA_HOME="${pkgs.jdk17.home}"

                echo "accesspath-emulator: android-35 google_apis x86_64"
                echo "  ap-emulator            # crea el AVD ap35 si falta y arranca"
                echo "  ap-avd [nombre]        # solo crea el AVD"
                echo "  adb devices            # comprueba que ha arrancado"
                echo "  /dev/kvm debe existir y ser accesible"
              '';

          # Android Studio + emulador: experiencia tipo IDE de escritorio.
          studio =
            mkShell "accesspath-studio"
              (
                common
                ++ androidHelpers
                ++ [
                  pkgs.jdk17
                  pkgs.gradle
                  pkgs.scrcpy
                  pkgs.android-studio
                  androidFull.androidsdk
                ]
              )
              ''
                ${androidHook androidFull}
                export JAVA_HOME="${pkgs.jdk17.home}"

                echo "accesspath-studio: Android Studio disponible"
                echo "  ap-studio              # abre Android Studio con la SDK del flake"
                echo "  ap-emulator            # crea el AVD ap35 si falta y arranca"
                echo "  la SDK de Nix es de solo lectura; componentes nuevos, anadelos al flake"
              '';
        };

        formatter = pkgs.nixfmt;
      }
    );
}
