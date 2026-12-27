#!/usr/bin/env bash
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LOGDIR="${TMPDIR:-/tmp}/item-hotkeys-tests"
CLIENT_TIMEOUT="${CLIENT_TIMEOUT:-300}"
BUILD_ONLY=0

for arg in "$@"; do
  case "$arg" in
    --build-only) BUILD_ONLY=1 ;;
    -h|--help)
      echo "usage: $0 [--build-only]"
      exit 0
      ;;
    *)
      echo "unknown argument: $arg" >&2
      exit 2
      ;;
  esac
done

mkdir -p "$LOGDIR"
FAILURES=0
CURRENT_PID=""

pass() { printf '[pass] %s\n' "$*"; }
fail() { printf '[fail] %s\n' "$*"; FAILURES=$((FAILURES + 1)); }

cleanup() {
  if [[ -n "$CURRENT_PID" ]]; then
    kill -TERM -- -"$CURRENT_PID" 2>/dev/null || true
    sleep 1
    kill -KILL -- -"$CURRENT_PID" 2>/dev/null || true
  fi
}
trap cleanup EXIT INT TERM

loaders_for() {
  case "$1" in
    1.21.1) echo "fabric neoforge" ;;
    1.20.1|1.19.2) echo "fabric forge" ;;
  esac
}

jar_for() {
  local version="$1" loader="$2"
  find "$ROOT/$version/$loader/build/libs" -maxdepth 1 -type f \
    -name "item_hotkeys-${loader}-${version}-*.jar" \
    ! -name '*-sources.jar' ! -name '*-javadoc.jar' 2>/dev/null | sort | head -n 1
}

verify_jar() {
  local version="$1" loader="$2" jar
  jar="$(jar_for "$version" "$loader")"
  if [[ -z "$jar" || ! -f "$jar" ]]; then
    fail "$version/$loader jar missing"
    return
  fi
  if python3 - "$jar" "$version" "$loader" <<'PY'
import json
import sys
import zipfile

jar, version, loader = sys.argv[1:4]
expected_mixins = {
    "AbstractContainerScreenAccessor",
    "AbstractContainerScreenMixin",
    "KeyboardHandlerMixin",
    "MinecraftMixin",
    "MouseHandlerMixin",
    "MultiPlayerGameModeMixin",
}
required_entries = {
    "com/putzwirk/item_hotkeys/HotkeyController.class",
    "assets/item_hotkeys/lang/en_us.json",
    "assets/item_hotkeys/lang/ru_ru.json",
    "assets/item_hotkeys/lang/uk_ua.json",
    "item_hotkeys.mixins.json",
}

with zipfile.ZipFile(jar) as z:
    names = set(z.namelist())
    missing = sorted(required_entries - names)
    if missing:
        raise SystemExit(f"missing jar entries: {missing}")

    mixins = json.loads(z.read("item_hotkeys.mixins.json"))
    if mixins.get("package") != "com.putzwirk.item_hotkeys.mixin":
        raise SystemExit("bad mixin package")
    missing_mixins = sorted(expected_mixins - set(mixins.get("client", [])))
    if missing_mixins:
        raise SystemExit(f"missing client mixins: {missing_mixins}")

    if loader == "fabric":
        meta = json.loads(z.read("fabric.mod.json"))
        if meta.get("id") != "item_hotkeys":
            raise SystemExit("bad fabric mod id")
        if meta.get("environment") != "client":
            raise SystemExit("fabric mod is not client-only")
        if not meta.get("version", "").endswith("+" + version):
            raise SystemExit(f"bad fabric version: {meta.get('version')}")
        if "item_hotkeys.mixins.json" not in meta.get("mixins", []):
            raise SystemExit("fabric mod does not declare mixin config")
    else:
        toml_name = "META-INF/mods.toml" if loader == "forge" else "META-INF/neoforge.mods.toml"
        if toml_name not in names:
            raise SystemExit(f"missing {toml_name}")
        toml = z.read(toml_name).decode("utf-8")
        if 'modId = "item_hotkeys"' not in toml:
            raise SystemExit("bad mod id in mods.toml")
        if version not in toml:
            raise SystemExit("bad version in mods.toml")
        manifest = z.read("META-INF/MANIFEST.MF").decode("utf-8", errors="ignore")
        if loader == "forge" and "MixinConfigs: item_hotkeys.mixins.json" not in manifest:
            raise SystemExit("forge manifest lacks MixinConfigs")

    if loader == "forge" and version != "1.21.1":
        if mixins.get("refmap") != "item_hotkeys.refmap.json":
            raise SystemExit("forge mixins config lacks refmap key")
        if "item_hotkeys.refmap.json" not in names:
            raise SystemExit("forge jar lacks refmap")
        refmap = json.loads(z.read("item_hotkeys.refmap.json"))
        if not refmap.get("mappings"):
            raise SystemExit("forge refmap is empty")
PY
  then
    pass "$version/$loader jar"
  else
    fail "$version/$loader jar validation"
  fi
}

smoke_client() {
  local version="$1" loader="$2"
  local log="$LOGDIR/client-$version-$loader.log"
  local startup="$LOGDIR/client-$version-$loader.startup.log"
  : > "$log"
  rm -f "$startup"
  local prefix=()
  if [[ -z "${DISPLAY:-}" && -z "${WAYLAND_DISPLAY:-}" ]] && command -v xvfb-run >/dev/null 2>&1; then
    prefix=(xvfb-run -a)
  fi
  local previous="$PWD"
  cd "$ROOT/$version" || return
  setsid "${prefix[@]}" ./gradlew ":${loader}:runClient" --console=plain > "$log" 2>&1 &
  CURRENT_PID=$!
  cd "$previous" || true

  local start matched=""
  start=$(date +%s)
  while :; do
    if [[ -s "$log" ]]; then
      matched="$(grep -m1 -E 'Sound engine started|Stopping!|Crash report|Mixin apply failed|InjectionError|Failed to start|Could not execute entrypoint' "$log" || true)"
      [[ -n "$matched" ]] && break
    fi
    if ! kill -0 "$CURRENT_PID" 2>/dev/null; then
      break
    fi
    if (( $(date +%s) - start >= CLIENT_TIMEOUT )); then
      matched="TIMEOUT"
      break
    fi
    sleep 1
  done
  sleep 2
  cp "$log" "$startup" 2>/dev/null || true
  kill -TERM -- -"$CURRENT_PID" 2>/dev/null || true
  sleep 2
  kill -KILL -- -"$CURRENT_PID" 2>/dev/null || true
  wait "$CURRENT_PID" 2>/dev/null || true
  CURRENT_PID=""

  if [[ "$matched" == *"Sound engine started"* ]] \
      && grep -q 'Item Hotkeys loaded on' "$startup" \
      && ! grep -qE 'Mixin apply failed|InjectionError|No refMap loaded|Reference map .* could not be read|Crash report|Could not execute entrypoint|at com\.putzwirk\.item_hotkeys|NoClassDefFoundError|NoSuchMethodError|NoSuchFieldError' "$startup"; then
    pass "client $version/$loader"
  else
    fail "client $version/$loader (log: $log)"
    if [[ "$matched" == "TIMEOUT" ]]; then
      echo "  timed out after ${CLIENT_TIMEOUT}s"
    fi
    tail -n 20 "$log" 2>/dev/null | sed 's/^/  /'
  fi
}

for version in 1.21.1 1.20.1 1.19.2; do
  build_log="$LOGDIR/build-$version.log"
  if (cd "$ROOT/$version" && ./gradlew clean build --console=plain > "$build_log" 2>&1); then
    pass "build $version"
    built=1
  else
    fail "build $version (log: $build_log)"
    tail -n 30 "$build_log" | sed 's/^/  /'
    built=0
  fi
  for loader in $(loaders_for "$version"); do
    if (( built )); then
      verify_jar "$version" "$loader"
    fi
    if (( built && ! BUILD_ONLY )); then
      smoke_client "$version" "$loader"
    fi
  done
done

if (( FAILURES > 0 )); then
  echo
  echo "$FAILURES failure(s); logs in $LOGDIR"
  exit 1
fi
echo
echo "all checks passed; logs in $LOGDIR"
