#!/usr/bin/env bash
# 用法：在 Git Bash 里执行  bash api-test.sh
# 前提：IDEA 里的 NoteServerApplication 正在运行（8080 端口）
# 说明：
#   1) 列表接口是分页的：GET /api/notes?page=1&size=10&keyword=Java
#      返回 {"total":总数,"page":当前页,"size":每页条数,"records":[...]}
#   2) 带中文的请求体统一用 heredoc 从标准输入传给 curl（--data-binary @-）。
#      原因：新版 Git Bash 自带的 /ucrt64/bin/curl 会把命令行参数里的中文转成 GBK，
#      服务端按 UTF-8 解析 JSON 就会报 "Invalid UTF-8 start byte"；走管道则原样传输 UTF-8 字节。

BASE="${BASE:-http://localhost:8080}"
CT="Content-Type: application/json"

echo "=== 0. 先登录拿 token（应 code=200） ==="
resp=$(curl -s -X POST "$BASE/api/auth/login" -H "$CT" -d '{"username":"demo","password":"123456"}')
token=$(echo "$resp" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
echo "--> token 长度 = ${#token}"
AUTH="Authorization: Bearer $token"

echo
echo "=== 1. 分页查询第 1 页、每页 2 条（应 total=3，records 只有 2 条：MySQL 建表、Spring Boot 4 入门） ==="
curl -s "$BASE/api/notes?page=1&size=2" -H "$AUTH"; echo

echo
echo "=== 2. 分页查询第 2 页、每页 2 条（应 total=3，records 只剩 1 条：Java 入门） ==="
curl -s "$BASE/api/notes?page=2&size=2" -H "$AUTH"; echo

echo
echo "=== 3. 关键字 + 分页（应 total=1，records 只有 Java 入门） ==="
curl -s "$BASE/api/notes?keyword=Java&page=1&size=10" -H "$AUTH"; echo

echo
echo "=== 4. size 乱传 999（应被兜底成 size=50，total=3） ==="
curl -s "$BASE/api/notes?page=1&size=999" -H "$AUTH"; echo

echo
echo "=== 5. 新增（应返回 code=200，并带一个自增 id） ==="
resp=$(curl -s -X POST "$BASE/api/notes" -H "$CT" -H "$AUTH" --data-binary @- <<'EOF'
{"userId":1,"title":"学习 Spring Boot","content":"写 CRUD 接口"}
EOF
)
echo "$resp"
id=$(echo "$resp" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
echo "--> 新笔记 id = $id"
if [ -z "$id" ]; then
  echo "!! 新增失败，没有拿到 id，后面几步（详情/修改/删除）会连带失败，先停在这里。"
  echo "!! 请把第 5 步的响应、以及 logs/note-server.log 里「系统异常」那段堆栈发给我。"
  exit 1
fi

echo
echo "=== 6. 新增后列表应变成 total=4，且新笔记排在第 1 页第 1 条 ==="
curl -s "$BASE/api/notes?page=1&size=2" -H "$AUTH"; echo

echo
echo "=== 7. 新增空标题（应返回 code=400，标题不能为空） ==="
curl -s -X POST "$BASE/api/notes" -H "$CT" -H "$AUTH" --data-binary @- <<'EOF'
{"userId":1,"title":"","content":"没有标题"}
EOF
echo

echo
echo "=== 8. 查详情（应查到刚新增的那条） ==="
curl -s "$BASE/api/notes/$id" -H "$AUTH"; echo

echo
echo "=== 9. 修改（标题和内容应更新，updatedAt 变新） ==="
curl -s -X PUT "$BASE/api/notes/$id" -H "$CT" -H "$AUTH" --data-binary @- <<'EOF'
{"title":"学习 Spring Boot 4","content":"更新后的内容"}
EOF
echo

echo
echo "=== 10. 查不存在的 id（应返回 code=404） ==="
curl -s "$BASE/api/notes/99999" -H "$AUTH"; echo

echo
echo "=== 11. 删除刚新增的那条（应返回 code=200） ==="
curl -s -X DELETE "$BASE/api/notes/$id" -H "$AUTH"; echo

echo
echo "=== 12. 再查刚删除的 id（应返回 code=404） ==="
curl -s "$BASE/api/notes/$id" -H "$AUTH"; echo

echo
echo "=== 13. 最终列表（应回到 total=3、3 条原始数据） ==="
curl -s "$BASE/api/notes" -H "$AUTH"; echo

echo
echo "=== 14. 不带 token 访问（应返回 code=401，未登录） ==="
curl -s "$BASE/api/notes"; echo

echo
echo "=== 15. 伪造 token 访问（应返回 code=401，token 无效） ==="
curl -s "$BASE/api/notes" -H "Authorization: Bearer abc.def.ghi"; echo
