"""One portable entry point for local, pre-commit and CI quality checks."""

import os
import subprocess
from pathlib import Path

root = Path(__file__).resolve().parents[1]
if os.name == "nt":
    command = ["cmd.exe", "/d", "/c", ".\\mvnw.cmd", "-B", "-ntp", "verify"]
else:
    command = ["sh", "mvnw", "-B", "-ntp", "verify"]
subprocess.run(command, cwd=root, check=True)
subprocess.run(["node", "--check", "src/main/resources/static/app.js"], cwd=root, check=True)

