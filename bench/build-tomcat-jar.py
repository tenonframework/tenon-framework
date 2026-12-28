#!/usr/bin/env python3
"""Build a Tomcat-provider variant of the example-mvc fat jar for benchmarking.

Reuses the exact same application classes and dependencies as the Undertow fat jar:
replaces only the ServerProvider SPI entry, then adds tenon-server-tomcat and
tomcat-embed-core (unless already present). Undertow classes remain on the classpath
but are never loaded because the SPI no longer declares the provider.
"""
import argparse
import os
import re
import zipfile

SPI = "META-INF/services/org.tenonframework.server.ServerProvider"
TOMCAT_PROVIDER = "org.tenonframework.server.tomcat.TomcatServerProvider"


def local_repository():
    settings = os.path.expanduser("~/.m2/settings.xml")
    if os.path.isfile(settings):
        with open(settings, encoding="utf-8") as f:
            match = re.search(r"<localRepository>\s*([^<\s]+)\s*</localRepository>", f.read())
        if match and not match.group(1).startswith("${"):
            return os.path.expanduser(match.group(1))
    return os.path.expanduser("~/.m2/repository")


def tomcat_version(root_dir):
    pom = os.path.join(root_dir, "pom.xml")
    with open(pom, encoding="utf-8") as f:
        match = re.search(r"<tomcat\.version>([^<]+)</tomcat\.version>", f.read())
    if not match:
        raise RuntimeError("Cannot find <tomcat.version> in " + pom)
    return match.group(1).strip()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    parser.add_argument("--out", default=None)
    args = parser.parse_args()

    root = os.path.abspath(args.root)
    base = os.path.join(root, "examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar")
    provider = os.path.join(root, "tenon-server-tomcat/target/tenon-server-tomcat-1.0.0-SNAPSHOT.jar")
    repo = local_repository()
    version = tomcat_version(root)
    core = os.path.join(repo, "org/apache/tomcat/embed/tomcat-embed-core", version,
                        "tomcat-embed-core-" + version + ".jar")
    out = args.out or os.path.join(root, "bench/target/tenon-tomcat-bench.jar")

    for path in (base, provider, core):
        if not os.path.isfile(path):
            raise SystemExit("Missing required jar: " + path
                             + "\nBuild first: mvn -pl examples/example-mvc,tenon-server-tomcat -am package -DskipTests")
    os.makedirs(os.path.dirname(out), exist_ok=True)

    with zipfile.ZipFile(base) as z:
        names = set(z.namelist())
        if SPI not in names:
            raise SystemExit("Base fat jar has no ServerProvider SPI: " + base)

    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as dst:
        with zipfile.ZipFile(base) as z:
            for info in z.infolist():
                data = z.read(info.filename)
                if info.filename == SPI:
                    data = (TOMCAT_PROVIDER + "\n").encode()
                dst.writestr(info.filename, data)
        for src in (provider, core):
            with zipfile.ZipFile(src) as z:
                for info in z.infolist():
                    if info.filename in names:
                        continue
                    names.add(info.filename)
                    dst.writestr(info.filename, z.read(info.filename))

    print("Built " + out + " (" + str(os.path.getsize(out)) + " bytes, Tomcat " + version + ")")


if __name__ == "__main__":
    main()
