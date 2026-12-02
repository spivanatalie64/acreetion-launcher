#!/usr/bin/env python3
"""Merge Android res directories into one, with AAPT-style overlay priority.

Usage: merge_res.py OUT_DIR RES_DIR [RES_DIR...]

Directories are given in INCREASING priority order (later wins), matching
how AAPT overlays library resources with app resources:

- File resources (drawable/, layout/, xml/, ...): a later directory's file
  replaces an earlier file at the same relative path.
- values/*.xml: files are merged element-wise. Top-level elements are keyed
  by (tag, name); on a key collision the later directory's element wins.
  Elements without a name are kept from all directories.

This exists because Gradle source sets reject duplicate file resources
across res.srcDirs, while the generic build must combine the launcher's
res/, the vendored IconLoaderLib res/ and the generic overlay res/.
"""

import os
import shutil
import sys
import xml.etree.ElementTree as ET


def is_values_path(rel):
    parts = rel.split(os.sep)
    return len(parts) == 2 and parts[0].startswith("values") and parts[1].endswith(".xml")


def merge_values_file(paths, out_path):
    """Merge several values XML files (increasing priority) into out_path."""
    merged = {}   # (tag, name) -> element
    order = []    # keys in first-seen order
    unnamed = []  # elements without a name attribute
    for path in paths:
        tree = ET.parse(path)
        for child in tree.getroot():
            name = child.get("name")
            if name is None:
                unnamed.append(child)
                continue
            key = (child.tag, name)
            if key not in merged:
                order.append(key)
            merged[key] = child
    root = ET.Element("resources")
    for key in order:
        root.append(merged[key])
    for child in unnamed:
        root.append(child)
    ET.ElementTree(root).write(out_path, encoding="utf-8", xml_declaration=True)


def main():
    out_dir = sys.argv[1]
    res_dirs = sys.argv[2:]
    if os.path.isdir(out_dir):
        shutil.rmtree(out_dir)
    os.makedirs(out_dir)

    values_groups = {}  # rel path -> [abs paths in priority order]
    for res_dir in res_dirs:
        for dirpath, _dirnames, filenames in os.walk(res_dir):
            for filename in filenames:
                src = os.path.join(dirpath, filename)
                rel = os.path.relpath(src, res_dir)
                dst = os.path.join(out_dir, rel)
                if is_values_path(rel):
                    values_groups.setdefault(rel, []).append(src)
                else:
                    os.makedirs(os.path.dirname(dst), exist_ok=True)
                    shutil.copyfile(src, dst)  # later dirs overwrite
    for rel, paths in values_groups.items():
        dst = os.path.join(out_dir, rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        if len(paths) == 1:
            shutil.copyfile(paths[0], dst)
        else:
            merge_values_file(paths, dst)
    print("merged %d res dirs -> %s (%d values files combined)"
          % (len(res_dirs), out_dir, len(values_groups)))


if __name__ == "__main__":
    main()
