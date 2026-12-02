#!/usr/bin/env python3
"""Generate the generic variant's default workspaces (audit item #17).

Copies res/xml/default_workspace_*.xml files that reference org.lineageos.*
packages into generic/src/main/res/xml/ with those elements removed, so the
generic build never ships dead LineageOS shortcuts/widgets. Files without
LineageOS references are not copied (the base res/ version is used as-is).

An element is removed when its own start-tag attributes reference
org.lineageos; children of kept parents are judged independently.

Usage: python3 generic/tools/clean_workspaces.py
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT_DIR = os.path.join(ROOT, "generic/src/main/res/xml")


def strip_lineage_elements(text):
    lines = text.split("\n")
    removed_lines = set()
    removed = 0
    stack = []  # frames: (tag, start_line, lineage_attr)
    pending = None  # [tag, start_line, accumulated_text]
    i = 0
    while i < len(lines):
        line = lines[i]
        if pending is not None:
            pending[2] += "\n" + line
            stripped = line.rstrip()
            if stripped.endswith("/>"):
                if "org.lineageos" in pending[2]:
                    removed_lines.update(range(pending[1], i + 1))
                    removed += 1
                pending = None
            elif stripped.endswith(">"):
                stack.append((pending[0], pending[1], "org.lineageos" in pending[2]))
                pending = None
            i += 1
            continue
        m = re.match(r"\s*<(/?)([A-Za-z_][\w.-]*)\b", line)
        if not m:
            i += 1
            continue
        closing, tag = m.group(1), m.group(2)
        if closing:
            if stack:
                _, start, lineage_attr = stack.pop()
                if lineage_attr:
                    removed_lines.update(range(start, i + 1))
                    removed += 1
            i += 1
            continue
        stripped = line.rstrip()
        if stripped.endswith("/>"):
            if "org.lineageos" in line:
                removed_lines.add(i)
                removed += 1
            i += 1
            continue
        if stripped.endswith(">"):
            stack.append((tag, i, "org.lineageos" in line))
            i += 1
            continue
        pending = [tag, i, line]
        i += 1
    kept = [line for idx, line in enumerate(lines) if idx not in removed_lines]
    return "\n".join(kept), removed


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    total = 0
    for path in sorted(glob.glob(os.path.join(ROOT, "res/xml/default_workspace_*.xml"))):
        text = open(path).read()
        if "org.lineageos" not in text:
            continue
        cleaned, removed = strip_lineage_elements(text)
        assert "org.lineageos" not in cleaned, f"still dirty: {path}"
        dest = os.path.join(OUT_DIR, os.path.basename(path))
        with open(dest, "w") as fh:
            fh.write(cleaned)
        total += removed
        print(f"{os.path.basename(path)}: removed {removed} element(s) -> {dest}")
    print(f"done, {total} element(s) removed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
