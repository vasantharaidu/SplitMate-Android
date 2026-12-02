#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
TEMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TEMP_DIR"' EXIT

flutter create \
  --empty \
  --project-name app \
  --org com.splitmate \
  --platforms=android,ios,web \
  "$TEMP_DIR/app"

cp -R "$TEMP_DIR/app/android" "$APP_DIR/"
cp -R "$TEMP_DIR/app/ios" "$APP_DIR/"
cp -R "$TEMP_DIR/app/web" "$APP_DIR/"

echo "Generated Android, iOS and Web platform projects in $APP_DIR"
