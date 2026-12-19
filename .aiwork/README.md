# AI Coding Framework 使用说明

`.aiwork` 是一套 AI 编码工作区模版，用于约束 AI 在真实工程里的阅读顺序、上下文边界、文档产物和执行流程。

**核心定位**：这不是业务代码框架，而是 **给 AI 和工程协作准备的上下文工程骨架**。

---

## 目录

- [快速开始--快速安装](#快速开始)
- [环境准备](#环境准备)
- [工作流程](#工作流程)
- [目录结构](#目录结构)
- [核心文件说明](#核心文件说明)
- [最佳实践](#最佳实践)
- [常见问题](#常见问题)
- [示例需求](#示例需求)
- [适用项目类型](#适用项目类型)

---

## 快速开始

### 第一步：使用npm安装
todo 待补充安装地址


安装完成后的项目结构应包含：

```
your-project/
├── .aiwork/                  # AI Coding 工作区
│   ├── README.md
│   ├── STARTER.md
│   ├── docs/
│   ├── logs/
│   ├── openspec/
│   ├── rules/
│   └── skills/
└── ... (其他项目文件)
```

### 第二步：准备需求文档

在 `.aiwork/docs/reqmts/current/` 目录下创建需求文档，使用 `docs/templates/REQUIREMENT_TEMPLATE.md` 模板：

```bash
# 复制模板
cp .aiwork/docs/templates/REQUIREMENT_TEMPLATE.md .aiwork/docs/reqmts/current/your-feature-spec.md
```

需求文档需包含以下关键信息：

| 字段   | 说明 | 示例                      |
|------|------|-------------------------|
| 需求ID | 唯一标识，用于创建工作目录 | `demo`                  |
| 开发模式 | 工作模式选择 | `澄清模式` 或 `敏捷模式`         |
| 代码仓库 | 业务代码仓库路径；留空时默认使用包含 `.aiwork/` 的项目根目录 | `/Users/待定义`            |
| 知识仓库 | 远程知识库 Git 地址或本地知识库路径；远程地址会统一缓存到 `~/.knowledge/<repo-name>` | `git@code.待补充git地址.git` |
| 功能点 | 按知识库要求填写，多个用逗号分隔 | `普通收银台支付方式渲染`           |

### 第三步：启动 AI Coding

使用 `/start-dev` 命令启动 AI Coding：

1. 在 IDE 中打开项目根目录（包含 `.aiwork/` 的目录）
2. 启动 Claude Code 或其他 AI 编程工具
3. 直接输入 `/start-dev` 命令启动开发模式
4. AI 会自动检测 `STARTER.md` 文件，加载规则并开始工作

### 第四步：AI 自动执行流程

AI 会按照以下步骤自动执行：

1. **设置工作根目录** - 设置 `AIWORK_DIR` 为 `.aiwork/` 目录绝对路径
2. **读取需求信息** - 从 `docs/reqmts/current/` 获取需求ID、开发模式、代码仓库、知识仓库和功能点
3. **准备知识仓库** - 当配置了远程知识库和功能点时，将远程知识库克隆或更新到 `~/.knowledge/<repo-name>`，并把 `$KNOWLEDGE_DIR` 重写为该本地路径
4. **创建工作目录** - 在 `openspec/changes/$REQ_ID/` 下存放产出文档
5. **创建日志目录** - 在 `logs/$REQ_ID/` 下记录过程决策日志
6. **分析需求** - 理解业务背景、范围、验收标准
7. **生成技术方案** - 按工作流模板输出设计文档
8. **编写代码** - 遵循 TDD 工作流和架构规约
9. **验证交付** - 满足验收标准后完成
10. **归档与更新** - 完成后归档需求，更新知识库
 

### 第五步：需求归档

需求完成后，使用 `/openspec-archive-change` 进行归档：

```bash
# 归档当前需求
/openspec-archive-change --change "$REQ_ID"
```

归档操作会：
1. 将 `openspec/changes/$REQ_ID/` 移动到 `openspec/changes/archive/`
2. 将 specs 同步到 `openspec/specs/` 全局规格目录
3. 将需求文档从 `docs/reqmts/current/` 移动到 `docs/reqmts/history/`

### 第六步：更新功能点知识库

归档完成后，使用 `/feature-point-analysis` 更新知识库：

```bash
# 基于归档的变更更新功能点知识库
/feature-point-analysis
```

该步骤会：
1. 基于 GitNexus 索引分析源码变更
2. 结合 `$KNOWLEDGE_DIR` 指向的本地知识库索引（远程知识库会先同步到 `~/.knowledge/<repo-name>`）
3. 从真实业务入口分析并更新功能点文档

**重要**：此步骤在归档后执行，确保知识库与代码保持同步。

---

## 环境准备

### 必需 Skills 安装

本框架依赖以下 skills，必须提前安装：

#### 1. dev-mode - 开发模式总控

**用途**：统一团队工作流程，避免不同工具下流程漂移。

**安装路径**：
- Claude Code: `~/.claude/skills/dev-mode/`
- Trae: `~/.trae/skills/dev-mode/`（路径根据配置调整）

**核心功能**：

| 功能 | 说明 |
|------|------|
| 驱动模式选择 | 澄清模式（superpowers驱动）或敏捷模式 |
| GitNexus 整合 | 代码探索和影响评估 |
| 人工介入复盘 | 触发 ai-intervention-review 流程 |
| 设计模式决策 | 使用 design-patterns 辅助架构设计 |

**触发口令**：

| 口令 | 说明 |
|------|------|
| `开发模式开启` | 进入开发模式，需选择驱动模式 |
| `澄清模式` | 使用 superpowers 驱动开发 |
| `敏捷模式` | 使用简化流程快速开发 |
| `开发模式结束` | 退出开发模式 |

#### 2. ai-intervention-review - 人工介入复盘

**用途**：当用户手动修正 AI 输出时，强制复盘沉淀经验。

**安装路径**：
- Claude Code: `~/.claude/skills/ai-intervention-review/`
- Trae: `~/.trae/skills/ai-intervention-review/`

**触发场景**：
- 用户说 "人工介入"、"手动修正"、"你漏了"、"我帮你改了"

**核心流程**：

```
触发 → 锁定（暂停改代码）→ 复盘文档 → 用户确认典型场景 → 解锁
```

**关键产物**：
- 复盘文档：`ai-intervention/logs/YYYYMMDD-HHMMSS.md`
- 锁状态：`ai-intervention/.state/ai_intervention.json`

**典型场景同步**：
- 当用户确认是典型场景（回复 `典型场景: yes`）时，复盘文档会自动同步到 Git 公共仓库
- 公共仓库路径优先查找同级目录 `../ai-coding-framework/`，用于团队共享经验沉淀

### GitNexus 使用说明

GitNexus 是代码探索和影响分析工具，集成在 dev-mode 中。

**核心场景**：

| 场景 | 命令 | 说明 |
|------|------|------|
| 检查索引状态 | `npx gitnexus status` | 确认索引是否新鲜 |
| 刷新索引 | `npx gitnexus analyze` | 重建代码索引 |
| 理解执行流 | `gitnexus_query({query})` | 找代码入口和调用链 |
| 影响分析 | `gitnexus_impact({target})` | 改动前的 blast radius |
| API 影响分析 | `gitnexus_api_impact({route})` | API route 的影响面 |
| 提交前复核 | `gitnexus_detect_changes({scope})` | 变更影响确认 |

**使用原则**：
- 先确认索引状态，stale 则先刷新
- 改代码前必须做影响分析
- 遇到 HIGH/CRITICAL 风险必须先与用户对齐

---

## 工作流程

### 整体流程图

```
┌─────────────────────────────────────────────────────────────────────┐
│                        AI Coding 工作流程                            │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│   ┌──────────────┐    ┌──────────────┐    ┌──────────────┐        │
│   │  STARTER.md  │───▶│  dev-mode    │───▶│  读取需求     │        │
│   │  (入口文件)   │    │  skill开启   │    │  reqmts/current│       │
│   └──────────────┘    └──────────────┘    └──────────────┘        │
│                                  │                                  │
│                    ┌─────────────┴─────────────┐                   │
│                    ▼                           ▼                   │
│            ┌──────────────┐            ┌──────────────┐           │
│            │  澄清模式     │            │  敏捷模式     │           │
│            │  superpowers │            │  简化流程     │           │
│            └──────────────┘            └──────────────┘           │
│                    │                           │                   │
│                    └─────────────┬─────────────┘                   │
│                                  ▼                                  │
│   ┌──────────────┐    ┌──────────────┐    ┌──────────────┐        │
│   │  编写代码     │◀───│  技术方案     │◀───│  需求分析     │        │
│   │  TDD工作流    │    │  设计文档     │    │  创建工作目录  │        │
│   └──────────────┘    └──────────────┘    └──────────────┘        │
│          │                                                        │
│          ▼                                                        │
│   ┌──────────────┐    ┌──────────────┐    ┌──────────────┐        │
│   │  单元测试     │───▶│  验收确认     │───▶│  交付完成     │        │
│   │  集成测试     │    │  满足标准     │    │  归档文档     │        │
│   └──────────────┘    └──────────────┘    └──────────────┘        │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

### 开发驱动模式

dev-mode 支持两种驱动模式：

#### 澄清模式

适用于需求不明确、边界模糊、涉及核心业务逻辑的复杂需求场景。

**流程特点**：
- 依托 OpenSpec 规范驱动开发（SDD）的核心优势
- 结合 Superpowers 工程化执行与质量管控能力
- 构建"规范定义→流程执行→质量校验→归档追溯"的完整 AI 开发闭环

**执行步骤**：

| 步骤 | 说明 | 关键产物 |
|------|------|----------|
| Step 1 | 使用 OpenSpec 完成需求理解，生成 proposal 和 specs | `proposal.md`, `specs/*/spec.md` |
| Step 2 | 基于 proposal，使用 Superpowers 进一步澄清需求细节 | 澄清问题清单、设计方案 |
| Step 3 | 同步需求澄清细节到 OpenSpec 文件（**不可跳过**） | 更新 proposal.md、spec.md |
| Step 4 | 同步任务拆分结论至 OpenSpec tasks.md | `tasks.md` |
| Step 5 | 跟进并同步任务状态至 OpenSpec | 更新 tasks.md checkbox |

**关键约束**：
- Step 3 和 Step 4 不可跳过，所有澄清结论必须同步到 OpenSpec 文件
- Superpowers 必须按照方案设计模板生成 design doc
- 从一个 skill 切换到另一个 skill 前，必须检查当前步骤是否完成

**工作流产物**：

| 阶段 | 模板 | 说明 |
|------|------|------|
| proposal | [proposal.md](openspec/schemas/clarify-workflow/templates/proposal.md) | 需求提案 |
| specs | [spec.md](openspec/schemas/clarify-workflow/templates/spec.md) | 规格说明 |
| tasks | [tasks.md](openspec/schemas/clarify-workflow/templates/tasks.md) | 任务清单 |

#### 敏捷模式

适用于需求清晰、时间紧迫的简单需求场景。

**流程特点**：
- 完全由 OpenSpec 规范驱动开发（SDD）
- 快速产出 proposal、specs、design 和 tasks
- 适合简单需求的快速开发

**执行步骤**：

| 步骤 | 说明 |
|------|------|
| Step 1 | 项目探索：理解需求文档、读取规则、使用 GitNexus 探索代码 |
| Step 2 | 使用 OpenSpec 完成需求理解，生成 proposal、specs、design 和 tasks |

**注意事项**：
- 不确定的需求先问清楚再动手，不要"猜对就算赢"
- 存量代码项目必须使用 GitNexus 找入口链路与影响面

**工作流产物**：

| 阶段 | 模板 | 说明 |
|------|------|------|
| proposal | [proposal.md](openspec/schemas/agile-workflow/templates/proposal.md) | 需求提案 |
| specs | [spec.md](openspec/schemas/agile-workflow/templates/spec.md) | 规格说明 |
| design | [design.md](openspec/schemas/agile-workflow/templates/design.md) | 技术设计 |
| tasks | [tasks.md](openspec/schemas/agile-workflow/templates/tasks.md) | 任务清单 |

### 模式选择建议

| 场景 | 推荐模式 |
|------|----------|
| 需求有模糊地带、涉及核心业务逻辑 | 澄清模式 |
| 需求文档已非常详细、时间紧迫 | 敏捷模式 |
| 新功能开发、架构设计复杂 | 澄清模式 |
| Bug 修复、小功能迭代 | 敏捷模式 |

**硬性要求**：无论是哪种开发模式，对于有存量代码的项目，代码探索和影响评估 MUST 采用 GitNexus。

### 文档产出结构

每个需求完成后，会在 `openspec/changes/$REQ_ID/` 下产生以下文档：

```
openspec/changes/trade-service-v1/
├── proposal.md          # 需求提案
├── specs/               # 规格说明
│   └── <capability>/spec.md
├── design.md            # 技术设计文档
└── tasks.md             # 任务清单
```

过程日志记录在 `logs/$REQ_ID/process-log.md`。

---

## 目录结构

```
.aiwork/
├── README.md                          # 本文档：框架使用说明
├── STARTER.md                         # AI Coding 启动入口文件
│
├── docs/                              # 文档目录
│   ├── reqmts/                        # 需求文档
│   │   ├── current/                   # 当前进行中的需求
│   │   │   └── trade-service-spec.md  # 示例：交易服务需求
│   │   └── history/                   # 已完成的历史需求
│   └── templates/                     # 文档模板
│       ├── REQUIREMENT_TEMPLATE.md    # 需求Spec文档模板
│       └── INCIDENT_DOC_TEMPLATE.md   # 故障复盘模板
│
├── logs/                              # 过程日志目录
│   └── $REQ_ID/                       # 每个需求的日志目录
│       └── process-log.md             # 过程决策日志
│
├── openspec/                          # OpenSpec 工作流配置
│   ├── config.yaml                    # OpenSpec 配置文件
│   ├── changes/                       # 需求变更目录（实现产物）
│   │   ├── $REQ_ID/                   # 当前需求工作目录
│   │   │   ├── proposal.md            # 提案文档
│   │   │   ├── specs/                 # 规格说明
│   │   │   ├── design.md              # 设计文档
│   │   │   └── tasks.md               # 任务清单
│   │   └── archive/                   # 已归档的变更
│   ├── schemas/                       # 工作流 Schema 定义
│   │   ├── agile-workflow/            # 敏捷模式工作流
│   │   │   ├── schema.yaml            # 工作流配置定义
│   │   │   └ templates/               # 工作流模板
│   │   │       ├── proposal.md        # 提案模板
│   │   │       ├── spec.md            # 规格模板
│   │   │       ├── design.md          # 设计模板
│   │   │       └── tasks.md           # 任务模板
│   │   └── clarify-workflow/          # 澄清模式工作流
│   │   │   ├── schema.yaml            # 工作流配置定义
│   │   │   └ templates/               # 工作流模板
│   │   │       ├── proposal.md        # 提案模板
│   │   │       ├── spec.md            # 规格模板
│   │   │       └── tasks.md           # 任务模板
│   └── specs/                         # 全局规格目录（归档后存放）
│
├── rules/                             # 通用规则（所有任务必须遵守）
│   ├── architecture-rule.md          # 架构设计规约
│   └── finance-security-rule.md       # 金融业务安全规范
│
└── skills/                            # 工作流指导（可扩展）
```

---

## 核心文件说明

### STARTER.md - 启动入口

**用途**：AI Coding 的启动入口文件，定义全局规范和启动流程。

**启动流程**：

1. 设置 `.aiwork/` 为 AI Coding 的工作根目录 `AIWORK_DIR`
2. 读取 `docs/reqmts/current/` 目录下的需求文件，获取需求ID、开发模式、代码仓库、知识仓库和功能点
3. 如果配置了远程知识仓库和功能点，将远程知识仓库同步到 `~/.knowledge/<repo-name>`，并将 `$KNOWLEDGE_DIR` 重写为该本地路径
4. 设置需求工作目录 `openspec/changes/$REQ_ID/`
5. 创建需求日志目录 `logs/$REQ_ID/` 和过程日志文件
6. 读取需求文件内容，唤起 `dev-mode` skill

**全局规则引用**：

| 规则文件 | 说明 |
|---------|------|
| [architecture-rule.md](rules/architecture-rule.md) | 架构设计规约 |
| [finance-security-rule.md](rules/finance-security-rule.md) | 金融领域安全规则 |
| [design.md](openspec/schemas/agile-workflow/templates/design.md) | 方案设计模板参考 |

### REQUIREMENT_TEMPLATE.md - 需求模板

**用途**：定义需求文档的标准格式，确保需求信息完整。

**核心章节**：

```markdown
## 基本信息
- 需求名称、需求ID、文档版本、编写者、日期
- 开发模式：澄清模式 或 敏捷模式
- 代码仓库路径

## 需求背景
描述要做什么、为什么要做

## 业务需求
- 功能点描述
- 用户输入
- 系统输出
- 业务规则

## 范围
- 需要做的
- 不需要做的

## 验收标准
明确的完成标准

## 约束和要求
- 性能要求
- 稳定性要求
- 安全要求
```

### OpenSpec 工作流 Schema

**用途**：定义两种开发模式的文档产出流程和模板。

#### agile-workflow（敏捷模式）

| Artifact | 说明 | 依赖 |
|----------|------|------|
| proposal | 需求提案，说明 WHY | 无 |
| specs | 规格说明，定义 WHAT | proposal |
| design | 技术设计，说明 HOW | proposal |
| tasks | 任务清单，实现步骤 | specs, design |

#### clarify-workflow（澄清模式）

| Artifact | 说明 | 依赖 |
|----------|------|------|
| proposal | 需求提案，说明 WHY | 无 |
| specs | 规格说明，定义 WHAT | proposal |
| tasks | 任务清单，实现步骤 | specs |

---

## 最佳实践

### 有 GitNexus 时

- 目录结构、类名、调用链、影响面等尽量交给 `GitNexus`
- 改代码前必须做影响分析
- 遇到 HIGH/CRITICAL 风险必须先与用户对齐

### 没有 GitNexus 时

- 可以适度增加 rules 文件的代码骨架说明
- 但仍要避免把海量代码结构硬编码进规则文件

### 人工介入复盘

当出现"人工介入/手动修正/你漏了/我帮你改了"等情况时：

1. 立刻暂停当前开发任务，不要继续改代码
2. 执行复盘流程，将经验沉淀到复盘文档
3. 用户确认典型场景后解锁
4. 复盘完成前禁止改其他代码文件

### 需求完成后归档

需求完成后的归档步骤：

1. 将 `openspec/changes/$REQ_ID/` 移动到 `openspec/changes/archive/`
2. 将 specs 同步到 `openspec/specs/` 全局规格目录
3. 将 `docs/reqmts/current/$REQ_ID.md` 移动到 `docs/reqmts/history/`

归档完成后，执行 `/feature-point-analysis` 更新知识库，基于归档的变更分析源码和功能点，保持知识库与代码同步。

---

## 常见问题

### Q: 如何选择开发模式？

| 场景 | 推荐模式 |
|------|----------|
| 需求文档已非常详细 | 敏捷模式 |
| 需求有模糊地带 | 澄清模式 |
| 涉及核心业务逻辑 | 澄清模式 |
| 时间紧迫、需求明确 | 敏捷模式 |

### Q: 如何添加新的规则文件？

在 `rules/` 目录下创建新的 `.md` 文件，然后在 `STARTER.md` 中添加引用：

```markdown
## 全局规则

- 新规则文件：$AIWORK_DIR/rules/your-new-rule.md
```

### Q: 如何添加新的工作流模板？

在 `openspec/schemas/` 目录下创建新的工作流目录：

```
openspec/schemas/
└── your-workflow/
    ├── schema.yaml
    └── templates/
        ├── proposal.md
        ├── spec.md
        └── tasks.md
```

### Q: 日志目录的作用是什么？

`logs/$REQ_ID/process-log.md` 是过程决策日志，记录整个 AI Coding 过程的所有操作和决策，包括：
- 方案推导
- 代码探索
- 关键决策
- 文件读写
- 命令执行
- 用户交互

这有助于回溯问题和沉淀经验。

---

## 示例需求

查看 `docs/reqmts/current/trade-service-spec.md` 获取完整的需求文档示例。

---

## 适用项目类型

这套模版适合以下工程：

- 有明显业务边界，AI 需要先理解项目再写代码
- 代码量较大，不能把所有背景都静态塞给 AI
- 希望沉淀统一的 spec、设计文档、故障复盘模板
- 希望把"哪些内容常驻、哪些内容按需加载"工程化下来
- 已经有 `GitNexus`、代码搜索或其他代码理解工具，想把静态上下文压到最小
