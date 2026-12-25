"""Resolve and guard a one-shot Android release. No tag is created until `tag` is called.

The main-branch workflow only starts from an explicitly changed release request.
Normal v* tag pushes continue to use the same signed-build path.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

VERSION = re.compile(r"[0-9]+\.[0-9]+\.[0-9]+(?:-[A-Za-z0-9]+(?:[.-][A-Za-z0-9]+)*)?\Z")
COMMIT = re.compile(r"[a-f0-9]{40}\Z")
ASSETS = {
    "app-release-5389603d33d0972a46fd9a89bead147668147d509268a79416693216f9e5593a.apk",
    "app-release-0bc826aa0617155349786f1b0669f8f1e9aaa0613456d21295a0cdfa469e9cde.apk",
}


class ReleaseError(ValueError):
    pass


def resolve(event: str, ref: str, gradle: str, marker: str | None) -> dict[str, str]:
    if event != "push":
        raise ReleaseError("Android release is only allowed for an explicit main/marker or version-tag push.")
    names = re.findall(r'^\s*versionName\s*=\s*"([^"\n]+)"\s*$', gradle, re.MULTILINE)
    codes = re.findall(r'^\s*versionCode\s*=\s*([0-9]+)\s*$', gradle, re.MULTILINE)
    if len(names) != 1 or len(codes) != 1 or not VERSION.fullmatch(names[0]) or not 0 < int(codes[0]) <= 2_100_000_000:
        raise ReleaseError("Source must declare exactly one valid versionName and versionCode.")
    version, code = names[0], codes[0]
    expected = "v" + version
    if ref == "refs/heads/main":
        try:
            request = json.loads(marker or "", object_pairs_hook=unique_fields)
        except (ValueError, TypeError):
            raise ReleaseError("Main release requires a valid explicit release request marker.") from None
        if (not isinstance(request, dict) or set(request) != {"tag", "versionCode"}
                or request["tag"] != expected or type(request["versionCode"]) is not int
                or str(request["versionCode"]) != code):
            raise ReleaseError("Release marker does not exactly match the source version name/code.")
        allow_create = "true"
    elif ref == "refs/tags/" + expected:
        allow_create = "false"
    else:
        raise ReleaseError("Requested tag does not match the exact source version or ref is not authorized.")
    return {"tag": expected, "version_name": version, "version_code": code, "allow_create": allow_create}


def unique_fields(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ReleaseError("Duplicate release request key.")
        result[key] = value
    return result


class GitHubApi:
    def __init__(self):
        repo = os.environ.get("GITHUB_REPOSITORY", "")
        token = os.environ.get("GH_TOKEN", "")
        if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo) or not token:
            raise ReleaseError("GitHub repository/token not available to release guard.")
        self.base = os.environ.get("GITHUB_API_URL", "https://api.github.com").rstrip("/") + "/repos/" + repo
        self.token = token

    def request(self, method: str, path: str, data=None):
        req = urllib.request.Request(self.base + path, method=method,
            data=json.dumps(data).encode() if data is not None else None,
            headers={"Authorization": "Bearer " + self.token,
                     "Accept": "application/vnd.github+json", "Content-Type": "application/json",
                     "X-GitHub-Api-Version": "2022-11-28"})
        try:
            with urllib.request.urlopen(req, timeout=30) as response:
                return response.status, json.load(response)
        except urllib.error.HTTPError as response:
            if response.code in {404, 422}:
                response.close()
                return response.code, None
            raise ReleaseError(f"GitHub API {method} returned HTTP {response.code}; refusing to assume absence or retry a write.") from None


def tag_commit(api, tag: str) -> str | None:
    status, body = api.request("GET", "/git/ref/tags/" + urllib.parse.quote(tag, safe=""))
    if status == 404:
        return None
    if status != 200 or not isinstance(body, dict):
        raise ReleaseError("Could not inspect existing tag.")
    obj = body.get("object", {})
    for _ in range(6):
        sha, kind = obj.get("sha", ""), obj.get("type", "")
        if not isinstance(sha, str) or not COMMIT.fullmatch(sha):
            raise ReleaseError("Existing tag has an invalid object SHA.")
        if kind == "commit":
            return sha
        if kind != "tag":
            raise ReleaseError("Existing tag does not reference a commit.")
        code, tagged = api.request("GET", "/git/tags/" + sha)
        if code != 200 or not isinstance(tagged, dict):
            raise ReleaseError("Could not peel an annotated tag.")
        obj = tagged.get("object", {})
    raise ReleaseError("Existing tag has too many indirections.")


def exact_release(api, tag: str):
    status, body = api.request("GET", "/releases/tags/" + urllib.parse.quote(tag, safe=""))
    if status == 200 and isinstance(body, dict):
        if body.get("tag_name") != tag:
            raise ReleaseError("GitHub returned a different release tag.")
        return body
    if status != 404:
        raise ReleaseError("Could not inspect existing release.")
    # Draft releases may not be returned by releases/tags on every API version.
    # Explicitly inspect authenticated metadata, never overwrite an old draft.
    for page in range(1, 11):
        code, releases = api.request("GET", f"/releases?per_page=100&page={page}")
        if code != 200 or not isinstance(releases, list):
            raise ReleaseError("Could not inspect release inventory.")
        found = [item for item in releases if item.get("tag_name") == tag]
        if len(found) > 1:
            raise ReleaseError("More than one release matches the requested tag.")
        if found:
            return found[0]
        if len(releases) < 100:
            return None
    raise ReleaseError("Could not exhaust release inventory safely.")


def check(api, tag: str, source: str, allow_create: bool) -> bool:
    """Read-only release preflight. True means the verified release already exists."""
    if not tag.startswith("v") or not VERSION.fullmatch(tag[1:]) or not COMMIT.fullmatch(source):
        raise ReleaseError("Invalid release tag or source SHA.")
    current = tag_commit(api, tag)
    if current is not None and current != source:
        raise ReleaseError("Existing tag points to a different commit; it will not be moved.")
    if current is None and not allow_create:
        raise ReleaseError("Tag push requires an existing exact tag.")
    release = exact_release(api, tag)
    if release is None:
        return False
    if current is None:
        raise ReleaseError("Existing release has no exact tag; refusing to create or overwrite it.")
    if release.get("draft") is not False:
        raise ReleaseError("A draft release already exists; inspect it instead of overwriting assets.")
    uploaded = {item.get("name") for item in release.get("assets", [])
                if item.get("state") == "uploaded" and type(item.get("size")) is int and item["size"] > 0}
    if not ASSETS.issubset(uploaded):
        raise ReleaseError("Existing release is incomplete; refusing to overwrite any release assets.")
    return True


def create_exact_tag(api, tag: str, source: str, allow_create: bool) -> bool:
    if check(api, tag, source, allow_create):
        return True
    if tag_commit(api, tag) is None:
        if not allow_create:
            raise ReleaseError("Tag disappeared; refusing to recreate it on a tag push.")
        code, _ = api.request("POST", "/git/refs", {"ref": "refs/tags/" + tag, "sha": source})
        if code not in {201, 422}:
            raise ReleaseError("Could not create exact new tag.")
    if tag_commit(api, tag) != source:
        raise ReleaseError("Tag changed during publication; refusing to release a different commit.")
    return check(api, tag, source, allow_create)


def emit(values):
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        for key, value in values.items():
            output.write(f"{key}={value}\n")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("mode", choices=["resolve", "check", "tag", "verify"])
    parser.add_argument("--tag")
    parser.add_argument("--source")
    parser.add_argument("--allow-create", choices=["true", "false"])
    args = parser.parse_args()
    try:
        if args.mode == "resolve":
            source = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
            if not COMMIT.fullmatch(source):
                raise ReleaseError("Could not identify checked-out source commit.")
            if os.environ.get("GITHUB_REF") == "refs/heads/main" and os.environ.get("GITHUB_SHA", source) != source:
                raise ReleaseError("Main-branch checkout does not match the triggering source commit.")
            marker = Path(".github/release-request.json")
            plan = resolve(os.environ.get("GITHUB_EVENT_NAME", ""), os.environ.get("GITHUB_REF", ""),
                           Path("app/build.gradle.kts").read_text(), marker.read_text() if marker.exists() else None)
            emit({**plan, "source": source})
        elif args.mode == "verify":
            if not args.tag or not args.source or not args.tag.startswith("v") or not VERSION.fullmatch(args.tag[1:]) or not COMMIT.fullmatch(args.source):
                raise ReleaseError("Invalid exact tag verification request.")
            if tag_commit(GitHubApi(), args.tag) != args.source:
                raise ReleaseError("Tag does not point to the signed source commit.")
        else:
            if not args.tag or not args.source or args.allow_create is None:
                raise ReleaseError("Release guard needs exact plan arguments.")
            fn = check if args.mode == "check" else create_exact_tag
            skip = fn(GitHubApi(), args.tag, args.source, args.allow_create == "true")
            emit({"skip": str(skip).lower()})
    except (ReleaseError, OSError, ValueError) as e:
        raise SystemExit(f"Release guard stopped: {e}") from None


if __name__ == "__main__":
    main()
