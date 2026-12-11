<div align="center">

# 🧠 Atelier Agent

### 一个不会失忆的 AI 助手

LangChain4j · Spring Boot 3.5 · DeepSeek · MongoDB · ChromaDB

[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.java.net/projects/jdk/17/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-green.svg)](https://spring.io/projects/spring-boot)
[![LangChain4j](https://img.shields.io/badge/LangChain4j-1.17-blue.svg)](https://docs.langchain4j.dev)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

</div>

---

> **"你告诉它你不喜欢香菜，下次开新对话，它还记得。"**

普通 AI 每开一个新对话就失忆。Atelier Agent 不一样——它有跨会话的长期记忆，像朋友一样越用越懂你。

你说项目用 Spring Boot，它下次默认你的技术栈。你纠正它"Windows 上没有 python3"，它再也不会犯同样的错。你透露你是大三学生，它从此调整回答的深度。

这不是"记住你刚才说了什么"，是**真的记住你这个人**。

---

## 📌 目录

- [✨ 它有什么不同](#-它有什么不同)
- [🧠 记忆系统](#-记忆系统)
- [🔧 不只是记忆](#-不只是记忆)
- [🏗️ 架构设计](#️-架构设计)
- [🚀 快速开始](#-快速开始)
- [📂 项目结构](#-项目结构)
- [🙏 致谢](#-致谢)

---

## ✨ 它有什么不同

| | 普通 AI 聊天 | Atelier Agent |
|---|---|---|
| **新对话** | 失忆，重新自我介绍 | 记得你是谁、喜欢什么 |
| **偏好** | 每次都要重复说 | 说一次，永远记住 |
| **纠错** | 下次还犯同样的错 | 记下教训，不再重蹈覆辙 |
| **项目背景** | 每次重新解释 | 自动带入上下文 |
| **历史对话** | 找不到 | 跨会话搜索召回 |

---

## 🧠 记忆系统

### 三层记忆架构

```
┌─────────────────────────────────────────────────────┐
│                    对话记忆 (短期)                     │
│         当前会话的上下文，MongoDB 持久化               │
│         "你刚说了这个需求，刚传了这个文件"              │
├─────────────────────────────────────────────────────┤
│              用户画像 user (长期)                     │
│         你是谁、喜欢什么、是什么样的人                 │
│         "用户是 Java 开发者，偏好简洁回复"             │
│         容量: 1375 字符 | 集合: user_profiles         │
├─────────────────────────────────────────────────────┤
│             工作笔记 memory (长期)                    │
│         Agent 在服务你时学到的经验                     │
│         "Windows 只有 python 没有 python3"           │
│         容量: 2200 字符 | 集合: chat_memories_memos   │
└─────────────────────────────────────────────────────┘
```

### 两道防线：确保该记的不会漏

**第一道 · 主动记忆**

对话过程中，模型识别到值得记的信息——你透露了偏好、身份、项目背景，或者纠正了它的错误——**当场调用记忆工具写入数据库**。不是"好的我记住了"然后什么都没做，是真的写进去。

**第二道 · 反思兜底**

模型难免有疏漏。所以**每 3 轮对话后，一个独立的反思 Agent 在后台审查最近的对话**，检查有没有该记但漏记的。如果有，它自己调记忆工具补上。

```
用户发消息 → 主对话流式回复 → onCompleteResponse 钩子
                                    ↓
                        memoryReflectionService.tick()
                                    ↓ 每 5 轮
                        异步反思 Agent (独立线程池)
                                    ↓
                        审查最近 20 条对话
                        ├─ 有值得记的 → 调 memory 工具写入
                        └─ 没有 → 回复 [NO_MEMORY_UPDATE]
                                    ↓ 任何异常
                        静默降级，你完全无感知
```

### user vs memory：怎么区分？

一句话判断：**换一个 AI 助手，这条信息还有用吗？**

| | `user` 用户画像 | `memory` 工作笔记 |
|---|---|---|
| **本质** | 描述**你**是谁 | 描述 **Agent 的**经验 |
| **换 AI 还有用吗** | ✅ 有用 | ❌ 没用 |
| **内容** | 身份、性格、偏好 | 环境、工具、操作约束、教训 |
| **示例** | "我是大三学生" | "这个 API 会 429 限流" |
| **容量** | 1375 字符 | 2200 字符 |

> 这个分类对齐了 [Hermes Agent](https://github.com/NousResearch/hermes-agent) 源码的真实设计——`USER.md` 是 agent 对用户的认知，`MEMORY.md` 是 agent 的工作笔记。

---

## 🔧 不只是记忆

### 📚 知识库 RAG

上传你的文档（Markdown / PDF / Word），自动分块向量化，对话时精准检索。

**父子索引架构**——小块做向量检索精准命中，大块提供完整上下文，兼顾精准和连贯：

```
文档 → 父块(~1500字符, 存MongoDB) → 子块(~300字符, 向量化)
                                      ↓ 检索
                              命中子块 → 取其父块 → 注入Prompt
```

### 🛠️ 多工具调用

| 工具 | 能力 | 说明 |
|------|------|------|
| `memory` | 长期记忆 | user/memory 双目标，add/replace/remove |
| `session_search` | 跨会话搜索 | 正则搜索所有历史对话 |
| `internet` | 联网搜索 | Tavily 实时搜索 |
| `email` | 发邮件 | QQ 邮箱 SMTP |
| `knowledge` | 知识库检索 | 向量召回 + 父块上下文 |
| `document` | 文档管理 | 会话级文件上传与管理 |
| `github` | GitHub | 仓库操作（Token 加密存储） |

### ⚡ 流式对话

SSE 流式输出，打字机效果，不用等整段回复。

---

## 🏗️ 架构设计

```
                    ┌──────────────┐
                    │   前端 / API  │
                    └──────┬───────┘
                           │ SSE
                    ┌──────▼───────┐
                    │  AiController │
                    └──────┬───────┘
                           │
           ┌───────────────▼───────────────┐
           │          AiServiceImpl         │
           │  ┌─────────────────────────┐   │
           │  │  SeparateChatAssistant   │   │
           │  │  (流式 AiService)        │   │
           │  │  tools + memory + RAG   │   │
           │  └────────────┬────────────┘   │
           │               │ onCompleteResponse
           │       ┌───────▼────────┐      │
           │       │ MemoryReflection│      │
           │       │ Service (异步)  │      │
           │       └───────┬────────┘      │
           └───────────────┼───────────────┘
                           │ 每 3 轮
                  ┌────────▼────────┐
                  │ ReflectionAgent │ 独立线程池
                  │ (非流式 AiService)│ 30s timeout
                  └────────┬────────┘
                           │
                  ┌────────▼────────┐
                  │  MemoryTools    │
                  │  user / memory  │
                  └────────┬────────┘
                           │
              ┌────────────▼────────────┐
              │       MongoDB           │
              │  user_profiles          │
              │  chat_memories_memos    │
              │  chat_memories (对话)   │
              └─────────────────────────┘
```

---

## 🚀 快速开始

### 环境要求

- **Java** 17+
- **MongoDB** 6+
- **Maven** 3.8+
- 一个 **DeepSeek API Key**

### 三步启动

```bash
# 1️⃣ 配置密钥(真实密钥不入库)
#    复制密钥模板并填入你自己的 key:
cp src/main/resources/application-local.yaml.example src/main/resources/application-local.yaml
#    (Windows cmd 无 cp 命令,手动复制文件亦可)
#    application-local.yaml 已被 .gitignore 忽略,可放心填写真实密钥

# 2️⃣ 编译
mvn clean compile

# 3️⃣ 启动
mvn spring-boot:run
```

> **密钥管理约定**：`application.yaml` 中所有密钥均为 `${ENV_VAR:}` 占位符，应用默认激活 `local` profile 从 `application-local.yaml` 读取。生产环境请通过环境变量注入（`DEEPSEEK_API_KEY`、`DASHSCOPE_API_KEY`、`TAVILY_API_KEY`、`WEATHER_API_KEY`、`QQ_EMAIL_AUTH_CODE`、`JWT_SECRET`、`GITHUB_MASTER_KEY`），或用 `SPRING_PROFILES_ACTIVE` 切换 profile。

### 连接个人 QQ 邮箱

部署时通过环境变量 `EMAIL_CONNECTION_MASTER_KEY` 设置并长期保留一个随机加密密钥。QQ 邮箱用户可以在侧栏点击「连接邮箱」，输入邮箱地址和 SMTP 授权码。服务验证 SMTP 登录后会加密保存授权码。绑定后，聊天中的发信工具会使用个人邮箱。站点可设置 `QQ_EMAIL_FROM` 和 `QQ_EMAIL_AUTH_CODE`，供未绑定个人邮箱的用户发信。

### 使用 OpenCode Go 的 DeepSeek

在 OpenCode Console 的 **Settings → Privacy → Regions** 启用 **Global**，并设置环境变量 `OPENCODE_GO_API_KEY`。本地使用 PowerShell 启动时，将 `opencode-go` 放在 `local` 之后，让 Go 的模型地址和密钥覆盖本地 DeepSeek 配置。

```powershell
$env:SPRING_PROFILES_ACTIVE = "local,opencode-go"
mvn spring-boot:run
```

启动后，聊天和记忆反思使用 `deepseek-v4.1-flash`。Go 模式关闭思考模式，以兼容现有工具调用历史。启动时为当前应用实例生成 OpenCode 会话头。 [OpenCode Go 文档](https://opencode.ai/docs/console/go/)

打开 `http://localhost:8080`，开始对话。

### 试试记忆功能

```
你: 我喜欢简洁的回复，别写太长
AI: 好的，已记住。（调用了 memory 工具）

（开个新对话）

你: 你还记得我有什么偏好吗？
AI: 你偏好简洁的回复。
```

---

## 📂 项目结构

```
src/main/
├── java/codes/limingjing/aichatdemo/
│   ├── assistant/          # AiService 接口
│   │   ├── SeparateChatAssistant.java    # 主对话（流式）
│   │   └── MemoryReflectionAssistant.java # 反思 Agent（非流式）
│   ├── config/             # 模型、线程池、记忆存储配置
│   ├── controller/         # REST 接口
│   ├── functioncall/       # 工具实现
│   │   ├── MemoryTools.java              # 记忆工具
│   │   ├── KnowledgeTools.java           # 知识库检索
│   │   ├── InternetTools.java            # 联网搜索
│   │   └── ...
│   ├── pojo/               # 实体类
│   ├── service/impl/       # 核心逻辑
│   │   ├── AiServiceImpl.java            # 主对话逻辑
│   │   ├── MemoryReflectionService.java  # 反思调度
│   │   └── ReflectionExecutor.java       # 异步执行器
│   └── Common/             # 工具类
│
└── resources/
    └── prompts/            # 提示词模板
        ├── default-agent-soul.md         # Agent 身份
        ├── system-instructions.md        # 记忆规则 + 工具指引
        ├── system-suffix.md              # UI 渲染指令
        └── memory-reflection.md          # 反思 Agent 指令
```

---

## 🙏 致谢

- [Hermes Agent](https://github.com/NousResearch/hermes-agent) — Periodic Nudge 反思机制和 user/memory 双目标设计的基础灵感来源
- [LangChain4j](https://github.com/langchain-ai/langchain4j) — Java 生态的 LLM 应用框架
- [DeepSeek](https://www.deepseek.com/) — 强大且经济的 LLM

---

<div align="center">

**告诉它一次，它记住一辈子。**

MIT License · Made by [LMJ](https://github.com/limingjing6666)

</div>
