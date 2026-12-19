# AGENTS.md

This file provides guidance to the AI agent when working with code in this repository.

## Project

Greenfield implementation of the **WeBox** employee meal ordering platform (employees + admin Console). The active requirement lives in `.aiwork/docs/reqmts/current/demo.md`; dish seed data is in `data/data.md` with images in `data/product_images/`.

## Mandatory constraints

- **All user-facing content must be in English**: UI copy, nav/titles, dish data (names, descriptions, categories, allergens, spice levels, options), form labels/placeholders, toasts/errors, AI recommendation reasons, dashboard text.
- Tech stack is fixed: **Java 17 + Spring Boot + Maven + MyBatis**, **React/Next.js** frontend, **standalone MySQL process** (no H2, SQLite, HSQLDB, Derby, or embedded MySQL). Redis is optional; if used, document startup in README.
- Money: use `BigDecimal` only; never `Double`/`Float`; divisions must use `RoundingMode.HALF_UP`. Display prices in `¥` to the cent (e.g. `¥22.50`).
- Logs must never contain unmasked card numbers, ID numbers, CVV, or payment passwords.
- Only modify this application's code; do not read/modify/delete files outside `D:\code\demo`.
- README must contain full local startup steps for JDK + Spring Boot app + MySQL (and Redis if introduced).

## `.aiwork` workflow

- Entry: `/start-dev` reads `.aiwork/docs/reqmts/current/`, sets `AIWORK_DIR`, `REQ_ID`, `DEV_MODE`, `REPO_DIR`, `KNOWLEDGE_DIR`, `FEATURES`, creates `.aiwork/logs/$REQ_ID/process-log.md` (append all actions/decisions), then invokes `/dev-mode`.
- Requirement work products go in `.aiwork/openspec/changes/$REQ_ID/` (`proposal.md`, `specs/`, `design.md`, `implementation-plan.md`, `tasks.md` per active schema in `.aiwork/openspec/config.yaml`).
- Run OpenSpec commands with CWD set to `.aiwork/` (`cd "$AIWORK_DIR"`).
- Global rules in `.aiwork/rules/` apply to all work: `architecture-rule.md` (Alibaba Java guidelines; layering `controller/rpc/mq/job -> service -> repo -> dao`, `Result`/`PageView` wrappers, no `select *`, DTO/BO/DO/Entity naming) and `finance-security-rule.md`. On conflict: this repo's rules override Alibaba manual; existing project code overrides both.
- **Path gotcha**: `.qoder/skills/*/SKILL.md` are stubs that reference `D:\code\compare\.aiwork\...`, which does not exist. Read the actual skill bodies from `.aiwork/skills/<name>/SKILL.md` in this repo.
- Spec scenarios MUST use exactly 4 `#` (`#### Scenario:`); tasks MUST be `- [ ] X.Y` checkboxes. When specs use `$KNOWLEDGE_DIR`/`$FEATURES` and either is empty, skip the knowledge-base step.
