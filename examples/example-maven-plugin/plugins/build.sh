#!/usr/bin/env bash
# Builds the sample plugin jar against the compiled host classes and packaged dependencies.
#
# Usage:
#   mvn package -pl examples/example-maven-plugin -am -DskipTests   # build the host first
#   ./plugins/build.sh [version]                                    # default version 1.0.0
#
# The jar contains only the plugin classes, META-INF/services descriptor and a manifest with
# Tenon-Plugin-Id / Tenon-Plugin-Version / Tenon-Plugin-Requires attributes. Host APIs are not
# bundled: the plugin class loader delegates to the host first (parent-first).
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
module="$(cd "$here/.." && pwd)"
classes="$module/target/classes"
lib="${PLUGIN_LIB:-$module/target/tenon-external/lib}"
version="${1:-1.0.0}"
output="$module/target/greeter-plugin.jar"

if [[ ! -d "$classes" ]]; then
    echo "Host classes not found at $classes; run 'mvn package' on example-maven-plugin first." >&2
    exit 1
fi
if [[ ! -d "$lib" ]]; then
    echo "Host libraries not found at $lib; build the external layout first" >&2
    echo "(mvn package -DskipTests) or set PLUGIN_LIB to the directory holding tenon-plugin and jakarta.ws.rs jars." >&2
    exit 1
fi

javac_bin="${JAVA_HOME:+$JAVA_HOME/bin/javac}"
javac_bin="${javac_bin:-javac}"
jar_bin="${JAVA_HOME:+$JAVA_HOME/bin/jar}"
jar_bin="${jar_bin:-jar}"

classpath="$classes"
for jar in "$lib"/*.jar; do
    classpath="$classpath:$jar"
done

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes/META-INF/services"
cp "$here/META-INF/services/org.tenonframework.plugin.TenonPlugin" "$work/classes/META-INF/services/"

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
