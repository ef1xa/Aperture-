#!/usr/bin/env bash
set -euo pipefail

# Creates a private GitHub repository for Aperture and pushes the project,
# automatically triggering the .github/workflows/build-apk.yml APK build workflow.
#
# Usage:
#   ./scripts/setup-private-repo.sh [repo-name]

REPO_NAME="${1:-aperture-photo-gallery}"

if ! command -v gh >/dev/null 2>&1; then
  echo "Error: GitHub CLI (gh) is required. Install from https://cli.github.com/"
  exit 1
fi

if ! gh auth status >/dev/null 2>&1; then
  echo "Please authenticate with GitHub CLI first: gh auth login"
  exit 1
fi

if [ ! -d .git ]; then
  git init -b main
fi

git add .
if ! git diff --cached --quiet; then
  git commit -m "Initial commit: Aperture Photo Gallery with APK auto-build workflow"
fi

gh repo create "$REPO_NAME" --private --source=. --remote=origin --push
echo "Private repository '$REPO_NAME' created and pushed. GitHub Actions is now building the APK."
