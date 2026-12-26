#!/usr/bin/env bash
# Publish Selvane's staged v1 asset bundle to a Cloudflare R2 bucket.
#
# Prerequisites:
#   - Cloudflare Wrangler CLI authenticated (`wrangler login` or CLOUDFLARE_API_TOKEN + CLOUDFLARE_ACCOUNT_ID)
#   - R2 bucket created (e.g. `wrangler r2 bucket create selvane-assets`)
#   - Public custom domain or r2.dev subdomain attached to the bucket
#
# Usage:
#   ./cloudflare-r2/publish.sh <bucket-name>
#   R2_BUCKET=selvane-assets ./cloudflare-r2/publish.sh
set -euo pipefail

cd "$(dirname "$0")"

BUCKET="${1:-${R2_BUCKET:-}}"
if [ -z "$BUCKET" ]; then
    echo "Usage: $0 <r2-bucket-name>" >&2
    echo "Example: $0 selvane-assets" >&2
    exit 1
fi

DIST_DIR="dist"
if [ ! -f "$DIST_DIR/v1/manifest.json" ]; then
    echo "ERROR: $DIST_DIR/v1/manifest.json not found. Run scripts/prepare_resources.py first." >&2
    exit 1
fi

if command -v wrangler >/dev/null 2>&1; then
    WRANGLER=(wrangler)
elif command -v npx >/dev/null 2>&1; then
    WRANGLER=(npx --yes wrangler)
else
    echo "ERROR: neither wrangler nor npx found on PATH." >&2
    exit 1
fi

upload_file() {
    local rel="$1"
    local file="$DIST_DIR/$rel"
    local ctype cache
    case "$rel" in
        *.json) ctype="application/json; charset=utf-8" ;;
        *.ogg)  ctype="audio/ogg" ;;
        *.mp4)  ctype="video/mp4" ;;
        *.webp) ctype="image/webp" ;;
        *)      ctype="application/octet-stream" ;;
    esac

    if [ "$rel" = "v1/manifest.json" ]; then
        cache="public, max-age=300"
    else
        cache="public, max-age=31536000, immutable"
    fi

    echo "Uploading $rel ($ctype, $cache)..."
    "${WRANGLER[@]}" r2 object put "$BUCKET/$rel" \
        --remote \
        --file "$file" \
        --content-type "$ctype" \
        --cache-control "$cache" >/dev/null
}

# Upload immutable assets first, then publish manifest.json last so clients
# never observe a manifest referencing an asset that isn't uploaded yet.
while IFS= read -r -d '' f; do
    rel="${f#$DIST_DIR/}"
    if [ "$rel" = "v1/manifest.json" ]; then
        continue
    fi
    upload_file "$rel"
done < <(find "$DIST_DIR/v1" -type f -print0 | sort -z)

upload_file "v1/manifest.json"

echo "Done! Published Selvane v1 assets to R2 bucket: $BUCKET"
echo "Point the Android build at your public bucket URL with:"
echo "  gradle :app:assembleDebug -PcdnBaseUrl=https://<your-r2-domain>"
