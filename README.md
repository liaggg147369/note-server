# note-server

一个基于 **Spring Boot 4 + MyBatis-Plus + MySQL** 的备忘录后端服务：支持账号密码登录（JWT 鉴权）、笔记的分页查询 / 新增 / 修改 / 删除，并提供在线接口文档（Swagger UI）与 curl 测试脚本。

## 技术栈

| 类别 | 选型 | 版本 |
| --- | --- | --- |
| 语言 / 运行时 | Java | 17 |
| 后端框架 | Spring Boot（Web MVC） | 4.1.4 |
| ORM | MyBatis-Plus（含分页插件 `mybatis-plus-jsqlparser`） | 3.5.19 |
| 数据库 | MySQL | 8.0 |
| 认证 | JJWT（JWT）+ Spring Security Crypto（BCrypt） | 0.13.0 |
| 接口文档 | springdoc-openapi（Swagger UI） | 3.3.1 |
| 参数校验 | Jakarta Validation | 随 Spring Boot |
| 其他 | Lombok、Maven Wrapper | — |

## 功能

- 账号密码登录，密码以 BCrypt 哈希存储，登录成功签发 JWT（默认有效期 120 分钟）
- 统一鉴权拦截器：除 `/api/auth/**` 外的 `/api/**` 接口都需要请求头 `Authorization: Bearer <token>`
- 笔记分页列表（支持标题关键字模糊搜索、按创建时间倒序），**只返回当前登录用户自己的笔记**
- 笔记详情 / 新增 / 修改 / 删除，并校验归属：`userId` 一律从 token 解析（忽略前端传参），查看/修改/删除他人笔记返回 403
- 统一返回结构 `{code, message, data}` 与全局异常处理
- Swagger 在线接口文档

## 接口说明

### 统一返回结构

```json
{ "code": 200, "message": "success", "data": { } }
```

| code | 含义 |
| --- | --- |
| 200 | 成功 |
| 400 | 参数校验失败 / 业务参数不合法 / 请求体不是合法 JSON |
| 401 | 未登录、token 无效或过期、用户名或密码错误 |
| 403 | 无权操作该笔记（笔记不属于当前登录用户） |
| 404 | 笔记不存在 |
| 500 | 服务器内部错误（详情见日志） |

### 接口清单

| 方法 | 路径 | 鉴权 | 参数 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/hello` | 否 | — | 连通性测试，返回 `Hello Spring Boot` |
| POST | `/api/auth/login` | 否 | 请求体 `{"username","password"}` | 账号密码登录，返回 `token`、`userId`、`username`、`nickname` |
| POST | `/api/auth/wx-login` | 否 | 请求体 `{"code"}`，来自小程序 `wx.login()` | 微信小程序登录：code 换 openid，首次自动注册并签发 JWT |
| GET | `/api/notes` | 是 | 查询参数 `page`（默认 1）、`size`（默认 10，范围 1~50）、`keyword`（可选） | 分页查询**自己的**笔记，返回 `{total, page, size, records}` |
| GET | `/api/notes/{id}` | 是 | 路径参数 `id` | 查询笔记详情（只能查自己的，否则 403） |
| POST | `/api/notes` | 是 | 请求体 `{"title","content"}`，`title` 必填；**不需要传 `userId`**（从 token 取，传了也会被忽略） | 新增笔记，返回带自增 `id` 的完整记录 |
| PUT | `/api/notes/{id}` | 是 | 请求体 `{"title","content"}` | 修改笔记的标题和内容（只能改自己的，否则 403） |
| DELETE | `/api/notes/{id}` | 是 | 路径参数 `id` | 删除笔记（只能删自己的，否则 403） |
| GET | `/swagger-ui/index.html` | 否 | — | Swagger 在线接口文档（`/v3/api-docs` 为 OpenAPI JSON） |

### 调用示例

```bash
# 1. 登录拿 token
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"demo","password":"123456"}'

# 2. 带 token 分页查询（把 <token> 换成上一步返回的 token）
curl -s "http://localhost:8080/api/notes?page=1&size=10&keyword=Java" \
  -H "Authorization: Bearer <token>"

# 3. 带 token 新增笔记（不需要传 userId，服务端从 token 里取）
curl -s -X POST http://localhost:8080/api/notes \
  -H "Content-Type: application/json" -H "Authorization: Bearer <token>" \
  --data-binary @- <<'EOF'
{"title":"新笔记","content":"内容"}
EOF
```

## 数据库设计

数据库名 `practice`，字符集 `utf8mb4`。

```sql
CREATE DATABASE IF NOT EXISTS `practice` DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE `user` (
  `id`         bigint      NOT NULL AUTO_INCREMENT,
  `username`   varchar(50) NOT NULL,
  `password`   varchar(100) NOT NULL COMMENT 'BCrypt 哈希，不存明文',
  `nickname`   varchar(50) DEFAULT NULL,
  `openid`     varchar(100) DEFAULT NULL COMMENT '微信 openid，微信登录用户自动写入',
  `created_at` datetime    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `username` (`username`),
  UNIQUE KEY `uk_openid` (`openid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `note` (
  `id`         bigint       NOT NULL AUTO_INCREMENT,
  `user_id`    bigint       NOT NULL COMMENT '所属用户，逻辑关联 user.id',
  `title`      varchar(100) NOT NULL,
  `content`    varchar(1000) DEFAULT NULL,
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

演示数据（两个演示账号 `demo`、`demo2`，密码都是 `123456`，密码存的是 BCrypt 哈希；`demo` 有 3 条笔记，`demo2` 没有笔记，用来演示数据隔离）：

```sql
INSERT INTO `user` (`username`, `password`, `nickname`) VALUES
('demo',  '$2a$10$d/yXK7g5fDeN.aRhkv5Q6uD3SukqT5l35xSOBV8ZdwFO7xiAHfDPG', '演示用户'),
('demo2', '$2a$10$d/yXK7g5fDeN.aRhkv5Q6uD3SukqT5l35xSOBV8ZdwFO7xiAHfDPG', '演示用户2');

INSERT INTO `note` (`user_id`, `title`, `content`) VALUES
(1, 'Java 入门', '变量和注释'),
(1, 'Spring Boot 4 入门', '开发 Web 接口'),
(1, 'MySQL 建表', '主键与自增');
```

> `note.user_id` 与 `user.id` 目前是逻辑关联，没有建外键约束。

## 快速开始

### 环境要求

- JDK 17 及以上
- MySQL 8.0 及以上
- Maven 3.9+（或直接使用项目自带的 `mvnw`）

### 启动步骤

1. 在 MySQL 中执行上面的建库、建表、演示数据 SQL。
2. 设置环境变量（不要写进配置文件），并按需修改 `src/main/resources/application.yaml` 里的数据库账号（`spring.datasource.username`）与 `jwt.secret`：
   - `DB_PASSWORD`：MySQL 密码，必填。
   - `WX_APP_ID` / `WX_APP_SECRET`：微信小程序测试号（或正式小程序）的 AppID 与 AppSecret，只在做「微信一键登录」时需要；AppSecret 只放后端，绝不能写进小程序前端。
   - IDEA：右上角运行配置下拉框 → 编辑配置 → 选中 `NoteServerApplication` → **环境变量** 填 `DB_PASSWORD=你的数据库密码`（需要微信登录时再加 `WX_APP_ID=...;WX_APP_SECRET=...`）；
   - 命令行：`DB_PASSWORD=你的数据库密码 WX_APP_ID=... WX_APP_SECRET=... ./mvnw spring-boot:run`（Git Bash）。
   - 已建好旧表的项目，只需执行一次：`ALTER TABLE \`user\` ADD COLUMN \`openid\` varchar(100) DEFAULT NULL AFTER nickname, ADD UNIQUE KEY \`uk_openid\` (\`openid\`);`
3. 启动应用（二选一）：
   - 用 IDEA 打开项目，运行 `NoteServerApplication`；
   - 命令行执行 `./mvnw spring-boot:run`（Windows 用 `mvnw.cmd spring-boot:run`）。
4. 验证：
   - 浏览器打开 <http://localhost:8080/swagger-ui/index.html> 查看接口文档；
   - 或在 Git Bash 执行 `bash auth-test.sh`、`bash api-test.sh`（见下一节）。

> 安全提示：数据库密码通过环境变量 `DB_PASSWORD` 注入，不写进仓库；`application.yaml` 里的 `jwt.secret` 是演示值，正式部署时也应换成随机长串并通过环境变量提供。

## 测试脚本

项目根目录提供两个 curl 测试脚本，前提是应用已在 `http://localhost:8080` 运行（可用环境变量 `BASE` 覆盖地址，例如 `BASE=http://localhost:8081 bash api-test.sh`）：

| 脚本 | 用例数 | 覆盖内容 |
| --- | --- | --- |
| `auth-test.sh` | 6 步 | 密码错误 401、空密码 400、正确登录 200、带 token 访问 200、不带 token 401、微信登录空 code 400 |
| `api-test.sh` | 22 步 | 分页（第 1/2 页、size 兜底 50）、关键字搜索、新增时传 `userId=999` 被忽略（归属 token 用户）、空标题 400、详情、修改、不存在 404、**越权 403（demo2 查/改/删 demo 的笔记）**、列表数据隔离（demo2 只看到自己的）、demo2 新增（userId 来自 token）、各自删除自己的笔记、无 token 401、伪造 token 401 |

脚本中带中文的请求体通过 heredoc 从标准输入传给 curl（`--data-binary @-`），避免新版 Git Bash 自带的 curl 把命令行参数里的中文转成 GBK 导致服务端 JSON 解析失败。

## 项目结构

```
note-server/
├── pom.xml
├── mvnw / mvnw.cmd / .mvn/            # Maven Wrapper
├── api-test.sh                        # 笔记 CRUD + 鉴权 + 越权测试脚本（22 步）
├── auth-test.sh                       # 登录认证测试脚本（6 步）
└── src/main/
    ├── java/com/example/note_server/
    │   ├── NoteServerApplication.java
    │   ├── common/                    # Result 统一返回、BusinessException、GlobalExceptionHandler
    │   ├── config/                    # WebConfig（拦截器注册）、OpenApiConfig、MybatisPlusConfig（分页插件）
    │   ├── controller/                # HelloController、AuthController、NoteController
    │   ├── dto/                       # LoginRequest、WxLoginRequest、LoginResponse、PageResult
    │   ├── entity/                    # Note、User
    │   ├── interceptor/               # AuthInterceptor（校验 Bearer token）
    │   ├── mapper/                    # NoteMapper、UserMapper（MyBatis-Plus BaseMapper）
    │   ├── service/                   # NoteService、AuthService、WxAuthService（微信 code 换 openid）
    │   └── util/                      # JwtUtil
    └── resources/application.yaml     # 端口、数据源、MyBatis-Plus、JWT 配置
```

## 后续计划

- 注册接口、刷新 token
- 微信登录绑定已有账号、获取微信昵称头像（需用户授权）
- 笔记标签 / 收藏等扩展字段
