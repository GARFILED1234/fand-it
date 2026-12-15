# 寻迹 · FandIt

五人软件工程课程项目，工作目录和代码统一使用 **FandIt**。当前分支在 v0.1 基础上接入账号认证、图片上传与用户管理。先走通一个例子，再按[分工](docs/01-团队与任务.md)接手。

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
| 广场搜索、分类、发布、详情、注册、JWT 登录与角色鉴权、图片上传与预览、昵称与密码修改、管理员查询和禁用恢复 | B 个人中心与我的发布 |
| 按字段打分、显示候选和理由 | E 多模态识别、评估、匹配推送，B 接入识别建议 |
| 申请、驳回、通过、归还、站内通知 | C 管理后台整合、待办、已读，D 审核、分页与统计 |
| H2 自动建库、MySQL 开发配置、测试 | MySQL 8 实机验收、部署安全检查、课程过程记录 |

**限本机和虚构数据。** demo 使用内存数据库，重启后账号、会话和新帖都会清空。MySQL 需要配置签名密钥，旧库需按版本升级认证、图片和用户管理相关表，见[环境手册](docs/02-环境与部署.md)。请使用专用测试密码。尚无图片识别，评分只用于寻找线索。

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

协作归档可运行 .\scripts\share.ps1，打包前检查源文件内没有个人信息或密钥。同名包已存在时脚本会停止，避免覆盖。
