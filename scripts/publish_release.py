#!/usr/bin/env python3
"""
Publishes the current VERSION of greek4geeks to GitHub Releases and uploads the Android APK.
"""

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path

REPO = "kleinski/greek4geeks"
ROOT_DIR = Path(__file__).resolve().parent.parent


def read_version() -> str:
    return (ROOT_DIR / "VERSION").read_text(encoding="utf-8").strip()


def extract_changelog_section(version: str) -> tuple[str, str]:
    changelog = (ROOT_DIR / "CHANGELOG.md").read_text(encoding="utf-8")
    lines = changelog.splitlines()
    heading_re = re.compile(rf"^## \[{re.escape(version)}\](?:\s*-\s*\d{{4}}-\d{{2}}-\d{{2}}\s*[—–-]\s*(.+))?$")

    capturing = False
    subtitle = ""
    section_lines: list[str] = []

    for line in lines:
        if not capturing:
            m = heading_re.match(line.strip())
            if m:
                capturing = True
                subtitle = (m.group(1) or "").strip()
        else:
            if line.strip().startswith("## [") or line.strip().startswith("---"):
                break
            section_lines.append(line)

    body = "\n".join(section_lines).strip()
    if not body:
        body = f"Siehe [CHANGELOG.md](https://github.com/{REPO}/blob/main/CHANGELOG.md) für Details."
    return subtitle, body


def build_release_body(
    version: str,
    changelog_notes: str,
    rel_name: str,
    rel_sha256: str,
    dbg_name: str,
    dbg_sha256: str,
) -> str:
    return f"""## greek4geeks v{version}

{changelog_notes}

---

### Download & Installation (Android 8.0+ / API 26+)
- **Release APK (empfohlen, R8-optimiert):** `{rel_name}`
  - SHA-256: `{rel_sha256}`
- **Debug APK (optional, parallel installierbar unter `.debug`):** `{dbg_name}`
  - SHA-256: `{dbg_sha256}`

Installation per ADB:
```bash
adb install -r {rel_name}
```
"""


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def get_github_token() -> str:
    env_token = os.environ.get("GITHUB_TOKEN", "").strip()
    if env_token:
        return env_token
    proc = subprocess.run(
        ["git", "credential", "fill"],
        input="protocol=https\nhost=github.com\n\n",
        text=True,
        capture_output=True,
        check=True,
    )
    for line in proc.stdout.splitlines():
        if line.startswith("password="):
            return line.split("=", 1)[1].strip()
    raise RuntimeError("Could not obtain GitHub token from GITHUB_TOKEN or git credential helper")


def api_request(
    url: str,
    token: str,
    method: str = "GET",
    data: bytes | None = None,
    content_type: str = "application/json",
) -> dict:
    headers = {
        "Authorization": f"Bearer {token}",
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "greek4geeks-Release-Publisher",
    }
    if data is not None:
        headers["Content-Type"] = content_type
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req) as resp:
        return json.loads(resp.read().decode("utf-8"))


def publish_github_release(version: str, title: str, body: str, assets: list[tuple[Path, str]], dry_run: bool) -> None:
    tag = f"v{version}"
    if dry_run:
        print(f"[dry-run] Would publish GitHub release {tag}: {title}")
        for path, _ in assets:
            print(f"[dry-run]   asset: {path.name} ({path.stat().st_size / (1024 * 1024):.1f} MB)")
        return

    token = get_github_token()
    base_url = f"https://api.github.com/repos/{REPO}/releases"

    try:
        release = api_request(f"{base_url}/tags/{tag}", token)
        print(f"Found existing release for {tag}, updating...")
        payload = json.dumps({
            "tag_name": tag,
            "name": title,
            "body": body,
            "draft": False,
            "prerelease": False,
        }).encode("utf-8")
        release = api_request(f"{base_url}/{release['id']}", token, method="PATCH", data=payload)
    except urllib.error.HTTPError as e:
        if e.code == 404:
            print(f"Creating new release for {tag}...")
            payload = json.dumps({
                "tag_name": tag,
                "target_commitish": "main",
                "name": title,
                "body": body,
                "draft": False,
                "prerelease": False,
            }).encode("utf-8")
            release = api_request(base_url, token, method="POST", data=payload)
        else:
            print(f"HTTP Error {e.code}: {e.read().decode('utf-8', errors='replace')}", file=sys.stderr)
            sys.exit(1)

    upload_url_template = release["upload_url"].split("{")[0]
    existing_assets = {a["name"]: a["id"] for a in release.get("assets", [])}

    for path, mime in assets:
        if path.name in existing_assets:
            asset_id = existing_assets[path.name]
            print(f"Deleting existing asset {path.name} ({asset_id})...")
            req = urllib.request.Request(
                f"{base_url}/assets/{asset_id}",
                headers={
                    "Authorization": f"Bearer {token}",
                    "Accept": "application/vnd.github+json",
                    "User-Agent": "greek4geeks-Release-Publisher",
                },
                method="DELETE",
            )
            with urllib.request.urlopen(req):
                pass
        print(f"Uploading {path.name} ({path.stat().st_size / (1024 * 1024):.1f} MB)...")
        upload_url = f"{upload_url_template}?name={path.name}"
        asset_resp = api_request(upload_url, token, method="POST", data=path.read_bytes(), content_type=mime)
        print(f"  ✓ {asset_resp['browser_download_url']}")

    print(f"\nRelease published: {release['html_url']}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Publish greek4geeks release to GitHub Releases.")
    parser.add_argument("--dry-run", action="store_true", help="Print planned actions without publishing")
    args = parser.parse_args()

    version = read_version()
    subtitle, notes = extract_changelog_section(version)
    title = f"greek4geeks v{version} — {subtitle}" if subtitle else f"greek4geeks v{version}"

    apk_rel = ROOT_DIR / f"greek4geeks-{version}-android-release.apk"
    apk_dbg = ROOT_DIR / f"greek4geeks-{version}-android-debug.apk"
    for p in (apk_rel, apk_dbg):
        if not p.is_file():
            raise FileNotFoundError(f"Missing release artifact: {p}")

    rel_sha256 = sha256_file(apk_rel)
    dbg_sha256 = sha256_file(apk_dbg)
    body = build_release_body(version, notes, apk_rel.name, rel_sha256, apk_dbg.name, dbg_sha256)
    assets = [
        (apk_rel, "application/vnd.android.package-archive"),
        (apk_dbg, "application/vnd.android.package-archive"),
    ]

    print(f"Preparing greek4geeks v{version} (release sha256: {rel_sha256[:16]}..., debug sha256: {dbg_sha256[:16]}...)")
    publish_github_release(version, title, body, assets, dry_run=args.dry_run)


if __name__ == "__main__":
    main()
