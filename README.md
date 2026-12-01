# KnowledgeForge —— AI 面试题库与知识库管理系统

> KnowledgeForge 是一个从知识资料导入、知识抽取、题目生成与审核，到普通用户组卷练习和结果回顾的题库系统。
>
> 项目由三部分组成：
> - **后端服务**：FastAPI + MySQL + LLM Agents + 本地 Embedding/FAISS，负责知识处理、AI 出题、题目治理、用户认证、组卷、答题判分和统计。
> - **管理员 Web 管理后台**：Vue 3 + TypeScript + Element Plus，负责知识库、题库、AI 出题任务和题目审核等管理工作。
> - **普通用户 Android App**：原生 Java + XML，负责用户登录、题库浏览、组卷、刷题、整卷结果回顾和练习记录等用户侧功能。
>
> **文档更新日期：2026-12-01**。功能状态以本文列出的阶段交付报告和当前 Android 客户端源码为依据；尚未接入的功能会明确标注为“未实现”或“占位”，不把规划功能写成已完成。

---

## 目录

1. [项目简介](#1-项目简介)
2. [产品功能概览](#2-产品功能概览)
3. [技术栈](#3-技术栈)
4. [系统架构](#4-系统架构)
5. [核心算法与业务规则](#5-核心算法与业务规则)
6. [后端功能模块](#6-后端功能模块)
7. [Vue 3 管理后台](#7-vue-3-管理后台)
8. [Android 普通用户 App](#8-android-普通用户-app)
9. [项目结构](#9-项目结构)
10. [快速开始](#10-快速开始)
11. [API 概览](#11-api-概览)
12. [配置项](#12-配置项)
13. [测试与质量](#13-测试与质量)
14. [安全与部署注意事项](#14-安全与部署注意事项)
15. [文档索引](#15-文档索引)
16. [开发状态与后续计划](#16-开发状态与后续计划)
17. [License](#17-license)

---

## 1. 项目简介

KnowledgeForge 解决的是**从知识资料到可练习面试题库**的完整流程：

```text
文档导入（PDF / DOCX / TXT / Markdown）
       ↓
文档解析、分块与知识抽取（LLM Agent）
       ↓
知识合并、知识去重与知识关系构建
       ↓
知识库 / 题库管理
       ↓
智能出题分配（根据知识库存量、使用情况和重要程度分配配额）
       ↓
LLM 生成题目 + 多层重复检测
       ↓
管理员人工审核并发布
       ↓
普通用户浏览开放题库、组卷与练习
       ↓
答案判分、练习结果回顾与学习记录
```

系统以 **MySQL 为业务数据的唯一事实源**。Agent 负责知识抽取、知识关系构建、题目生成和重复检测等智能环节；本地 Embedding 与 FAISS 为语义召回提供支持。AI 生成的题目经过结构化校验和人工审核后才可发布。

### 当前开发状态

- ✅ **后端核心能力已实现**：知识导入、知识抽取与去重、知识关系、题库和题目管理、AI 出题分配、多层题目去重、管理员认证、普通用户认证、组卷快照、练习会话、答题判分、练习统计及基础评论 API。
- ✅ **Vue 3 管理后台已实现主要业务页面**：登录、Dashboard、知识库和知识点管理、知识关系、题库管理、AI 出题、生成任务、题目审核、出题策略、知识范围配置和导入任务管理。
- ✅ **原生 Android 用户端已实现主要练习流程**：注册/登录、启动时会话恢复、首页、开放题库、组卷配置、四种题型答题、计时、草稿保存、题目标记、整卷结果回顾、练习记录，以及“我的”基础页面、设置页和关于我们页。
- 🚧 **仍在完善的用户端功能**：评论列表及回复、通知中心、收藏、错题本、学习报告、意见反馈后端提交、用户资料编辑等尚未形成完整闭环。部分入口当前仅显示“暂未接入”提示。
- 🚧 **尚未实现的智能评题能力**：简答题当前为待批改（`ungraded`），尚未接入 AI 自动评分或完整人工评阅工作台。

---

## 2. 产品功能概览

### 2.1 管理员侧

管理员通过 Web 管理后台维护知识和题库：

1. 上传知识资料并创建导入任务。
2. 查看 Agent 抽取、合并和去重后的知识点。
3. 管理知识库、知识点重要程度和知识关系。
4. 创建或配置题库，设置是否对普通用户开放练习。
5. 手动指定知识点出题，或使用智能分配模式生成题目。
6. 查看生成任务、分配计划、题目质量和去重结果。
7. 审核 AI 生成题目，发布、驳回或下架题目。

### 2.2 普通用户侧

普通用户通过 Android App 使用已开放的题库：

1. 注册、登录；App 启动时尝试恢复已有登录会话。
2. 浏览开放题库及可练习题量。
3. 选择题库、题型、难度和题目数量进行组卷。
4. 开始练习，支持单选、多选、判断和简答。
5. 保存未提交草稿、标记题目、切换题目和恢复练习进度。
6. 完成答题后查看整份试卷的结果、答案、正误和解析。
7. 查看历史练习记录，继续未完成会话或查看已完成结果。

### 2.3 核心业务边界

- **试卷与练习会话分离**：试卷（Paper）保存题目快照；每次开始练习会创建独立 Session。再次练习不会覆盖旧会话的作答记录。
- **题目快照不可变**：组卷时保存题干、选项、答案、解析、知识点等快照数据；后续源题修改不影响已生成试卷。
- **未提交题目不泄露答案**：普通会话查询返回白名单投影；完成后通过结果接口获取回顾需要的答案与解析。
- **简答题暂不自动判分**：后端将简答题提交状态记为 `ungraded`，不把它伪装成正确或错误。
- **后端统计和单份试卷展示口径不同**：后端个人/题目统计基于有效已判分提交；Android 单份试卷结果展示还会把未作答题纳入该份试卷的正确率分母，简答待批改项单独展示。阅读统计时应区分统计口径。

---

## 3. 技术栈

### 3.1 后端

| 层 | 技术 | 用途 |
| --- | --- | --- |
| Web 框架 | **FastAPI + Uvicorn** | API 服务、自动 OpenAPI / Swagger 文档 |
| 数据校验 | **Pydantic v2 / pydantic-settings** | 请求响应 Schema、环境配置加载 |
| ORM / 迁移 | **SQLAlchemy 2.x + Alembic** | 数据模型与数据库版本迁移 |
| 数据库 | **MySQL 8.x**（PyMySQL） | 业务数据唯一事实源 |
| 认证 | **PyJWT + bcrypt** | 管理员与普通用户身份认证、密码哈希、JWT |
| LLM 编排 | **LangChain + LangGraph** | 知识抽取、出题与去重 Agent 流程 |
| LLM | **MiMo（OpenAI 兼容接口）** | 知识抽取、题目生成、重复候选复核；模型由环境变量配置 |
| 文本向量 | **FlagEmbedding**（项目配置使用 `BAAI/bge-small-zh-v1.5`） | 中文语义向量 |
| 向量检索 | **FAISS**（`faiss-cpu`，含 NumPy fallback） | 语义候选召回 |
| 文档解析 | **pdfplumber / python-docx** | PDF、DOCX 文本解析 |
| 测试 | **pytest + httpx** | 单元、集成、API 测试和模型冒烟测试 |
| 部署 | **Docker / Docker Compose** | FastAPI 与 MySQL 编排部署 |

当前设计未引入 Redis、Celery、RabbitMQ、图数据库或独立向量数据库。后台任务使用线程与信号量控制；FAISS 索引为服务进程内存态，因此当前后端部署要求单 worker，详见[部署注意事项](#14-安全与部署注意事项)。

### 3.2 管理员 Web 前端

| 层 | 技术 | 用途 |
| --- | --- | --- |
| 框架 | **Vue 3**（Composition API、`<script setup>`） | 管理后台单页应用 |
| 构建 | **Vite** | 开发服务器与生产构建 |
| 语言 | **TypeScript** | 前端类型约束 |
| UI | **Element Plus** | 表格、表单、弹窗、通知等 |
| 状态管理 | **Pinia** | 管理员登录态和认证信息 |
| 路由 | **Vue Router 4** | 页面路由、路由守卫和懒加载 |
| HTTP | **Axios** | API 请求与响应拦截器 |
| 图标 | **Lucide Vue Next** | 图标体系 |
| 样式 | **CSS 变量 + Design System** | 统一蓝色主题与组件规范 |
| 类型检查 | **vue-tsc** | TypeScript 检查 |

### 3.3 Android 普通用户 App

| 层 | 技术 | 用途 |
| --- | --- | --- |
| 开发语言 | **Java** | 原生 Android 业务开发，不使用 Kotlin |
| UI | **XML Layout** | 页面布局与资源样式 |
| 页面 | **Activity / Fragment** | 登录注册、首页、练习、记录和我的等页面 |
| 导航 | **AndroidX Navigation Component** | Tab 内页面导航、组卷到答题和结果页跳转 |
| 架构 | **MVVM + Repository** | ViewModel 管理 UI 状态，Repository 组织数据请求 |
| 生命周期 | **AndroidX Lifecycle（ViewModel / LiveData）** | UI 状态观察与生命周期管理 |
| 网络 | **Retrofit + OkHttp** | HTTP API 请求、拦截器和网络层 |
| JSON | **Gson** | API 数据序列化和反序列化 |
| UI 组件 | **Material Components** | 卡片、按钮、弹窗、输入框、Switch 等 |
| 本地存储 | **SharedPreferences** | Token、账号偏好、计时和本地设置项 |

> Android 当前源码包包含 `app/src` 源码与资源；具体 Android Gradle Plugin、Gradle、JDK、compileSdk 和依赖版本以完整 Android Studio 工程中的构建配置为准，本 README 不臆造版本号。

---

## 4. 系统架构

```text
┌────────────────────────┐       ┌───────────────────────────┐
│ Vue 3 管理后台          │       │ 原生 Android 用户端       │
│ frontend/              │       │ com.knowledgeforge.app    │
│ Element Plus / Pinia   │       │ Java / XML / MVVM         │
│ 知识、题库、任务、审核   │       │ 登录、组卷、刷题、记录     │
└────────────┬───────────┘       └─────────────┬─────────────┘
             │                                 │
             └──────────── HTTP / JSON ────────┘
                              │
                              ▼
             ┌──────────────────────────────────┐
             │ FastAPI 后端                     │
             │ /api/v1                          │
             │ Request ID / CORS / 异常处理      │
             │ 管理员认证与普通用户认证           │
             └────────────────┬─────────────────┘
                              │
                 ┌────────────┴────────────┐
                 ▼                         ▼
       ┌────────────────────┐    ┌──────────────────────┐
       │ Service / Repository│    │ Agent / LangGraph    │
       │ 业务规则、数据访问   │    │ 抽取、关系、出题、去重 │
       └─────────┬──────────┘    └──────────┬───────────┘
                 │                          │
                 ▼                          ▼
       ┌────────────────────┐    ┌──────────────────────┐
       │ MySQL              │    │ Embedding + FAISS     │
       │ 唯一业务事实源       │    │ 本地向量索引           │
       └────────────────────┘    └──────────────────────┘
```

### 4.1 后端分层

- **API 层**：处理 HTTP 路由、认证依赖、请求响应模型。
- **Service 层**：承载业务规则，例如组卷、会话状态变更、答题判分、统计与 Agent 流程编排。
- **Repository 层**：集中处理数据库访问。
- **Agent 层**：负责知识抽取、知识去重、关系构建、出题决策、题目生成和题目去重复核。Agent 不直接绕过 Service/Repository 写入业务数据。
- **MySQL**：作为知识、题目、任务、用户、试卷和答题记录的唯一业务事实源。
- **FAISS**：语义召回索引，可按 MySQL 数据重建；当前不是独立持久化数据库。

### 4.2 Android 客户端分层

```text
Activity / Fragment
        │ 观察 LiveData、处理用户交互
        ▼
ViewModel / UiState
        │ 页面状态与业务动作
        ▼
Repository
        │ 聚合数据请求、复用 Model
        ▼
Retrofit API Service
        │
        ▼
ApiClient / OkHttp / AuthInterceptor
        │ Token 注入、刷新与请求执行
        ▼
FastAPI 用户侧 API
```

Android 客户端不直接承担后端判分权威逻辑。客户端负责展示、草稿编辑、导航和请求组织；最终答案、判分状态和会话状态以服务端响应为准。

---

## 5. 核心算法与业务规则

### 5.1 题目多层去重

题目去重是本项目的重要能力，主要流程如下：

1. **版本化文本指纹**：对题型、题干、选项和答案进行结构化规范化，生成 SHA-256 指纹；精确重复无需调用 LLM。
2. **关键词 + 向量候选召回**：通过关键词检索和 FAISS 向量 Top-K 召回候选。
3. **范围感知阈值**：根据同题库/同知识范围或跨范围场景使用不同阈值。
4. **LLM 批量复核**：只对高相似候选做结构化裁决，输出 duplicate / distinct / uncertain 等结论。
5. **并发和数据库兜底**：进程内写锁、入库前终验和数据库唯一键共同降低并发重复写入风险。
6. **审计记录**：记录判定分数、LLM 结论、原因和模型版本，供后续检查。

指纹规范化会注意中文标点、Unicode、代码字面量、英文词边界、技术标识符大小写与运算符等语义细节，避免把 `JDK 8` 和 `JDK8`、`==` 和 `===` 等不同内容误判成相同。

### 5.2 语义相似度

项目既有算法说明中的融合分为：

```text
融合分 = 0.6 × 向量余弦相似度 + 0.4 × 二元组（bigram）文本余弦相似度
```

候选召回包含关键词检索与 FAISS 向量检索。任一通道不可用时允许降级为单通道评分并记录告警；语义层异常不能被静默当作“没有重复”。

### 5.3 范围感知去重决策

| 场景 | 判定规则 | LLM 调用 |
| --- | --- | --- |
| 指纹精确命中 | 直接判重 | 0 次 |
| 同范围候选 | 融合分达到同范围候选阈值后进入复核 | 按需 |
| 跨范围候选 | 使用更严格的跨范围阈值 | 仅高相似候选 |
| 同批新题 | 批次内进行两两候选比较 | 按需 |

当前配置示例中，同范围候选阈值为 `0.65`，跨范围高相似阈值为 `0.75`；实际值以部署环境 `.env` 为准。

LLM 超时、非法 JSON 或字段缺失时，候选会进入 `uncertain` 等待人工复核，不静默放行。

### 5.4 知识去重（导入侧）

知识去重流程为：

```text
normalize
   → 精确比对
   → Embedding
   → 向量检索
   → 规则决策
   → LLM 仲裁
```

项目原有设计使用低/高双阈值区分判不同、判重复和需要 LLM 仲裁的中间区间，默认示例为 `0.60 / 0.88`，实际以环境配置为准。

### 5.5 智能出题分配

智能出题基于知识库存量、近期使用频率和知识点重要程度计算需求分数：

```text
demand_score = stock_score × w1/100
             + usage_score × w2/100
             + importance_score × w3/100
```

项目既有默认权重示例为 `50 / 30 / 20`。候选知识点按需求分数筛选，配额使用最大余数法分配，并受单知识点任务数量上限约束。策略支持全局默认配置和题库级覆盖。

### 5.6 组卷快照与练习会话

- 组卷只从开放题库中的 `published` 题目选题。
- 组卷时生成 `practice_paper` 与 `practice_paper_item`，将题目内容保存为不可变快照，并生成快照哈希。
- 每次练习由 `practice_session` 表示；一个 Paper 可以对应多个 Session。
- `practice_session_item` 保存题目状态、草稿、标记状态和最近一次答题状态。
- 保存草稿不产生答题记录，不增加已答数量或正确率统计。
- 完成会话后可以读取 `/sessions/{id}/result` 回顾整份试卷；再次练习会创建新会话，不覆盖旧记录。

### 5.7 答案类型与判分

目前支持四种题型：

| 题型 | `question_type` | 请求答案类型 | 判分说明 |
| --- | --- | --- | --- |
| 单选题 | `SINGLE_CHOICE` | `String` | 选项键匹配 |
| 多选题 | `MULTIPLE_CHOICE` | `List<String>` | 按选项集合精确匹配，漏选或多选均判错 |
| 判断题 | `TRUE_FALSE` | `Boolean` | 统一归一化 TRUE / FALSE |
| 简答题 | `SHORT_ANSWER` | `String` | 当前为 `ungraded`，不做自动 AI 评分 |

判分以试卷快照中的标准答案为依据，不依赖源题后续变化。提交接口支持幂等键：同一个 key 和同一份 payload 重试会复用原提交；同 key 不同 payload 会返回冲突错误；新 key 表示新的尝试。

### 5.8 正确率统计口径

后端提供的统计需要区分：

- **全部已判分提交正确率**：正确的有效已判分提交次数 / 全部有效已判分提交次数，同一用户重复提交会分别计数。
- **首次作答正确率**：每个用户对同一道题首次有效且已判分的提交正确用户数 / 有首次有效已判分提交的用户数。
- **简答未判分**：`ungraded` 不进入正确率分母。
- **单份试卷结果页展示**：Android 客户端在试卷层面计算时，会把未作答题纳入该份试卷正确率分母；待批改简答题单独显示，不直接算作错误。

这些口径不能混为一个“正确率”。后端统计还会返回样本阈值和展示状态；样本不足时不能把统计值当成稳定结论。

---

## 6. 后端功能模块

### 6.1 管理员认证与权限

- 管理员登录：`POST /api/v1/auth/login`。
- 当前管理员信息：`GET /api/v1/auth/me`。
- 管理接口由 `get_current_admin()` 等依赖控制权限。
- 密码使用 bcrypt 哈希；日志不记录密码、Token、数据库口令或 API Key。

### 6.2 普通用户体系

普通用户与管理员是两类独立主体：

- 普通用户表：`app_user`。
- 登录会话表：`user_auth_session`。
- 普通用户 Access Token 使用独立 `token_type`，不与管理员 Token 混用。
- 普通用户注册、登录、刷新、登出、资料读取/修改和个人统计接口已实现。
- Refresh Token 使用轮换机制：刷新成功后旧 Refresh Token 被撤销；数据库保存 Token 哈希，不保存原文。

### 6.3 知识库与知识点管理

- 知识点 CRUD、分页、关键词、难度与状态筛选。
- 知识库分类与知识点—知识库映射。
- 知识点重要程度：`core / important / normal / supplementary`。
- 知识点来源包含系统默认、Agent 标注和人工调整等状态；人工标注不应被后续导入覆盖。
- 知识关系包含前置、相关、扩展、对比等类型，并校验目标存在性、自环和重复关系。

### 6.4 文档导入与知识流水线

- 支持 PDF、DOCX、TXT、Markdown 文档解析。
- 上传文件生成 UUID 文件名并按日期目录存储；数据库保存文件信息，不将文件二进制写入业务表。
- 导入任务使用状态流转：`PENDING → RUNNING → SUCCESS / PARTIAL_SUCCESS / FAILED / CANCELLED`。
- 后台执行解析、分块、LLM 抽取、知识合并、知识去重和关系构建。
- 任务状态和错误信息可查询；部分关系构建等阶段支持重试。

### 6.5 题库与题目管理

- 支持单选、多选、判断和简答四种题型。
- 题目、选项、题目—知识关联按事务写入。
- 题目审核状态：`pending_review → published / rejected / disabled`。
- 只有已发布题目可以被普通用户组卷使用。
- 审核和下架状态会联动题目去重资格及向量索引状态。

### 6.6 AI 智能出题

- **手动模式**：管理员指定题库、知识点、题型、难度和数量。
- **自动模式**：根据知识需求评分和当前策略预览分配计划，再创建任务。
- 生成任务统计 requested、generated、passed、重复、失败和未满足数量等结果。
- 生成结果经过结构化校验和重复检测，默认进入人工审核流程，不自动绕过审核发布。

### 6.7 题目多层去重与审计

- 题目指纹精确去重、关键词与向量候选召回、范围阈值、LLM 批量复核。
- 提供向量索引状态、去重记录查询和服务进程内索引重建接口。
- 去重记录保存裁决依据，供管理员复查。

### 6.8 普通用户组卷与练习

主要能力：

- 开放题库列表、题库详情和可练习知识点查询。
- 组卷、试卷列表/详情、试卷归档和再次练习。
- 练习会话查询、恢复、完成、放弃和结果回顾。
- 答题草稿保存、题目标记、当前题序更新。
- 单题提交、按题型判分、幂等保护和练习统计。

### 6.9 评论基础 API

后端已有基础评论查询、创建、删除和审核相关接口，并迁移普通用户身份归属。完整的评论回复、点赞、举报和用户侧“我的评论”交互仍需继续完善；Android 当前并未完成评论列表与回复页接入。

### 6.10 Dashboard 与用户管理

- 管理 Dashboard 提供知识、题目、任务和审核等聚合指标。
- 管理侧提供普通用户列表、详情和状态管理能力；具体字段与权限以当前 API Schema 为准。

---

## 7. Vue 3 管理后台

前端目录：`frontend/`。通过 Axios 调用 FastAPI `/api/v1`，使用管理员 JWT Bearer Token。

### 7.1 已实现页面

| 页面/模块 | 已实现内容 |
| --- | --- |
| 登录 | 管理员登录、Token 保存、路由鉴权 |
| Dashboard | 知识、题目、导入任务和审核统计概览 |
| 知识库管理 | 知识库 CRUD、状态管理、知识点数量 |
| 知识点管理 | 列表、详情、编辑、难度、状态、重要程度和来源 |
| 知识关系 | 前置、相关、扩展和对比关系的查询与维护 |
| AI 出题 | manual / auto 模式、智能分配预览、部分分配确认 |
| 生成任务 | 任务列表、状态、进度、分配计划快照和结果摘要 |
| 题目审核 | 待审核列表、题目详情、编辑、发布和驳回 |
| 题目管理 | 不同状态题目查询、详情、编辑和下架 |
| 出题策略 | 全局默认策略、题库级覆盖、权重校验 |
| 知识范围 | 题库关联知识库的多选、搜索、分页和保存 |
| 导入任务 | PDF/DOCX/TXT/MD 上传、任务状态与阶段查询 |
| 管理员信息 | 当前管理员资料和退出登录 |

### 7.2 前端交互约定

- 页面通过 API 层封装请求，不在视图中复制 HTTP 细节。
- 路由守卫负责管理员登录态检查。
- 统一处理响应信封 `{ code, message, data }` 与错误消息。
- 题型、难度、重要程度和任务状态通过统一映射展示。
- 对加载、空状态、请求失败和操作确认提供明确 UI。

### 7.3 当前未完成项

- 题目批量审核、批量下架。
- 题目复制/移动和版本历史。
- 更完整的富文本 / Markdown 题目编辑器。
- 更丰富的统计图表。
- AI 解析自动生成入口。
- 生成任务重试/取消等操作（以当前后端接口是否提供为准）。
- 国际化、暗色主题和完整移动端适配。

---

## 8. Android 普通用户 App

Android 包名：`com.knowledgeforge.app`。客户端使用 Java + XML，主要网络逻辑和业务状态通过 Repository、ViewModel 与 API Service 组织。

### 8.1 导航结构

底部包含四个 Tab：

- 首页
- 练习
- 记录
- 我的

`MainActivity` 承载主导航；练习 Tab 使用 Navigation Component 管理练习入口、组卷、答题和结果页；记录 Tab 可进入进行中的会话或已完成的整卷结果。

### 8.2 登录、注册与自动登录

- 登录与注册页面已实现。
- `SplashActivity` 是启动入口，负责启动时恢复登录会话。
- Access Token 仍有效时直接进入主页；Access Token 过期或临近过期时复用 TokenRefreshManager 尝试刷新。
- Refresh Token 明确失效时清除会话并进入登录页。
- 网络临时错误不会直接清除本地 Token；启动页可以提示用户重试或改用账号密码登录。
- Token 保存由 `TokenStorage / SharedPreferencesTokenStorage` 负责；登录界面支持记住账号，不长期保存用户密码。
- 网络请求统一通过 `ApiClient`、`AuthInterceptor`、`ApiCallExecutor` 等现有模块执行；刷新 Token 使用轮换后的新令牌对。

### 8.3 首页

- 调用当前用户资料与开放题库等用户侧接口。
- 展示题库入口、题库信息以及最近练习等内容。
- 首页数据通过 `HomeRepository`、`HomeViewModel` 和 `HomeUiState` 组织。

### 8.4 练习与组卷

- 练习入口展示可用题库和继续练习信息。
- 组卷配置可选择题型、难度分布和题目数量等选项。
- 组卷成功后创建练习会话并进入答题页。
- 从已有记录继续练习时，使用原 Session 恢复进度，而不是重新组卷。

### 8.5 刷题与整卷结果

当前答题页面支持四种题型：

| 题型 | 控件形式 |
| --- | --- |
| 单选题 | 单项选择 |
| 多选题 | 多项选择 |
| 判断题 | 正确 / 错误 |
| 简答题 | 多行文本输入 |

答题页还支持：

- 正向累计计时；
- 上一题、下一题和答题卡切题；
- 保存答案草稿、标记题目和保存当前题序；
- 最后一题统一交卷；
- 完成后跳转至整卷结果页。

结果页使用纵向滚动展示整份试卷，不按题目拆成多个页面。题目结果包含用户答案、正确答案、正确/错误状态和可用解析；选择题正确选项与用户选错项使用不同颜色标记。简答题待批改时单独展示，不伪造自动判分结果。

### 8.6 练习记录

- 展示历史练习会话。
- 按进行中、已完成、已放弃等会话状态筛选。
- 进行中记录可以继续练习；已完成记录打开整卷结果页。
- 记录分页和用户统计使用后端接口；单份试卷展示正确率时会结合该卷题目总数处理未作答题。

### 8.7 我的、设置与关于我们

当前“我的”页面和基础设置模块已实现：

- 用户昵称、用户 ID 和页面入口展示。
- 快捷入口：练习记录、我的收藏、错题本、学习报告。
- 个人功能项：我的评论、意见反馈、关于我们。
- 顶部有通知入口与设置入口；设置页内提供退出登录。
- **意见反馈**：当前为本地填写弹窗，不调用后端，也不表示反馈已发送。
- **关于我们**：静态产品介绍页，版本号从当前安装包读取。
- **设置项**：系统通知、评论回复通知、每日练习提醒、答题震动偏好等目前只保存本地开关状态；尚未全部接入真实推送、定时调度或答题交互行为。
- **退出登录**：在设置页发起；撤销当前 Refresh Token（网络请求尽力执行），清除本地 Session 并回到登录页。

以下入口当前尚未形成完整页面/接口闭环，点击时会提示暂未接入：通知中心、我的评论列表、我的收藏、错题本、学习报告等。此阶段不展示 VIP/会员功能，也不展示数据备份入口。

---

## 9. 项目结构

### 9.1 后端目录

```text
backend/
├── app/
│   ├── main.py
│   ├── api/v1/              # 管理员与普通用户 API
│   ├── core/                # 配置、数据库、安全、异常、日志
│   ├── middleware/          # Request ID、CORS、异常处理
│   ├── models/              # SQLAlchemy 数据模型
│   ├── schemas/             # Pydantic 请求响应模型
│   ├── repositories/        # 数据访问层
│   ├── services/            # 导入、去重、出题、组卷、判分、统计等业务
│   └── dependencies/        # 用户/管理员认证与依赖注入
├── agent/
│   ├── common/              # LLM、Embedding、FAISS 与配置
│   ├── knowledge_extract/   # 知识抽取流水线
│   ├── knowledge_deduplicate/
│   ├── knowledge_relation/
│   ├── question_decision/   # 智能出题分配
│   ├── question_generate/   # 题目生成
│   └── question_dedup/      # 题目去重复核
├── migrations/              # Alembic 迁移
├── scripts/                 # 初始化、索引、冒烟和校准脚本
├── tests/                   # 自动化测试
├── docs/                    # 后端说明与交付文档
├── Dockerfile
├── docker-compose.yml
└── requirements.txt
```

### 9.2 Vue 管理后台目录

```text
frontend/
├── src/
│   ├── api/                 # Axios API 封装
│   ├── views/               # 登录、Dashboard、知识、题库、出题、审核、任务页面
│   ├── components/          # 可复用业务组件
│   ├── composables/         # 组合式函数
│   ├── constants/           # 题型、难度、状态和策略枚举
│   ├── layouts/             # 管理后台布局
│   ├── router/              # Vue Router 与路由守卫
│   ├── stores/              # Pinia 状态
│   ├── types/               # TypeScript 类型
│   ├── utils/               # 工具函数
│   └── assets/              # 全局样式和设计系统
├── docs/
├── .env.development
├── index.html
├── vite.config.ts
└── package.json
```

### 9.3 Android 客户端主要源码目录

当前客户端包名为 `com.knowledgeforge.app`，主要源码结构如下（仅列出核心目录）：

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/knowledgeforge/app/
│   ├── MainActivity.java
│   ├── MyApplication.java
│   ├── data/
│   │   ├── local/            # TokenStorage、本地会话存储
│   │   └── repository/       # Auth、启动恢复、Home、Practice Repository
│   ├── network/
│   │   ├── api/              # User、Practice、Answer、Statistics API Service
│   │   ├── auth/             # AuthInterceptor、TokenRefreshManager、会话事件
│   │   ├── callback/         # API Callback
│   │   ├── model/            # 请求/响应 Model
│   │   ├── ApiClient.java
│   │   └── ApiCallExecutor.java
│   ├── ui/
│   │   ├── auth/             # 注册
│   │   ├── login/            # 登录
│   │   ├── startup/          # Splash 与启动会话恢复
│   │   ├── home/             # 首页
│   │   ├── practice/         # 练习入口、组卷、答题、结果
│   │   ├── records/          # 练习记录状态与 ViewModel
│   │   ├── navigation/       # Tab、我的、设置、关于我们
│   │   └── common/           # 通用 UI 事件
│   ├── util/                 # 正确率等工具
│   └── res/
│       ├── drawable/         # 图标、背景与状态资源
│       ├── layout/           # XML 页面布局
│       ├── navigation/       # Navigation Graph
│       ├── menu/             # 底部导航菜单
│       └── values/           # 颜色、主题与字符串
└── test/ / androidTest/      # 本地与仪器测试目录
```

> Android 项目可能独立于后端仓库维护。如果 Android 工程目录名不是 `app/` 或 `android-app/`，以上结构表示其 App Module 的源码布局，而不是要求移动或重命名现有工程目录。

### 9.4 主要业务数据表

核心表包括：

- 管理与知识：`admin_user`、`knowledge`、`knowledge_base`、`knowledge_relation`、`question_bank_knowledge_base`。
- 题目与出题：`question`、`question_option`、`question_knowledge`、`question_bank`、`question_generation_task`、`question_generation_policy`、`question_dedup_record`。
- 普通用户：`app_user`、`user_auth_session`。
- 练习：`practice_paper`、`practice_paper_item`、`practice_session`、`practice_session_item`、`question_answer_record`。
- 评论：`question_comment`。

实际字段和外键以 SQLAlchemy Model 与 Alembic 迁移为准。

---

## 10. 快速开始

### 10.1 后端环境要求

- Python 3.11+（具体以 `.python-version` 与当前开发环境为准）。
- MySQL 8.0+。
- 可选：Docker / Docker Compose。
- 可用的 LLM API Key；Embedding 模型需要本地模型文件或可访问的模型缓存。

### 10.2 创建虚拟环境并安装依赖

```bash
cd backend
python -m venv .venv

# Windows PowerShell
.venv\Scripts\Activate.ps1

# Linux / macOS
source .venv/bin/activate

pip install -r requirements.txt
```

### 10.3 配置环境变量

```bash
# Windows
copy .env.example .env

# Linux / macOS
cp .env.example .env
```

至少配置 MySQL 连接信息、JWT 密钥、LLM API Key / Base URL / Model，以及 Embedding 模型路径。详细参数见[配置项](#12-配置项)。

### 10.4 初始化数据库

```bash
# 示例：创建数据库
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS interview_agent DEFAULT CHARACTER SET utf8mb4;"

# 在 backend 目录中执行数据库迁移
alembic upgrade head

# 创建管理员账号
python scripts/create_admin.py
```

数据库名称、账号与连接地址需要与 `.env` 保持一致。不要在生产环境直接使用示例密码或默认密钥。

### 10.5 启动后端

```bash
uvicorn app.main:app --host 0.0.0.0 --port 8000 --workers 1
```

Swagger 文档：`http://localhost:8000/docs`。

> 题目向量索引当前是服务进程内存态，必须按单 worker 部署。不要为了增加并发直接改成多个 Uvicorn worker。

### 10.6 启动 Vue 管理后台

```bash
cd frontend
npm install
npm run dev

# 其他常用命令
npm run type-check
npm run build
```

开发服务器默认端口为 `5173`；API Base URL 由 `frontend/.env.development` 等环境配置决定，需指向后端服务地址。

### 10.7 启动 Android App

Android App 使用 Android Studio 打开完整 Android 工程：

1. 确认工程包含 `settings.gradle`、`build.gradle`（或 `build.gradle.kts`）、Gradle Wrapper 和 `app/` 模块。
2. 使用工程构建文件要求的 JDK、Android SDK 和 Gradle 版本执行 Sync。
3. 在 `ApiConfig.java` 中检查 API Base URL，确保真机/模拟器能够访问后端。
4. 确认后端已启动且用户侧 API 可访问。
5. 选择 Android 设备或模拟器，运行 App。

本项目此前提供的部分客户端交付压缩包仅包含 `src/` 目录，不含 Gradle Wrapper 与完整构建配置；如果你使用的是这种源码包，需要将 `src/` 合并到完整 Android 工程的 App Module 后再构建。

### 10.8 Docker 启动

```bash
cd backend
docker compose up -d
```

Docker 镜像、卷、环境变量和端口映射以当前 `docker-compose.yml` 为准。部署前需要确认 MySQL 持久化目录和密钥配置。

---

## 11. API 概览

后端 API 统一以 `/api/v1` 为业务前缀，主要响应格式为：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

分页数据通常包含 `items`、`page`、`page_size` 和 `total`。具体 Schema、字段类型与错误码以 Swagger 和当前 Pydantic 响应模型为准。

### 11.1 管理员 API

| 分组 | 前缀示例 | 用途 |
| --- | --- | --- |
| 管理员认证 | `/auth` | 管理员登录、当前管理员信息 |
| 知识库 | `/knowledge-bases` | 知识库 CRUD |
| 知识点 | `/knowledge` | 知识点 CRUD、重要程度、关系 |
| 题库 | `/question-banks` | 题库管理、开放状态、知识范围 |
| 题目 | `/questions` | 题目查询、编辑、审核与统计 |
| AI 出题 | `/question-generation` | 生成任务、智能分配、策略和审核 |
| 去重 | `/question-dedup` | 索引状态、去重记录与索引重建 |
| 导入任务 | `/import-tasks` | 文档上传、任务列表和详情 |
| Dashboard | `/dashboard` | 管理端聚合指标 |
| 普通用户管理 | `/admin/app-users` | 普通用户列表、详情和状态管理 |

### 11.2 普通用户认证 API

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| POST | `/users/register` | 普通用户注册并返回令牌对 |
| POST | `/users/login` | 账号密码登录 |
| POST | `/users/refresh` | 刷新 Access Token 并轮换 Refresh Token |
| POST | `/users/logout` | 撤销当前刷新会话 |
| GET | `/users/me` | 获取当前用户资料 |
| PATCH | `/users/me` | 更新允许修改的个人资料字段 |
| GET | `/users/me/statistics` | 获取当前用户练习与答题统计 |

普通用户私有接口使用普通用户 Access Token：

```http
Authorization: Bearer <user_access_token>
```

管理员 Token 与普通用户 Token 通过 `token_type` 区分，不应互相混用。

### 11.3 普通用户题库与练习 API

主要路径包括：

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| GET | `/practice/question-banks` | 开放题库列表 |
| GET | `/practice/question-banks/{id}` | 开放题库详情 |
| GET | `/practice/question-banks/{id}/knowledge-points` | 题库可练习知识点 |
| POST | `/practice/papers/assemble` | 组卷并创建初始练习会话 |
| GET | `/practice/papers` | 我的试卷列表 |
| GET | `/practice/papers/{id}` | 试卷快照详情（未答题不返回标准答案） |
| POST | `/practice/papers/{id}/sessions` | 使用原试卷创建新的练习会话 |
| PATCH | `/practice/papers/{id}/archive` | 归档试卷 |
| GET | `/practice/sessions` | 练习会话列表，可按状态筛选 |
| GET | `/practice/sessions/{id}` | 会话详情与题目草稿 |
| POST | `/practice/sessions/{id}/resume` | 恢复进行中的练习 |
| POST | `/practice/sessions/{id}/complete` | 完成本次练习 |
| POST | `/practice/sessions/{id}/abandon` | 放弃本次练习 |
| GET | `/practice/sessions/{id}/result` | 整卷结果和答案解析 |
| GET | `/practice/sessions/{id}/answers` | 本会话答题记录 |
| PUT | `/practice/sessions/{id}/items/{paper_item_id}/draft` | 保存题目草稿 |
| PATCH | `/practice/sessions/{id}/items/{paper_item_id}/mark` | 标记/取消标记题目 |
| PATCH | `/practice/sessions/{id}/progress` | 更新当前题序 |
| POST | `/practice/sessions/{sid}/items/{paper_item_id}/submit` | 提交单题答案并判分 |

具体路径和请求模型应以当前 `PracticeApiService`、后端路由及 OpenAPI 为准。

### 11.4 答题历史、统计与评论 API

- 答题历史：`/answers/history`、`/answers/{id}`。
- 兼容答题接口：`/answers/submit` 与 `/answers/statistics/{question_id}`。
- 题目统计：`/questions/{id}/statistics`。
- 评论基础 API：`/comments/question/{question_id}`、`/comments/{comment_id}` 及审核相关端点。

评论接口虽有基础后端能力，但 Android 端的评论列表和回复交互尚未完成。

---

## 12. 配置项

后端配置以 `backend/.env.example` 为准。以下为 README 原有配置文档中列出的主要项目，默认值仅作说明，部署时应检查实际配置：

| 变量 | 说明 | 示例 / 默认 |
| --- | --- | --- |
| `APP_ENV` / `DEBUG` | 运行环境与调试开关 | `development` / `false` |
| `MYSQL_HOST` / `MYSQL_PORT` | MySQL 地址与端口 | `127.0.0.1:3306` |
| `MYSQL_DATABASE` | 数据库名 | `interview_agent`（示例） |
| `MYSQL_USERNAME` / `MYSQL_PASSWORD` | 数据库账号和密码 | 按环境设置 |
| `JWT_SECRET_KEY` / `JWT_*` | JWT 密钥和令牌有效期 | 必须使用安全随机值 |
| `JWT_REFRESH_EXPIRE_DAYS` | Refresh Token 有效天数 | 后端交付报告示例为 `30` |
| `UPLOAD_DIR` / `MAX_UPLOAD_SIZE` | 上传目录与文件大小限制 | `uploads` |
| `LLM_API_KEY` / `LLM_BASE_URL` / `LLM_MODEL` | LLM 服务连接和模型 | 以当前服务商配置为准 |
| `EMBEDDING_MODEL` / `EMBEDDING_VERSION` | Embedding 模型路径与版本 | `BAAI/bge-small-zh-v1.5`（项目默认示例） |
| `DEDUP_LOW_THRESHOLD` / `DEDUP_HIGH_THRESHOLD` | 知识去重双阈值 | `0.60` / `0.88`（项目示例） |
| `QUESTION_DEDUP_ENABLED` | 题目去重开关 | `true` |
| `QUESTION_DEDUP_SAME_SCOPE_CANDIDATE_THRESHOLD` | 同范围候选阈值 | `0.65`（项目示例） |
| `QUESTION_DEDUP_CROSS_SCOPE_HIGH_THRESHOLD` | 跨范围高相似阈值 | `0.75`（项目示例） |
| `QUESTION_DEDUP_FINAL_BLOCK_THRESHOLD` | 入库前最终阻断阈值 | `0.85`（项目示例） |
| `QUESTION_DEDUP_VECTOR_TOP_K` / `KEYWORD_TOP_K` | 向量/关键词候选数量 | `15` / `15` |
| `QUESTION_DEDUP_LLM_MAX_CANDIDATES` / `LLM_BATCH_SIZE` | LLM 复核候选上限/批量大小 | `5` / `5` |
| `QUESTION_DEDUP_MAX_REGENERATION_ATTEMPTS` | 补生成最大重试次数 | `2`（项目示例） |
| `QUESTION_STATISTICS_MIN_SAMPLES` | 题目统计样本阈值 | `20`（项目示例） |

不要将 `.env`、API Key、JWT 密钥、数据库密码或其他凭证提交到 Git。

---

## 13. 测试与质量

### 13.1 后端自动化测试

可在 `backend/` 目录运行：

```bash
python -m pytest tests/ -q
```

可核对的阶段测试报告中包含以下记录：

| 报告阶段 | 测试记录 | 说明 |
| --- | --- | --- |
| 普通用户与练习功能交付 | `314 passed` | 覆盖认证、组卷快照、草稿、会话、判分幂等和统计等 |
| 后续接口核查/补充报告 | `340 collected`；其中 `334 passed / 6 skipped` | 6 项为需要真实 FlagEmbedding 模型环境的 Embedding 冒烟测试 |
| 练习 API 冒烟 | `12/12 passed` | 注册、登录、刷新轮换、组卷、草稿、判分、完成和再练等 |
| 后续补充 API 冒烟 | `10/10 passed` | 真实 MySQL 环境下的接口补充检查 |

> 上表来自不同阶段的交付报告，不是同一次测试运行结果。运行当前代码时，应以本地 `pytest` 实际输出为准。不要将 `334 passed / 6 skipped` 写成 `340 passed`。

### 13.2 主要测试覆盖

- 普通用户注册、登录、Refresh Token 轮换、登出和用户/管理员身份隔离。
- 题库开放状态、组卷参数校验、库存不足和幂等行为。
- 试卷快照不可变、未答题答案安全和跨用户资源隔离。
- 草稿保存、标记、进度恢复、完成和放弃状态约束。
- 单选、多选、判断与简答题的答案类型、判分和 `ungraded` 处理。
- 同 key 同 payload 幂等重放；同 key 不同 payload 冲突。
- 全部提交正确率、首次作答正确率及统计样本阈值。
- 题目指纹、语义召回、LLM 复核、并发与索引生命周期。

### 13.3 前端检查

```bash
cd frontend
npm run type-check
npm run build
```

### 13.4 Android 客户端检查

Android 完整构建需要完整 Android Studio 工程与 Gradle 配置。此前提供的部分客户端源码快照仅包含 `src/`，不能据此证明完整 Gradle Build 或真机测试已通过。合并源码后应至少执行：

- Gradle Sync；
- Android Studio Rebuild；
- 登录/注册和自动登录流程；
- Access Token 过期刷新、Refresh Token 失效和断网恢复；
- 组卷、四种题型答题、草稿恢复、交卷、整卷结果回顾；
- 练习记录继续练习与历史结果跳转；
- 设置页退出登录。

---

## 14. 安全与部署注意事项

1. **FAISS 当前为进程内存态**：后端必须单 worker/单进程启动。多个 Worker 会持有各自索引，不能保证一致的语义去重结果。
2. **启动阶段构建索引**：服务生命周期中会初始化/重建向量索引；索引不可用时应按现有降级策略处理，不得静默把“无法检查”当作“没有重复”。
3. **索引重建在服务进程内执行**：服务进程内重建接口与离线脚本不是同一件事；离线脚本创建的内存索引不会自动注入正在运行的服务进程。
4. **普通用户与管理员 Token 分离**：`user_access` 与 `admin_access` 不可互换使用；所有用户数据以服务端认证主体为归属依据，不接受客户端伪造用户 ID。
5. **Refresh Token 轮换**：刷新成功后保存新的 Access Token 和 Refresh Token；旧 Refresh Token 不可重放。
6. **Access Token 无状态限制**：当前交付报告记录 Access Token 使用无状态 JWT；登出主要撤销 Refresh Token，会话已发出的 Access Token 在自身过期前仍可能有效。若要即时吊销 Access Token，需要单独设计服务端状态或黑名单能力。
7. **网络临时失败不要误退出**：Android 启动会话恢复时，网络超时或服务器异常不等价于 Refresh Token 失效。只有明确的认证失效响应才清除会话。
8. **上传与日志安全**：生产环境应使用 HTTPS；不得记录密码、完整 Token、数据库口令和 API Key。
9. **历史数据迁移**：数据库结构修改必须使用 Alembic；保留历史管理员答题记录，不应为了普通用户体系而擅自将旧记录归属到普通用户。
10. **生产配置**：检查 `.env`、上传目录权限、MySQL 备份、日志轮转和服务进程守护；不要直接复用开发环境密钥。

---

## 15. 文档索引

主要设计、执行和验收文档位于仓库 `docs/`、`backend/docs/` 与 `frontend/docs/` 中。建议优先查看：

| 主题 | 代表性文档 |
| --- | --- |
| 后端总体/数据库/Agent 设计 | `docs/backend-design.md`、`docs/database-design.md`、Agent 设计文档 |
| 知识导入与知识去重 | 知识导入阶段文档、知识去重实现报告 |
| 智能出题与知识需求分配 | QuestionDecisionAgent、出题策略和分配预览相关文档 |
| 题目多层去重 | `QUESTION_DEDUPLICATION_IMPLEMENTATION_REPORT.md`、`QUESTION_DEDUPLICATION_HARDENING_REPORT.md` |
| 普通用户体系与练习后端 | `USER_PRACTICE_IMPLEMENTATION_REPORT.md`、普通用户体系/组卷快照/练习会话开发文档 |
| API Schema 与契约审计 | `API_RESPONSE_SCHEMA_AUDIT.md` 及 Round 2 / Round 3 报告 |
| Vue 管理前端 | `frontend/docs/ADMIN_WEB_QUESTION_MANAGEMENT_REPORT.md`、`ADMIN_WEB_SMART_QUESTION_ALLOCATION_REPORT.md` |
| 普通用户 Android 客户端 | Android 项目中的 `README`、接口联调说明和阶段修改报告 |
| 题目去重部署 | `backend/docs/QUESTION_DEDUP_DEPLOYMENT.md` |

文件名可能随阶段调整；应以仓库当前 `docs/` 目录实际文件为准。

---

## 16. 开发状态与后续计划

### 16.1 已实现：后端

| 模块 | 状态 | 说明 |
| --- | --- | --- |
| 知识导入流水线 | ✅ | 解析、分块、LLM 抽取、合并、去重与关系构建 |
| 知识库管理 | ✅ | 知识点、知识库、映射、重要程度和知识关系 |
| 题库与题目管理 | ✅ | 四种题型、题目选项、审核状态与事务写入 |
| AI 出题 | ✅ | 手动/自动两种模式、需求评分和最大余数法配额 |
| 题目多层去重 | ✅ | 指纹、关键词、向量候选、范围阈值、LLM 复核与审计 |
| 管理员认证 | ✅ | JWT、权限依赖和统一响应/错误处理 |
| 普通用户体系 | ✅ | 注册、登录、刷新轮换、登出、资料和个人统计 |
| 组卷与练习会话 | ✅ | 试卷快照、草稿、标记、进度、恢复、完成、放弃和再练 |
| 答题与判分 | ✅ | 单选、多选、判断自动判分；简答为待批改 |
| 练习结果与统计 | ✅ | 整卷结果、历史记录、个人统计和题目统计 |
| 评论基础 API | ✅ | 基础查询、创建、删除和审核接口；完整互动生态仍待完善 |
| 普通用户管理 API | ✅ | 普通用户列表、详情和状态管理 |

### 16.2 已实现：Vue 管理后台

| 模块 | 状态 | 说明 |
| --- | --- | --- |
| 登录与认证 | ✅ | 管理员登录、Token 持久化和路由守卫 |
| Dashboard | ✅ | 知识、题目、任务和审核统计 |
| 知识库/知识点/知识关系 | ✅ | CRUD、筛选、重要程度和关系维护 |
| 题库管理 | ✅ | 题库、开放状态与知识范围 |
| AI 出题 | ✅ | manual / auto、分配预览和任务创建 |
| 生成任务 | ✅ | 列表、详情、状态、进度和计划快照 |
| 题目审核 | ✅ | 查看、编辑、发布、驳回和状态管理 |
| 出题策略 | ✅ | 全局默认与题库级覆盖 |
| 导入任务 | ✅ | 文件上传和任务查询 |

### 16.3 已实现：Android 原生 App

| 模块 | 状态 | 说明 |
| --- | --- | --- |
| 登录/注册 | ✅ | 普通用户登录、注册 |
| 自动登录 | ✅ | Splash 启动会话检查、Refresh Token 恢复 |
| 首页 | ✅ | 用户资料和开放题库等入口 |
| 练习入口/组卷 | ✅ | 题库选择、组卷配置和创建会话 |
| 刷题 | ✅ | 单选、多选、判断、简答；计时、草稿、标记和进度 |
| 整卷结果 | ✅ | 一页纵向滚动展示整卷答案、正误和解析 |
| 练习记录 | ✅ | 历史会话、继续练习与结果回顾 |
| 我的页面 | ✅ | 个人信息、常用入口和设置入口 |
| 意见反馈 | 🟡 | 本地弹窗输入，尚未提交后端 |
| 设置 | ✅ | 本地设置偏好、缓存清理、退出登录等基础能力 |
| 关于我们 | ✅ | 静态介绍页与安装包版本展示 |

### 16.4 尚未完成 / 后续迭代

| 模块 | 状态 | 后续内容 |
| --- | --- | --- |
| Android 通知中心 | 🚧 | 系统通知与评论回复通知列表、未读数和真实推送接入 |
| Android 我的评论 | 🚧 | 当前用户评论列表、回复查看与跳转到题目 |
| Android 我的收藏 | 🚧 | 收藏/取消收藏接口和收藏列表页面 |
| Android 错题本 | 🚧 | 错题筛选、再练和掌握状态 |
| Android 学习报告 | 🚧 | 学习趋势、题型/知识点统计和薄弱项展示 |
| Android 反馈发送 | 🚧 | 将本地弹窗内容提交到后端并提供反馈记录 |
| 用户资料编辑 | 🚧 | 昵称、头像修改界面和 PATCH `/users/me` 接入 |
| 评论完整互动 | 🚧 | 回复、点赞、举报、通知和审核流程完善 |
| 简答题智能评题 | 🚧 | AI/人工评分、评语和讲解；当前保持 `ungraded` |
| 考试模式 | 🚧 | 当前只开放普通练习；exam 模式字段预留但未开放 |
| 题目解析生成 | 🚧 | AI 自动生成标准答案解析与知识点讲解 |
| FAISS 持久化/多进程共享 | 🚧 | 当前索引依赖进程内存，仍需单 worker |
| 管理端批量能力 | 🚧 | 批量审核、批量下架、题目复制/移动、版本历史 |
| 管理端体验完善 | 🚧 | 更完整的富文本、统计图表、任务重试/取消 |
| 国际化与暗色主题 | 🚧 | 当前界面以中文与亮色主题为主 |

### 16.5 推荐迭代顺序

```text
Android 用户端闭环完善
  ├── 我的评论 / 评论回复 / 通知中心
  ├── 收藏 / 错题本 / 学习报告
  ├── 资料编辑 / 反馈后端接入
  └── 全面回归测试与发布准备

后端能力增强
  ├── 简答题 AI 或人工评阅
  ├── 考试模式
  └── FAISS 索引持久化与扩展部署评估

管理后台增强
  ├── 批量操作与题目版本管理
  ├── 富文本编辑与统计图表
  └── 任务重试/取消与体验优化
```

---

## 17. License

项目当前尚未在此 README 中声明开源许可证。若需要公开发布、商用或二次分发，请先确认项目依赖许可证及作者授权，并在仓库中添加明确的 LICENSE 文件。
