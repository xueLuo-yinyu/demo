---
name: dev-mode
description: 按 .aiwork 规范执行开发。支持澄清模式（OpenSpec + superpowers 澄清）和敏捷模式（OpenSpec 快速产出），强制 TDD、改动前影响分析、过程日志和人工介入复盘。由 /start-dev 进入，或用户明确要求“开发模式/澄清模式/敏捷模式”时使用。
---

# dev-mode

输入：`start-dev` 传入的 `AIWORK_DIR`、`REQ_ID`、`DEV_MODE`、`REPO_DIR`、`KNOWLEDGE_DIR`、`FEATURES`、`REQ_DIR` 及需求内容。变量缺失时从 `.aiwork/docs/reqmts/current/` 重新读取；`REQ_ID` 仍为空时向用户确认。

## 0. 准备

- 读取 `.aiwork/rules/architecture-rule.md`、`.aiwork/rules/finance-security-rule.md` 和需求文档。
- 只在 `REPO_DIR` 内探索代码。改代码前必须做影响分析：优先 GitNexus（若可用），否则用 Grep/Glob/Read 梳理调用链和影响面；遇到 HIGH/CRITICAL 风险先与用户对齐。
- 全程追加写入 `$AIWORK_DIR/logs/$REQ_ID/process-log.md`。
- OpenSpec 命令的工作目录是 `$AIWORK_DIR`，执行前先 `cd "$AIWORK_DIR"`。
  - 若 `openspec` 不在 PATH，执行：
    `export PATH="$(cygpath -u "$APPDATA")/npm:/c/Program Files/nodejs:$PATH"`
  - 若 CLI 确实不可用，按 `.aiwork/openspec/schemas/<schema>/templates/` 手工创建产物，并在日志中注明降级原因。

## 1. 选择模式

- `DEV_MODE` 已指定则直接使用。
- 未指定时询问用户：
  - **澄清模式**：需求模糊、涉及核心业务逻辑、新功能或复杂架构。
  - **敏捷模式**：需求清晰、时间紧迫、Bug 修复或小功能迭代。

## 2. 澄清模式（clarify-workflow）

1. `openspec new change "$REQ_ID" --schema clarify-workflow`
2. 生成 proposal 和 specs（参考 `.aiwork/openspec/schemas/clarify-workflow/templates/`）。
3. 调用 superpowers 的 `brainstorming` 进一步澄清需求；需要方案设计时用 `writing-plans`，按模板生成设计文档。
4. 把澄清结论同步回 proposal.md / specs（不可跳过）。
5. 把任务拆分同步到 tasks.md（不可跳过）。
6. 实现阶段使用 `test-driven-development`：先写失败测试，再实现；每完成一项更新 tasks.md 的 checkbox。

## 3. 敏捷模式（agile-workflow）

1. 可用 `openspec-propose` 一次生成 proposal、specs、design、tasks；或先 `openspec new change "$REQ_ID" --schema agile-workflow` 再逐项生成。
2. 不确定的需求先问清楚，不要猜。
3. 实现阶段同样使用 TDD，并随时更新 tasks.md。

## 4. 实现与验证

- 先写测试并确认失败，再写实现，再运行测试。
- 本仓库验证命令：`mvn test`（Java 17）。
- 声明完成前使用 `verification-before-completion`：实际运行命令并确认输出，禁止未验证就宣称完成。
- 把验证命令和结果写入 `process-log.md`。

## 5. 人工介入

用户说“人工介入 / 手动修正 / 你漏了 / 我帮你改了”时：立即停止修改代码，调用 `ai-intervention-review`；复盘完成并解锁前不得改动其他代码。

## 6. 归档

实现与验收完成后，提示用户运行 `/openspec-archive-change`。归档会移动 change、同步 specs 到全局规格目录、并把需求文档移到 `docs/reqmts/history/`。
