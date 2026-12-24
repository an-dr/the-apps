"""Prints line coverage per file from Kover's report. With --missed, also the lines no test reaches."""
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
rows, covered, total = [], 0, 0
for package in root.iter("package"):
    for source in package.iter("sourcefile"):
        lines = [(int(l.get("nr")), int(l.get("ci")) > 0) for l in source.iter("line")]
        hit = sum(ok for _, ok in lines)
        covered, total = covered + hit, total + len(lines)
        spans = []
        for nr, ok in lines:
            if ok:
                spans.append(None)
            elif spans and spans[-1]:
                spans[-1][1] = nr
            else:
                spans.append([nr, nr])
        missed = " ".join(f"{a}-{b}" if a != b else str(a) for a, b in filter(None, spans))
        rows.append((len(lines) - hit, hit, len(lines), source.get("name"), missed))
for miss, hit, n, name, missed in sorted(rows, reverse=True):
    print(f"COV {100 * hit / max(n, 1):5.1f}%  {hit:4}/{n:<4} {name}")
    if "--missed" in sys.argv and missed:
        print(f"COV      missed: {missed}")
print(f"COV TOTAL {100 * covered / total:.1f}% ({covered}/{total} lines)")
