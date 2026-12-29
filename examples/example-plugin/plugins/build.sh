#!/usr/bin/env bash
# Builds the sample plugin jar against the compiled host classes and packaged dependencies.
#
# Usage:
#   mvn package -pl examples/example-plugin -am -DskipTests   # build the host first
#   ./plugins/build.sh [version]                                    # default version 1.0.0
#   PLUGIN_LIB=/path/to/jars ./plugins/build.sh                   # override the API classpath
#
# Works with either packaging layout: the external layout reads target/tenon-external/lib,
# the layered layout extracts BOOT-INF/lib from the executable jar into a temporary directory.
# Only the API jars are needed at compile time; the plugin jar bundles none of them.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
module="$(cd "$here/.." && pwd)"
classes="$module/target/classes"
version="${1:-1.0.0}"
output="$module/target/greeter-plugin.jar"

work=""
tmp_lib=""
cleanup() {
    if [[ -n "$work" ]]; then rm -rf "$work"; fi
    if [[ -n "$tmp_lib" ]]; then rm -rf "$tmp_lib"; fi
}
trap cleanup EXIT

if [[ ! -d "$classes" ]]; then
    echo "Host classes not found at $classes; run 'mvn package' on example-plugin first." >&2
    exit 1
fi

lib="${PLUGIN_LIB:-}"
if [[ -z "$lib" ]]; then
    if [[ -d "$module/target/tenon-external/lib" ]]; then
        lib="$module/target/tenon-external/lib"
    else
        shopt -s nullglob
        archives=("$module"/target/*.jar "$module"/target/tenon-external/*.jar)
        shopt -u nullglob
        if (( ${#archives[@]} == 0 )); then
            echo "No executable host jar found under $module/target; run 'mvn package' first." >&2
            exit 1
        fi
        if ! command -v unzip >/dev/null 2>&1; then
            echo "unzip is required to read BOOT-INF/lib from a layered archive;" >&2
            echo "or set PLUGIN_LIB to a directory holding the API jars." >&2
            exit 1
        fi
        tmp_lib="$(mktemp -d)"
        for archive in "${archives[@]}"; do
            unzip -oq -j "$archive" 'BOOT-INF/lib/*.jar' -d "$tmp_lib" >/dev/null 2>&1 || true
        done
        lib="$tmp_lib"
    fi
fi

if [[ ! -d "$lib" ]]; then
    echo "Host libraries not found at $lib; set PLUGIN_LIB to a directory holding the API jars." >&2
    exit 1
fi
shopt -s nullglob
jars=("$lib"/*.jar)
shopt -u nullglob
if (( ${#jars[@]} == 0 )); then
    echo "No jars found in $lib; expected tenon-plugin and jakarta.ws.rs API jars." >&2
    echo "Set PLUGIN_LIB to the dependency directory of the active packaging layout." >&2
    exit 1
fi

javac_bin="${JAVA_HOME:+$JAVA_HOME/bin/javac}"
javac_bin="${javac_bin:-javac}"
jar_bin="${JAVA_HOME:+$JAVA_HOME/bin/jar}"
jar_bin="${jar_bin:-jar}"

classpath="$classes"
for jar in "${jars[@]}"; do
    classpath="$classpath:$jar"
done

work="$(mktemp -d)"
mkdir -p "$work/classes/META-INF/services"
cp "$here/META-INF/services/org.tenonframework.plugin.Plugin" "$work/classes/META-INF/services/"

cat > "$work/manifest.txt" <<EOF
Manifest-Version: 1.0
Implementation-Title: greeter-plugin
Implementation-Version: $version
Tenon-Plugin-Id: greeter
Tenon-Plugin-Version: $version
Tenon-Plugin-Requires: 1.0
EOF

find "$here/src" -name '*.java' > "$work/sources.txt"
"$javac_bin" -cp "$classpath" -d "$work/classes" @"$work/sources.txt"
"$jar_bin" cfm "$output" "$work/manifest.txt" -C "$work/classes" .

echo "Built $output (greeter v$version)"
