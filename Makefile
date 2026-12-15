# AccessPath mobile — Kotlin Multiplatform / Android.
#
# Contrato igual al Makefile de SplitWeb:
#   - `make` (sin argumentos) muestra la ayuda.
#   - En NixOS cada target entra solo en el shell del flake que necesita
#     (`nix develop .#mobile`, `.#emulator` o `.#studio`). `NIX_AUTO=0`
#     desactiva el salto.
#   - Fuera de NixOS se usan las herramientas del PATH.

.PHONY: help nix-check env build install run dev test devices logcat uninstall \
	emulator avd studio clean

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

NIX_AUTO ?= 1
define nix_reexec
@if [ "$(IS_NIXOS)" = "yes" ] && [ -z "$(IN_NIX_SHELL)" ] && [ "$(NIX_AUTO)" = "1" ] && [ -f flake.nix ] && command -v nix >/dev/null 2>&1; then \
	shell="$(1)"; if [ "$$shell" = "default" ]; then shell=""; fi; \
	echo "$(YELLOW)→ Entrando en nix develop$${shell:+ .#$$shell}...$(NC)"; \
	exec env -u IN_NIX_SHELL NIX_AUTO=0 nix --extra-experimental-features 'nix-command flakes' develop $${shell:+.#$$shell} -c "$(MAKE)" --no-print-directory $(MAKECMDGOALS); \
fi
endef

# --- Ayuda --------------------------------------------------------------
help: ## Show this help
	@echo ""
	@echo "$(BLUE)AccessPath mobile$(NC) — Kotlin Multiplatform / Android"
	@echo ""
	@echo "$(GREEN)Build$(NC)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "env" "Crear local.properties (API_BASE_URL=http://10.0.2.2:8080)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "build" "assembleDebug -> composeApp-debug.apk"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "test" "testDebugUnitTest"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "clean" "gradlew clean"
	@echo ""
	@echo "$(GREEN)Dispositivo$(NC)"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "devices" "adb devices -l"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "install" "Compilar e instalar el APK"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "run" "Instalar y abrir la MainActivity"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "dev" "install + run"
	@printf "  $(GREEN)%-18s$(NC) %s\n" "logcat" "adb logcat"
	@printf "  $(RED)%-18s$(NC) %s\n" "uninstall" "Desinstalar la app"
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
	@for t in java adb gradle; do \
	  if command -v $$t >/dev/null 2>&1; then echo "  $$t ✓"; else echo "  $$t (no en PATH)"; fi; \
	done
	@if [ -n "$$ANDROID_HOME" ]; then echo "  ANDROID_HOME=$$ANDROID_HOME"; else echo "  ANDROID_HOME no definido (usa nix develop)"; fi
	@if [ -e /dev/kvm ]; then echo "  /dev/kvm ✓"; else echo "  /dev/kvm ✗ (el emulador no arrancara)" ]; fi

# --- Configuracion ------------------------------------------------------
env: ## Crear local.properties si falta
	@if [ ! -f "$(LOCAL_PROPS)" ]; then \
	  printf 'API_BASE_URL=http://%s:8080\nMAPS_API_KEY=\n' "$(EMULATOR_HOST)" > "$(LOCAL_PROPS)"; \
	  echo "$(GREEN)local.properties creado$(NC) con API_BASE_URL=http://$(EMULATOR_HOST):8080"; \
	  echo "  (10.0.2.2 es el host visto desde el emulador; para un movil fisico usa la IP LAN)"; \
	else echo "  local.properties ya existe."; fi

# --- Build / test -------------------------------------------------------
build: ## assembleDebug
	$(call nix_reexec,default)
	@$(MAKE) --no-print-directory env
	@./gradlew :composeApp:assembleDebug
	@echo "$(GREEN)APK:$(NC) $(APK)"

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

run: install ## Instalar y abrir la app
	$(call nix_reexec,default)
	@adb shell am start -n "$(APP_ID)/.MainActivity"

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
