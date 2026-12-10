#!/bin/bash
set -euo pipefail

app_path="${1:?Pass the Release .app path}"
if [[ ! -d "$app_path" ]]; then
  echo "Release app bundle does not exist: $app_path" >&2
  exit 1
fi

if find "$app_path" \( -name '*.gamekit' -o -name 'gameCenterResources.json' \) -print | grep -q .; then
  echo "Development-only GameKit configuration was bundled in Release." >&2
  exit 1
fi

if [[ -e "$app_path/embedded.mobileprovision" ]]; then
  echo "Unsigned verification unexpectedly contains a provisioning profile." >&2
  exit 1
fi

echo "Unsigned Release bundle excludes development-only GameKit resources."
