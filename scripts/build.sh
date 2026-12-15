#!/usr/bin/env bash
# Cross-shell build launcher for Memento.
#
# On Git Bash / MSYS2 / Cygwin the standard `gradlew` shell script mangles the Windows
# classpath, so we invoke the Gradle wrapper jar directly. Linux / macOS simply delegate to
# the standard wrapper.
#
# Requirements:
#   - JAVA_HOME points to a JDK 17-24 (verified with JDK 21).
#   - ANDROID_HOME / ANDROID_SDK_ROOT points to an Android SDK with platform 36.
#
# Usage:
#   JAVA_HOME=/path/to/jdk ./scripts/build.sh :app:assembleDebug
#   JAVA_HOME=/path/to/jdk ./scripts/build.sh :app:testDebugUnitTest

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

case "$(uname -s)" in
  MINGW* | MSYS* | CYGWIN*)
    if [ -z "${JAVA_HOME:-}" ]; then
      echo "JAVA_HOME is not set. Point it at a JDK 17-24 installation (JDK 21 recommended)." >&2
      exit 1
    fi

    JAVA_EXE="$JAVA_HOME/bin/java.exe"
    [ -x "$JAVA_EXE" ] || JAVA_EXE="$JAVA_HOME/bin/java"
    if [ ! -x "$JAVA_EXE" ]; then
      echo "No java executable found under JAVA_HOME=$JAVA_HOME" >&2
      exit 1
    fi

    ROOT_WIN="$(cygpath -m "$ROOT_DIR")"
    export GRADLE_USER_HOME="$ROOT_WIN/.gradle-home"
    export ANDROID_USER_HOME="$ROOT_WIN/.android-home"
    export TMP="$ROOT_WIN/.tmp"
    export TEMP="$ROOT_WIN/.tmp"
    mkdir -p "$ROOT_DIR/.tmp" "$ROOT_DIR/.android-home"

    unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
    exec "$JAVA_EXE" \
      -Dfile.encoding=UTF-8 \
      -Djava.io.tmpdir="$ROOT_WIN/.tmp" \
      -Dorg.gradle.appname=gradlew \
      -classpath "$ROOT_WIN/gradle/wrapper/gradle-wrapper.jar" \
      org.gradle.wrapper.GradleWrapperMain "$@"
    ;;
  *)
    exec "$ROOT_DIR/gradlew" "$@"
    ;;
esac
