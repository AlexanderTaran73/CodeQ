#!/usr/bin/env python3
"""Measure a compiled project using JaCoCo XML, JDK jdeps and source files.

This tool deliberately does not infer defects from lint or review findings.
Run the same build, tests and this script for each preserved project version.
Only the Python standard library is required.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import statistics
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


PACKAGE = "ru.codeq.recipes"
PACKAGE_PATH = PACKAGE.replace(".", "/")
COUNTER_TYPES = ("INSTRUCTION", "BRANCH", "LINE", "COMPLEXITY", "METHOD", "CLASS")


def fail(message: str) -> None:
    raise ValueError(message)


def counter_values(element: ET.Element) -> dict[str, dict[str, int | float | None]]:
    """Read direct counters only: descendant counters would double count."""
    result = {}
    for kind in COUNTER_TYPES:
        counter = element.find(f"counter[@type='{kind}']")
        covered = int(counter.get("covered", "0")) if counter is not None else 0
        missed = int(counter.get("missed", "0")) if counter is not None else 0
        total = covered + missed
        result[kind] = {
            "covered": covered,
            "missed": missed,
            "total": total,
            "covered_ratio": round(covered / total, 6) if total else None,
        }
    return result


def sum_counters(elements: list[ET.Element]) -> dict:
    result = {kind: {"covered": 0, "missed": 0} for kind in COUNTER_TYPES}
    for element in elements:
        for kind, values in counter_values(element).items():
            result[kind]["covered"] += values["covered"]
            result[kind]["missed"] += values["missed"]
    for values in result.values():
        total = values["covered"] + values["missed"]
        values["total"] = total
        values["covered_ratio"] = round(values["covered"] / total, 6) if total else None
    return result


def distribution(values: list[int]) -> dict:
    if not values:
        return {"method_count": 0, "sum": 0, "mean": None, "median": None, "max": None}
    return {
        "method_count": len(values),
        "sum": sum(values),
        "mean": round(statistics.mean(values), 6),
        "median": statistics.median(values),
        "max": max(values),
    }


def is_business_class(class_name: str) -> bool:
    simple_name = class_name.rsplit("/", 1)[-1].split("$", 1)[0]
    return simple_name.endswith(("Service", "Matcher"))


def read_jacoco(path: Path, compiled_names: set[str]) -> dict:
    report = ET.parse(path).getroot()
    if report.tag != "report":
        fail(f"Expected a JaCoCo <report> in {path}.")
    packages = [
        package
        for package in report.findall(".//package")
        if package.get("name", "") == PACKAGE_PATH
        or package.get("name", "").startswith(PACKAGE_PATH + "/")
    ]
    classes = [item for package in packages for item in package.findall("class")]
    if not classes:
        fail(f"No JaCoCo classes for {PACKAGE}; generate coverage before measuring.")
    unknown_classes = {
        item.get("name", "").replace("/", ".") for item in classes
    } - compiled_names
    if unknown_classes:
        fail("JaCoCo contains missing compiled classes: " + ", ".join(sorted(unknown_classes)))
    coverage = sum_counters(packages)
    if not coverage["INSTRUCTION"]["total"] or not coverage["LINE"]["total"]:
        fail("JaCoCo has no production instructions/lines; zero coverage is not assumed.")

    all_complexities = []
    ordinary_complexities = []
    business_complexities = []
    class_results = []
    for item in sorted(classes, key=lambda value: value.get("name", "")):
        class_name = item.get("name", "")
        business = is_business_class(class_name)
        methods = []
        for method in item.findall("method"):
            complexity = method.find("counter[@type='COMPLEXITY']")
            if complexity is None:
                # Abstract/native methods have no control flow to measure.
                continue
            total = int(complexity.get("covered", "0")) + int(
                complexity.get("missed", "0")
            )
            name = method.get("name", "")
            ordinary = name not in {"<init>", "<clinit>"}
            all_complexities.append(total)
            if ordinary:
                ordinary_complexities.append(total)
                if business:
                    business_complexities.append(total)
            methods.append(
                {
                    "name": name,
                    "descriptor": method.get("desc", ""),
                    "source_line": int(method.get("line")) if method.get("line") else None,
                    "complexity": total,
                    "constructor_or_initializer": not ordinary,
                }
            )
        class_results.append(
            {
                "class": class_name.replace("/", "."),
                "business_scope": business,
                "counters": counter_values(item),
                "methods": sorted(methods, key=lambda value: (value["name"], value["descriptor"])),
            }
        )
    business_classes = [item for item in classes if is_business_class(item.get("name", ""))]
    if not business_classes:
        fail("No *Service or *Matcher business classes found in the coverage report.")
    return {
        "coverage": coverage,
        "complexity_all_methods": distribution(all_complexities),
        "complexity_ordinary_methods": distribution(ordinary_complexities),
        "business": {
            "class_names": sorted(item.get("name", "").replace("/", ".") for item in business_classes),
            "coverage_sum_of_class_counters": sum_counters(business_classes),
            "complexity_ordinary_methods": distribution(business_complexities),
        },
        "classes": class_results,
    }


def java_code_lines(source: str) -> int:
    """Approximate physical SLOC with string-aware comment removal.

    Java's Unicode-escape preprocessing is intentionally not emulated. This is
    an explicit source-size approximation, not a compiler or a complexity tool.
    Nonblank lines inside text blocks count as source lines.
    """
    state = "code"
    count = 0
    for line in source.splitlines():
        index = 0
        has_code = state in {"string", "character", "text_block"} and bool(line.strip())
        while index < len(line):
            char = line[index]
            if state == "block_comment":
                end = line.find("*/", index)
                if end < 0:
                    break
                state = "code"
                index = end + 2
            elif state in {"string", "character"}:
                has_code = True
                quote = '"' if state == "string" else "'"
                if char == "\\":
                    index += 2
                elif char == quote:
                    state = "code"
                    index += 1
                else:
                    index += 1
            elif state == "text_block":
                if not char.isspace():
                    has_code = True
                if char == "\\":
                    index += 2
                elif line.startswith('"""', index):
                    state = "code"
                    index += 3
                else:
                    index += 1
            elif char.isspace():
                index += 1
            elif line.startswith("//", index):
                break
            elif line.startswith("/*", index):
                state = "block_comment"
                index += 2
            elif line.startswith('"""', index):
                has_code = True
                state = "text_block"
                index += 3
            elif char in {'"', "'"}:
                has_code = True
                state = "string" if char == '"' else "character"
                index += 1
            else:
                has_code = True
                index += 1
        count += int(has_code)
    return count


def source_metrics(source_root: Path) -> dict:
    files = sorted(source_root.rglob("*.java"))
    if not files:
        fail(f"No production Java sources in {source_root}.")
    result = []
    manifest = hashlib.sha256()
    for path in files:
        raw = path.read_bytes()
        relative = path.relative_to(source_root).as_posix()
        digest = hashlib.sha256(raw).hexdigest()
        manifest.update(f"{relative}\0{digest}\n".encode("utf-8"))
        source = raw.decode("utf-8-sig")
        result.append(
            {
                "file": relative,
                "physical_lines": len(source.splitlines()),
                "approximate_sloc": java_code_lines(source),
                "sha256": digest,
            }
        )
    total = sum(item["approximate_sloc"] for item in result)
    if not total:
        fail("Production source SLOC is zero; defect density cannot be measured.")
    return {
        "source_file_count": len(files),
        "physical_lines": sum(item["physical_lines"] for item in result),
        "approximate_sloc": total,
        "source_manifest_sha256": manifest.hexdigest(),
        "files": result,
    }


def compiled_classes(classes_root: Path) -> tuple[set[str], str]:
    classes = sorted((classes_root / PACKAGE_PATH).rglob("*.class"))
    if not classes:
        fail(f"No compiled production classes for {PACKAGE} in {classes_root}.")
    names = set()
    manifest = hashlib.sha256()
    for path in classes:
        relative = path.relative_to(classes_root).as_posix()
        names.add(relative.removesuffix(".class").replace("/", "."))
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        manifest.update(f"{relative}\0{digest}\n".encode("utf-8"))
    return names, manifest.hexdigest()


def find_jdeps(java_home: Path | None) -> str:
    if java_home is not None:
        executable = java_home / "bin" / ("jdeps.exe" if os.name == "nt" else "jdeps")
        if not executable.is_file():
            fail(f"jdeps is missing from Java home: {executable}.")
        return str(executable.resolve())
    executable = shutil.which("jdeps")
    if executable is None:
        fail("jdeps was not found. Set JAVA_HOME to a JDK or pass --java-home.")
    return executable


def run_jdeps(executable: str, classes_root: Path, names: set[str]) -> dict:
    command = [
        executable,
        "--multi-release", "21",
        "-verbose:class",
        "-filter:none",
        "--ignore-missing-deps",
        "--class-path", str(classes_root),
        str(classes_root),
    ]
    process = subprocess.run(command, capture_output=True, text=True, timeout=120, check=False)
    if process.returncode:
        fail(f"jdeps failed ({process.returncode}): {process.stderr.strip() or process.stdout.strip()}")
    edges = set()
    rows = 0
    unresolved_external_rows = 0
    for line in process.stdout.splitlines():
        match = re.match(r"^\s+(\S+)\s+->\s+(\S+)(?:\s+.*)?$", line)
        if match is None or match[1] not in names:
            continue
        source, target = match[1], match[2]
        rows += 1
        if target.startswith(PACKAGE + ".") and target not in names:
            fail(f"jdeps references an absent internal class: {target}.")
        if target in names and source != target:
            edges.add((source, target))
        if target not in names and line.rstrip().endswith("not found"):
            unresolved_external_rows += 1
    if not rows:
        fail("jdeps returned no production dependency rows; coupling is not assumed to be zero.")
    out_neighbors = {name: set() for name in names}
    in_neighbors = {name: set() for name in names}
    for source, target in edges:
        out_neighbors[source].add(target)
        in_neighbors[target].add(source)
    version = subprocess.run(
        [executable, "--version"], capture_output=True, text=True, timeout=10, check=False
    )
    if version.returncode:
        fail("jdeps --version failed; cannot record the measurement tool version.")
    return {
        "jdeps_version": version.stdout.strip(),
        "options": command[1:],
        "class_count_including_nested_classes": len(names),
        "dependency_rows_read": rows,
        "unresolved_external_dependency_rows": unresolved_external_rows,
        "internal_directed_edge_count": len(edges),
        "mean_internal_fan_out": round(len(edges) / len(names), 6),
        "max_internal_fan_out": max(len(value) for value in out_neighbors.values()),
        "max_internal_fan_in": max(len(value) for value in in_neighbors.values()),
        "classes": [
            {
                "class": name,
                "internal_fan_out": len(out_neighbors[name]),
                "internal_fan_in": len(in_neighbors[name]),
                "depends_on": sorted(out_neighbors[name]),
            }
            for name in sorted(names)
        ],
        "edges": [{"from": source, "to": target} for source, target in sorted(edges)],
    }


def nonnegative_int(value: str) -> int:
    number = int(value)
    if number < 0:
        raise argparse.ArgumentTypeError("must be nonnegative")
    return number


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--label", required=True, choices=("mvp", "final"))
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--jacoco", type=Path, default=Path("target/site/jacoco/jacoco.xml"))
    parser.add_argument("--classes", type=Path, default=Path("target/classes"))
    parser.add_argument("--sources", type=Path, default=Path("src/main/java"))
    parser.add_argument("--confirmed-defects", type=nonnegative_int, default=0)
    default_java_home = Path(os.environ["JAVA_HOME"]) if os.environ.get("JAVA_HOME") else None
    parser.add_argument("--java-home", type=Path, default=default_java_home)
    args = parser.parse_args()
    try:
        if not args.jacoco.is_file():
            fail(f"Missing JaCoCo XML: {args.jacoco}. Run the coverage-enabled build first.")
        if not args.classes.is_dir():
            fail(f"Missing compiled classes: {args.classes}. Compile production code first.")
        if not args.sources.is_dir():
            fail(f"Missing production sources: {args.sources}.")
        names, class_manifest = compiled_classes(args.classes)
        sources = source_metrics(args.sources)
        jacoco = read_jacoco(args.jacoco, names)
        coupling = run_jdeps(find_jdeps(args.java_home), args.classes, names)
        result = {
            "format_version": 1,
            "label": args.label,
            "methodology": {
                "production_scope": f"{PACKAGE} and subpackages; tests and measurement scripts excluded",
                "complexity": "JaCoCo bytecode COMPLEXITY: covered + missed per concrete method; exception handlers do not add branches",
                "ordinary_methods": "All JaCoCo-reported production methods except <init> and <clinit>; DTOs are not manually excluded",
                "business_scope": "Production classes whose outer simple name ends with Service or Matcher; nested classes included",
                "coverage": "Overall counters are summed at package level; business counters are summed at class level and may double-count shared source lines of nested classes",
                "coupling": "Unique directed references between compiled production classes from jdeps; self references excluded, nested classes are separate nodes",
                "coupling_limitations": "Static bytecode dependencies only; external libraries excluded from the metric; runtime reflection/DI behavior and cohesion are not measured",
                "source_size": "Approximate physical nonblank Java code lines after string-aware comment removal; Unicode-escape preprocessing is not emulated; nonblank text-block lines count",
                "defects": "Caller-supplied count of unresolved confirmed behavioral defects at this version; justify in REVIEW.md; lint and maintainability findings are not automatically defects",
                "comparison": "Use identical JDK/compiler/JaCoCo/script versions and test scenarios; run a fresh build before each measurement; report added tests and behavior-changing bug fixes separately",
                "sources": {
                    "jacoco_counters": "https://www.jacoco.org/jacoco/trunk/doc/counters.html",
                    "jacoco_xml_format": "https://github.com/jacoco/jacoco/blob/master/org.jacoco.report/src/org/jacoco/report/xml/report.dtd",
                    "jdeps": "https://docs.oracle.com/en/java/javase/21/docs/specs/man/jdeps.html",
                },
            },
            "inputs": {
                "jacoco_xml": args.jacoco.as_posix(),
                "jacoco_xml_sha256": hashlib.sha256(args.jacoco.read_bytes()).hexdigest(),
                "classes_root": args.classes.as_posix(),
                "compiled_classes_manifest_sha256": class_manifest,
                "sources_root": args.sources.as_posix(),
                "metrics_script_sha256": hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
            },
            "source_size": sources,
            "jacoco": jacoco,
            "coupling": coupling,
            "confirmed_defects": {
                "count": args.confirmed_defects,
                "denominator_approximate_production_sloc": sources["approximate_sloc"],
                "density_per_kloc": round(args.confirmed_defects * 1000 / sources["approximate_sloc"], 6),
            },
        }
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print(f"Metrics written to {args.output}")
        return 0
    except (OSError, ValueError, ET.ParseError, subprocess.TimeoutExpired) as error:
        print(f"Measurement failed: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
