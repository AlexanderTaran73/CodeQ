"""One portable entry point for local, pre-commit and CI quality checks."""

import argparse
import os
import subprocess
from pathlib import Path

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--system-maven", action="store_true", help="Use Maven already installed on the CI runner")
args = parser.parse_args()
if os.name == "nt":
    launcher = ["cmd.exe", "/d", "/c", "mvn.cmd" if args.system_maven else ".\\mvnw.cmd"]
else:
    launcher = ["mvn"] if args.system_maven else ["sh", "mvnw"]
if args.system_maven:
    subprocess.run([*launcher, "--version"], cwd=root, check=True)
subprocess.run([*launcher, "-B", "-ntp", "clean", "verify"], cwd=root, check=True)
npm = ["cmd.exe", "/d", "/c", "npm.cmd"] if os.name == "nt" else ["npm"]
subprocess.run([*npm, "run", "lint"], cwd=root, check=True)
subprocess.run([*npm, "run", "format:check"], cwd=root, check=True)

