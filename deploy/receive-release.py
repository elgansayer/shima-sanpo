#!/usr/bin/env python3
"""Accept a website archive using the VPS's restricted deployment SSH key."""

import fcntl
import gzip
import os
from pathlib import Path
import re
import shutil
import sys
import tarfile
import tempfile

ROOT = Path("/srv/shima-sanpo")
RELEASE_NAME = re.compile(r"[0-9a-f]{40}-[a-z0-9_]+")
REQUIRED_FILES = (
    "index.html",
    "worker.js",
    "course/ja.js",
    "assets/icon.png",
    "assets/island_day.webp",
    "assets/island_night.webp",
    "assets/otter_boat.webp",
    "assets/otter_book.webp",
    "dictionary/manifest.json",
    "dictionary/ja-teaching.json",
    "dictionary/packs/index.json",
    "dictionary/packs/ja-jmdict-common.jsonl.gz",
)


def static_file_filter(member, destination):
    if not (member.isfile() or member.isdir()):
        raise tarfile.FilterError(f"Only directories and regular files are accepted: {member.name}")
    return tarfile.data_filter(member, destination)


def deploy(stream, root, revision):
    releases = root / "releases"
    releases.mkdir(exist_ok=True)
    with (root / ".deploy.lock").open("ab") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        with tempfile.TemporaryDirectory(dir=root, prefix=".incoming-") as incoming:
            staging = Path(incoming)
            site = staging / "site"
            site.mkdir()
            with gzip.GzipFile(fileobj=stream) as compressed:
                with tarfile.open(fileobj=compressed, mode="r|") as archive:
                    archive.extractall(site, filter=static_file_filter)
                # Read to EOF to validate the gzip trailer before activating the release.
                while compressed.read(1024 * 1024):
                    pass

            for filename in REQUIRED_FILES:
                asset = site / filename
                if not asset.is_file() or asset.stat().st_size == 0:
                    raise ValueError(f"Missing required website file: {filename}")
            (site / "deployment.txt").write_text(f"{revision}\n", encoding="ascii")

            suffix = staging.name.removeprefix(".incoming-")
            release = releases / f"{revision}-{suffix}"
            os.utime(site)
            site.rename(release)
            next_release = staging / "current"
            next_release.symlink_to(release.relative_to(root), target_is_directory=True)
            os.replace(next_release, root / "current")

        older_releases = [
            candidate
            for candidate in releases.iterdir()
            if candidate != release
            and RELEASE_NAME.fullmatch(candidate.name)
            and not candidate.is_symlink()
            and candidate.is_dir()
        ]
        older_releases.sort(key=lambda candidate: candidate.stat().st_mtime_ns, reverse=True)
        for candidate in older_releases[2:]:
            shutil.rmtree(candidate)

    print(f"Activated {revision}")


def main():
    command = os.environ.get("SSH_ORIGINAL_COMMAND", "")
    match = re.fullmatch(r"deploy ([0-9a-f]{40})", command)
    if not match:
        sys.exit("Expected a deploy command with a full Git commit SHA.")

    os.umask(0o022)
    deploy(sys.stdin.buffer, ROOT, match[1])


if __name__ == "__main__":
    main()
