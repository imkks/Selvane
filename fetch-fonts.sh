#!/usr/bin/env bash
# Selvane — fetch the bundled open-license fonts.
#
# The font TTFs are binaries that cannot be pushed through Muse, so they are
# gitignored (app/src/main/res/font/*.ttf) and re-downloaded here instead.
# Run once after a clean checkout, before building:
#
#     ./fetch-fonts.sh
#
# Idempotent: re-running simply re-downloads the same files to the same
# places. Both families are SIL Open Font License 1.1; the license texts are
# regenerated into FONTS-LICENSE at the project root.
#
#   Fraunces (display serif, variable) — google/fonts, ofl/fraunces
#   Inter    (UI sans, variable)       — google/fonts, ofl/inter
set -euo pipefail

cd "$(dirname "$0")"

FONT_DIR="app/src/main/res/font"
mkdir -p "$FONT_DIR"

FRAUNCES_URL="https://raw.githubusercontent.com/google/fonts/main/ofl/fraunces/Fraunces%5BSOFT%2CWONK%2Copsz%2Cwght%5D.ttf"
INTER_URL="https://raw.githubusercontent.com/google/fonts/main/ofl/inter/Inter%5Bopsz%2Cwght%5D.ttf"
FRAUNCES_OFL_URL="https://raw.githubusercontent.com/google/fonts/main/ofl/fraunces/OFL.txt"
INTER_OFL_URL="https://raw.githubusercontent.com/google/fonts/main/ofl/inter/OFL.txt"

fetch() {
    # fetch <url> <dest> — download to a temp file first so a failed or
    # truncated download never leaves a corrupt font that crashes cold start.
    local url="$1" dest="$2" tmp
    tmp="$(mktemp)"
    trap 'rm -f "$tmp"' RETURN
    curl -fsSL --retry 3 -o "$tmp" "$url"
    if [ ! -s "$tmp" ]; then
        echo "fetch-fonts: downloaded file is empty: $url" >&2
        return 1
    fi
    mv "$tmp" "$dest"
    trap - RETURN
    echo "fetch-fonts: $dest ($(wc -c < "$dest" | tr -d ' ') bytes)"
}

fetch "$FRAUNCES_URL" "$FONT_DIR/fraunces.ttf"
fetch "$INTER_URL"    "$FONT_DIR/inter.ttf"

# Regenerate the combined license file (truncates first, so idempotent).
{
    echo "Selvane bundled fonts — licenses"
    echo
    echo "Fraunces (display serif) — app/src/main/res/font/fraunces.ttf"
    echo "Source: $FRAUNCES_URL"
    echo
    curl -fsSL --retry 3 "$FRAUNCES_OFL_URL"
    echo
    echo "================================================================"
    echo
    echo "Inter (UI sans) — app/src/main/res/font/inter.ttf"
    echo "Source: $INTER_URL"
    echo
    curl -fsSL --retry 3 "$INTER_OFL_URL"
} > FONTS-LICENSE
echo "fetch-fonts: FONTS-LICENSE regenerated"
echo "fetch-fonts: done — fonts are in $FONT_DIR"
