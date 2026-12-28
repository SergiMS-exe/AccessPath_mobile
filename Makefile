# AccessPath mobile — Kotlin Multiplatform (Android + iOS).
#
# En NixOS cada target entra solo en el shell del flake que necesita
# (`nix develop .#emulator`, `.#studio`, `ios` o el `default` con xcross).
# `NIX_AUTO=0` desactiva el salto. Fuera de NixOS se usan las herramientas
# del PATH.
#
#   make build          # APK debug de Android
#   make build-release  # APK release (firmada si hay configuracion de firma)
#   make ios-ipa        # IPA unsigned en Linux/NixOS con xcross
#   make ios-build      # build de simulador iOS en macOS con Xcode

.PHONY: help nix-check env versions build build-release install launch run dev test devices logcat uninstall \
	emulator avd studio clean ios-build ios-sim ios-ipa

.DEFAULT_GOAL := help

SHELL := bash
.SHELLFLAGS := -e -o pipefail -c
# Un solo shell por recipe para que `exec nix develop` reemplace make entero.
.ONESHELL:

BLUE := $$(printf '\033[34m')
GREEN := $$(printf '\033[32m')
YELLOW := $$(printf '\033[33m')
RED := $$(printf '\033[31m')
NC := $$(printf '\033[0m')

ROOT := $(CURDIR)
LOCAL_PROPS := $(ROOT)/local.properties
APK := $(ROOT)/composeApp/build/outputs/apk/debug/composeApp-debug.apk
APP_ID := org.s3m4su.accesspath
# El emulador ve el host en 10.0.2.2; un movil fisico necesita la IP LAN.
EMULATOR_HOST := 10.0.2.2

# --- Deteccion de entorno ------------------------------------------------
ifeq ($(OS),Windows_NT)
IS_NIXOS := no
else
IS_NIXOS := $(shell test -f /etc/os-release && grep -qi '^ID=nixos' /etc/os-release && echo yes || echo no)
endif
IN_NIX_SHELL := $(shell echo "$${IN_NIX_SHELL:-}")
NIX_FLAKES := --extra-experimental-features 'nix-command flakes'

NIX_AUTO ?= 1
define nix_reexec
@if [ "$(IS_NIXOS)" = "yes" ] && [ -z "$(IN_NIX_SHELL)" ] && [ "$(NIX_AUTO)" = "1" ] && [ -f flake.nix ] && command -v nix >/dev/null 2>&1; then \
	shell="$(1)"; if [ "$$shell" = "default" ]; then shell=""; fi; \
	echo "$(YELLOW)→ Entrando en nix develop$${shell:+ .#$$shell}...$(NC)"; \
	exec env -u IN_NIX_SHELL NIX_AUTO=0 nix $(NIX_FLAKES) develop $${shell:+.#$$shell} -c "$(MAKE)" --no-print-directory $(MAKECMDGOALS); \
fi
endef

# --- Ayuda --------------------------------------------------------------
help: ## Show this help
	@echo ""
	@echo "$(BLUE)AccessPath mobile$(NC) — Kotlin Multiplatform / Android + iOS"
	@echo ""
	@echo "$(GREEN)Build$(NC)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "env" "Crear local.properties (API_BASE_URL=http://10.0.2.2:8080)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "versions" "Mostrar versiones del toolchain"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "build" "assembleDebug -> composeApp-debug.apk"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "build-release" "assembleRelease (firmada si hay firma configurada)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "test" "testDebugUnitTest"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "clean" "gradlew clean"
	@echo ""
	@echo "$(GREEN)Android$(NC)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "devices" "adb devices -l"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "install" "Compilar e instalar el APK"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "launch" "Abrir la MainActivity en el dispositivo"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "run" "Instalar y abrir la MainActivity"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "dev" "install + run"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "logcat" "adb logcat"
	@printf "  $(RED)%-18s$(NC) %s\n" "uninstall" "Desinstalar la app"
	@echo ""
	@echo "$(GREEN)iOS$(NC)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "ios-ipa" "IPA unsigned en Linux/NixOS con xcross (XCODE_XIP=...)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "ios-build" "Build para simulador iOS (solo macOS + Xcode)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "ios-sim" "Abrir el simulador/proyecto iOS (solo macOS)"
	@echo ""
	@echo "$(GREEN)Emulador / IDE$(NC)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "emulator" "Crear (si falta) y arrancar el AVD ap35"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "avd" "Solo crear el AVD ap35"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "studio" "Abrir Android Studio con la SDK del flake"
	@echo ""
	@printf "  $(BLUE)%-18s$(NC) %s\n" "nix-check" "Sistema, shell, SDK y KVM"
	@echo ""

# --- Diagnostico --------------------------------------------------------
nix-check:
	@echo "$(BLUE)Sistema:$(NC)"
	@if [ "$(IS_NIXOS)" = "yes" ]; then \
	  if [ -n "$(IN_NIX_SHELL)" ]; then echo "  NixOS (nix develop) ✓"; \
	  else echo "  NixOS (fuera del shell) — los targets entran solos"; fi; \
	else echo "  no-NixOS — se usan las herramientas del PATH"; fi
	@echo "$(BLUE)Herramientas:$(NC)"
	@for t in java adb gradle xcodebuild; do \
	  if command -v $$t >/dev/null 2>&1; then echo "  $$t ✓"; else echo "  $$t (no en PATH)"; fi; \
	done
	@if [ -n "$$ANDROID_HOME" ]; then echo "  ANDROID_HOME=$$ANDROID_HOME"; else echo "  ANDROID_HOME no definido (usa nix develop)"; fi
	@if [ -e /dev/kvm ]; then echo "  /dev/kvm ✓"; else echo "  /dev/kvm ✗ (el emulador no arrancara)"; fi

versions: ## Mostrar versiones del toolchain
	@echo "JDK:        $$(java -version 2>&1 | head -1)"
	@echo "Gradle:     $$(sed -n 's/.*gradle-\([0-9.]*\)-bin.zip.*/\1/p' gradle/wrapper/gradle-wrapper.properties) (wrapper)"
	@echo "Kotlin:     $$(sed -n 's/^kotlin = "\(.*\)"/\1/p' gradle/libs.versions.toml)"
	@echo "AGP:        $$(sed -n 's/^agp = "\(.*\)"/\1/p' gradle/libs.versions.toml)"
	@echo "Compose MP: $$(sed -n 's/^composeMultiplatform = "\(.*\)"/\1/p' gradle/libs.versions.toml)"
	@echo "ANDROID_HOME=$$ANDROID_HOME"
	@command -v adb >/dev/null 2>&1 && adb --version 2>/dev/null | head -1 || true
	@command -v xcross >/dev/null 2>&1 && xcross --version 2>/dev/null | head -1 || true

# --- Configuracion ------------------------------------------------------
env: ## Crear local.properties si falta
	@if [ ! -f "$(LOCAL_PROPS)" ]; then \
	  printf 'API_BASE_URL=http://%s:8080\n' "$(EMULATOR_HOST)" > "$(LOCAL_PROPS)"; \
	  echo "$(GREEN)local.properties creado$(NC) con API_BASE_URL=http://$(EMULATOR_HOST):8080"; \
	  echo "  (10.0.2.2 es el host visto desde el emulador; para un movil fisico usa la IP LAN)"; \
	else echo "  local.properties ya existe."; fi

# --- Build / test -------------------------------------------------------
build: ## assembleDebug
	$(call nix_reexec,default)
	@$(MAKE) --no-print-directory env
	@./gradlew :composeApp:assembleDebug
	@echo "$(GREEN)APK:$(NC) $(APK)"

build-release: ## assembleRelease (firmada si hay firma configurada)
	$(call nix_reexec,default)
	@$(MAKE) --no-print-directory env
	@./gradlew :composeApp:assembleRelease
	@echo "$(GREEN)APK release en composeApp/build/outputs/apk/release/$(NC)"

test: ## testDebugUnitTest
	$(call nix_reexec,default)
	@$(MAKE) --no-print-directory env
	@./gradlew :composeApp:testDebugUnitTest

clean: ## gradlew clean
	$(call nix_reexec,default)
	@$(MAKE) --no-print-directory env
	@./gradlew clean

# --- Dispositivo --------------------------------------------------------
devices: ## adb devices -l
	$(call nix_reexec,default)
	@adb devices -l

install: build ## Instalar el APK
	$(call nix_reexec,default)
	@adb install -r "$(APK)"

launch: ## Abrir la MainActivity
	$(call nix_reexec,default)
	@adb shell am start -n "$(APP_ID)/.MainActivity"

run: install launch ## Instalar y abrir la app

dev: ## install + run
	$(call nix_reexec,default)
	@$(MAKE) --no-print-directory install
	@adb shell am start -n "$(APP_ID)/.MainActivity"

logcat: ## adb logcat
	$(call nix_reexec,default)
	@adb logcat

uninstall: ## Desinstalar la app
	$(call nix_reexec,default)
	@adb uninstall "$(APP_ID)"

# --- Emulador / IDE -----------------------------------------------------
emulator: ## Crear (si falta) y arrancar el AVD ap35
	$(call nix_reexec,emulator)
	@ap-emulator

avd: ## Solo crear el AVD ap35
	$(call nix_reexec,emulator)
	@ap-avd

studio: ## Abrir Android Studio
	$(call nix_reexec,studio)
	@ap-studio

# --- iOS ----------------------------------------------------------------
XCODE_XIP ?= $(firstword $(wildcard $(HOME)/Downloads/Xcode*.xip))

ios-ipa: env ## IPA unsigned en Linux/NixOS con xcross (XCODE_XIP=/ruta/Xcode.xip)
	@if command -v nix >/dev/null 2>&1; then \
	  nix $(NIX_FLAKES) run .#ios-ipa -- $(if $(XCODE_XIP),"$(XCODE_XIP)",); \
	else \
	  echo "$(RED)ios-ipa necesita nix (o usa 'make ios-build' en macOS).$(NC)"; exit 1; \
	fi

ios-build: env ## Build de simulador iOS (solo macOS + Xcode)
ifneq ($(shell uname -s),Darwin)
	@echo "$(RED)iOS builds requieren macOS; en Linux/NixOS usa 'make ios-ipa' con un Xcode.xip.$(NC)"; exit 1
else
	@cd iosApp && xcodebuild -project iosApp.xcodeproj -scheme iosApp \
		-destination 'generic/platform=iOS Simulator' -configuration Debug build
endif

ios-sim: ## Boot iOS simulator + open project (solo macOS)
ifneq ($(shell uname -s),Darwin)
	@echo "$(RED)Los simuladores iOS requieren macOS; en Linux/NixOS usa 'make ios-ipa'.$(NC)"; exit 1
else
	@xcrun simctl boot "iPhone 16" 2>/dev/null || true
	@open iosApp/iosApp.xcodeproj
endif
