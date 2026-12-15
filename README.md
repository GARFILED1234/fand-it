# 寻迹 · FandIt

五人软件工程课程项目，工作目录和代码统一使用 **FandIt**。当前分支在 v0.1 基础上接入账号认证和图片上传。先走通一个例子，再按[分工](docs/01-团队与任务.md)接手。

## Windows 快速启动

需要 JDK 17 或 21、Maven 3.9、Node.js 22.12+（推荐 22 或 24）、npm。首次安装需联网。在项目根目录打开 PowerShell。

```powershell
.\scripts\dev.ps1
```

本机 PowerShell 禁止运行脚本时，首次先用 `npm.cmd --prefix frontend ci` 安装依赖。运行 `mvn.cmd -f backend/pom.xml package` 构建成功后，用 `node scripts/dev.mjs` 启动。只改前端时可复用已构建的 JAR。

看到地址后打开 [信息广场](http://127.0.0.1:5173)，按 Ctrl+C 停止。脚本只在当前进程选择 JDK，构建后以 demo 模式启动，**重启清空数据**。数据库和大模型账号均可暂不配置。其他平台和分步命令见[环境手册](docs/02-环境与部署.md)。

**两人验收**　打开两个独立浏览器窗口（普通与隐私窗口），分别注册不同账号。在窗口一发布招领帖，把详情地址复制到窗口二申请认领，回到窗口一刷新后审核、确认线下归还。窗口二查看消息。原来的三位样例用户没有登录凭据，请用新账号发布招领帖演练。详见[认证与角色联调](docs/06-接口契约.md)。

## 当前边界

| 已可运行 | 仍需组员开发 |
|---|---|
| 广场搜索、分类、发布、详情、注册、JWT 登录与角色鉴权、图片上传与预览 | A 用户管理，B 个人中心 |
| 按字段打分、显示候选和理由 | E 多模态识别、评估、匹配推送，B 接入识别建议 |
| 申请、驳回、通过、归还、站内通知 | C 管理后台、待办、已读，D 审核、分页与统计 |
| H2 自动建库、MySQL 开发配置、测试 | MySQL 8 实机验收、部署安全检查、课程过程记录 |

**限本机和虚构数据。** demo 使用内存数据库，重启后账号、会话和新帖都会清空。MySQL 需要配置签名密钥，旧库需按版本升级认证与图片表，见[环境手册](docs/02-环境与部署.md)。请使用专用测试密码。尚无图片识别，评分只用于寻找线索。

## 工作区

- [backend](backend/)　Spring Boot 3、MyBatis-Plus starter、MyBatis Mapper 与 JDBC。Java 目标版本 17。
- [frontend](frontend/)　Vue 3、Vue Router、Vite、Axios、Element Plus 按需使用。
- [database](database/)　两种数据库共享的建表和演示数据。修改后重新打包。
- [scripts](scripts/)　启动、环境选择、构建与测试入口。
- [docs](docs/README.md)　项目定义、接口、设计、过程管理、测试和提交材料。

```powershell
.\scripts\check.ps1
. .\scripts\toolchain.ps1
npm.cmd --prefix frontend run e2e
```

check 会按锁文件重新安装前端依赖。端到端测试单独启动隔离端口，需要本机 Edge 或指定 Chrome。详细说明见[测试计划](docs/09-测试与验收.md)。

# 寻迹 · AI 校园失物招领系统（后端）

> 课程小组作业 · **D 同学的分工交付**：数据库设计、物品管理、认领审核、业务逻辑。
> 技术栈：Python 3.11+ / FastAPI / SQLAlchemy 2.0 / SQLite（可切 MySQL 8.0）。
> 无需前端即可完整演示：自带演示数据、接口文档、端到端演示脚本和 36 个自动化测试。

---

## 一、这个仓库交付了什么

| D 的分工任务 | 对应实现 |
| --- | --- |
| 数据库设计 | `app/models.py`（8 张表 + 索引 + 外键 + CHECK 约束）、`sql/schema_mysql.sql`（MySQL 版 DDL） |
| 物品管理 | `app/routers/items.py`、`app/services/items.py`：发布 / 编辑 / 关闭 / 确认归还 / 软删除 / 搜索筛选分页 |
| 认领审核 | `app/routers/claims.py`、`app/services/claims.py`：申请、撤回、通过、驳回、超时过期、重复申请限制 |
| 业务逻辑 | 状态机、权限校验、乐观锁防并发、事务一致性、联系方式脱敏、站内通知、审计日志、后台看板 |
| 支撑能力 | 登录鉴权（可撤销令牌）、AI 匹配接入点（E 的模型可直接对接） |

---

## 二、目录结构

```
xunji/
├── app/
│   ├── main.py            # 应用工厂 + 路由挂载 + CORS
│   ├── config.py          # 环境变量配置
│   ├── db.py              # engine / session / Base
│   ├── models.py          # ★ 数据库设计（8 张表）
│   ├── schemas.py         # 请求体校验
│   ├── serializers.py     # 出参组装（含字段权限：联系方式脱敏）
│   ├── security.py        # 密码哈希、令牌、当前用户依赖
│   ├── errors.py          # 统一错误码
│   ├── constants.py       # 角色/状态/状态机定义
│   ├── utils.py           # 时间、脱敏、文本相似度
│   ├── seed.py            # 演示数据
│   ├── routers/           # auth / items / claims / notifications / admin / meta
│   └── services/          # items / claims / matching / notify / audit / stats
├── scripts/
│   ├── init_db.py         # 建表 + 写入演示数据
│   └── demo_flow.py       # 端到端业务流程演示（一条命令跑完闭环）
├── sql/
│   ├── schema_mysql.sql   # MySQL 8.0 建表脚本（含视图）
│   └── seed_base.sql      # 分类/地点基础数据
├── tests/                 # 36 个自动化测试
├── requirements.txt
└── README.md
```

---

## 三、快速开始（3 分钟）

```bash
cd xunji

# 1. 安装依赖
python -m venv .venv
# Windows: .venv\Scripts\activate    macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt

# 2. 建表并写入演示数据
python scripts/init_db.py --reset

# 3. 启动服务
uvicorn app.main:app --reload --port 8000
```

打开接口文档：<http://127.0.0.1:8000/docs>（可以直接在页面上点“Authorize”填 token 调试）。

**演示账号**

| 角色 | 账号 | 密码 |
| --- | --- | --- |
| 管理员（审核老师） | `20200001` | `admin123` |
| 学生 | `20230001` ~ `20230005` | `123456` |

**一条命令看完整闭环**（登录 → 发布 → AI 匹配 → 申请认领 → 审核通过 → 确认归还 → 通知 → 看板）：

```bash
python scripts/demo_flow.py
```

**跑测试**

```bash
pytest            # 36 passed
```

---

## 四、业务流程与状态机

```
                    ┌────────────── 审核通过（认领申请 approved）──────────────┐
                    │                                                          ▼
 发布 ──> [published] ───────────────────────────────────────────────────> [claimed]
              │  │                                                             │
              │  └──────── 发布者/管理员关闭 ────────┐                          │ 发布者确认已归还
              │                                      ▼                          ▼
              └──────────────────────────────> [closed]                   [completed]
```

认领申请状态机：

```
pending ──approve──> approved        物品 published -> claimed，其余 pending 自动驳回
pending ──reject───> rejected        必须填写审核意见
pending ──cancel───> cancelled       申请人主动撤回
pending ──expire───> expired         超过 7 天无人处理（管理员/定时任务触发）
```

### 核心业务规则（答辩可直接讲）

1. **不能认领自己发布的物品**，物品状态不是 `published` 时不可申请。
2. 同一物品同一用户**最多同时存在 1 条待审核申请**，被驳回后最多再申请 2 次（`XUNJI_MAX_CLAIM_ATTEMPTS`，默认 3 次）。
3. **审核权限**：管理员或该物品的发布者；任何人不能审核自己的申请。
4. **审批通过是一个事务**：物品置为 `claimed` + 申请置为 `approved` + 同物品其他待审核申请自动驳回 + 三方通知，一起提交或一起回滚。
5. **并发安全**：`items.version` 乐观锁。两个管理员同时点“通过”，只有一个成功，另一个返回 `409 ITEM_STATE_CHANGED`。
6. **关闭物品**时挂在它上面的待审核申请自动失效并通知申请人，不会留下“永远待审核”的脏数据。
7. **联系方式脱敏**：只有发布者本人、管理员、认领已通过的人能看到完整手机号，其他人看到 `138****5678`。
8. **软删除 + 审计**：物品删除只打 `deleted_at`；`item.create / item.update / claim.approve …` 全部落 `audit_logs`，可追溯。

---

## 五、数据库设计

### 表一览

| 表 | 作用 | 关键设计 |
| --- | --- | --- |
| `users` | 用户（学生 / 管理员） | 学号唯一，密码 PBKDF2-SHA256 加盐存储 |
| `categories` | 物品分类 | 与 AI 识别类别对齐，可停用 |
| `locations` | 校园地点 | 带 `area` 片区，用于匹配加分 |
| `items` | 物品（失物 + 招领统一建模） | `type` 区分 lost/found；`version` 乐观锁；`deleted_at` 软删除；AI 字段预留 |
| `claims` | 认领申请 | 唯一键 `(item_id, applicant_id, attempt_no)` 防重复；审核人/意见/时间留痕 |
| `notifications` | 站内消息 | 按用户+已读状态建索引 |
| `audit_logs` | 操作审计 | 冗余 `actor_name`，用户删除后仍可追溯 |
| `auth_tokens` | 登录令牌 | 可撤销，天然支持“退出即失效” |

### 关系

```
users 1 ──< items 1 ──< claims >── 1 users (申请人)
  │            │  └────> categories / locations
  │            └──< notifications（按 ref_type/ref_id 关联）
  └──< audit_logs / auth_tokens
```

### 几个设计取舍（写实验报告可直接用）

- **失物与招领合并成一张 `items` 表**：两者字段完全相同，只有 `type` 不同；一张表让“匹配”变成同表自连接，查询和索引都更简单。
- **状态用字符串而不是 0/1/2**：可读性强，出问题时看日志/数据库一眼就懂；约束交给 CHECK + 应用层状态机双重把关。
- **`attempt_no` + 唯一键**：把“同一用户对同一物品的第 N 次申请”变成数据库层面的唯一约束，避免并发下重复插入。
- **乐观锁而不是悲观锁**：审批冲突是低频事件，乐观锁不需要长时间持锁，SQLite/MySQL 行为一致。
- **时间统一 UTC 存库**：避免服务器/前端时区不一致导致“丢失时间”错乱，出参统一带 `Z`。

---

## 六、接口清单

Base URL：`/api/v1`，认证方式：`Authorization: Bearer <token>`。
完整字段与在线调试见 `/docs`。

### 认证

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/auth/register` | 公开 | 注册（学生），返回 token |
| POST | `/auth/login` | 公开 | 登录，返回 token |
| POST | `/auth/logout` | 登录 | 退出，令牌立即失效 |
| GET | `/auth/me` | 登录 | 当前用户 |
| PATCH | `/auth/me` | 登录 | 修改资料 |
| POST | `/auth/password` | 登录 | 修改密码 |

### 物品

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/items` | 公开 | 搜索 + 筛选（`keyword/type/status/category_id/location_id/date_from/date_to/sort/page`） |
| GET | `/items/mine` | 登录 | 我发布的（含全部状态） |
| POST | `/items` | 登录 | 发布失物/招领 |
| GET | `/items/{id}` | 公开 | 详情（按权限脱敏联系方式，自动 +1 浏览量） |
| PATCH | `/items/{id}` | 发布者/管理员 | 编辑（已认领后仅允许改联系方式） |
| POST | `/items/{id}/close` | 发布者/管理员 | 关闭，联动取消待审核申请 |
| POST | `/items/{id}/complete` | 发布者/管理员 | 确认已归还 |
| DELETE | `/items/{id}` | 发布者/管理员 | 软删除 |
| GET | `/items/{id}/matches` | 公开 | AI 相似物品推荐 |

### 认领

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/claims` | 登录 | 提交认领申请 |
| GET | `/claims/mine` | 登录 | 我提交的申请 |
| GET | `/claims/received` | 登录 | 我发布的物品收到的申请 |
| GET | `/claims/{id}` | 相关人/管理员 | 申请详情 |
| POST | `/claims/{id}/cancel` | 申请人 | 撤回 |
| POST | `/claims/{id}/review` | 管理员/发布者 | `{"action":"approve\|reject","note":"..."}` |

### 消息与管理后台

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/notifications` | 登录 | 消息列表（`only_unread`） |
| GET | `/notifications/unread-count` | 登录 | 未读数 |
| POST | `/notifications/{id}/read`、`/notifications/read-all` | 登录 | 标记已读 |
| GET | `/admin/dashboard` | 管理员 | 看板（数量/找回率/平均审核时长/热门分类地点） |
| GET | `/admin/claims` | 管理员 | 全部申请 |
| POST | `/admin/claims/expire` | 管理员 | 触发超时申请过期 |
| GET | `/admin/audit-logs` | 管理员 | 审计日志 |
| GET | `/admin/users` | 管理员 | 用户列表 |
| GET | `/admin/ai/pending` | 管理员/服务账号 | 待 AI 识别队列 |
| POST | `/admin/items/{id}/ai-result` | 管理员/服务账号 | 回填 AI 识别结果 |

### 错误格式

所有业务错误统一返回：

```json
{ "code": "CLAIM_NOT_PENDING", "message": "该申请已处理，不能重复审核" }
```

前端只判断 `code`，`message` 直接展示给用户。常用错误码：
`UNAUTHORIZED`、`FORBIDDEN`、`ITEM_NOT_FOUND`、`ITEM_STATUS_INVALID`、`ITEM_LOCKED`、
`CLAIM_OWN_ITEM`、`CLAIM_DUPLICATE`、`CLAIM_NOT_PENDING`、`CLAIM_LIMIT_EXCEEDED`、`ITEM_STATE_CHANGED`。

---

## 七、与 E（AI 工程师）的对接方式

后端已经把 AI 能力做成**可插拔**，E 的模型还没上线时系统也能完整跑通（规则匹配兜底）。

| 能力 | 接入点 | 说明 |
| --- | --- | --- |
| 图片识别物品类别 / 特征 | `GET /admin/ai/pending` 拉取待识别物品 → 模型推理 → `POST /admin/items/{id}/ai-result` 回填 `ai_category / ai_tags / ai_confidence` | 识别结果会展示在物品详情，并参与匹配打分 |
| 智能匹配 | 配置环境变量 `XUNJI_AI_SERVICE_URL=http://<E的服务>:<port>`，后端会 POST `{base}/match` | 请求体包含物品信息 + 候选列表；响应 `{"matches":[{"item_id":33,"score":87,"reason":"类别一致"}]}`；超时或报错自动回退规则匹配 |
| 相似物品推荐 | `GET /items/{id}/matches` | 前端（C 的匹配页）直接调用即可，无需关心是 AI 还是规则 |

规则匹配打分（兜底逻辑）：类别一致 +45、同一地点 +20（同片区 +8）、文本相似度最高 +25、时间接近 +5~10，低于 40 分不展示。

---

## 八、测试覆盖

`pytest` 共 36 个用例，全部通过，覆盖：

- **认证**：注册、重复学号、错误密码、退出令牌失效、改密、越权访问管理接口
- **物品**：编号规则、默认状态、联系方式脱敏、筛选/搜索/分页、编辑权限、状态机非法流转、软删除、非法分类、未来时间校验
- **认领**：认领自己的物品、重复申请、申请次数上限、审核权限、通过后自动驳回其他申请并通知、重复审核、驳回必填意见、撤回、关闭物品联动取消、完成后通知
- **匹配**：失物↔招领命中、无关物品不命中、只匹配互补类型、AI 队列与结果回填
- **后台**：看板统计、审计日志、超时申请自动过期、用户检索

---

## 九、切换到 MySQL

```bash
pip install pymysql
set XUNJI_DATABASE_URL=mysql+pymysql://root:密码@127.0.0.1:3306/xunji?charset=utf8mb4
python scripts/init_db.py --reset
```

也可以直接用 `sql/schema_mysql.sql` 建库建表，再执行 `sql/seed_base.sql` 灌入分类和地点。
（SQLite 与 MySQL 共用同一套 ORM 代码，没有数据库方言差异带来的额外改动。）

---

## 十、可选的后续扩展

- 图片上传（当前接口接收图片 URL，组内可加本地/OSS 上传）
- 认领申请的申诉与二次审核
- 定时任务（APScheduler / cron 调 `/admin/claims/expire`）
- 信用分：恶意认领扣分，低分限制申请
- 接口鉴权升级为「服务账号」，供 E 的模型服务调用管理接口
