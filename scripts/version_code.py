#!/usr/bin/env python3
"""Derive versionCode and versionName from a tag such as v1.4.0.

Scheme: major * 10000 + minor * 100 + patch. v1.0.0 gives 10000.
Prints KEY=VALUE lines so the workflow can read them.
"""
import re
import sys

TAG = re.compile(r"^v(\d+)\.(\d+)\.(\d+)$")


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: version_code.py vMAJOR.MINOR.PATCH", file=sys.stderr)
        return 2
    match = TAG.match(sys.argv[1])
    if not match:
        print(f"not a release tag: {sys.argv[1]}", file=sys.stderr)
        return 2
    major, minor, patch = (int(part) for part in match.groups())
    if minor > 99 or patch > 99:
        print("minor and patch must be 0 to 99", file=sys.stderr)
        return 2
    print(f"VERSION_CODE={major * 10000 + minor * 100 + patch}")
    print(f"VERSION_NAME={major}.{minor}.{patch}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
