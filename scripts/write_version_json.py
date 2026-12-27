#!/usr/bin/env python3
"""Write version.json for the update check (spec section 8).

Fields: versionCode, versionName, apkSha256, minSdk, releasedAt.
"""
import argparse
import datetime
import hashlib
import json
import pathlib


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True)
    parser.add_argument("--version-code", required=True, type=int)
    parser.add_argument("--version-name", required=True)
    parser.add_argument("--min-sdk", required=True, type=int)
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    digest = hashlib.sha256(pathlib.Path(args.apk).read_bytes()).hexdigest()
    payload = {
        "versionCode": args.version_code,
        "versionName": args.version_name,
        "apkSha256": digest,
        "minSdk": args.min_sdk,
        "releasedAt": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }
    pathlib.Path(args.out).write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(payload, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
