# Process Log - REQ_ID: 2

## 2026-12-19 20:32 - start-dev initialization
- AIWORK_DIR = D:\code\demo\.aiwork
- REQ_ID = 2
- DEV_MODE = 澄清模式
- REPO_DIR = D:\code\demo
- KNOWLEDGE_DIR = (empty)
- FEATURES = (empty; requirement file has no `####` headings under 业务需求, only `###`)
- REQ_DIR = D:\code\demo\.aiwork\openspec\changes\2\ (not created)
- REQ_LOG_DIR = D:\code\demo\.aiwork\logs\2
- Requirement file read: D:\code\demo\.aiwork\docs\reqmts\current\demo.md
- Knowledge base step skipped (KNOWLEDGE_DIR and FEATURES empty)
- Rules read: architecture-rule.md, finance-security-rule.md, STARTER.md
- Note: requirement file contains an LLM API key; must not be echoed into user-facing content or logs beyond requirement reference.

## 2026-12-19 - dev-mode clarify-workflow start
- Mode: 澄清模式 (clarify-workflow); openspec 1.16.0 available.
- Ran `openspec new change "2" --schema clarify-workflow` in D:\code\demo\.aiwork; created changes/2.
- Explored existing repo (change 1 archived, full base app implemented): backend Spring Boot/MyBatis/MySQL, frontend Next.js.
- Gap analysis vs demo.md:
  - Stock: atomic conditional deductStock exists; cancel restores; low-stock UI hint and SSE realtime updates missing; insufficient-stock error only reports first dish and no structured list; menu cache 60s TTL.
  - AI: existing RecommendationService is local scoring only, no LLM, no streaming, no 7-day history/allergen exclusion, no AI assistant entry.
  - Dashboard: existing dashboard is all-time totals + Top 5 table only; missing today overview, Top10 bar chart, meal-period split, 7-day trend, low-stock list, refresh; label uses Total Orders instead of Today.
- Drafted proposal.md for change 2.

## 2026-12-19 - brainstorming & design
- Invoked brainstorming skill; recon on Result/GlobalExceptionHandler/DishModal/cart/DataInitializer.
- Asked user about LLM endpoint; user chose "OpenAI-compatible via env (Recommended)".
- Design decisions: SSE realtime stock with fetch streaming + bearer; in-tx ordered FOR UPDATE + shortage aggregation; conditional cancel updates; OpenAI-compatible streaming LLM with env config (LLM_BASE_URL default https://api.deepseek.com/v1, LLM_MODEL default deepseek-chat, LLM_API_KEY required) + NDJSON streaming cards + server-side candidate filtering; dashboard definitions using created_at date, pending=Pending+Confirmed, top10 non-cancelled, meal distribution today non-cancelled, 7-day filled trend, low stock <=3 incl 0; native SVG charts + manual/auto refresh.
- Wrote changes/2/design.md; synced clarifications into changes/2/proposal.md.

## 2026-12-19 - specs
- Created delta specs:
  - changes/2/specs/realtime-stock/spec.md (ADDED)
  - changes/2/specs/ai-recommendation/spec.md (ADDED)
  - changes/2/specs/admin-console/spec.md (MODIFIED Business dashboard)

## 2026-12-19 - implementation plan and tasks
- Created `changes/2/implementation-plan.md` with zero-context tasks, exact file paths, signatures, TDD steps, and verification commands (Maven JAVA_HOME=/d/jdk17 note; no git commit steps).
- Created `changes/2/tasks.md` with 6 task groups / 14 checkbox items.
- Knowledge-base step skipped (KNOWLEDGE_DIR/FEATURES empty).

## 2026-12-19 - backend implementation (Tasks 1-3)
- Stock low-stock rules: added `StockRules` (threshold 3, low stock 1..3, sold out <=0), `MenuItemDTO.lowStock`, `MenuService` flags and snapshot.
- Realtime SSE: added `StockEventPublisher` (per-date emitter sets, initial snapshot, 15s heartbeat, cleanup, after-commit publish), `StockController` (`GET /api/menu/stock/stream`), snapshot DTOs, timeout config.
- Order concurrency/shortage: `OrderService.createOrder` aggregates per-dish demand, ordered `FOR UPDATE` daily menu locks, collects all shortages into `InsufficientStockException` (HTTP 400 `INSUFFICIENT_STOCK` with `data.items`), deducts only if all sufficient; conditional `cancelIfPending` / `updateStatusIfCurrent` prevent duplicate restores; after-commit cache eviction + stock broadcast on order/admin cancel/status/menu changes.
- Tests added/updated: `MenuServiceTest`, `StockEventPublisherTest`, `OrderServiceTest`, `AdminServiceTest`.

## 2026-12-19 - backend implementation (Tasks 2 & 3 dashboard, AI)
- Dashboard: restructured `DashboardDTO` + DTOs; added mapper queries for today overview, Top 10 (quantity DESC, revenue DESC, name ASC), meal distribution, 7-day daily stats, recent ordered dishes, low-stock rows; `AdminService.dashboard` computes Shanghai-day windows, pending=Pending+Confirmed, cancelled-excluded revenue, zero-filled 7-day trend, low-stock list.
- AI module: added `LlmRepo`/`LlmRepoImpl` (JDK HttpClient OpenAI-compatible streaming, env config, English errors, key never logged/returned), `LlmStreamParser`, `NdjsonLineBuffer`, `AiRecommendationService` (server-side candidate filtering: on-shelf, remaining>0, no flagged allergen overlap, not ordered in last 7 days non-cancelled; NDJSON streaming parse, whitelist validation, dedupe, `recommendation`/`done`/`error` SSE events), `AiRecommendationController` (`POST /api/menu/ai/recommendations`).
- Tests added: `AiRecommendationServiceTest`, `LlmStreamParserTest`, `NdjsonLineBufferTest`, `LlmRepoImplTest`.

## 2026-12-19 - frontend implementation (Tasks 4-5)
- `lib/api.ts`: `ApiError.data` propagated from result envelope.
- `lib/types.ts`: `MenuItem.lowStock`, new Dashboard shape, stock snapshot/shortage, AI recommendation types.
- `lib/sse.ts`: fetch + ReadableStream SSE parser (Bearer token, multi-frame/buffered, CRLF-safe, error envelope -> ApiError).
- Menu: `AiAssistant` panel (English input 1..500, quick prompts, streaming cards, direct add-to-cart or required-option modal via `DishModal`); menu page low-stock/sold-out badges and live stock subscription to `/api/menu/stock/stream?date=` with 3s reconnect; `DishModal` low-stock badge/banner.
- Checkout: displays all `INSUFFICIENT_STOCK` shortage items from `ApiError.data.items` with Back to Cart adjustment link.
- Console: native SVG `TopDishesBarChart` and `TrendLineChart`; rebuilt dashboard with today overview cards, Top 10 bar chart, Lunch/Dinner distribution, 7-day trend, low-stock warnings, manual Refresh, 15s auto-refresh toggle, last-updated time.
- `globals.css`: styles for low-stock flags, AI panel/cards, dashboard charts/meal distribution.

## 2026-12-19 - configuration and README (Task 6.1)
- `application.yml`: `webox.stock-stream-timeout-seconds` and `webox.ai.*` env-backed settings (`LLM_BASE_URL`, `LLM_MODEL`, `LLM_API_KEY`, `LLM_TIMEOUT_SECONDS`).
- `README.md`: added env variable table, LLM setup examples (key only via env, never committed/logged), realtime stock, AI assistant, dashboard behavior notes.

## 2026-12-19 - verification (Task 6.2)
- Backend full test suite: `cd /d/code/demo && JAVA_HOME=/d/jdk17 /d/maven/apache-maven-3.9.9/bin/mvn -q -f backend/pom.xml test` -> PASS (only JVM CDS warning output).
- Frontend build: `cd /d/code/demo/frontend && npm run build` -> PASS (all routes compiled/type-checked).
- Sanity greps: no `Double`/`Float` in backend main Java; no hardcoded `sk-`/Bearer secrets in backend/src or frontend/src; all spec scenario headings use `#### Scenario:`; all tasks.md items checked `- [x] X.Y`.
- Runtime smoke with packaged backend (`java -jar backend/target/webox-backend-1.0.0.jar`, `LLM_API_KEY=`):
  - unauth `/api/menu/stock/stream` -> HTTP 401.
  - demo admin/employee login -> tokens issued; `/api/menu` -> 9 items with `lowStock` field.
  - `/api/admin/dashboard` initially returned HTTP 500; root cause was `&lt;=` in `DailyMenuMapper.listLowStockRows` annotation (non-`<script>` annotation passed literally to MySQL). Fixed to `<=`; reran backend tests (PASS) and smoke: dashboard HTTP 200 with today overview 0/0.00, 7 trend dates 2026-12-13..2026-12-19, empty Top/meal/low-stock data.
  - stock SSE initial `event:stock` with snapshot; AI POST with empty key -> `event:error` `AI_NOT_CONFIGURED` English message; blank query -> HTTP 400.
- Runtime smoke with built frontend (`next start -p 3005` + backend): `/menu` and `/console` -> HTTP 200; proxied login, `/api/menu`, stock SSE stream, and AI error SSE event all worked through Next rewrites.
- Live LLM recommendation success path not runtime-tested in this environment because no API key was supplied; verified via unit test with local mock OpenAI-compatible streaming server. Visual browser interaction not automated (no browser tool available); page rendering and API/SSE proxy behavior were smoke-tested via HTTP.
- All temporary smoke logs/processes cleaned up; no git commit/push performed.
- Next: prompt user to archive change 2 via `/openspec-archive-change`.

## 2026-12-19 - archive change 2
- Ran `/openspec-archive-change` for change 2 (schema clarify-workflow; 14/14 tasks complete, all artifacts done).
- User chose "Sync now (Recommended)"; synced delta specs to main specs:
  - `admin-console`: replaced `Business dashboard` requirement with updated dashboard requirement (6 scenarios); rest preserved.
  - `ai-recommendation`: created new main spec (5 requirements, 15 scenarios).
  - `realtime-stock`: created new main spec (5 requirements, 14 scenarios).
- `openspec validate --specs` -> 8 passed, 0 failed (warnings only: TBD Purpose placeholders on new specs and pre-existing specs; long requirement text on admin-console[4], ai-recommendation[1]).
- Archived change directory: `.aiwork/openspec/changes/2` -> `.aiwork/openspec/changes/archive/2026-12-19-2`.
- No active changes remain; no git commit/push performed.
