# E 部分：AI 图片特征建议接口

| 方法 | 路径 | 权限 | 请求 |
|---|---|---|---|
| POST | `/api/ai/suggestions` | 登录用户 | `{"imageId":"UUID","consent":true}` |

- 图片必须来自当前用户的 `/api/files/upload`。
- `consent` 必须为 `true`，否则返回 400。
- 图片只发送给配置的 DeepSeek 视觉模型，不保存模型原始响应。
- 成功返回 `available=true` 和 `suggestion`；模型未启用、失败或无有效结果返回 `available=false`。
- 结果必须由用户核对、编辑；接口不自动发布，不认定物品归属，不自动创建匹配。

## 开关与验收

默认关闭外部模型。`GET /api/health` 的 `vision` 返回 `off` 时，页面只提供本地演示。联调旧后端未返回该字段时也使用演示。启用前确认使用的服务和模型接受带图片的请求。仅在后端进程设置环境变量，禁止写入仓库、前端或日志。

| 环境变量 | 用途 |
|---|---|
| FANDIT_AI_DEEPSEEK_ENABLED | 设为 true 启用，重启后 vision 为 deepseek。该标志只表示已配置 |
| DEEPSEEK_API_KEY | 启用时必填，使用独立的开发凭据 |
| FANDIT_AI_DEEPSEEK_MODEL | 设为服务商明确支持图片输入的模型名 |

只发送用户本次确认的 JPEG 草稿。连接超时 3 秒，后端读取超时 9 秒，前端单次请求上限 12 秒。有效建议示例为 `{"available":true,"suggestion":{"title":"耳机","categoryId":1,"color":"白色","description":"带充电盒"},"message":"识别完成，请核对并自行编辑"}`。已发布、过期和非本人图片均返回 404。

自动化测试使用模拟响应，无真实模型调用。检查真实服务可用性时只用经许可的测试图片，单独记录模型名、耗时及人工修正项。
