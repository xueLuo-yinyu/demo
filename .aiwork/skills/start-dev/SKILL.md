---
name: start-dev
description: 启动 .aiwork AI Coding 工作流：读取 docs/reqmts/current 下的需求，显式设置 AIWORK_DIR/REQ_ID/DEV_MODE/REPO_DIR/KNOWLEDGE_DIR/FEATURES，创建过程日志，然后进入 dev-mode。用户输入 /start-dev 或说“开始开发”“启动 AI Coding”时使用。
disable-model-invocation: true
---

# start-dev

本技能是 `.aiwork/STARTER.md` 的可执行入口。开始前先读取：

- `.aiwork/STARTER.md`
- `.aiwork/rules/architecture-rule.md`
- `.aiwork/rules/finance-security-rule.md`

## 启动步骤

1. **设置 AIWORK_DIR**
   - 取项目根目录下 `.aiwork` 的绝对路径，例如 Git Bash：`cd .aiwork && pwd -W`。
   - 之后每设置一个变量，都以显式方式展示给用户。

2. **读取需求并提取变量**
   - 读取 `.aiwork/docs/reqmts/current/` 下所有 `.md` 文件（忽略 `.gitkeep`）。
   - 通过精确匹配提取：`REQ_ID`、`DEV_MODE`、`REPO_DIR`、`KNOWLEDGE_DIR`、`FEATURES`。
   - 存在多个需求文件时，先询问用户处理哪一个。
   - 取不到的变量留空，禁止猜测；`REQ_ID` 为空时必须让用户输入，否则停止。
   - `FEATURES` 为空时，把“业务需求”下每个 `####` 标题视为一个功能点，用逗号分隔。
   - `REPO_DIR` 为空时，默认为 `AIWORK_DIR` 的父目录。

3. **处理知识仓库**（仅当 `KNOWLEDGE_DIR` 与 `FEATURES` 都非空）
   - 远程 Git 地址：克隆到 `~/.knowledge/<repo-name>`，已存在则执行 `git pull`。
   - 本地路径：直接执行 `git pull`。
   - 拉取失败时停止，让用户三选一：使用现有知识库继续 / 人工已更新继续 / 暂停开发。
   - 把 `KNOWLEDGE_DIR` 重写为本地绝对路径。
   - 此阶段禁止读取知识库内容（懒加载）。

4. **设置但不创建 REQ_DIR**
   - `REQ_DIR=$AIWORK_DIR/openspec/changes/$REQ_ID/`，只记录变量，不创建目录。

5. **创建过程日志**
   - 创建 `$AIWORK_DIR/logs/$REQ_ID/process-log.md`。
   - 从此刻起，把方案推导、代码探索、关键决策、文件读写、命令执行、知识召回、用户交互按时间追加到该文件，整个会话持续记录。

6. **进入开发模式**
   - 使用 Skill 工具调用 `dev-mode`，传入上述全部变量、需求文件内容和 `REQ_DIR`。

## 成功后输出

向用户展示一张变量表（AIWORK_DIR、REQ_ID、DEV_MODE、REPO_DIR、KNOWLEDGE_DIR、FEATURES、REQ_DIR、REQ_LOG_DIR），然后再进入 `dev-mode`。

## 硬性约束

- 项目代码探索只允许发生在 `REPO_DIR` 内。
- 全程使用绝对路径。
- Windows Git Bash 下 `openspec`/`node` 可能不在 PATH，执行前补充：
  `export PATH="$(cygpath -u "$APPDATA")/npm:/c/Program Files/nodejs:$PATH"`
