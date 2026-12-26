#!/bin/bash
# Takes every capture: creates the demo project, starts the sandbox IDE with capture.groovy as
# a startup script and waits until it closes by itself. Uses only the installed IDE, offline.
#   docs/marketplace/tools/capture.sh [step,step...]   # default: all
# CONFIG_FROM=<config folder of another sandbox> starts from its theme and dismissed promotions.
set -euo pipefail

TOOLS=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$TOOLS/../../.." && pwd)
W=$ROOT/build/marketplace
# A short, neutral path, because the captures show it. Removed at the end.
DEMO=/Users/Shared/storefront
[[ ! -e "$DEMO" ]] || { echo "$DEMO already exists" >&2; exit 1; }
IDE=$(sed -n 's/^localIdePath=//p' "$ROOT/local.properties")
VERSION=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["version"])' "$IDE/Contents/Resources/product-info.json")
CONFIG=$ROOT/.intellijPlatform/sandbox/structura/IU-$VERSION/config
STARTUP=$CONFIG/extensions/com.intellij/startup
trap 'rm -rf "$STARTUP/structura-capture.groovy" "$DEMO"' EXIT

if [[ ! -d "$CONFIG/options" && -n "${CONFIG_FROM:-}" ]]; then
  mkdir -p "$CONFIG"
  rsync -a --exclude extensions --exclude ssl --exclude tasks "$CONFIG_FROM/" "$CONFIG/"
fi
mkdir -p "$CONFIG/options" "$STARTUP" "$W/shots/raw"
"$TOOLS/demo.sh" "$DEMO"
cat > "$CONFIG/options/trusted-paths.xml" <<EOF
<application>
  <component name="Trusted.Paths">
    <option name="TRUSTED_PROJECT_PATHS">
      <map>
        <entry key="$DEMO" value="true" />
      </map>
    </option>
  </component>
</application>
EOF
sed -e "s#@@ROOT@@#$ROOT#g" -e "s#@@DEMO@@#$DEMO#g" -e "s#@@ONLY@@#${1:-}#g" "$TOOLS/capture.groovy" > "$STARTUP/structura-capture.groovy"

export JAVA_HOME=${JAVA_HOME:-$IDE/Contents/jbr/Contents/Home}
cd "$ROOT"
./gradlew --offline --console=plain runIde "--args=$DEMO" > "$W/runide.log" 2>&1 || true
grep -E '!|DONE' "$W/shots/capture.log"
