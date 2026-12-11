#!/usr/bin/env bash
# Generate docs/download.md from the repo's published GitHub Releases. Called by pages.yml before
# `mkdocs build`, so the download page's links track each release automatically with no hand-editing
# and no commit to any branch (the GitHub Release workflow dispatches a Pages deploy after publishing).
#
#   scripts/ci/gen-download-page.sh            # prints the page to stdout
#
# Google Play stays the primary Android path: the Play button and the beta-program tip are static and
# are always printed. What the Releases feed is the direct downloads — a sideload APK, and the desktop
# installers — each shown per channel, as content tabs:
#   - Stable: the newest non-prerelease Release.
#   - Prerelease: the newest alpha/beta/rc, shown only when it is newer than Stable. A prerelease that
#                 a stable release already superseded is stale, not a channel.
# Both are resolved from the Releases API on every run, so publishing a prerelease no longer replaces the
# stable links (and vice versa). Links are built from each Release's real asset names, so the APKs'
# app-versioning "<tag>.<commits>" suffix is picked up without reconstructing it, and a platform with no
# asset in that Release (say macOS) is simply omitted.
#
# With no published Releases at all — a fresh repo — it prints the page as it stands without any direct
# downloads (Play plus build-from-source) and exits 0, rather than failing the Pages build.
#
# Needs an authenticated `gh` (GH_TOKEN in CI). GH_REPO overrides the repo (default
# sigmabeta/vgls-android).
set -euo pipefail

REPO="${GH_REPO:-sigmabeta/vgls-android}"
RELEASES="https://github.com/$REPO/releases"
PLAY="https://play.google.com/store/apps/details?id=com.vgleadsheets"
PLAY_BETA="https://play.google.com/apps/testing/com.vgleadsheets"

# Newest-first list of published (non-draft) Releases as "<tag> <isPrerelease>" lines.
list=$(gh release list --repo "$REPO" --exclude-drafts --limit 100 \
  --json tagName,isPrerelease --jq '.[] | "\(.tagName) \(.isPrerelease)"')

stable=$(awk '$2 == "false" { print $1; exit }' <<<"$list")
# The newest Release overall, if it's a prerelease, is the beta channel; otherwise there's no beta
# newer than stable.
beta=$(awk 'NR == 1 && $2 == "true" { print $1 }' <<<"$list")

# label:tag, in channel order: what the tabs render, and the only thing the direct-download sections
# need. Empty means no published Release, i.e. the no-downloads page.
channels=()
[ -n "$stable" ] && channels+=("Stable:$stable")
[ -n "$beta" ] && channels+=("Prerelease:$beta")

# button <label> <url> [extra-classes]
button() { printf '[%s](%s){ .md-button%s }\n' "$1" "$2" "${3:-}"; }
# Tab bodies are indented four spaces (pymdownx.tabbed); blank lines stay empty.
indent() { sed 's/^\(.\)/    \1/'; }

# The asset names of one Release, sorted, one per line.
assets_of() {
  gh release view "$1" --repo "$REPO" --json assets --jq '.assets[].name' | sort
}
# First asset name matching a regex (empty if none). Every pattern is anchored on the file type, so the
# vgleadsheets-<version>-mapping.txt.gz R8 mapping published beside the APKs is never picked.
pick() { grep -E "$1" <<<"$2" | head -1 || true; }

# render_android <tag>: the sideload APK for one channel.
render_android() {
  local tag="$1" base="$RELEASES/download/$1" assets apk
  assets=$(assets_of "$tag")
  apk=$(pick 'universal\.apk$' "$assets")
  [ -n "$apk" ] || apk=$(pick '\.apk$' "$assets")

  printf 'Version **[%s](%s/tag/%s)**.\n' "$tag" "$RELEASES" "$tag"
  if [ -z "$apk" ]; then
    printf 'This release has no APK; use Google Play above.\n'
    return 0
  fi
  printf '\n'
  button ":material-android: Download APK (sideload) :material-download:" "$base/$apk" " .md-button--primary"
  return 0
}

# render_desktop <tag>: the installers for one channel, omitting any platform without an asset.
render_desktop() {
  local tag="$1" base="$RELEASES/download/$1" assets deb rpm msi dmg
  assets=$(assets_of "$tag")
  deb=$(pick '\.deb$' "$assets")
  rpm=$(pick '\.rpm$' "$assets")
  msi=$(pick '\.msi$' "$assets")
  dmg=$(pick '\.dmg$' "$assets")

  printf 'Version **[%s](%s/tag/%s)**.\n' "$tag" "$RELEASES" "$tag"

  if [ -n "$msi" ]; then
    printf '\n#### Windows\n\n'
    button ":material-microsoft-windows: Download .msi :material-download:" "$base/$msi" " .md-button--primary"
  fi
  if [ -n "$deb" ] || [ -n "$rpm" ]; then
    printf '\n#### Linux\n\n'
    [ -n "$deb" ] && button ":material-debian: .deb (Debian / Ubuntu) :material-download:" "$base/$deb" " .md-button--primary"
    [ -n "$rpm" ] && button ":material-redhat: .rpm (Fedora / RHEL) :material-download:" "$base/$rpm"
  fi
  if [ -n "$dmg" ]; then
    printf '\n#### macOS (Apple Silicon)\n\n'
    button ":material-apple: Download .dmg :material-download:" "$base/$dmg" " .md-button--primary"
  fi
  if [ -z "$msi$deb$rpm$dmg" ]; then
    printf '\nThis release has no desktop installers.\n'
  fi
  return 0
}

# tabs <renderer>: the channel tabs for one direct-download section.
tabs() {
  local render="$1" entry label tag
  for entry in "${channels[@]}"; do
    label=${entry%%:*}
    tag=${entry#*:}
    printf '=== "%s"\n\n' "$label"
    if [ "$label" = "Prerelease" ]; then
      {
        printf '!!! warning\n'
        printf '    Prereleases are less tested than stable releases. Installing one over stable keeps your\n'
        printf '    library, but going back to an older stable build means uninstalling first, which clears\n'
        printf '    favorites, playlists and history.\n\n'
        "$render" "$tag"
      } | indent
    else
      "$render" "$tag" | indent
    fi
    echo
  done
}

printf '%s\n' '<!-- Generated by scripts/ci/gen-download-page.sh on each release. Do not edit by hand. -->'
printf '# Download\n\n'

if [ "${#channels[@]}" -gt 0 ]; then
  cat <<EOF
Google Play is the easiest way to install and update the Android app. The direct downloads below come
from the newest GitHub Release; **Stable** is the recommended build, and **Prerelease** gets new
features first and may have rough edges. Older builds are on the [releases page]($RELEASES).

EOF
fi

cat <<EOF
## Android

Android 8.0 (API 26) or newer, on phones, tablets and foldables.

[:material-google-play: Get it on Google Play :material-open-in-new:]($PLAY){ .md-button .md-button--primary }
[Build it yourself](build.md){ .md-button }

!!! tip "Want new features first?"
    Join the [beta testing program]($PLAY_BETA) on
    Google Play. Beta builds come out of the \`beta\` branch and may have rough edges; you can leave
    the program at any time and go back to the stable release.
EOF

if [ "${#channels[@]}" -gt 0 ]; then
  cat <<'EOF'

### Sideload the APK

The same app, delivered by GitHub instead of Play: for a device without Play services, or to pin a
version. Installing it over a Play-installed copy fails with a signature mismatch (and vice versa), so
uninstall one before switching.
EOF
  printf '\n'
  tabs render_android
  cat <<'EOF'
## Desktop

Self-contained installers with a bundled Java runtime, so there's nothing else to install.
EOF
  printf '\n'
  tabs render_desktop
  cat <<'EOF'
The macOS build is Apple Silicon (arm64) and unsigned, so Gatekeeper warns on first open: right-click
then **Open**, or run `xattr -dr com.apple.quarantine /Applications/VGLeadSheets.app`.

Prefer to build from source? See **[Build from source](build.md)**.
EOF
else
  cat <<'EOF'

## Desktop

There are no prebuilt desktop installers yet. The desktop app runs on Windows, macOS and Linux
from source; see **[Build from source](build.md#desktop)**.
EOF
fi
