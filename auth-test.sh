#!/usr/bin/env bash
# 用法：在 Git Bash 里执行  bash auth-test.sh
# 前提：IDEA 里的 NoteServerApplication 正在运行（8080 端口）

BASE="${BASE:-http://localhost:8080}"
CT="Content-Type: application/json"

echo "=== 1. 密码错误（应返回 code=401，用户名或密码错误） ==="
curl -s -X POST "$BASE/api/auth/login" -H "$CT" -d '{"username":"demo","password":"wrong"}'; echo

echo
echo "=== 2. 空密码（应返回 code=400，密码不能为空） ==="
curl -s -X POST "$BASE/api/auth/login" -H "$CT" -d '{"username":"demo","password":""}'; echo

echo
echo "=== 3. 正确登录（应返回 code=200，data 里有 token） ==="
resp=$(curl -s -X POST "$BASE/api/auth/login" -H "$CT" -d '{"username":"demo","password":"123456"}')
echo "$resp"
token=$(echo "$resp" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
echo "--> token 长度 = ${#token}"

echo
echo "=== 4. 带 token 访问笔记列表（应返回 code=200 和 4 条笔记） ==="
curl -s "$BASE/api/notes" -H "Authorization: Bearer $token"; echo

echo
echo "=== 5. 不带 token 访问笔记列表（应返回 code=401） ==="
curl -s "$BASE/api/notes"; echo

echo
echo "=== 6. 微信登录空 code（应返回 code=400，code 不能为空） ==="
curl -s -X POST "$BASE/api/auth/wx-login" -H "$CT" -d '{}'; echo
