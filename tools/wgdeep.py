#!/usr/bin/env python3
"""Lists WorldGuard 6 regions that stop at Y 0 or at Y 255 in worlds that go beyond them (read-only, changes nothing).

    tools/wgdeep.py <server dir> [--world world] [--floor -64] [--ceiling 320]

WorldGuard regions are 3D. Before Akashic Bellow, a region drawn "from bedrock to sky" goes from Y 0 to 255, so it does
not protect the new layers. This report shows each such region and the WorldEdit/WorldGuard commands that extend it
in game (run them with the WorldEdit agent active, so the selection is not clamped to 0..255):

    //pos1 <x>,<floor>,<z>   //pos2 <x>,<ceiling - 1>,<z>   /rg redefine <id>     (standing in that world)

Only the end that touches the old limit is extended. Regions that touch neither (built for a specific height) are
listed apart and are left as they are.
Only the YAML storage (worlds/<world>/regions.yml) is read; with `sql.use: true` query the database instead.
"""
import argparse
import os
import re
import sys

NUM = r"(-?[\d.]+(?:[eE][-+]?\d+)?)"  # SnakeYAML writes large doubles as 3.0E7
REGION = re.compile(r"^    (\S.*):\s*$")
CORNER = re.compile(r"^        (min|max): \{x: " + NUM + r", y: " + NUM + r", z: " + NUM + r"\}")
POLY_Y = re.compile(r"^        (min-y|max-y): (-?\d+)")
TYPE = re.compile(r"^        type: (\S+)")


def unquote(key):
    """A YAML mapping key as written by SnakeYAML: plain, 'single' ('' is a quote) or "double" quoted."""
    if len(key) >= 2 and key[0] == key[-1] == "'":
        return key[1:-1].replace("''", "'")
    if len(key) >= 2 and key[0] == key[-1] == '"':
        return key[1:-1].encode().decode("unicode_escape")
    return key


def regions(path):
    out, cur = [], None
    with open(path, encoding="utf-8") as f:
        for line in f:
            m = REGION.match(line)
            if m:
                cur = {"id": unquote(m.group(1)), "type": None}
                out.append(cur)
                continue
            if cur is None:
                continue
            m = CORNER.match(line)
            if m:
                cur[m.group(1)] = tuple(float(v) for v in m.group(2, 3, 4))
                continue
            m = POLY_Y.match(line)
            if m:
                cur[m.group(1)] = int(m.group(2))
                continue
            m = TYPE.match(line)
            if m:
                cur["type"] = m.group(1)
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("server")
    ap.add_argument("--world", default="world", help="Bukkit world name with the deep layer (default: world)")
    ap.add_argument("--floor", type=int, default=-64, help="Bellow floor of that world (default: -64)")
    ap.add_argument("--ceiling", type=int, default=320, help="general.maxY of that world (default: 320)")
    a = ap.parse_args()
    path = os.path.join(a.server, "plugins", "WorldGuard", "worlds", a.world, "regions.yml")
    if not os.path.isfile(path):
        sys.exit("no " + path)
    old_limits, other = [], []

    def bottom(y):
        return a.floor if y == 0 else y

    def top(y):
        return a.ceiling - 1 if y in (255, 256) else y

    def stops(lo, hi):
        return bottom(lo) != lo or top(hi) > hi

    for r in regions(path):
        if r["type"] == "cuboid" and "min" in r and "max" in r:
            lo, hi = r["min"], r["max"]
            (old_limits if stops(lo[1], hi[1]) else other).append(
                (r, "cuboid y %d..%d" % (lo[1], hi[1]),
                 "//pos1 %d,%d,%d  //pos2 %d,%d,%d  /rg redefine %s"
                 % (lo[0], bottom(lo[1]), lo[2], hi[0], top(hi[1]), hi[2], r["id"])))
        elif r["type"] == "poly2d" and "min-y" in r:
            (old_limits if stops(r["min-y"], r["max-y"]) else other).append(
                (r, "poly2d y %d..%d" % (r["min-y"], r["max-y"]),
                 "/rg select %s  //expand vert  /rg redefine %s" % (r["id"], r["id"])))
        else:
            # a cuboid or polygon whose heights were not understood must not pass for "left as it is"
            unknown = r["type"] in ("cuboid", "poly2d")
            other.append((r, (r["type"] or "?") + (" (heights not parsed: check by hand)" if unknown else ""), ""))
    print("%s (Y %d..%d)" % (path, a.floor, a.ceiling - 1))
    print("\nStop at Y 0 or 255 (do not protect beyond it): %d" % len(old_limits))
    for r, shape, fix in old_limits:
        print("  %-24s %-22s %s" % (r["id"], shape, fix))
    print("\nOther regions (left as they are): %d" % len(other))
    for r, shape, _ in other:
        print("  %-24s %s" % (r["id"], shape))


if __name__ == "__main__":
    main()
