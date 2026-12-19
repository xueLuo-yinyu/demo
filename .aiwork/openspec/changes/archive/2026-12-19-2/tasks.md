## 1. Stock Model and Realtime Stock Backend

- [x] 1.1 Add `StockRules` low-stock threshold helper and add `lowStock` to `MenuItemDTO` and `MenuService` (tests first in `MenuServiceTest`)
- [x] 1.2 Implement stock snapshot DTOs, `MenuService.getStockSnapshot`, `StockEventPublisher` SSE subscribe/publish with heartbeat and cleanup, and `StockController` stream endpoint (tests first in `StockEventPublisherTest`)
- [x] 1.3 Aggregate per-dish stock demand in `OrderService`, return all shortages via `InsufficientStockException`/`GlobalExceptionHandler`, add conditional cancel/status SQL, and push stock snapshots after commit from order and admin flows (tests first in `OrderServiceTest`/`AdminServiceTest`)

## 2. Dashboard Backend

- [x] 2.1 Restructure `DashboardDTO` with today overview, Top 10, meal distribution, 7-day trend, and low-stock list DTOs; add mapper queries in `OrderMapper`/`DailyMenuMapper` and repo wrappers
- [x] 2.2 Implement real-order dashboard aggregation in `AdminService.dashboard` with Shanghai timezone day windows, zero-filled trend, pending = Pending + Confirmed, formatted money, and low-stock list (tests first in `AdminServiceTest`)

## 3. AI Recommendation Backend

- [x] 3.1 Implement `LlmRepo`/`LlmRepoImpl` OpenAI-compatible streaming HTTP client with env configuration, `LlmStreamParser`, `NdjsonLineBuffer`, and add `listRecentOrderedDishIds` query (tests first)
- [x] 3.2 Implement `AiRecommendationService` candidate filtering (on-shelf, remaining > 0, allergens, recent 7 days non-cancelled), prompt construction, streaming NDJSON recommendation validation, error events, and `AiRecommendationController` POST SSE endpoint (tests first)

## 4. Frontend Realtime Stock and AI Assistant

- [x] 4.1 Extend `types.ts`, `api.ts` error `data`, and add `sse.ts` fetch-streaming SSE helper with Bearer token
- [x] 4.2 Add low-stock indicators to menu cards and `DishModal`, subscribe Menu page to `/api/menu/stock/stream` with reconnect and live stock updates
- [x] 4.3 Add `AiAssistant` panel with English prompt input, quick prompts, streaming recommendation cards, direct add-to-cart / required-option modal handling; display insufficient-stock details and back-to-cart guidance on checkout page

## 5. Frontend Console Dashboard

- [x] 5.1 Implement `TopDishesBarChart` and `TrendLineChart` native SVG components
- [x] 5.2 Rebuild Console dashboard page with today overview cards, Top 10 bar chart, meal distribution, 7-day trend, low-stock warning list, Refresh button, 15s auto-refresh, and English copy

## 6. Configuration, Documentation, and Verification

- [x] 6.1 Add `webox.ai.*` and stock stream timeout configuration to `application.yml`; update `README.md` with LLM env setup, realtime stock, AI assistant, and dashboard notes
- [x] 6.2 Run backend tests (`JAVA_HOME=/d/jdk17 mvn -f backend/pom.xml test`) and frontend build (`cd frontend && npm run build`), fix failures, and record results in `.aiwork/logs/2/process-log.md`
