#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
sha256sum -c nube/dependencias.sha256
if [[ -x /usr/lib/jvm/java-17-openjdk-amd64/bin/javac ]] && ! "${JAVA_HOME:+$JAVA_HOME/bin/}javac" -version 2>&1 | grep -Eq '^javac 17(\.|$)'; then
  export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
fi
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
if ! javac -version 2>&1 | grep -Eq '^javac 17(\.|$)'; then
  echo 'Se necesita JDK 17. Configurá JAVA_HOME.' >&2
  exit 1
fi
cd forge
mkdir -p build
# GameTest es un servidor. No necesita sonidos ni texturas de cliente.
opts=(--no-daemon --max-workers=3 --console=plain -x downloadAssets)
case "${1:-}" in
  --offline) opts+=(--offline) ;;
  "") ;;
  *) echo 'Uso: bash nube/verificar.sh [--offline]' >&2; exit 2 ;;
esac
bash gradlew "${opts[@]}" build runGameTestServer 2>&1 | tee build/orbital.log
grep -E 'All [1-9][0-9]* required tests passed' build/orbital.log
version=$(sed -n "s/^version = '\([^']*\)'.*/\1/p" build.gradle)
test -n "$version"
cd build/libs
jar="Mekanism-Orbital-1.20.1-$version.jar"
jar tf "$jar" > ../contenido.txt
grep -Fxq ar/orbital/Orbital.class ../contenido.txt
if grep -Eq '/ShopCheck.class$' ../contenido.txt; then echo 'Se incluyó código de prueba' >&2; exit 1; fi
sha256sum "$jar" | tee SHA256SUMS.txt
