#!/usr/bin/env sh
set -eu

url="${NDOPIFY_CLI_URL:-https://github.com/wutsi/ndopify-mono/releases/download/ndopify-cli-latest/ndopify-cli.tar.gz}"
prefix="${NDOPIFY_PREFIX:-$HOME/.local}"
lib="$prefix/lib/ndopify"
bin="$prefix/bin"

command -v curl >/dev/null 2>&1 || { echo "ndopify: curl is required" >&2; exit 1; }
command -v tar >/dev/null 2>&1 || { echo "ndopify: tar is required" >&2; exit 1; }

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

if ! curl -fsSL --connect-timeout 10 --max-time 300 "$url" -o "$tmp/ndopify-cli.tar.gz" 2>/dev/null; then
    echo "ndopify: could not download $url" >&2
    exit 1
fi
if ! tar -xzf "$tmp/ndopify-cli.tar.gz" -C "$tmp" 2>/dev/null; then
    echo "ndopify: could not unpack the CLI archive" >&2
    exit 1
fi

install -d "$lib" "$bin"
install -m 644 "$tmp/ndopify.jar" "$lib/ndopify.jar"
install -m 755 "$tmp/ndopify" "$bin/ndopify"

case ":$PATH:" in
    *":$bin:"*) ;;
    *) echo "ndopify: add $bin to PATH" >&2 ;;
esac
echo "ndopify: installed in $bin"
