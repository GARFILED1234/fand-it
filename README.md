# 寻迹 · FandIt

五人软件工程课程项目，工作目录和代码统一使用 **FandIt**。当前版本 v0.1 为本地开发基线。先走通一个例子，再按[分工](docs/01-团队与任务.md)接手。

## Windows 快速启动

需要 JDK 17 或 21、Maven 3.9、Node.js 22.12+（推荐 22 或 24）、npm。首次安装需联网。在项目根目录打开 PowerShell。

```powershell
.\scripts\dev.ps1
```

看到地址后打开 [信息广场](http://127.0.0.1:5173)，按 Ctrl+C 停止。脚本只在当前进程选择 JDK，构建后以 demo 模式启动，**重启清空数据**。数据库和大模型账号均可暂不配置。其他平台和分步命令见[环境手册](docs/02-环境与部署.md)。

**三分钟验收**　默认小林点开「白色无线耳机」→ 选择 100 分的「白色耳机盒」→ 填一条虚构特征并申请 → 右上切换小周 → 通过、确认已线下归还 → 切回小林查看消息。另可发布一条当天的寻物帖，再换身份发布同日同类同色同地点招领帖。

## 当前边界

| 已可运行 | 仍需组员开发 |
|---|---|
| 广场搜索、分类、发布、详情、演示身份 | A 真实注册、鉴权、图片存储，B 个人中心、图片表单 |
| 按字段打分、显示候选和理由 | E 多模态识别、评估、匹配推送，B 接入识别建议 |
| 申请、驳回、通过、归还、站内通知 | C 管理后台、待办、已读，D 审核、分页与统计 |
| H2 自动建库、MySQL 开发配置、测试 | MySQL 8 实机验收、部署安全检查、课程过程记录 |

**仅限本机与虚构数据。** X-Demo-User 可任意切换，mysql 配置也沿用演示身份。没有正式登录与真实图像识别。评分不证明物品归属。不要暴露到公网或填入真实证件、联系方式、密码及认领凭证。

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
