# B 前端联调说明

## 两种运行方式

- 仓库根目录双击「启动寻迹联调版.bat」或执行 `./scripts/preview-board.ps1 -OpenBrowser`。依赖 Git、JDK 17 或 21、Maven、Node.js 22.12+。需要本地已获取 A 的 fec22a9、D 的 ec44ff5 和 common 的 929af3a。脚本用 git archive 将三个快照的对应目录导出到 target/board-preview，在该目录构建临时服务。不会切换或合并分支。D 的物品代码依赖 common 中的 AuditLog。不要在临时目录内手工开发。
- 双击「启动寻迹.bat」可运行原演示服务。演示版昵称、编辑预览与文字草稿只对当前标签页有效，编辑预览不参与服务器匹配。身份切换保留在演示模式。图片只在本机预览。两套服务均使用 5173 和 8080，切换前停止旧服务。
- 独立前端可在 frontend 目录执行 `npm ci` 和 `npm run dev`。通过 API_TARGET 指向现有后端，默认使用本机 8080。地图 /map 与广场共用帖子接口。

## 认领、消息与管理后台

请使用「启动寻迹联调版.bat」验收以下功能。认领列表、已读和匹配提醒依赖 scripts/board-preview 中的联调实现。原演示后端仅提供基础消息列表，不支持这些扩展接口。

- 登录后进入「我的认领」查看申请进度，切到「待办」处理收到的申请或确认线下归还。列表不显示证明。点击消息打开最新详情，或单独标为已读。消息页显示最近 50 条，进入或刷新时更新。
- 发布时沿用 RuleMatcher 的反向候选前五名。联调暂定 80 分及以上，按寻物与招领 ID 对去重，双方各收一次站内提醒。地点 2 统一为食堂，细分建筑写在描述内，不参与地点分值区分。
- 管理后台仅联调版可用。默认从启动窗口读取 board_admin 的临时密码。也可在启动前设置 FANDIT_PREVIEW_PASSWORD（12 至 128 位），此时不打印密码。仅用于本机隔离 H2，重启数据重置。
- 登录管理员后进入 /admin。可搜索及停启普通账号、下架开放帖子、恢复已下架帖子、查看最近 100 条成功处理记录。处理需填写原因。待审核、待交付与已归还的帖子禁止下架。统计包含已下架的历史发布量，归还量只计 FOUND 且 RETURNED。
- scripts/prepare-board.mjs 在固定快照导出后应用接口、下架状态与查询过滤，管理接口在 scripts/BoardAdmin.java。正式整合时需将这些变更迁移至鉴权后端和数据库迁移脚本，勿部署临时管理员。

## 验收流程

1. 在联调版创建临时账号，进入个人中心修改昵称。修改密码后重新登录。验证退出后访问我的发布会返回登录页。
2. 新发布支持单张 JPG、PNG 或 WebP，最大 5 MB。选择或拖放后会上传草稿图片，发布前可删除或更换。编辑现有帖子保留原图和类型。移除图片、离开表单会尝试清理未绑定的图片，网络失败或直接关闭浏览器时依赖服务端过期回收。
3. 发布后从我的发布进入编辑。仅本人且状态为 OPEN 的记录可编辑。其他状态由服务端锁定。通过 PATCH /api/items/{id} 更新展示字段。当前没有删除发布记录的接口。
4. 按类型、分类、区域、状态和关键词检索，可按发布日期、事件日期或寻找中优先排序。每页 6、9、18 或 36 条。D 的分页服务按 50 条分批读取匹配数据，再做跨页排序、区域、状态和本人筛选。旧数组接口最多 100 条。大数据量时需要服务端接管组合筛选和排序。
5. 校园地图的构建插件 tools/contours.mjs 将原始坐标转成相对路径，并预先计算包围盒。单测逐点检查内外环。变更路径后执行 npm test、npm run build 与地图回归。

## AI 接口约定

图片上传成功后，用户主动点击「AI 识别」，前端先征得用户同意，再调用 /api/ai/suggestions。

请求 JSON：

```json
{"imageId":"图片UUID","consent":true}
```

成功响应结构：

```json
{"available":true,"suggestion":{"title":"纸质地图","color":"绿色","categoryId":3,"description":"校园导览图"},"message":"识别完成，请核对并自行编辑"}
```

前端请求超时 12 秒。模型未配置、识别失败或超时均允许用户手动填写。AI 结果只作为建议，支持逐项采纳或全部采纳。

真实模型启用前，在后端进程环境中设置 FANDIT_AI_DEEPSEEK_ENABLED=true、DEEPSEEK_API_KEY。可选设置 DEEPSEEK_BASE_URL 和 DEEPSEEK_MODEL。密钥只保存在服务端环境变量，不放进前端 .env 或 Git。

## 验证命令

在仓库根目录执行，先安装前端依赖并打包演示后端。浏览器用例使用 Edge 与独立端口 5174、18080。AI 测试通过 Playwright 拦截请求模拟成功和失败。

```powershell
. ./scripts/toolchain.ps1
npm.cmd --prefix frontend test
npm.cmd --prefix frontend run build
npm.cmd --prefix frontend run e2e
./scripts/preview-board.ps1 -BuildOnly
$env:FANDIT_TEST_JAR='../target/board-preview/backend/target/fandit-api-0.1.0.jar'
$env:FANDIT_TEST_AI='true'
npm.cmd --prefix frontend run e2e -- e2e/account.spec.js
Remove-Item Env:FANDIT_TEST_JAR, Env:FANDIT_TEST_AI
```
