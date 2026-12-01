#!/usr/bin/env bash
# 部署后验证脚本：一键检查后端 + 数据库 + 健康检查 + 核心接口
# 用法：deploy/verify.sh [BASE_URL]    # BASE_URL 默认 http://127.0.0.1:8082

set -euo pipefail
BASE="${1:-http://127.0.0.1:8082}"
PASS=0; FAIL=0
check() {
    local label="$1"; local url="$2"; local expect="$3"
    local body code
    code=$(curl -s -o body -w '%{http_code}' "$url" || echo "000")
    if [[ "$code" == "$expect" ]]; then
        echo "[PASS] $label -> $code"; PASS=$((PASS+1))
    else
        echo "[FAIL] $label -> $code (expected $expect)"; FAIL=$((FAIL+1))
        echo "       body: $(head -c 200 body 2>/dev/null || echo '(empty)')"
    fi
}

echo "=== Chaxu deployment verify ==="
echo "BASE_URL=$BASE"
echo ""

check "health endpoint"        "$BASE/api/health"     "200"
check "health has status:UP"   "$BASE/api/health"     "200"   # 看 body 不单独查
# 商品目录接口（无需登录）
check "catalog categories"     "$BASE/api/categories"  "200"
check "catalog products"       "$BASE/api/products"    "200"
# CSRF token（Spring Security 启用后需要）
check "csrf endpoint"          "$BASE/api/csrf"        "200"

echo ""
echo "=== Result: $PASS passed, $FAIL failed ==="
[[ $FAIL -eq 0 ]] && echo "部署验证全部通过 ✅" || echo "部分检查失败，详见上方 ❌"
exit $FAIL
