#!/usr/bin/env bash
# 校验作用域清单四处一致：
#   1) scope.list
#   2) app/src/main/java/com/jiugeyo/hookhub/core/AdaptedApps.kt
#   3) app/src/main/res/values/arrays.xml 的 xposed_scope
#   4) app/src/main/AndroidManifest.xml 的 <queries><package android:name="..."/>
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
scope_file="$root/scope.list"
apps_kt="$root/app/src/main/java/com/jiugeyo/hookhub/core/AdaptedApps.kt"
arrays_xml="$root/app/src/main/res/values/arrays.xml"
manifest_xml="$root/app/src/main/AndroidManifest.xml"

scope=$(grep -vE '^[[:space:]]*(#|$)' "$scope_file" | tr -d ' \r\t' | sort -u)
apps=$(grep -oE 'AdaptedApp\("[^"]+"' "$apps_kt" | sed 's/AdaptedApp("//; s/"//' | sort -u)
res=$(grep -A20 'name="xposed_scope"' "$arrays_xml" | grep -oE '<item>[^<]+</item>' | sed 's#<item>##; s#</item>##' | tr -d ' \r\t' | sort -u)
queries=$(grep -oE '<package android:name="[^"]+"' "$manifest_xml" | sed 's/<package android:name="//; s/"//' | tr -d ' \r\t' | sort -u)

fail=0
check_pair() {
  local name="$1" other="$2"
  if [ "$scope" != "$other" ]; then
    echo "ERROR: scope.list 与 $name 不一致："
    diff <(printf '%s\n' "$scope") <(printf '%s\n' "$other") || true
    fail=1
  fi
}
check_pair "AdaptedApps.kt" "$apps"
check_pair "arrays.xml(xposed_scope)" "$res"
check_pair "AndroidManifest.xml(<queries>)" "$queries"
if [ "$fail" -ne 0 ]; then
  exit 1
fi
echo "scope.list in sync: $(printf '%s' "$scope" | tr '\n' ' ')"
