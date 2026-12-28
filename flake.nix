{
  description = "AccessPath mobile: Kotlin Multiplatform / Android + iOS (SDK, emulador, Android Studio y xcross)";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
    flake-utils.url = "github:numtide/flake-utils";
    xcross.url = "github:arxdeus/xcross";

    # Optional, local-only Xcode input for `nix run .#ios-ipa`:
    #
    #   nix run .#ios-ipa --override-input xcode-xip file+file:///path/to/Xcode_27.xip
    #
    # The default is an empty directory; the script also accepts the archive
    # path directly or $XCODE_XIP, so no 2 GB copy into the store is required:
    #
    #   nix run .#ios-ipa -- /path/to/Xcode_27.xip
    xcode-xip = {
      url = "path:./nix/xcode-xip";
      flake = false;
    };
  };

  outputs = { self, nixpkgs, flake-utils, xcross, xcode-xip }:
    flake-utils.lib.eachSystem [ "x86_64-linux" "aarch64-linux" ] (system:
      let
        # The Google cmdline-tools ship under a non-free license, so the
        # Android SDK components need allowUnfree. Nothing else in the
        # shell is unfree.
        pkgs = import nixpkgs {
          inherit system;
          config = {
            # Several Google SDK components (cmdline-tools, platform-tools…)
            # ship under non-free licenses, and the download requires
            # accepting android-sdk-license. Both are handled here so
            # `nix develop` is fully unattended.
            allowUnfree = true;
            android_sdk.accept_license = true;
          };
        };

        # The Gradle daemon JVM is pinned by gradle/gradle-daemon-jvm.properties
        # to Azul Zulu 21, so the shell ships exactly that (the project itself
        # compiles to JVM 11 — see gradle/libs.versions.toml). xcross Compose
        # also needs a JDK 21+ matching the Kotlin/Native host arch.
        jdk = pkgs.zulu; # Azul Zulu 21

        # Android SDK matching the version catalog:
        #   compileSdk/targetSdk 35, build-tools 35.0.0 (AGP 8.8 default),
        #   plus the emulator and an x86_64 API 35 system image so
        #   `make emulator` works out of the box on Linux.
        androidComposition = pkgs.androidenv.composeAndroidPackages {
          cmdLineToolsVersion = "19.0";
          platformVersions = [ "35" ];
          buildToolsVersions = [ "35.0.0" ];
          includeSystemImages = true;
          systemImageTypes = [ "google_apis" ];
          abiVersions = [ "x86_64" ];
          includeEmulator = true;
        };
        androidSdk = androidComposition.androidsdk;

        isLinux = pkgs.stdenv.hostPlatform.isLinux;

        # xcross only publishes Linux x86_64/aarch64 host archives. The flake's
        # pinned xcross flake still references 2.1.3 in setup/nix/sources.nix,
        # so override the release archive to the current CLI. The Nix wrapper
        # and toolchain wiring stay the ones from the xcross flake.
        xcrossVersion = "2.3.2";
        xcrossHashes = {
          x86_64-linux = "sha256-0PIdAqEydfmTxJ39NK2wmA6+0cxgcZv0Y2PU9GiFFw8=";
          aarch64-linux = "sha256-jIAWWgYPK61O4Py9O75pkdkJ6W51L14Ncm5n9Ofj70U=";
        };
        xcrossArch = if pkgs.stdenv.hostPlatform.isAarch64 then "arm64" else "x64";

        # Compose Multiplatform does not use Flutter. mkXcrossShell requires a
        # `flutter` argument and puts it in the shell, so pass a tiny stub and
        # drop the Flutter paths from the generated config instead of pulling
        # the whole Flutter SDK into the closure.
        dummyFlutter = pkgs.runCommand "xcross-no-flutter" { } ''
          mkdir -p "$out/bin"
        '';

        xcrossScope = xcross.lib.scope pkgs;
        defaultXcodeXip = builtins.toString xcode-xip;

        # Kotlin/Native's downloaded Linux toolchain (LLVM/clang used during
        # host warm-up and bitcode generation) is an Ubuntu binary whose
        # interpreter is /lib64/ld-linux-*. On NixOS it runs through nix-ld;
        # pin the loader and runtime libraries to this nixpkgs instead of
        # trusting a possibly stale NIX_LD inherited from the login session.
        nixLdEnv = {
          NIX_LD = pkgs.stdenv.cc.bintools.dynamicLinker;
          NIX_LD_LIBRARY_PATH = pkgs.lib.makeLibraryPath [
            pkgs.stdenv.cc.cc.lib
            pkgs.zlib
            pkgs.openssl
            pkgs.libxml2
            pkgs.libedit
            pkgs.ncurses
            pkgs.sqlite
            pkgs.libffi
          ];
        };

        # Kotlin/Native's compiler JVM dlopen()s prebuilt Ubuntu .so files
        # (libcallbacks, libllvmstubs, ...), which need libstdc++, libgcc_s
        # and zlib on LD_LIBRARY_PATH. Keep this minimal: adding every nixLd
        # library here leaks glibc-2.44 builds into the older swiftc from
        # xcross's nixpkgs and breaks the Swift compile step.
        konanRuntimeLibs = pkgs.lib.makeLibraryPath [
          pkgs.stdenv.cc.cc.lib
          pkgs.zlib
        ];

        # dl.google.com has been returning 404/HTTP-1.1 failures from some
        # networks. Gradle reads this mirror before google(); settings.gradle.kts
        # only uses it when set, so builds outside the flake are unaffected.
        googleMavenMirror = "https://maven.aliyun.com/repository/google";
        gradleEnv = {
          ACCESSPATH_GOOGLE_MAVEN_MIRROR = googleMavenMirror;
        };


        # Latest xcross CLI wrapped for the Nix store using the flake's
        # Swift/LLVM/runtime package set.
        xcrossPackage = xcross.packages.${system}.xcross.overrideAttrs (old: {
          version = xcrossVersion;
          src = pkgs.fetchurl {
            url = "https://github.com/arxdeus/xcross/releases/download/v${xcrossVersion}/xcross-linux-${xcrossArch}.tar.gz";
            hash = xcrossHashes.${system};
          };
        });

        # Keep all mutable xcross state inside the checkout (already covered
        # by `.cache/` in .gitignore) so a fresh clone with an Xcode .xip can
        # build an IPA without any prior `xcross sdk install` / `compose setup`.
        # `$PWD` is expanded by xcross when it loads the config; run xcross
        # from the project root (the dev shell starts there).
        xcrossSettings = {
          roots = {
            darwinSdk = "$PWD/.cache/xcross/swift-sdks/xcross-darwin.artifactbundle";
            konanData = "$PWD/.cache/konan";
            flutterSdk = null;
          };
          tools.flutter = null;
          environment.FLUTTER_ROOT = null;
        };

        xcrossConfig = xcross.lib.mkXcrossConfig {
          inherit pkgs;
          xcross = xcrossPackage;
          flutter = dummyFlutter;
          jdk = jdk;
          settings = xcrossSettings;
          name = "accesspath-xcross-config.json";
        };

        mkXcrossShell = extra:
          xcross.lib.mkXcrossShell ({
            inherit pkgs;
            xcross = xcrossPackage;
            flutter = dummyFlutter;
            jdk = jdk;
            settings = xcrossSettings;
          } // extra);

        # Helpers para crear/lanzar el emulador y abrir Android Studio desde los
        # shells .#emulator y .#studio.
        androidHook = ''
          export ANDROID_HOME="${androidComposition.androidsdk}/libexec/android-sdk"
          export ANDROID_SDK_ROOT="$ANDROID_HOME"
          export ANDROID_USER_HOME="''${ANDROID_USER_HOME:-$HOME/.android}"
          export ANDROID_AVD_HOME="''${ANDROID_AVD_HOME:-$ANDROID_USER_HOME/avd}"
          mkdir -p "$ANDROID_USER_HOME" "$ANDROID_AVD_HOME"
          export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
          export QT_QPA_PLATFORM="''${QT_QPA_PLATFORM:-xcb}"
        '';

        androidHelpers = [
          (pkgs.writeShellScriptBin "ap-avd" ''
            set -euo pipefail
            name="''${1:-ap35}"
            if ! avdmanager list avd 2>/dev/null | grep -q "Name: $name"; then
              echo "Creando AVD '$name' (android-35 google_apis x86_64, Pixel 6)..."
              echo "no" | avdmanager create avd -n "$name" \
                -k "system-images;android-35;google_apis;x86_64" -d pixel_6
            fi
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

        androidPackages = [
          androidSdk
          pkgs.gnumake
          pkgs.git
        ] ++ pkgs.lib.optionals pkgs.stdenv.hostPlatform.isx86_64 [
          # The emulator is x86_64-only; on aarch64 Linux use a real
          # device (`make install`) instead.
          androidComposition.emulator
        ];


        # One-shot, unsigned IPA builder. It installs the Darwin SDK from the
        # supplied Xcode.xip if missing, installs/checks the Kotlin/Native
        # toolchain, builds the release IPA and prints its path. Works on a
        # machine that has never run xcross before.
        iosIpa = pkgs.writeShellApplication {
          name = "ios-ipa";
          runtimeInputs =
            [
              xcrossPackage
              jdk
              pkgs.gnumake
              pkgs.curl
              pkgs.diffutils
              pkgs.findutils
              pkgs.gnugrep
              pkgs.gnused
              pkgs.coreutils
              pkgs.python3
            ]
            ++ xcrossScope.runtimePackages;
          text = ''
            usage() {
              cat <<'EOF'
            Build an unsigned AccessPath IPA with xcross.

            Usage:
              nix run .#ios-ipa -- [options] <Xcode.xip>
              nix run .#ios-ipa -- --xcode-xip /path/to/Xcode.xip
              XCODE_XIP=/path/to/Xcode.xip nix run .#ios-ipa

            Options:
              --xcode-xip PATH       Xcode .xip to install the Darwin SDK from
              --project-dir DIR      Gradle project root (default: current dir)
              --configuration MODE   debug or release (default: release)
              --debug / --release    Shortcut for --configuration
              -v, --verbose          Verbose xcross output
              --bundle-id ID         Override CFBundleIdentifier
              --app-name NAME        Override the iOS product name
              --entry ENTRY          auto, swift or kotlin
              --ios-app-dir DIR      iOS app folder
              -h, --help             Show this help

            Any other arguments after `--` are passed to `xcross compose build`.
            The IPA is written to build/xcross-ios/<name>.ipa.
            EOF
            }

            xcode_xip="''${XCODE_XIP:-''${XCROSS_XCODE_XIP:-}}"
            project_dir=""
            configuration="release"
            build_args=()

            while [ "$#" -gt 0 ]; do
              case "$1" in
                --xcode-xip) xcode_xip="''${2:?--xcode-xip needs a path}"; shift 2 ;;
                --xcode-xip=*) xcode_xip="''${1#*=}"; shift ;;
                --project-dir) project_dir="''${2:?--project-dir needs a path}"; shift 2 ;;
                --project-dir=*) project_dir="''${1#*=}"; shift ;;
                --configuration) configuration="''${2:?--configuration needs a value}"; shift 2 ;;
                --configuration=*) configuration="''${1#*=}"; shift ;;
                --debug) configuration="debug"; shift ;;
                --release) configuration="release"; shift ;;
                -v|--verbose) build_args+=("$1"); shift ;;
                --bundle-id|--app-name|--entry|--ios-app-dir)
                  build_args+=("$1" "''${2:?$1 needs a value}"); shift 2 ;;
                --) shift; build_args+=("$@"); break ;;
                -h|--help) usage; exit 0 ;;
                -*) echo "ios-ipa: unknown option: $1" >&2; usage >&2; exit 2 ;;
                *)
                  if [ -z "$xcode_xip" ]; then
                    xcode_xip="$1"
                  else
                    build_args+=("$1")
                  fi
                  shift
                  ;;
              esac
            done

            if [ -z "$project_dir" ]; then
              if [ -f settings.gradle.kts ] || [ -f settings.gradle ]; then
                project_dir="$PWD"
              else
                echo "ios-ipa: run from the Gradle project root or pass --project-dir" >&2
                exit 1
              fi
            fi
            cd "$project_dir"

            # Default Xcode archive from the flake input (override with
            # --override-input xcode-xip ...). The default input is an empty
            # directory, so an unset input is simply ignored.
            default_xip="${defaultXcodeXip}"
            if [ -z "$xcode_xip" ] && [ -n "$default_xip" ]; then
              if [ -d "$default_xip" ]; then
                xcode_xip="$(find "$default_xip" -maxdepth 2 -type f -iname '*.xip' | sort | head -n 1 || true)"
              elif [ -f "$default_xip" ]; then
                xcode_xip="$default_xip"
              fi
            fi
            if [ -z "$xcode_xip" ]; then
              for candidate in "$HOME"/Downloads/Xcode*.xip; do
                [ -f "$candidate" ] && xcode_xip="$candidate"
              done
            fi
            sdk_bundle="$PWD/.cache/xcross/swift-sdks/xcross-darwin.artifactbundle"
            if [ -z "$xcode_xip" ] || [ ! -f "$xcode_xip" ]; then
              if [ ! -f "$sdk_bundle/info.json" ] || [ ! -f "$sdk_bundle/xcross-host-toolchain.json" ]; then
                echo "ios-ipa: no Xcode .xip found." >&2
                echo "Pass its path (positional or --xcode-xip), set XCODE_XIP, or use --override-input xcode-xip." >&2
                usage >&2
                exit 1
              fi
            fi

            export XCROSS_CONFIG="${xcrossConfig}"
            export SWIFT_EXEC="${xcrossScope.swiftCompiler}"
            export SWIFT_EXEC_MANIFEST="${xcrossScope.swiftCompiler}"
            export CC="${xcrossScope.swiftToolchain}/bin/clang"
            export CXX="${xcrossScope.swiftToolchain}/bin/clang++"
            export JAVA_HOME="${jdk.home}"
            export NIX_LD="${nixLdEnv.NIX_LD}"
            export NIX_LD_LIBRARY_PATH="${nixLdEnv.NIX_LD_LIBRARY_PATH}"
            # NIX_LD_LIBRARY_PATH only applies to exec'd binaries through
            # nix-ld; the Kotlin/Native compiler JVM dlopen()s its prebuilt
            # libraries, so their runtime deps must be on LD_LIBRARY_PATH.
            export LD_LIBRARY_PATH="${konanRuntimeLibs}''${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
            export ACCESSPATH_GOOGLE_MAVEN_MIRROR="${gradleEnv.ACCESSPATH_GOOGLE_MAVEN_MIRROR}"


            if [ ! -f "$sdk_bundle/info.json" ] || [ ! -f "$sdk_bundle/xcross-host-toolchain.json" ]; then
              echo "==> Installing Darwin SDK from $xcode_xip"
              xcross sdk install "$xcode_xip"
            else
              echo "==> Darwin SDK already installed at $sdk_bundle"
            fi

            echo "==> Checking Kotlin/Native toolchain"
            if ! xcross compose setup --check; then
              echo "==> Installing Kotlin/Native toolchain"
              xcross compose setup
            fi

            # xcross patches Kotlin/Native's HostManager to enable every Apple
            # target on Linux, but the Gradle klib compile runs before xcross's
            # own prepared konan.properties overrides exist. Teach the installed
            # Kotlin/Native distribution about the Apple target sysroot and
            # toolchain paths so PlatformManager can construct its
            # AppleConfigurablesImpl entries (otherwise Kotlin 2.1.x NPEs in
            # AppleConfigurablesImpl.<init>). xcross's own konanc overrides are
            # layered on top of this file.
            case "$(uname -m)" in
              x86_64) konan_host=linux_x64 ;;
              aarch64) konan_host=linux_arm64 ;;
              *) konan_host=linux_x64 ;;
            esac
            darwin_sdk_dir="$PWD/.cache/xcross/swift-sdks/xcross-darwin.artifactbundle"
            darwin_toolchain_dir="$darwin_sdk_dir/Developer/Toolchains/XcodeDefault.xctoolchain"
            apple_targets="macos_x64 macos_arm64 ios_arm64 ios_x64 ios_simulator_arm64 ios_arm32 tvos_arm64 tvos_x64 tvos_simulator_arm64 watchos_arm32 watchos_arm64 watchos_device_arm64 watchos_x64 watchos_simulator_arm64 watchos_x86"
            for props in "$PWD"/.cache/konan/kotlin-native-prebuilt-*/konan/konan.properties; do
              [ -f "$props" ] || continue
              for target in $apple_targets; do
                key="targetToolchain.$konan_host-$target"
                grep -q "^$key=" "$props" || printf '%s = %s\n' "$key" "$darwin_toolchain_dir" >> "$props"
                key="targetSysRoot.$target"
                grep -q "^$key=" "$props" || printf '%s = %s\n' "$key" "$darwin_sdk_dir" >> "$props"
              done
              key="additionalToolsDir.$konan_host"
              grep -q "^$key=" "$props" || printf '%s = %s\n' "$key" "$darwin_toolchain_dir" >> "$props"
            done
            # Kotlin/Native 2.1.x keeps trove4j.jar as a separate runtime
            # dependency (run_konan puts both JARs on the classpath), but
            # xcross invokes the compiler with `-cp kotlin-native-compiler-
            # embeddable.jar` alone. Fold trove4j into the compiler JAR so
            # that invocation works on older Kotlin releases.
            for lib in "$PWD"/.cache/konan/kotlin-native-prebuilt-*/konan/lib; do
              [ -f "$lib/trove4j.jar" ] || continue
              [ -f "$lib/kotlin-native-compiler-embeddable.jar" ] || continue
              python3 -c '
            import sys, zipfile
            jar, trove = sys.argv[1], sys.argv[2]
            with zipfile.ZipFile(jar) as z:
                existing = set(z.namelist())
            if "gnu/trove/TObjectHashingStrategy.class" in existing:
                sys.exit(0)
            with zipfile.ZipFile(trove) as tz, zipfile.ZipFile(jar, "a", compression=zipfile.ZIP_DEFLATED) as z:
                for info in tz.infolist():
                    if info.filename not in existing:
                        z.writestr(info.filename, tz.read(info))
            ' "$lib/kotlin-native-compiler-embeddable.jar" "$lib/trove4j.jar"
            done

            echo "==> Building unsigned $configuration IPA"
            xcross compose build --configuration "$configuration" --ipa "''${build_args[@]}"

            ipa="$(find "$PWD/build/xcross-ios" -maxdepth 1 -type f -name '*.ipa' | sort | head -n 1 || true)"
            if [ -n "$ipa" ]; then
              echo "==> Unsigned IPA: $ipa"
            fi
          '';
        };
      in
      if isLinux then {
        devShells.default = mkXcrossShell ({
          name = "accesspath-mobile";
          packages = androidPackages;
          ANDROID_HOME = "${androidSdk}/libexec/android-sdk";
          ANDROID_SDK_ROOT = "${androidSdk}/libexec/android-sdk";
          # Same TMPDIR convention as splitweb: keep /tmp clean and work
          # under immutable NixOS.
          shellHook = ''
            export TMPDIR="$PWD/.cache/tmp"
            mkdir -p "$TMPDIR"
            export LD_LIBRARY_PATH="${konanRuntimeLibs}''${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
          '';
        } // nixLdEnv // gradleEnv);

        # Lean iOS-only shell (no Android SDK/emulator); use this if you only
        # want to run `xcross compose doctor/build` interactively.
        devShells.ios = mkXcrossShell ({
          name = "accesspath-ios";
          packages = [
            pkgs.gnumake
            pkgs.git
          ];
          shellHook = ''
            export TMPDIR="$PWD/.cache/tmp"
            mkdir -p "$TMPDIR"
            export LD_LIBRARY_PATH="${konanRuntimeLibs}''${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
          '';
        } // nixLdEnv // gradleEnv);

        # Emulador por linea de comandos (sin IDE).
        devShells.emulator = pkgs.mkShell {
          name = "accesspath-emulator";
          packages = [
            pkgs.gnumake
            pkgs.git
            pkgs.curl
            pkgs.jq
            pkgs.unzip
            pkgs.scrcpy
            pkgs.jdk17
            androidComposition.androidsdk
          ] ++ androidHelpers;
          shellHook = ''
            ${androidHook}
            export JAVA_HOME="${pkgs.jdk17.home}"
            export TMPDIR="$PWD/.cache/tmp"
            mkdir -p "$TMPDIR"
            echo "accesspath-emulator: android-35 google_apis x86_64"
            echo "  ap-emulator            # crea el AVD ap35 si falta y arranca"
            echo "  ap-avd [nombre]        # solo crea el AVD"
          '';
        };

        # Android Studio + emulador.
        devShells.studio = pkgs.mkShell {
          name = "accesspath-studio";
          packages = [
            pkgs.gnumake
            pkgs.git
            pkgs.curl
            pkgs.jq
            pkgs.unzip
            pkgs.scrcpy
            pkgs.jdk17
            pkgs.android-studio
            androidComposition.androidsdk
          ] ++ androidHelpers;
          shellHook = ''
            ${androidHook}
            export JAVA_HOME="${pkgs.jdk17.home}"
            export TMPDIR="$PWD/.cache/tmp"
            mkdir -p "$TMPDIR"
            echo "accesspath-studio: Android Studio disponible"
            echo "  ap-studio              # abre Android Studio con la SDK del flake"
            echo "  ap-emulator            # crea el AVD ap35 si falta y arranca"
          '';
        };

        packages.ios-ipa = iosIpa;
        apps.ios-ipa = {
          type = "app";
          program = "${iosIpa}/bin/ios-ipa";
          meta.description = "Build an unsigned AccessPath iOS .ipa with xcross";
        };

      } else {
        devShells.default = pkgs.mkShell {
          name = "accesspath-mobile";
          packages = [ jdk androidSdk pkgs.gnumake pkgs.git ];
          ANDROID_HOME = "${androidSdk}/libexec/android-sdk";
          ANDROID_SDK_ROOT = "${androidSdk}/libexec/android-sdk";
          shellHook = ''
            export TMPDIR="$PWD/.cache/tmp"
            mkdir -p "$TMPDIR"
          '';
        };
      });
}
