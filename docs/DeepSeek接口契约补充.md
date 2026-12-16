# E 部分：AI 图片特征建议接口

| 方法 | 路径 | 权限 | 请求 |
|---|---|---|---|
| POST | `/api/ai/suggestions` | 登录用户 | `{"imageId":"UUID","consent":true}` |

- 图片必须来自当前用户的 `/api/files/upload`。
- `consent` 必须为 `true`，否则返回 400。
- 图片只发送给配置的 DeepSeek 视觉模型，不保存模型原始响应。
- 成功返回 `available=true` 和 `suggestion`；模型未启用、失败或无有效结果返回 `available=false`。
- 结果必须由用户核对、编辑；接口不自动发布，不认定物品归属，不自动创建匹配。
