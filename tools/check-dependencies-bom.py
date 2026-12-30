#!/usr/bin/env python3
"""Verify that tenon-dependencies stays in sync with tenon-parent.

tenon-dependencies is the public platform BOM. It deliberately does not inherit
tenon-parent (that would leak the parent's expanded dependency management into
every importing application), so its managed dependencies and version properties
are maintained as a separate copy. This check makes the copy verifiable in CI.

Rules:
  1. Both POMs declare the same project version.
  2. Both declare the same values for every property.
  3. After dropping upstream BOM imports (type=pom, scope=import) from the
     parent, both declare exactly the same managed dependency signatures.

Usage: python3 tools/check-dependencies-bom.py
"""

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

NS = "{http://maven.apache.org/POM/4.0.0}"
ROOT = Path(__file__).resolve().parent.parent
PARENT = ROOT / "pom.xml"
BOM = ROOT / "tenon-dependencies" / "pom.xml"


def project_version(root):
    return root.find(NS + "version").text.strip()


def properties(root):
    node = root.find(NS + "properties")
    return {
        child.tag.replace(NS, ""): (child.text or "").strip()
        for child in node
    }


def managed_dependencies(root):
    """Return sorted (groupId, artifactId, version, type, scope, exclusions)."""
    dm = root.find(NS + "dependencyManagement")
    deps = dm.find(NS + "dependencies")
    result = []
    for dep in deps.findall(NS + "dependency"):
        def text(tag, default=""):
            node = dep.find(NS + tag)
            return node.text.strip() if node is not None and node.text else default

        dep_type = text("type", "jar")
        scope = text("scope", "compile")
        if dep_type == "pom" and scope == "import":
            continue  # upstream BOM import, internal reactor build only

        exclusions = []
        exclusions_node = dep.find(NS + "exclusions")
        if exclusions_node is not None:
            for exclusion in exclusions_node.findall(NS + "exclusion"):
                exclusions.append((text_of(exclusion, "groupId"), text_of(exclusion, "artifactId")))

        result.append((
            text("groupId"), text("artifactId"), text("version"),
            dep_type, scope, tuple(exclusions),
        ))
    return sorted(result)


def text_of(node, tag):
    child = node.find(NS + tag)
    return child.text.strip() if child is not None and child.text else ""


def compare(label, left, right, errors):
    if left == right:
        print("OK  %s" % label)
        return
    errors.append(label)
    if isinstance(left, dict):
        for key in sorted(set(left) | set(right)):
            if left.get(key) != right.get(key):
                print("  mismatch %s: parent=%r bom=%r" % (key, left.get(key), right.get(key)))
    else:
        only_parent = [x for x in left if x not in right]
        only_bom = [x for x in right if x not in left]
        for item in only_parent:
            print("  only in tenon-parent:     %s" % (item,))
        for item in only_bom:
            print("  only in tenon-dependencies: %s" % (item,))


def main():
    parent_root = ET.parse(PARENT).getroot()
    bom_root = ET.parse(BOM).getroot()

    errors = []
    pv, bv = project_version(parent_root), project_version(bom_root)
    if pv == bv:
        print("OK  project version: %s" % pv)
    else:
        errors.append("project version")
        print("  version mismatch: parent=%s bom=%s" % (pv, bv))

    compare("properties (%d entries)" % len(properties(parent_root)),
            properties(parent_root), properties(bom_root), errors)

    pm, bm = managed_dependencies(parent_root), managed_dependencies(bom_root)
    compare("managed dependencies (parent=%d, bom=%d)" % (len(pm), len(bm)), pm, bm, errors)

    if errors:
        print("\nFAILED: %s" % ", ".join(errors))
        return 1
    print("\nOK: tenon-dependencies is in sync with tenon-parent")
    return 0


if __name__ == "__main__":
    sys.exit(main())
