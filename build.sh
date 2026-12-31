#!/usr/bin/env bash
#
# Builds and runs the game without an IDE. Needs a JDK (Java 8 or newer) on the PATH.
# Run "./build.sh help" for the commands.

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SRC="$ROOT/src"
OUT="$ROOT/build"
CLASSES="$OUT/classes"
JAR="$OUT/2d-shooter.jar"
MAIN_CLASS="com.game.Main"

usage() {
    cat <<'EOF'
Usage: ./build.sh [command]

  build             compile the sources and copy res/ into build/classes (the default)
  run [JVM flags]   build, then start the game, e.g. ./build.sh run -Dshooter.mute=true
  jar               build, then package build/2d-shooter.jar (start it with java -jar)
  clean             delete build/
EOF
}

die() {
    echo "build.sh: $*" >&2
    exit 1
}

need() {
    command -v "$1" >/dev/null 2>&1 || die "'$1' not found on the PATH; install a JDK (Java 8 or newer)"
}

build() {
    need javac
    [ -d "$SRC" ] || die "source directory not found: $SRC"

    # Start from an empty directory, so classes whose source was deleted cannot linger.
    rm -rf "$CLASSES"
    mkdir -p "$CLASSES"

    local sources=() file
    while IFS= read -r -d '' file; do
        sources+=("$file")
    done < <(find "$SRC" -name '*.java' -print0)
    [ "${#sources[@]}" -gt 0 ] || die "no .java files under $SRC"

    echo "Compiling ${#sources[@]} source files into $CLASSES"
    # -cp pins the classpath to the output directory (empty at this point), so nothing from
    # the CLASSPATH variable or the current directory can leak into the build.
    javac -encoding UTF-8 -cp "$CLASSES" -d "$CLASSES" "${sources[@]}"

    # The game loads its images, levels and music from the classpath as /res/...,
    # so res/ has to sit next to com/.
    cp -R "$SRC/res" "$CLASSES/res"
}

run() {
    need java
    build
    # exec replaces this shell with the JVM, so Ctrl-C and kill reach the game itself.
    exec java "$@" -cp "$CLASSES" "$MAIN_CLASS"
}

package() {
    need jar
    build
    rm -f "$JAR"
    jar cfe "$JAR" "$MAIN_CLASS" -C "$CLASSES" .
    echo "Built $JAR"
}

clean() {
    rm -rf "$OUT"
    echo "Removed $OUT"
}

cmd="${1:-build}"
if [ $# -gt 0 ]; then
    shift
fi

no_args() {
    [ $# -eq 0 ] || die "'$cmd' takes no arguments (JVM flags go after 'run')"
}

case "$cmd" in
    build) no_args "$@"; build ;;
    run) run "$@" ;;
    jar) no_args "$@"; package ;;
    clean) no_args "$@"; clean ;;
    help | -h | --help) usage ;;
    *)
        usage >&2
        exit 2
        ;;
esac
