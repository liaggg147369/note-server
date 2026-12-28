#!/usr/bin/env bash
# 用法：在 Git Bash 里执行  bash api-test.sh
# 前提：IDEA 里的 NoteServerApplication 正在运行（8080 端口）
# 说明：
#   1) 列表接口是分页的：GET /api/notes?page=1&size=10&keyword=Java
#      返回 {"total":总数,"page":当前页,"size":每页条数,"records":[...]}
#   2) 笔记归属由服务端根据 token 判断：userId 从 token 取，只能看到/修改/删除自己的笔记（越权返回 403）。
#      数据库里预置了两个演示账号：demo（id=1，3 条笔记）和 demo2（id=2，0 条笔记），密码都是 123456。
#   3) 带中文的请求体统一用 heredoc 从标准输入传给 curl（--data-binary @-）。
#      原因：新版 Git Bash 自带的 /ucrt64/bin/curl 会把命令行参数里的中文转成 GBK，
#      服务端按 UTF-8 解析 JSON 就会报 "Invalid UTF-8 start byte"；走管道则原样传输 UTF-8 字节。

BASE="${BASE:-http://localhost:8080}"
CT="Content-Type: application/json"

echo "=== 0. 登录 demo 和 demo2 两个账号（应各拿到一个 token） ==="
resp=$(curl -s -X POST "$BASE/api/auth/login" -H "$CT" -d '{"username":"demo","password":"123456"}')
token=$(echo "$resp" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
AUTH="Authorization: Bearer $token"
resp2=$(curl -s -X POST "$BASE/api/auth/login" -H "$CT" -d '{"username":"demo2","password":"123456"}')
token2=$(echo "$resp2" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
AUTH2="Authorization: Bearer $token2"
echo "--> demo  token 长度 = ${#token}（用户 id=1）"
echo "--> demo2 token 长度 = ${#token2}（用户 id=2）"

echo
echo "=== 1. demo 分页第 1 页、每页 2 条（应 total=3，records 2 条：MySQL 建表、Spring Boot 4 入门） ==="
curl -s "$BASE/api/notes?page=1&size=2" -H "$AUTH"; echo

echo
echo "=== 2. demo 分页第 2 页、每页 2 条（应 total=3，records 只剩 1 条：Java 入门） ==="
curl -s "$BASE/api/notes?page=2&size=2" -H "$AUTH"; echo

echo
echo "=== 3. 关键字 + 分页（应 total=1，records 只有 Java 入门） ==="
curl -s "$BASE/api/notes?keyword=Java&page=1&size=10" -H "$AUTH"; echo

echo
echo "=== 4. size 乱传 999（应被兜底成 size=50，total=3） ==="
curl -s "$BASE/api/notes?page=1&size=999" -H "$AUTH"; echo

echo
echo "=== 5. demo 新增，请求体故意带 userId=999（应被忽略：返回 userId=1，并带自增 id） ==="
resp=$(curl -s -X POST "$BASE/api/notes" -H "$CT" -H "$AUTH" --data-binary @- <<'EOF'
{"userId":999,"title":"学习 Spring Boot","content":"写 CRUD 接口"}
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
echo "=== 6. demo 列表应变成 total=4，且新笔记排在第 1 页第 1 条 ==="
curl -s "$BASE/api/notes?page=1&size=2" -H "$AUTH"; echo

echo
echo "=== 7. 空标题且不传 userId（应返回 code=400，title：标题不能为空 —— 说明 userId 已不再需要前端传） ==="
curl -s -X POST "$BASE/api/notes" -H "$CT" -H "$AUTH" --data-binary @- <<'EOF'
{"title":"","content":"没有标题"}
EOF
echo

echo
echo "=== 8. demo 查自己的详情（应查到刚新增的那条） ==="
curl -s "$BASE/api/notes/$id" -H "$AUTH"; echo

echo
echo "=== 9. demo 修改自己的笔记（标题和内容应更新，updatedAt 变新） ==="
curl -s -X PUT "$BASE/api/notes/$id" -H "$CT" -H "$AUTH" --data-binary @- <<'EOF'
{"title":"学习 Spring Boot 4","content":"更新后的内容"}
EOF
echo

echo
echo "=== 10. 查不存在的 id（应返回 code=404） ==="
curl -s "$BASE/api/notes/99999" -H "$AUTH"; echo

echo
echo "=== 11. 越权：demo2 查 demo 的笔记 id=1（应返回 code=403，无权操作该笔记） ==="
curl -s "$BASE/api/notes/1" -H "$AUTH2"; echo

echo
echo "=== 12. 越权：demo2 改 demo 的笔记 id=1（应返回 code=403） ==="
curl -s -X PUT "$BASE/api/notes/1" -H "$CT" -H "$AUTH2" --data-binary @- <<'EOF'
{"title":"恶意篡改","content":"不该成功"}
EOF
echo

echo
echo "=== 13. 越权：demo2 删 demo 的笔记 id=1（应返回 code=403） ==="
curl -s -X DELETE "$BASE/api/notes/1" -H "$AUTH2"; echo

echo
echo "=== 14. demo2 的列表（应 total=0 —— 列表只查自己的，看不到 demo 的 4 条） ==="
curl -s "$BASE/api/notes" -H "$AUTH2"; echo

echo
echo "=== 15. demo2 新增自己的笔记，不传 userId（应成功，返回 userId=2，说明 userId 来自 token） ==="
resp2=$(curl -s -X POST "$BASE/api/notes" -H "$CT" -H "$AUTH2" --data-binary @- <<'EOF'
{"title":"demo2 的笔记","content":"别人的数据我看不到"}
EOF
)
echo "$resp2"
id2=$(echo "$resp2" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
echo "--> demo2 新笔记 id = $id2"

echo
echo "=== 16. 各看各的：demo2 列表应 total=1，demo 列表仍 total=4 ==="
curl -s "$BASE/api/notes" -H "$AUTH2"; echo
curl -s "$BASE/api/notes" -H "$AUTH"; echo

echo
echo "=== 17. demo2 删自己的笔记（应返回 code=200） ==="
curl -s -X DELETE "$BASE/api/notes/$id2" -H "$AUTH2"; echo

echo
echo "=== 18. demo 删第 5 步新增的笔记（应返回 code=200） ==="
curl -s -X DELETE "$BASE/api/notes/$id" -H "$AUTH"; echo

echo
echo "=== 19. 再查刚删除的 id（应返回 code=404） ==="
curl -s "$BASE/api/notes/$id" -H "$AUTH"; echo

echo
echo "=== 20. demo 最终列表（应回到 total=3、3 条原始数据，id=1 未被 demo2 改动/删除） ==="
curl -s "$BASE/api/notes" -H "$AUTH"; echo

echo
echo "=== 21. 不带 token 访问（应返回 code=401，未登录） ==="
curl -s "$BASE/api/notes"; echo

echo
echo "=== 22. 伪造 token 访问（应返回 code=401，token 无效） ==="
curl -s "$BASE/api/notes" -H "Authorization: Bearer abc.def.ghi"; echo
