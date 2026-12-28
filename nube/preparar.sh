#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if ! javac -version 2>&1 | grep -Eq '^javac 17(\.|$)'; then
  if [[ ! -x /usr/lib/jvm/java-17-openjdk-amd64/bin/javac ]]; then
    apt-get update
    DEBIAN_FRONTEND=noninteractive apt-get install -y openjdk-17-jdk-headless
  fi
  export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
  export PATH="$JAVA_HOME/bin:$PATH"
fi
bash nube/verificar.sh
