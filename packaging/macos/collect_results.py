#!/usr/bin/env python3
"""Collect the results of the check on a Mac (job check-macos in release.yml) before the release is published.

    python3 packaging/macos/collect_results.py <directory with the macOS files>

GitHub often has no Mac. A job without one ends as "cancelled" or stays in the queue for a long time, so this script
waits for a limited time and does not depend on the result of the job. Only a file with the result and the SHA-256 of
exactly the file to publish counts as a passed check:

    failed check     exit status 1, nothing is published
    no result        a warning, and the release notes say NOT TESTED

Needs the program gh, GH_TOKEN, GITHUB_REPOSITORY and GITHUB_RUN_ID.
"""
from __future__ import annotations

import hashlib
import json
import os
import subprocess
import sys
import tempfile
import time
from pathlib import Path

TARGETS = ("macos-arm64", "macos-x64")
WAIT_MINUTES = 20  # GitHub gives up after 15 minutes without a Mac, and the check itself needs a few minutes


def gh(*args: str) -> str:
    return subprocess.run(["gh", *args], check=True, capture_output=True, text=True).stdout


def job_ended(run: str, target: str) -> bool:
    pages = json.loads(gh("api", "--paginate", "--slurp", f"repos/{os.environ['GITHUB_REPOSITORY']}/actions/runs/{run}/jobs"))
    jobs = [j for page in pages for j in page["jobs"] if j["name"] == f"Start on a Mac ({target})"]
    return bool(jobs) and all(j["status"] == "completed" for j in jobs)


def result(run: str, target: str, sha256: str) -> str | None:
    """passed or failed, or None without a result for exactly this file."""
    with tempfile.TemporaryDirectory() as tmp:
        try:
            gh("run", "download", run, "--repo", os.environ["GITHUB_REPOSITORY"], "--name", f"macos-check-{target}", "--dir", tmp)
        except subprocess.CalledProcessError:
            return None
        state, _, tested = (Path(tmp) / target).read_text().strip().partition(" ")
        return state if tested == sha256 and state in ("passed", "failed") else None


def main() -> None:
    run, files = os.environ["GITHUB_RUN_ID"], {}
    for target in TARGETS:
        path, = Path(sys.argv[1]).glob(f"MyLibreLab-*-{target}")
        files[target] = hashlib.sha256(path.read_bytes()).hexdigest()
    states: dict[str, str | None] = dict.fromkeys(TARGETS)
    end = time.monotonic() + WAIT_MINUTES * 60
    waiting = set(TARGETS)
    while waiting:
        for target in sorted(waiting):
            ended = job_ended(run, target)  # before the download, because the result is stored before the job ends
            states[target] = result(run, target, files[target])
            if states[target] or ended:
                waiting.remove(target)
        if waiting:
            if time.monotonic() > end:
                break
            print(f"waiting for a Mac: {', '.join(sorted(waiting))}", flush=True)
            time.sleep(30)

    text = {"passed": "started and checked on a Mac", "failed": "FAILED on a Mac", None: "NOT TESTED on a Mac"}
    line = "macOS files: built on Linux. " + ", ".join(f"{t}: {text[s]}" for t, s in states.items()) + "."
    print(line)
    for target, state in states.items():
        if state is None:
            print(f"::warning title={target} was not tested::No Mac was available, so nobody has started this file. "
                  "Start it on a Mac before you recommend the release.")
        elif state == "failed":
            print(f"::error title={target} failed on a Mac::See the job Start on a Mac ({target}).")
    for name, content in (("GITHUB_OUTPUT", f"line={line}\n"), ("GITHUB_STEP_SUMMARY", f"### {line}\n")):
        if name in os.environ:
            with open(os.environ[name], "a", encoding="utf-8") as f:
                f.write(content)
    if "failed" in states.values():
        sys.exit(1)


if __name__ == "__main__":
    main()
