#!/usr/bin/env python3
"""Turn the in-app release notes in AppUpdate.kt into Google Play release notes.

Google Play's "What's new" field is plain text, 500 characters per language, so
this prints just the bulleted changes for one version (no header, no markup).
Diagnostics go to stderr so stdout can be pasted straight into the Play Console.

Usage:
    ./play-release-notes.py            # newest version
    ./play-release-notes.py 2.1.0      # a specific version
    ./play-release-notes.py --list     # show what's available
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

DEFAULT_SOURCE = (
    Path(__file__).resolve().parent
    / "vgls/common/model/api/src/commonMain/kotlin/com/vgleadsheets/model/updates/AppUpdate.kt"
)

# Kotlin tokens that matter here: comments (skipped), strings, words, numbers, and punctuation.
TOKEN_RE = re.compile(
    r"""//[^\n]*|/\*.*?\*/"""
    r"""|"(?P<string>(?:[^"\\\n]|\\.)*)\""""
    r"""|(?P<word>\w+)"""
    r"""|(?P<punct>[^\s\w])""",
    re.DOTALL,
)


def unescape(value: str) -> str:
    """Undo the Kotlin escapes that actually appear in these literals."""
    replacements = {
        '\\"': '"',
        "\\'": "'",
        "\\n": "\n",
        "\\t": "\t",
        "\\r": "\r",
        "\\$": "$",
        "\\\\": "\\",
    }
    out = []
    i = 0
    while i < len(value):
        if value[i] == "\\" and i + 1 < len(value):
            pair = value[i : i + 2]
            if pair in replacements:
                out.append(replacements[pair])
                i += 2
                continue
            if value[i + 1] == "u" and i + 5 < len(value):
                out.append(chr(int(value[i + 2 : i + 6], 16)))
                i += 6
                continue
        out.append(value[i])
        i += 1
    return "".join(out)


def tokenize(source: str) -> list[tuple[str, str]]:
    """Split Kotlin source into (kind, text) tokens, dropping whitespace and comments."""
    return [
        (match.lastgroup, match.group(match.lastgroup))
        for match in TOKEN_RE.finditer(source)
        if match.lastgroup is not None
    ]


def parse_updates(source: str) -> list[dict]:
    """Extract every `val X = AppUpdate(...)` block from the Kotlin source."""
    tokens = tokenize(source)
    updates: list[dict] = []
    i = 0
    while i < len(tokens):
        # The leading `=` excludes the `data class AppUpdate(` declaration.
        if tokens[i : i + 3] != [("punct", "="), ("word", "AppUpdate"), ("punct", "(")]:
            i += 1
            continue
        i += 3
        depth = 1
        field = ""
        update: dict = {"versionName": "", "versionCode": 0, "releaseDate": "", "changes": []}
        joining = False  # The previous token was a `+` between two string literals.
        while i < len(tokens) and depth > 0:
            kind, text = tokens[i]
            if kind == "punct" and text == "(":
                depth += 1
            elif kind == "punct" and text == ")":
                depth -= 1
            elif kind == "word" and depth == 1 and tokens[i + 1 : i + 2] == [("punct", "=")]:
                field = text
            elif kind == "word" and field == "versionCode" and depth == 1:
                update["versionCode"] = int(text)
            elif kind == "string":
                value = unescape(text)
                if field == "changes" and joining:
                    update["changes"][-1] += value
                elif field == "changes":
                    update["changes"].append(value)
                elif field in ("versionName", "releaseDate"):
                    update[field] = value
            joining = (kind, text) == ("punct", "+") and tokens[i - 1][0] == "string"
            i += 1
        updates.append(update)
    return updates


def version_key(update: dict) -> tuple:
    parts = []
    for part in update["versionName"].split("."):
        try:
            parts.append(int(part))
        except ValueError:
            break
    return tuple(parts) + (update["versionCode"],)


def resolve(updates: list[dict], wanted: str | None) -> dict:
    if not updates:
        sys.exit("error: no AppUpdate blocks found")
    if wanted is None:
        return max(updates, key=version_key)
    for update in updates:
        if update["versionName"] == wanted:
            return update
    available = ", ".join(u["versionName"] for u in sorted(updates, key=version_key))
    sys.exit(f"error: version {wanted!r} not found. Available: {available}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("version", nargs="?", help="version to print (default: newest)")
    parser.add_argument("--file", type=Path, default=DEFAULT_SOURCE, help="AppUpdate.kt path")
    parser.add_argument("--prefix", default="\u2022 ", help='bullet prefix (default: "\\u2022 ")')
    parser.add_argument(
        "--max-chars",
        type=int,
        default=500,
        help="Google Play limit; warn above it, 0 to disable (default: 500)",
    )
    parser.add_argument("--strict", action="store_true", help="fail instead of warning when over the limit")
    parser.add_argument("--list", action="store_true", help="list versions and exit")
    args = parser.parse_args()

    try:
        source = args.file.read_text(encoding="utf-8")
    except OSError as error:
        sys.exit(f"error: cannot read {args.file}: {error}")

    updates = parse_updates(source)

    if args.list:
        for update in sorted(updates, key=version_key):
            print(f'{update["versionName"]:>8}  {update["releaseDate"]}  ({len(update["changes"])} changes)')
        return

    update = resolve(updates, args.version)
    if not update["changes"]:
        sys.exit(f"error: version {update['versionName']!r} lists no changes")
    notes = "\n".join(f'{args.prefix}{change}' for change in update["changes"])
    print(notes)

    if args.max_chars > 0 and len(notes) > args.max_chars:
        print(
            f"warning: {len(notes)} characters, over Google Play's {args.max_chars} limit "
            f"by {len(notes) - args.max_chars} — trim a change.",
            file=sys.stderr,
        )
        if args.strict:
            sys.exit(1)
    else:
        print(f"{update['versionName']}: {len(notes)} characters", file=sys.stderr)


if __name__ == "__main__":
    main()
