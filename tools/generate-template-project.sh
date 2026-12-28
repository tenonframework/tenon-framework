#!/usr/bin/env bash
# Create a minimal Tenon Maven project skeleton.
# Usage: ./tools/generate-template-project.sh
set -euo pipefail

TENON_VERSION="1.0.0"
DEFAULT_VERSION="1.0.0-SNAPSHOT"

GROUP_ID_PATTERN='^[A-Za-z_][A-Za-z0-9_-]*(\.[A-Za-z_][A-Za-z0-9_-]*)*$'
ARTIFACT_ID_PATTERN='^[A-Za-z_][A-Za-z0-9_.-]*$'
VERSION_PATTERN='^[A-Za-z0-9_.-]+$'
PACKAGE_PATTERN='^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)*$'

prompt() {
    local label="$1" default="$2" pattern="$3" hint="$4" value
    while true; do
        if [ -n "$default" ]; then
            printf '%s [%s]: ' "$label" "$default" >&2
        else
            printf '%s: ' "$label" >&2
        fi
        if ! IFS= read -r value; then
            printf '\nCancelled.\n' >&2
            exit 1
        fi
        if [ -z "$value" ] && [ -n "$default" ]; then
            value="$default"
        fi
        if [ -z "$value" ]; then
            printf '  %s must not be empty, please try again.\n' "$label" >&2
            continue
        fi
        if [[ ! "$value" =~ $pattern ]]; then
            printf '  Invalid %s: %s\n' "$label" "$hint" >&2
            continue
        fi
        printf '%s' "$value"
        return 0
    done
}

printf '=== Tenon Project Initialization ===\n'
group_id="$(prompt 'groupId' '' "$GROUP_ID_PATTERN" 'letters, digits, underscores, hyphens and dots; must start with a letter or underscore')"
artifact_id="$(prompt 'artifactId' '' "$ARTIFACT_ID_PATTERN" 'letters, digits, underscores, hyphens and dots; must start with a letter or underscore')"
version="$(prompt 'version' "$DEFAULT_VERSION" "$VERSION_PATTERN" 'letters, digits, underscores, hyphens and dots only')"
package="$(prompt 'package' '' "$PACKAGE_PATTERN" 'valid Java package name, e.g. com.example.demo')"

download_dir="${HOME}/Downloads"
if [ ! -d "$download_dir" ]; then
    mkdir -p "$download_dir"
fi
project_dir="${download_dir}/${artifact_id}"
printf '\nPlease confirm the following settings:\n'
printf '  groupId    : %s\n' "$group_id"
printf '  artifactId : %s\n' "$artifact_id"
printf '  version    : %s\n' "$version"
printf '  package    : %s\n' "$package"
printf '  target dir : %s\n' "$project_dir"
printf 'Create this project? [y/N]: '
if ! IFS= read -r confirm; then
    printf '\nCancelled.\n' >&2
    exit 1
fi
case "$confirm" in
    y|Y|yes|YES|Yes) ;;
    *) printf 'Cancelled.\n'; exit 0 ;;
esac

if [ -e "$project_dir" ] && [ -n "$(find "$project_dir" -mindepth 1 -maxdepth 1 -print -quit)" ]; then
    printf 'Target directory %s already exists and is not empty. Aborted without overwriting any files.\n' "$project_dir" >&2
    exit 1
fi

package_path="$(printf '%s' "$package" | tr '.' '/')"
src_dir="$project_dir/src/main/java/$package_path"
resources_dir="$project_dir/src/main/resources"
mkdir -p "$src_dir" "$resources_dir"

cat > "$project_dir/pom.xml" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <groupId>${group_id}</groupId>
    <artifactId>${artifact_id}</artifactId>
    <version>${version}</version>

    <properties>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <maven.compiler.release>17</maven.compiler.release>
        <tenon.version>${TENON_VERSION}</tenon.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.tenonframework</groupId>
                <artifactId>tenon-parent</artifactId>
                <version>\${tenon.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <dependencies>
        <dependency>
            <groupId>org.tenonframework</groupId>
            <artifactId>tenon-app</artifactId>
        </dependency>
        <!-- Explicitly select one HTTP container provider (or use tenon-server-tomcat). -->
        <dependency>
            <groupId>org.tenonframework</groupId>
            <artifactId>tenon-server-undertow</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.13.0</version>
                <configuration>
                    <release>17</release>
                </configuration>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-shade-plugin</artifactId>
                <version>3.6.0</version>
                <executions>
                    <execution>
                        <id>fat-jar</id>
                        <phase>package</phase>
                        <goals>
                            <goal>shade</goal>
                        </goals>
                        <configuration>
                            <createDependencyReducedPom>false</createDependencyReducedPom>
                            <shadedArtifactAttached>true</shadedArtifactAttached>
                            <shadedClassifierName>all</shadedClassifierName>
                            <transformers>
                                <transformer implementation="org.apache.maven.plugins.shade.resource.ServicesResourceTransformer"/>
                                <transformer implementation="org.apache.maven.plugins.shade.resource.ManifestResourceTransformer">
                                    <mainClass>${package}.Main</mainClass>
                                </transformer>
                            </transformers>
                            <filters>
                                <filter>
                                    <artifact>*:*</artifact>
                                    <excludes>
                                        <exclude>META-INF/*.SF</exclude>
                                        <exclude>META-INF/*.DSA</exclude>
                                        <exclude>META-INF/*.RSA</exclude>
                                        <exclude>module-info.class</exclude>
                                    </excludes>
                                </filter>
                            </filters>
                        </configuration>
                    </execution>
                </executions>
            </plugin>
        </plugins>
    </build>
</project>
EOF

cat > "$project_dir/src/main/resources/config.yml" <<EOF
app:
  name: ${artifact_id}
  port: 8080

logging:
  appender:
    console:
      enable: true
      level: INFO
EOF

cat > "$project_dir/src/main/java/$package_path/Main.java" <<EOF
package ${package};

import org.tenonframework.app.App;

/**
 * Application entry point.
 */
public class Main {
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
EOF

cat > "$project_dir/.gitignore" <<'EOF'
target/
*.iml
.idea/
.classpath
.project
.settings/
EOF

printf '\nProject created: %s\n' "$project_dir"
printf '  mvn -f %s/pom.xml clean package\n' "$project_dir"
printf '  java -jar %s/target/%s-%s-all.jar\n' "$project_dir" "$artifact_id" "$version"
