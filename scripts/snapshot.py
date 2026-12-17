"""Preserve the accepted initial MVP without initializing a Git repository."""

import argparse
import hashlib
import json
from datetime import datetime, timezone
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", default="snapshots/mvp-source.zip")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    destination = root / args.output
    manifest_path = destination.with_suffix(".manifest.json")
    checksum_path = destination.with_suffix(".sha256")
    if any(path.exists() for path in (destination, manifest_path, checksum_path)):
        raise SystemExit("Snapshot already exists; refusing to overwrite the MVP.")
    paths = []
    for folder in ("src", "scripts", ".mvn"):
        paths.extend(path for path in (root / folder).rglob("*") if path.is_file())
    for name in ("pom.xml", "mvnw", "mvnw.cmd", "Dockerfile", "compose.yaml",
                 ".gitignore", ".gitattributes", ".dockerignore", "README.md", "SPEC.md"):
        path = root / name
        if not path.is_file():
            raise SystemExit(f"Required MVP file missing: {name}")
        paths.append(path)
    paths = sorted(path for path in paths if "__pycache__" not in path.parts)
    destination.parent.mkdir(parents=True, exist_ok=True)
    files = {}
    with ZipFile(destination, "x", compression=ZIP_DEFLATED) as archive:
        for path in paths:
            relative = path.relative_to(root).as_posix()
            archive.write(path, relative)
            files[relative] = hashlib.sha256(path.read_bytes()).hexdigest()
    digest = hashlib.sha256(destination.read_bytes()).hexdigest()
    manifest_path.write_text(json.dumps({
        "created_at_utc": datetime.now(timezone.utc).isoformat(),
        "description": "Working AI-generated MVP, before review fixes and refactoring",
        "archive": destination.name,
        "sha256": digest,
        "files": files,
    }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    checksum_path.write_text(f"{digest}  {destination.name}\n", encoding="utf-8")
    print(f"Preserved {len(files)} files: {destination.relative_to(root)}")
    print(f"SHA256: {digest}")


if __name__ == "__main__":
    main()
