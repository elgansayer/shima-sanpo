"""Publish only verified catalog files to the dedicated static site."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile

REMOTE = "https://github.com/elgansayer/shima-courses.git"


def release(directory):
    manifest = (directory / "catalog.json").read_bytes()
    catalog = json.loads(manifest)
    if catalog["version"] != 1 or not catalog["courses"]:
        raise ValueError("Expected a nonempty v1 catalog")
    for course in catalog["courses"]:
        for asset in [course] + ([course["web"]] if "web" in course else []):
            name = asset["path"]
            if not re.fullmatch(r"[a-z0-9-]+-[a-f0-9]{64}\.(json|db)", name):
                raise ValueError(f"Unexpected asset name {name!r}")
            path = directory / name
            if path.is_symlink():
                raise ValueError("Refusing symlink")
            data = path.read_bytes()
            digest = hashlib.sha256(data).hexdigest()
            if digest != asset["sha256"] or digest not in name or len(data) != asset["size"]:
                raise ValueError(f"Bad size or checksum for {name}")
            yield name, data
    yield ".nojekyll", b""
    yield "catalog.json", manifest


def publish(directory, deploy):
    cache = Path.home() / ".cache" / "shima-courses"
    cache.mkdir(parents=True, exist_ok=True)
    # No working copy or application history is included in the publication.
    with tempfile.TemporaryDirectory(dir=cache) as tmp:
        def git(*args, data=None):
            return subprocess.check_output(["git", *args], cwd=tmp, input=data).decode().strip()

        git("init", "--bare", "-q", "-b", "main")
        git("remote", "add", "origin", REMOTE)
        parent = None
        if deploy and git("ls-remote", "origin", "refs/heads/main"):
            git("fetch", "-q", "--depth=1", "--filter=blob:none", "origin", "main")
            parent = git("rev-parse", "FETCH_HEAD")
            # Keep old content-addressed files for clients with cached catalogs.
            git("read-tree", parent)
        count = 0
        for name, data in release(directory):
            blob = git("hash-object", "-w", "--stdin", data=data)
            git("update-index", "--add", "--cacheinfo", f"100644,{blob},{name}")
            count += 1
        print(f"Verified {count - 2} assets")
        if not deploy:
            return
        tree = git("write-tree")
        if parent and tree == git("rev-parse", parent + "^{tree}"):
            print("Already published")
            return
        commit = git("commit-tree", tree, *(["-p", parent] if parent else []),
                     "-m", "Publish verified Shima Sanpo course catalog")
        git("push", "origin", f"{commit}:refs/heads/main")
        print(commit)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--deploy", action="store_true", help="Push to the public course site")
    args = parser.parse_args()
    publish(args.directory, args.deploy)
