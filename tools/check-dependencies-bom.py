#!/usr/bin/env python3
"""Guard the structure of the tenon-dependencies platform BOM.

tenon-dependencies is the public platform BOM: an explicit, bounded set of managed
dependencies. tenon-parent inherits it, so version properties and managed entries
have a single source of truth. Upstream BOM imports (netty-bom, grpc-bom,
jackson-bom) stay in tenon-parent for internal reactor builds only; importing them
here would expand the public contract from 67 to 237 entries.

Rules:
  1. tenon-parent declares tenon-dependencies as its parent with a matching version
     and a working relativePath.
  2. tenon-dependencies has no parent, no import-scoped entries and no duplicate GAVs.
  3. tenon-parent has no properties block, and its dependencyManagement contains
     only the three upstream BOM imports.
  4. tenon-dependencies manages the 28 Tenon modules (via ${project.version}) plus
     the third-party baseline, and keeps its publishing plugin.
  5. GPG signing is bound to install (not deploy) in both POMs, so signatures exist
     before the Central publishing extension stages artifacts in the deploy phase.

Usage: python3 tools/check-dependencies-bom.py
"""

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

NS = "{http://maven.apache.org/POM/4.0.0}"
ROOT = Path(__file__).resolve().parent.parent
PARENT = ROOT / "pom.xml"
BOM = ROOT / "tenon-dependencies" / "pom.xml"
UPSTREAM_BOMS = {"netty-bom", "grpc-bom", "jackson-bom"}
TENON_MODULES = 28
BOM_ENTRIES = 66

errors = []


def check(condition, label, detail=""):
    if condition:
        print("OK  %s" % label)
    else:
        errors.append(label)
        print("FAIL  %s%s" % (label, (" - " + detail) if detail else ""))


def text(node, tag, default=""):
    child = node.find(NS + tag)
    return child.text.strip() if child is not None and child.text else default


def dependencies(root):
    dm = root.find(NS + "dependencyManagement")
    deps = dm.find(NS + "dependencies") if dm is not None else None
    return [] if deps is None else deps.findall(NS + "dependency")


def is_import(dep):
    return text(dep, "type", "jar") == "pom" and text(dep, "scope", "compile") == "import"


def signatures(deps):
    return [(text(d, "groupId"), text(d, "artifactId")) for d in deps if not is_import(d)]


def signing_phase(root):
    """Return the phase of the sign-artifacts execution in a POM, or '' if absent."""
    for plugin in root.findall(".//" + NS + "plugin"):
        if text(plugin, "artifactId") == "maven-gpg-plugin":
            for execution in plugin.findall(NS + "executions/" + NS + "execution"):
                if text(execution, "id") == "sign-artifacts":
                    return text(execution, "phase")
    return ""


def main():
    parent = ET.parse(PARENT).getroot()
    bom = ET.parse(BOM).getroot()

    bom_version = text(bom, "version")
    bom_group = text(bom, "groupId")
    bom_artifact = text(bom, "artifactId")

    p = parent.find(NS + "parent")
    check(p is not None, "tenon-parent declares a parent")
    if p is not None:
        check(text(p, "groupId") == bom_group
              and text(p, "artifactId") == bom_artifact,
              "parent points at tenon-dependencies")
        check(text(p, "version") == bom_version,
              "parent version matches BOM version", "parent=%s bom=%s" % (text(p, "version"), bom_version))
        check(text(p, "relativePath") == "tenon-dependencies/pom.xml",
              "relativePath resolves the BOM in the reactor")

    check(bom.find(NS + "parent") is None,
          "tenon-dependencies has no parent (keeps the narrow contract)")
    check(parent.find(NS + "properties") is None,
          "tenon-parent has no duplicated properties block")

    pdeps = dependencies(parent)
    pimports = [text(d, "artifactId") for d in pdeps if is_import(d)]
    check(len(pdeps) == 3 and set(pimports) == UPSTREAM_BOMS,
          "tenon-parent dependencyManagement holds only the 3 upstream BOM imports",
          "found: %s" % pimports)

    bdeps = dependencies(bom)
    bsig = signatures(bdeps)
    check(not any(is_import(d) for d in bdeps),
          "tenon-dependencies contains no upstream BOM imports")
    check(len(bsig) == BOM_ENTRIES,
          "tenon-dependencies manages %d explicit entries" % BOM_ENTRIES,
          "found: %d" % len(bsig))
    check(len(set(bsig)) == len(bsig), "no duplicate managed GAVs")

    internal = [d for d in bdeps if text(d, "groupId") == bom_group]
    check(len(internal) == TENON_MODULES
          and all(text(d, "version") == "${project.version}" for d in internal),
          "%d Tenon modules managed via ${project.version}" % TENON_MODULES,
          "found: %d" % len(internal))

    plugins = {text(x, "artifactId")
               for x in bom.findall(".//" + NS + "plugin")}
    check("central-publishing-maven-plugin" in plugins,
          "BOM keeps its publishing plugin")

    check(signing_phase(parent) == "install" and signing_phase(bom) == "install",
          "GPG signing runs in install, before deploy-phase Central staging",
          "parent=%s bom=%s" % (signing_phase(parent) or "missing", signing_phase(bom) or "missing"))

    if errors:
        print("\nFAILED: %s" % ", ".join(errors))
        return 1
    print("\nOK: tenon-dependencies structure is intact (single source of truth)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
