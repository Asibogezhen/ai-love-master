# AI恋爱大师 开发日志

## 2026-07-26：核心功能打磨与问题修复

### 1. 路线图不显示

**问题**：策划约会后路线图始终不出现，日志显示 `generateDatingPlan` 工具未被调用。

**根因分析**（两层）：
1. 服务器运行的是 7月24日旧代码，`DatingTools` 中根本没有注入 `RouteMapTools`，路线图生成逻辑缺失
2. JSON 提取用 `plan.lastIndexOf('{')` 定位路线数据，在嵌套 JSON（stops 数组内有多个对象）中会匹配到数组内部的 `{`，导致解析出无效 JSON

**改进**：
- 将 JSON 提取改为以 `"routeTitle"` 为锚点 + 花括号配对深度计数，精确截取完整 JSON 对象
- 新增 `extractRouteJsonViaLLM()` 兜底：主 LLM 未输出路线 JSON 时，用第二次 LLM 调用专门提取
- 清理可能的 markdown 代码块包裹（```json ... ```）
- 更新系统提示词，明确告诉 AI「generateDatingPlan 已包含路线图，无需单独调用 generateRouteMap」

### 2. 跨会话记忆丢失

**问题**：用户开启新对话后，AI 忘记之前聊过的内容。

**根因**：服务器旧代码使用 `sessionId + ":" + provider` 作为记忆键，每个会话有独立记忆。前端 `newSession()` 会生成新 sessionId，导致后端创建全新记忆。

**改进**：
- `LoveAppService` 所有方法统一使用 `"global:" + provider` 作为记忆键
- `conversationId` 统一设为 `"global"`
- `MessageWindowChatMemory` 窗口扩大到 `maxMessages(100)`
- `clearSession()` 改为清除所有全局记忆（因为是共享的）
- 服务器重新编译部署

### 3. 约会地点脱离实际（距离约束被忽略）

**问题**：用户说"五公里内"，生成的方案完全不考虑地点间距，跨区选点。

**根因**：`generateDatingPlan` 工具只有 `city`、`preference`、`budget` 三个参数，用户附加的约束（五公里内、安静、靠窗等）无处传递，被 AI 直接丢弃。

**改进**：
- 新增 `constraints` 参数，专门接收用户的额外约束条件
- 搜索词融合约束（如 `"北京 文艺 五公里内 约会地点推荐"`）
- LLM prompt 加入"核心规则"板块：
  - 3 个地点必须在同一商圈或步行可达范围内（≤2 公里）
  - 交通时间不超过 20 分钟
  - 用户的特殊要求必须全部满足
- 要求 LLM 在输出中明确说明各地点之间的距离关系
- 更新系统提示词，告诉 AI 把用户约束如实传入 `constraints` 参数

### 4. 图片与约会地点不匹配

**问题**：下载的图片是通用浪漫场景，跟推荐的具体地点（如"石坪栈道"、"168.SWEETU油罐咖啡馆"）毫无关系。

**根因**：没有为具体地点搜索图片的逻辑。AI 自行搜索通用关键词（如"浪漫约会场景"），完全不关联方案中的地点名。

**改进**：
- `generateDatingPlan` 提取路线 JSON 后，新增 `searchVenueImages()` 方法
- 为每个地点名 + 城市名精确搜索（如 `"苍南 石坪栈道 环境 实景图"`）
- 第一次搜索无图时，用纯地点名 + 城市名二次重试
- 三个地点的图片搜索使用 `CompletableFuture` 并行执行，耗时从 ~15s 降至 ~5s

### 5. 图片加载超时（60s timeout）

**问题**：前端一直显示"思考中"，60 秒后超时断开。

**根因分析**（两层）：
1. 最初 `searchVenueImages` 会同步下载每张远程图片到本地，每个下载超时 23 秒（8s connect + 15s read），3 张图片最多耗时 69 秒
2. 图片搜索 + LLM 生成 + 天气查询均为串行，单次 `generateDatingPlan` 调用实测耗时 71 秒
3. 前端 axios `timeout: 60000` 在结果返回前就断连了

**改进**：
- 去掉同步图片下载，直接使用远程 URL（浏览器渲染远程图片没问题）
- 三个地点图片搜索改为 `CompletableFuture` 并行，总耗时约 5 秒
- 前端 axios 超时从 60s 增加到 180s（3 分钟）
- PDF 导出时如需嵌入图片，改为预下载到本地 `/api/images/` 后读取，本地文件 100% 可靠

### 6. PDF 导出三连坑

**问题 1：中文文件名导致 HTTP 响应头非法**

`Content-Disposition: attachment; filename="恋爱大师-xxx.pdf"` → Tomcat 拒绝：`The Unicode character [恋] cannot be encoded as it is outside the permitted range of 0 to 255`

**改进**：文件名改为 ASCII `lovemaster-xxx.pdf`，通过 `filename*=UTF-8''` 编码保留中文提示

**问题 2：内容被截断**

`trimToFirstHeading()` 方法砍掉了第一个标题前的所有文本，导致 AI 的客套结语（"如果你对这个计划满意…"）在 PDF 中消失。

**改进**：直接删除该方法，保留完整原始内容，不再自作聪明地裁剪

**问题 3：图片显示为超链接**

远程图片 URL（tripcdn.com、storage.googleapis.com 等）在 PDF 导出时下载失败（403、HTML 响应等），只显示占位文本。

**改进**：约会方案中的地点图片通过 `downloadToLocal` 预先下载到本地 `/api/images/`，PDF 从本地读取。后来为了速度去掉同步下载，改用远程 URL 直接展示（浏览器正常），PDF 问题另案处理

### 7. 消息撤回交互优化

**问题**：撤回按钮藏在气泡内部左下角，hover 才显示，颜色半透明，用户很难发现。

**改进**：
- 第一版：按钮移到气泡左侧，红色样式，始终可见 → 用户反馈效果不好
- 最终版：改为**右键菜单**，在发送中的用户消息上点右键弹出"↩ 撤回消息"选项，点击空白处关闭

### 8. 快捷操作去重

**问题**：QuickActions 底部栏有"做个测评"，WelcomeBanner 首页卡片也有"恋爱测评"，功能重复。

**改进**：从 QuickActions 移除"做个测评"，保留 WelcomeBanner 的"恋爱测评"卡片

### 9. 环境配置记忆

**问题**：多次搞错前端端口（默认以为 5173，实际是 5275）。

**改进**：保存到全局记忆文件，不再遗忘

---

## 技术要点总结

| 技术点 | 教训 |
|--------|------|
| `lastIndexOf` | 不能用于结构化的嵌套数据定位，必须用语义锚点 + 配对计数 |
| 工具参数设计 | 要给用户自由输入预留通道（如 `constraints`），不要只设计固定枚举参数 |
| HTTP 响应头 | `Content-Disposition` filename 不能含非 ASCII 字符，用 `filename*=UTF-8''` |
| 图片搜索 | Tavily 是文本搜索引擎，搜具体店名效果差，加城市名 + "环境" 提升命中率 |
| 并行优化 | `CompletableFuture` 对独立 API 调用的效果立竿见影 |
| 前端超时 | 工具链调用（LLM + 搜索 + 图片）的总耗时远超大模型直回，超时要设 3 分钟以上 |
| 右键菜单 | 比 hover 按钮更适合"偶尔使用但有破坏性"的操作（如撤回） |
| 代码部署 | 编译了 ≠ 部署了，服务器必须重启才能生效 |
