#!/bin/bash
set -eu
cd "$(dirname "$0")"
if [[ -d "$HOME/.local/forge-modern/amazon-corretto-17.jdk" ]]; then
  export JAVA_HOME="$HOME/.local/forge-modern/amazon-corretto-17.jdk/Contents/Home"
fi
export PATH="$JAVA_HOME/bin:$HOME/.local/forge-modern/apache-maven-3.9.11/bin:$PATH"
if [[ ${1:-} == --capture ]]; then
  dir=forge-gui-mobile-dev/target/capture
  if [[ ${2:-} == portrait ]]; then dir="$dir-portrait"; fi
  if [[ ${2:-} == compare ]]; then dir="$dir-compare"; fi
  mkdir -p "$dir"
  old=$(stat -f %i "$dir/latest.png" 2>/dev/null || true)
  touch "$dir/request"
  for ((i=0; i<150; i++)); do
    if [[ ! -e "$dir/request" && -f "$dir/latest.png" && "$(stat -f %i "$dir/latest.png")" != "$old" ]]; then
      echo "$PWD/$dir/latest.png"
      exit 0
    fi
    sleep 0.1
  done
  rm -f "$dir/request"
  echo "No new frame. Check that the rebuilt client is running and visible." >&2
  exit 1
fi
if [[ ${1:-} != --run ]]; then
  mvn -B -ntp -pl forge-gui-mobile-dev -am -Dcheckstyle.skip=true compile dependency:build-classpath -Dmdep.outputFile=target/mobile.cp
  if [[ ${1:-} == --build ]]; then exit 0; fi
else
  shift
fi
cd forge-gui-mobile-dev
if [[ $# == 0 ]]; then set -- landscape width=1152 height=576; fi
args=$(sed -n 's/.*<mandatory.java.args>\(.*\)<\/mandatory.java.args>.*/\1/p' pom.xml)
# Maven replaces target/classes during compilation. Give each session its own copy.
session=$(mktemp -d "$PWD/target/session.XXXXXX")
trap 'rm -rf "$session"' EXIT
IFS=: read -ra entries <<< "target/classes:$(cat target/mobile.cp)"
cp_entries=()
for entry in "${entries[@]}"; do
  if [[ "$entry" == */target/classes || "$entry" == target/classes ]]; then
    dest="$session/${#cp_entries[@]}"
    cp -R "$entry" "$dest"
    entry="$dest"
  fi
  cp_entries+=("$entry")
done
classpath=$(IFS=:; echo "${cp_entries[*]}")
preview=false
if [[ " $* " == *" portrait "* ]]; then preview=true; fi
java -Dforge.compare="${FORGE_COMPARE:-false}" -Dforge.portraitPreview="$preview" -Dforge.capture=true -Xmx4g $args -cp "$classpath" forge.app.Main "$@"
