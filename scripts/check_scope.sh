#!/usr/bin/env bash
# 校验 scope.list / AdaptedApps.kt / arrays.xml 三处作用域清单一致。
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
scope_file="$root/scope.list"
apps_kt="$root/app/src/main/java/com/jiugeyo/hookhub/core/AdaptedApps.kt"
arrays_xml="$root/app/src/main/res/values/arrays.xml"

scope=$(grep -vE '^[[:space:]]*(#|$)' "$scope_file" | tr -d ' \r\t' | sort -u)
apps=$(grep -oE 'AdaptedApp\("[^"]+"' "$apps_kt" | sed 's/AdaptedApp("//; s/"//' | sort -u)
res=$(grep -A20 'name="xposed_scope"' "$arrays_xml" | grep -oE '<item>[^<]+</item>' | sed 's#<item>##; s#</item>##' | tr -d ' \r\t' | sort -u)

fail=0
if [ "$scope" != "$apps" ]; then
  echo "ERROR: scope.list 与 AdaptedApps.kt 不一致："
  diff <(printf '%s\n' "$scope") <(printf '%s\n' "$apps") || true
  fail=1
fi
if [ "$scope" != "$res" ]; then
  echo "ERROR: scope.list 与 arrays.xml(xposed_scope) 不一致："
  diff <(printf '%s\n' "$scope") <(printf '%s\n' "$res") || true
  fail=1
fi
if [ "$fail" -ne 0 ]; then
  exit 1
fi
echo "scope.list in sync: $(printf '%s' "$scope" | tr '\n' ' ')"
