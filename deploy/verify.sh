#!/usr/bin/env bash
# 部署后验证脚本：检查健康检查、公开接口与安全边界
# 用法：bash deploy/verify.sh [BASE_URL]    # BASE_URL 默认 http://127.0.0.1:8082

set -uo pipefail
BASE="${1:-http://127.0.0.1:8082}"
TMP="$(mktemp)"
trap 'rm -f "$TMP"' EXIT
PASS=0
FAIL=0

check() {
    local label="$1" url="$2" expect="$3" pattern="${4:-}"
    local code
    code=$(curl -s -o "$TMP" -w '%{http_code}' "$url" 2>/dev/null || echo "000")
    if [[ "$code" != "$expect" ]]; then
        echo "[FAIL] $label -> $code (expected $expect)"
        echo "       body: $(head -c 200 "$TMP" 2>/dev/null || echo '(empty)')"
        FAIL=$((FAIL+1))
        return
    fi
    if [[ -n "$pattern" ]] && ! grep -q "$pattern" "$TMP"; then
        echo "[FAIL] $label -> $code but body missing '$pattern'"
        echo "       body: $(head -c 200 "$TMP" 2>/dev/null || echo '(empty)')"
        FAIL=$((FAIL+1))
        return
    fi
    echo "[PASS] $label -> $code"
    PASS=$((PASS+1))
}

echo "=== Chaxu deployment verify ==="
echo "BASE_URL=$BASE"
echo ""

check "health endpoint"     "$BASE/api/health"   "200" '"status":"UP"'
check "catalog categories"  "$BASE/api/categories" "200"
check "catalog products"    "$BASE/api/products" "200" '"code":"OK"'
check "store list"          "$BASE/api/stores"   "200" '"code":"OK"'
check "csrf endpoint"       "$BASE/api/csrf"     "200" '"token"'
check "admin requires auth" "$BASE/api/admin/stats" "401"

echo ""
echo "=== Result: $PASS passed, $FAIL failed ==="
[[ $FAIL -eq 0 ]] && echo "部署验证全部通过" || echo "部分检查失败，详见上方"
exit "$FAIL"
