---
name: ai-intervention-review
description: 当用户指出 AI 漏改或手动修正了 AI 的输出时，暂停开发并强制复盘沉淀经验。触发词：人工介入、手动修正、你漏了、我帮你改了、我改好了。
---

# ai-intervention-review

## 触发

用户表达“人工介入 / 手动修正 / 你漏了 / 我帮你改了 / 我改好了”等意思时立即触发。

## 流程

1. **锁定**：停止所有代码修改；复盘完成并解锁前，不得改动其他代码文件。
2. **记录锁状态**：创建 `.aiwork/ai-intervention/.state/ai_intervention.json`，内容至少包含：
   `{"locked": true, "time": "<ISO8601>", "reason": "<用户原话>"}`
3. **写复盘文档**：创建 `.aiwork/ai-intervention/logs/YYYYMMDD-HHMMSS.md`，包含：
   - 用户原话与发生位置（文件/行号）
   - AI 原本做了什么
   - 用户改成了什么（diff 或关键差异）
   - 根因：需求理解、规则缺失、探索不足、验证缺失等
   - 改进项：应补充到哪条规则、技能或 `AGENTS.md`
4. **确认**：向用户展示复盘摘要，询问是否属于“典型场景”。
5. **同步**：用户确认“典型场景: yes”时，若同级存在 `../ai-coding-framework/`，把复盘文档复制过去。
6. **解锁**：把 `.state/ai_intervention.json` 改为 `{"locked": false, ...}`，之后才可继续编码。
7. **留痕**：把本次介入追加到 `$AIWORK_DIR/logs/$REQ_ID/process-log.md`。
