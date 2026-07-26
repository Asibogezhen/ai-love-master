# AI 恋爱大师

基于 Spring AI 的智能恋爱助手，提供情感咨询、约会策划、关系评估、报告生成等一站式服务。支持云端/本地双模型切换，集成天气、搜索、路线图、PDF 导出等实用工具。

## 功能

### 对话与咨询
- **多模式对话**：支持纯文本、RAG 知识库增强、ReAct 工具调用、截图分析四种对话模式
- **双模型切换**：阿里云百炼 DashScope（云端）和 Ollama（本地）一键切换
- **聊天记录分析**：上传微信/QQ 聊天截图，多模态视觉模型自动分析双方沟通模式、关系状态并给出话术参考

### 情感评估
- **六维恋爱测评**：沟通方式、亲密度、信任度、冲突处理、价值观契合、成长空间六个维度
- **AI 自动分析**：每个维度 4 道题，自动评分并生成分析报告（优势、风险、推荐书籍、改善活动）
- **关系状态诊断**：判定当前关系所处阶段并给出针对性建议

### 约会策划
- **个性化约会方案**：输入城市、偏好、预算，结合实时天气和网络搜索自动生成完整方案
- **可视化路线图**：生成标注时间、地点、交通方式的手绘风格路线 PNG 图
- **实景图片搜索**：自动搜索约会地点的网络实景照片

### 报告与导出
- **恋爱报告生成**：自由描述 → 结构化 JSON 报告（情感状态、优势、风险、建议、评分）
- **PDF 导出**：支持将对话内容或报告导出为带图片的精美 PDF
- **分镜脚本 TXT 导出**：支持导出结构化的约会脚本

### 工具能力
- **互联网搜索**：Tavily 搜索引擎，支持网页搜索和图片搜索
- **天气查询**：和风天气 API，实时天气 + 7 日预报
- **日期计算**：恋爱天数、纪念日倒计时、纪念日是星期几
- **网页抓取**：提取网页正文内容辅助分析

## 技术栈

| 层 | 技术 |
|---|---|
| 后端框架 | Spring Boot 3.4.5 + Java 21 |
| AI 引擎 | Spring AI 1.0 + DashScope + Ollama |
| 向量存储 | PostgreSQL 16 + PGVector (HNSW 索引) |
| 前端 | Vue 3 + TypeScript + Vite + TailwindCSS 4 |
| API 文档 | Knife4j (Swagger) |
| 协议 | MCP Server/Client (SSE) |
| 工具库 | Hutool、Jsoup、OpenPDF |

## 项目结构

```
AI恋爱大师/
├── src/main/java/com/lovemaster/
│   ├── LoveMasterApplication.java   # 入口
│   ├── advisor/                     # ReAct 推理追踪、日志记录
│   ├── config/                      # 属性配置、工具注册、SPA路由
│   ├── controller/                  # ChatController、AssessmentController、ReportController、FileController
│   ├── dto/                         # 数据传输对象（报告、评估、消息类型）
│   ├── rag/                         # 知识库初始化（PGVector加载markdown知识库）
│   ├── service/                     # LoveAppService（核心对话编排）、AssessmentService、AssessmentStore
│   ├── tools/                       # 工具类（搜索、天气、网页抓取、约会方案、图片、路线图、日期、PDF导出）
│   └── debug/                       # HTTP日志配置
├── src/main/resources/
│   ├── application.yml              # 应用配置
│   ├── knowledge/                   # RAG 知识库（6篇恋爱心理学文章）
│   └── assessment/questions.json    # 测评问卷
├── lovemaster-frontend/             # 前端源码
│   └── src/
│       ├── api/                     # API 接口封装（axios client、chat、report、mcp）
│       ├── components/chat/         # 聊天组件（消息气泡、规划卡片、操作面板）
│       ├── components/layout/       # 布局组件（侧边栏）
│       ├── stores/                  # Pinia 状态管理（chatStore）
│       ├── types/                   # TypeScript 类型定义
│       ├── views/                   # 页面（ChatView、ReportsView、ReportDetail）
│       └── router/                  # Vue Router 路由
├── docker-compose.yml               # PostgreSQL + pgvector 容器
├── pom.xml                          # Maven 依赖
├── start.bat                        # 一键启动脚本
└── .env.example                     # 环境变量模板
```

## 快速开始

### 环境要求

- JDK 21+
- Maven 3.8+
- Docker Desktop（数据库）
- Node.js 18+（前端开发）
- Ollama（可选，本地模型）

### 1. 克隆项目

```bash
git clone https://github.com/Asibogezhen/ai-love-master.git
cd ai-love-master
```

### 2. 配置 API Key

```bash
# 复制环境变量模板
cp .env.example .env
```

编辑 `.env`，填入你的 API Key：

```env
DASHSCOPE_API_KEY=你的阿里云百炼Key
TAVILY_API_KEY=你的Tavily搜索Key
HEFENG_API_KEY=你的和风天气Key
```

### 3. 启动数据库

```bash
docker compose up -d
```

### 4. 构建并启动

```bash
# 构建前端（仅首次或前端修改后）
cd lovemaster-frontend
npm install
npm run build
cd ..

# 复制前端到 Spring Boot 静态目录
cp -r lovemaster-frontend/dist/* src/main/resources/static/

# 构建并启动后端
mvn package -DskipTests
java -jar target/ai-love-master-0.0.1-SNAPSHOT.jar
```

或直接双击 `start.bat` 一键启动。

### 5. 访问

浏览器打开 `http://localhost:8090`

## 使用 Ollama 本地模型

1. 安装 [Ollama](https://ollama.com)
2. 拉取模型：`ollama pull qwen2.5:1.5b`
3. 在聊天界面左上角切换 Provider 为 `ollama`

> 注意：本地模型不支持 ReAct 工具调用和多模态，适合纯文本聊天和 RAG 增强对话。
