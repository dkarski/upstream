#!/usr/bin/env bash
# Turn a fresh copy of kompakt-app-template into a concrete app. Run once, right after creating the repo.
#
# Usage: scripts/init-app.sh "<App Name>" <package> [slug]
#   App Name  shown under the launcher icon, e.g. "Calm Notes"
#   package   Android application id, e.g. dev.example.calmnotes (must be unique in InkApps, cannot change later)
#   slug      short id for keystore/APK file names; defaults to the project directory name
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [[ $# -lt 2 ]]; then
  sed -n '2,8p' "$0" | sed 's/^# \{0,1\}//'
  exit 1
fi

NAME="$1"
PKG="$2"
SLUG="${3:-$(basename "$ROOT")}"

TEMPLATE_PKG="dev.kompakt.template"
TEMPLATE_DIR="app/src/main/java/dev/kompakt/template"

if ! grep -q "APP_ID=\"$TEMPLATE_PKG\"" scripts/env.sh; then
  echo "This project is already initialized (scripts/env.sh no longer uses $TEMPLATE_PKG)." >&2
  exit 1
fi
if [[ -z "${NAME//[[:space:]]/}" || "$PKG" == "$TEMPLATE_PKG" ]]; then
  echo "Choose a non-empty app name and a package different from $TEMPLATE_PKG." >&2
  exit 1
fi
if [[ ! "$PKG" =~ ^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$ ]]; then
  echo "Invalid package '$PKG'. Use lowercase segments separated by dots, e.g. dev.example.calmnotes" >&2
  exit 1
fi
if [[ ! "$SLUG" =~ ^[a-z0-9][a-z0-9-]*$ ]]; then
  echo "Invalid slug '$SLUG'. Use lowercase letters, digits and dashes, or pass one as the 3rd argument." >&2
  exit 1
fi

# Escaped name for Android string resources (XML + aapt apostrophe rules).
NAME_XML="$(APP_DISPLAY_NAME="$NAME" python3 - <<'PYNAME'
import os
from xml.sax.saxutils import escape
name = os.environ['APP_DISPLAY_NAME']
name = name.replace('\\', '\\\\').replace('"', '\\"').replace("'", "\\'").replace('\n', '\\n')
if name.startswith(('@', '?')):
    name = '\\' + name
print(escape(name))
PYNAME
)"
export NAME NAME_XML PKG SLUG TEMPLATE_PKG

# Text files to rewrite: everything tracked-looking except build output, the wrapper and this script.
files=()
while IFS= read -r f; do files+=("$f"); done < <(
  find . -type f \( -name '*.kt' -o -name '*.kts' -o -name '*.xml' -o -name '*.md' -o -name '*.sh' \
    -o -name '*.py' -o -name '*.yml' -o -name '*.json' -o -name '*.toml' -o -name '*.properties' -o -name '*.pro' \) \
    -not -path './.git/*' -not -path '*/build/*' -not -path './.gradle/*' -not -path './gradle/wrapper/*' \
    -not -path './scripts/init-app.sh' -not -name 'local.properties'
)

for f in "${files[@]}"; do
  # The template repo name must survive the "kompakt-app" -> slug replacement.
  perl -pi -e '
    s/kompakt-app-template/\x00TPL\x00/g;
    s/\Q$ENV{TEMPLATE_PKG}\E/$ENV{PKG}/g;
    s/kompakt-app/$ENV{SLUG}/g;
    s/\x00TPL\x00/kompakt-app-template/g;
  ' "$f"
done

# App name: XML-escaped in resources, plain elsewhere.
for f in "${files[@]}"; do
  case "$f" in
    *.kt|*.kts) ;; # UI app names are read from resources, never embedded in source literals.
    *.xml) perl -pi -e 's/Kompakt App/$ENV{NAME_XML}/g' "$f" ;;
    *)     perl -pi -e 's/Kompakt App/$ENV{NAME}/g' "$f" ;;
  esac
done

# Drop the template-only parts of the docs.
perl -0pi -e 's/<!-- template:start -->.*?<!-- template:end -->\n?//s' README.md AGENTS.md

# Move every source set, including tests, to the initialized package.
for source_set in app/src/*; do
  old_dir="$source_set/java/dev/kompakt/template"
  if [[ -d "$old_dir" ]]; then
    new_dir="$source_set/java/$(printf '%s' "$PKG" | tr '.' '/')"
    if [[ "$old_dir" != "$new_dir" ]]; then
      mkdir -p "$(dirname "$new_dir")"
      mv "$old_dir" "$new_dir"
    fi
  fi
done
find app/src -type d -empty -delete

echo "Initialized: name='$NAME' package='$PKG' slug='$SLUG'"
echo "Next: scripts/run.sh (with the Kompakt connected), then add your domain UI in app/src/main/java/$(printf '%s' "$PKG" | tr '.' '/')/ui/."
