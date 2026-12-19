# WeBox Stock Realtime, AI Assistant & Dashboard Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add real-time daily stock display/updates with concurrency-safe deduction and shortage details, an OpenAI-compatible streaming AI meal assistant with constrained dish-card recommendations, and a real-order Console dashboard (today overview, Top 10 bar chart, meal distribution, 7-day trend, low-stock list).

**Architecture:** Spring Boot backend follows existing `controller -> service -> repo -> dao` layering; new `com.webox.ai` module wraps LLM calls in `LlmRepo`; stock SSE is managed in-process by `StockEventPublisher` and triggered after transaction commit; dashboard aggregates existing `orders`/`order_items`/`dish_daily_menu` tables. Next.js frontend consumes SSE via `fetch` + `ReadableStream` (Bearer token supported), renders AI cards and SVG charts.

**Tech Stack:** Java 17, Spring Boot 3.2.5, Maven, MyBatis, standalone MySQL 8, JUnit 5 + Mockito; Next.js 14 (App Router), React 18, TypeScript; JDK `java.net.http.HttpClient` for LLM streaming; no new frontend dependencies.

**Spec:** `.aiwork/openspec/changes/2/design.md`, `.aiwork/openspec/changes/2/proposal.md`, `.aiwork/openspec/changes/2/specs/`

## Global Constraints

- All user-facing copy (UI, toasts/errors, AI reasons, dashboard labels, validation messages) MUST be English.
- Money MUST use `BigDecimal` only; never `Double`/`Float`; divisions use `RoundingMode.HALF_UP`; display with `¥` to the cent via existing `MoneyUtils`/`formatPrice`.
- Logs MUST NEVER contain `LLM_API_KEY`, Authorization tokens, or unmasked card/ID/CVV/payment password data.
- LLM config only via env: `LLM_BASE_URL` (default `https://api.deepseek.com/v1`), `LLM_MODEL` (default `deepseek-chat`), `LLM_API_KEY` (default empty). Never commit or hardcode the key.
- Only modify files inside `D:\code\demo`. Do not read/modify files outside it.
- MySQL is standalone; no embedded DB. Redis not required.
- Do not run `git commit`/`git push` unless the user explicitly asks.
- Verification commands in Git Bash on this machine: prefix Maven with `JAVA_HOME=/d/jdk17` (default `JAVA_HOME=D:\jdk` is invalid). Frontend: `cd frontend && npm run build`.
- Spec scenarios use `#### Scenario:`; tasks.md checkboxes use `- [ ] X.Y`.

## Review Focus

1. One order with the same dish in multiple lines (different options): stock demand MUST be aggregated per dish so partial deduction cannot happen.
2. LLM stream chunks split a JSON line across network reads: parser MUST buffer until newline and only emit complete valid recommendations.
3. LLM returns markdown fences, prose, or unknown dish IDs: backend MUST ignore them and still terminate with `done` (or `error` on upstream failure), never leak invalid dish data.
4. Dashboard with zero orders or days without orders: response MUST contain 0 counts/`0.00` revenue (no nulls/NaN), and Pending is `Pending + Confirmed`.
5. Concurrent/duplicate cancel (employee + admin): conditional status update MUST allow exactly one restore and one stock broadcast.
6. SSE client disconnect or auth failure: emitter MUST be removed on completion/timeout/error; unauthenticated requests MUST be rejected.

---

### Task 1: Low-stock marker in menu DTO and MenuService

**Files:**
- Create: `backend/src/main/java/com/webox/common/constant/StockRules.java`
- Modify: `backend/src/main/java/com/webox/menu/model/MenuItemDTO.java`
- Modify: `backend/src/main/java/com/webox/menu/service/MenuService.java`
- Test: `backend/src/test/java/com/webox/menu/MenuServiceTest.java`

**Interfaces:**
- Consumes: existing `MenuRepo.listDailyMenuRows`, `MenuService.loadMenuItems`.
- Produces: `StockRules.isLowStock(Integer remaining)` / `StockRules.isSoldOut(Integer remaining)` (threshold 3, low stock = 1..3); `MenuItemDTO` gains `boolean lowStock` before `optionGroups` (update all constructor callers); `MenuItemDTO.withRecommendation` preserves `lowStock`.

- [ ] **Step 1: Write failing tests** in `MenuServiceTest`:
  - `lowStockFlagSetForOneToThree`: row with remaining 3 -> `item.lowStock()==true`, `soldOut()==false`; remaining 1 -> true; remaining 4 -> false; remaining 0 -> `lowStock()==false`, `soldOut()==true`.
- [ ] **Step 2: Run** `JAVA_HOME=/d/jdk17 mvn -q -f backend/pom.xml -Dtest=MenuServiceTest test`; expect compile/test failure.
- [ ] **Step 3: Implement** `StockRules` (`public static final int LOW_STOCK_THRESHOLD = 3;` `isLowStock(Integer r)` returns `r != null && r > 0 && r <= 3`; `isSoldOut(Integer r)` returns `r == null || r <= 0`). Add `boolean lowStock` to `MenuItemDTO`, set in `MenuService.loadMenuItems` via `StockRules.isLowStock(row.getRemainingStock())` and `soldOut` via `StockRules.isSoldOut(...)`; update `withRecommendation` and any other constructors.
- [ ] **Step 4: Run test**; expect PASS.

### Task 2: Stock SSE backend (`StockEventPublisher` + `StockController`)

**Files:**
- Create: `backend/src/main/java/com/webox/menu/model/StockSnapshotItemDTO.java` (record `Long dishId, Integer remainingStock, boolean lowStock, boolean soldOut`)
- Create: `backend/src/main/java/com/webox/menu/model/StockSnapshotDTO.java` (record `LocalDate date, List<StockSnapshotItemDTO> items`)
- Create: `backend/src/main/java/com/webox/menu/service/StockEventPublisher.java`
- Create: `backend/src/main/java/com/webox/menu/controller/StockController.java`
- Modify: `backend/src/main/java/com/webox/menu/service/MenuService.java` (add `getStockSnapshot(LocalDate date)`)
- Modify: `backend/src/main/resources/application.yml` (`webox.stock-stream-timeout-seconds: ${STOCK_STREAM_TIMEOUT_SECONDS:1800}`)
- Test: `backend/src/test/java/com/webox/menu/StockEventPublisherTest.java`

**Interfaces:**
- Produces:
  - `MenuService.getStockSnapshot(LocalDate date): StockSnapshotDTO` — uses `menuRepo.listDailyMenuRows(date)` (already on-shelf only), maps to snapshot items with `StockRules`.
  - `StockEventPublisher(MenuService menuService)`; methods `SseEmitter subscribe(LocalDate date)`, `void publishSnapshot(LocalDate date)`; protected `SseEmitter newEmitter()` (overridable in tests).
  - `StockController` `GET /api/menu/stock/stream` with `@RequestParam(required=false) @DateTimeFormat(iso=DATE) LocalDate date` (default `LocalDate.now(clock)`), returns `SseEmitter`.
- Behavior: on subscribe send initial `stock` event with `menuService.getStockSnapshot(date)`; 15s heartbeat comment via `ScheduledExecutorService`; 30min emitter timeout from config; cleanup map entries on completion/timeout/error; `publishSnapshot(date)` sends latest snapshot to all emitters for that date and removes failed ones.

- [ ] **Step 1: Write failing test** `StockEventPublisherTest` with a capturing `SseEmitter` subclass returned from overridden `newEmitter()`:
  - `subscribeSendsInitialSnapshot`: stub `menuService.getStockSnapshot(today)` returns snapshot; call `subscribe(today)`; assert one event named `stock` with the snapshot.
  - `publishBroadcastsToAllSubscribers`: subscribe twice, clear captured, call `publishSnapshot(today)`; assert both captured a `stock` event.
  - `failedEmitterIsRemoved`: capturing emitter throws on next send; publish snapshot twice; assert subsequent publish does not attempt removed emitter (e.g., send count doesn't grow).
- [ ] **Step 2: Run** `JAVA_HOME=/d/jdk17 mvn -q -f backend/pom.xml -Dtest=StockEventPublisherTest test`; expect failure.
- [ ] **Step 3: Implement** the publisher/controller/DTOs/menu snapshot method as above. Use `ConcurrentHashMap<LocalDate, CopyOnWriteArraySet<SseEmitter>>`; register callbacks `onCompletion/onTimeout/onError` to remove; `@PreDestroy` shutdown heartbeat scheduler. `StockController` returns emitter with no extra business logic.
- [ ] **Step 4: Run test**; expect PASS. Also add an assertion to `AuthInterceptorTest` that unauthenticated `/api/menu/stock/stream` throws `UNAUTHORIZED` (or verify existing generic `/api/**` test covers it).

### Task 3: Order stock aggregation, insufficient-stock details, conditional cancel, after-commit notifications

**Files:**
- Create: `backend/src/main/java/com/webox/order/model/StockShortageDTO.java` (record `Long dishId, String dishName, int requestedQuantity, int remainingStock`)
- Create: `backend/src/main/java/com/webox/order/model/InsufficientStockDTO.java` (record `List<StockShortageDTO> items`)
- Create: `backend/src/main/java/com/webox/common/exception/InsufficientStockException.java` (extends `BusinessException`, errorCode `INSUFFICIENT_STOCK`, holds `List<StockShortageDTO> shortages`, message constructed in English listing all: `"Insufficient stock for: Name (requested X, only Y left), ..."`)
- Modify: `backend/src/main/java/com/webox/common/api/Result.java` (add `failed(String code, String msg, T data)`)
- Modify: `backend/src/main/java/com/webox/common/exception/GlobalExceptionHandler.java` (handle `InsufficientStockException` -> 400 `Result.failed("INSUFFICIENT_STOCK", msg, new InsufficientStockDTO(shortages))`)
- Modify: `backend/src/main/java/com/webox/common/exception/ErrorCode.java` (add `AI_NOT_CONFIGURED`, `AI_UPSTREAM_ERROR`)
- Modify: `backend/src/main/java/com/webox/menu/dao/DailyMenuMapper.java` + `MenuRepo.java` (add `List<DailyMenuRowDO> selectForUpdate(@Param("date") LocalDate date, @Param("dishIds") List<Long> dishIds)` with `<script>SELECT id, menu_date, dish_id, total_stock, remaining_stock FROM dish_daily_menu WHERE menu_date = #{date} AND dish_id IN (...) ORDER BY dish_id FOR UPDATE</script>`; repo wrapper `lockDailyMenuRows`; repo `listLowStockRows(LocalDate date, int threshold)`)
- Modify: `backend/src/main/java/com/webox/menu/dao/DailyMenuMapper.java` (add `@Select(... JOIN dishes ... WHERE m.menu_date=#{date} AND m.remaining_stock <= #{threshold} ORDER BY m.remaining_stock ASC, d.name ASC)`)
- Modify: `backend/src/main/java/com/webox/order/dao/OrderMapper.java` + `OrderRepo.java` (add `int cancelIfPending(@Param("id") Long id, @Param("userId") Long userId, @Param("updatedAt") LocalDateTime updatedAt)` updating `status='Cancelled' WHERE id=? AND user_id=? AND status='Pending'`; repo `boolean cancelIfPending(...)`; add `int updateStatusIfCurrent(@Param("id") Long id, @Param("currentStatus") String currentStatus, @Param("nextStatus") String nextStatus, @Param("updatedAt") LocalDateTime updatedAt)`; repo `boolean updateStatusIfCurrent(...)`)
- Modify: `backend/src/main/java/com/webox/order/service/OrderService.java`
- Modify: `backend/src/main/java/com/webox/admin/service/AdminService.java`
- Test: `backend/src/test/java/com/webox/order/OrderServiceTest.java`, `backend/src/test/java/com/webox/admin/AdminServiceTest.java`

**Interfaces:**
- `OrderService` constructor becomes `(OrderRepo, MenuRepo, PreferenceService, MenuCache, StockEventPublisher, CutoffPolicy, Clock, ObjectMapper)`.
- `AdminService` constructor becomes `(MenuRepo, OrderRepo, OrderService, MenuCache, StockEventPublisher, Clock, String uploadDir)`.
- `OrderService.createOrder`:
  1. Existing validations unchanged.
  2. Build `TreeMap<Long, Integer> demandByDish` summing quantities across all request items (supports same dish multiple option lines).
  3. `List<DailyMenuRowDO> locked = menuRepo.lockDailyMenuRows(resolved.date(), new ArrayList<>(demandByDish.keySet()))`; map by dishId.
  4. For each demand entry, if row missing or `remainingStock < qty` collect `StockShortageDTO(dishId, name, qty, remaining==null?0:remaining)` (use dish name from itemDOs/dish lookup; maintain `Map<Long,String> dishNames` from item DOs). If any -> throw `InsufficientStockException(shortages)` before any deduction/insert.
  5. Deduct once per dish with aggregated qty via `menuRepo.deductStock(...)`; if false throw `InsufficientStockException` for that dish.
  6. After insert order/items: `runAfterCommit(() -> { menuCache.evictAll(); stockEventPublisher.publishSnapshot(resolved.date()); })` where `runAfterCommit` uses `TransactionSynchronizationManager.registerSynchronization` when synchronization active, else runs immediately.
- `OrderService.cancelOrder`: replace `updateStatus` with `if (!orderRepo.cancelIfPending(orderId, userId, now)) throw new BusinessException(INVALID_ORDER_STATUS, "Only Pending orders can be cancelled")`; restore stock; after-commit evict + publish snapshot for `order.getDeliveryDate()`.
- `AdminService.updateOrderStatus`: use `orderRepo.updateStatusIfCurrent(id, current.getValue(), next.getValue(), now)`; if false throw `INVALID_ORDER_STATUS`; on cancel restore stock + after-commit evict + publish snapshot for delivery date.
- `AdminService.setDailyMenu`: after-commit evict + `publishSnapshot(request.date())`. `createDish/updateDish/setOnShelf`: after-commit evict + `publishSnapshot(LocalDate.now(clock))` (wrap non-transactional setOnShelf with immediate call after repo update).

- [ ] **Step 1: Update/add failing tests**:
  - `OrderServiceTest` constructor helper adds `mock(StockEventPublisher.class)`; update cancel test to stub `when(orderRepo.cancelIfPending(5L, 7L, any())).thenReturn(true)` and verify `restoreStock` + `stockEventPublisher.publishSnapshot(today)`.
  - `aggregatesSameDishAcrossOptionLines`: two lines dish 1 qty 2 + qty 1 with remaining 2 -> throws `InsufficientStockException` with one shortage `{dishId=1, requestedQuantity=3, remainingStock=2}`; verify `deductStock` never called, `insertOrder` never called.
  - `reportsAllInsufficientDishes`: dish 1 rem 1 requested 2, dish 2 rem 0 requested 1 -> exception has 2 shortages with English message containing both dish names; no deduct/insert.
  - `concurrentDeductFailureThrowsInsufficientStock`: locked rows sufficient but `deductStock` returns false -> exception `INSUFFICIENT_STOCK`, no order insert.
  - `cancelWhenConditionalUpdateLosesRace`: `cancelIfPending` returns false -> `INVALID_ORDER_STATUS`, `restoreStock` never called.
  - `AdminServiceTest`: constructor adds mocked publisher; update status change tests to stub `updateStatusIfCurrent(...)` true; `adminCancelRestoresStock` verifies restore + publish; `concurrentAdminCancelDoesNotRestoreTwice` stub false -> exception and no restore; setDailyMenu verifies `publishSnapshot(today)`.
- [ ] **Step 2: Run** `JAVA_HOME=/d/jdk17 mvn -q -f backend/pom.xml -Dtest=OrderServiceTest,AdminServiceTest test`; expect failure.
- [ ] **Step 3: Implement** all above changes. Keep existing per-item option/price validation intact; ensure same-dish aggregation uses mapped dish IDs and no duplicate deduct.
- [ ] **Step 4: Run tests**; expect PASS.

### Task 4: Order & dashboard models + mapper queries + AdminService.dashboard

**Files:**
- Create: `backend/src/main/java/com/webox/admin/model/TodayOverviewDTO.java` (record `long totalOrders, String totalRevenue, long completedOrders, long pendingOrders, long cancelledOrders`)
- Create: `backend/src/main/java/com/webox/admin/model/MealDistributionDTO.java` (record `long lunch, long dinner`)
- Create: `backend/src/main/java/com/webox/admin/model/TrendPointDTO.java` (record `String date, long orderCount, String revenue`)
- Create: `backend/src/main/java/com/webox/admin/model/LowStockDishDTO.java` (record `Long dishId, String name, int remainingStock, int totalStock, boolean soldOut`)
- Create: `backend/src/main/java/com/webox/order/model/MealPeriodCountDO.java` (class `String mealPeriod; Long count` with getters/setters)
- Create: `backend/src/main/java/com/webox/order/model/DailyStatDO.java` (class `LocalDate statDate; Long orderCount; BigDecimal revenue` getters/setters)
- Modify: `backend/src/main/java/com/webox/admin/model/DashboardDTO.java` -> record `String today, TodayOverviewDTO todayOverview, List<TopDishDTO> topDishes, MealDistributionDTO mealDistribution, List<TrendPointDTO> trend, List<LowStockDishDTO> lowStockDishes`
- Modify: `backend/src/main/java/com/webox/order/dao/OrderMapper.java` + `OrderRepo.java`:
  - `long countOrdersBetween(LocalDateTime start, LocalDateTime end)` (`SELECT COUNT(id) FROM orders WHERE created_at >= #{start} AND created_at < #{end}`)
  - `BigDecimal sumRevenueBetween(LocalDateTime start, LocalDateTime end)` (`SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE created_at >= #{start} AND created_at < #{end} AND status != 'Cancelled'`)
  - `List<StatusCountDO> countByStatusBetween(start, end)` (`SELECT status, COUNT(id) AS count FROM orders WHERE created_at >= #{start} AND created_at < #{end} GROUP BY status`)
  - `List<MealPeriodCountDO> countByMealPeriodBetween(start, end)` (same range AND status != 'Cancelled' GROUP BY meal_period)
  - `List<DailyStatDO> dailyStatsBetween(start, end)` (`SELECT DATE(created_at) AS stat_date, COUNT(id) AS order_count, COALESCE(SUM(total_amount),0) AS revenue FROM orders WHERE created_at >= #{start} AND created_at < #{end} AND status != 'Cancelled' GROUP BY DATE(created_at)`)
  - Change `topDishes()` SQL to `LIMIT 10` and `ORDER BY quantity DESC, revenue DESC, oi.dish_name ASC`
  - Repo wrapper methods for each, also `listLowStockRows(LocalDate date, int threshold)` via MenuRepo (Task 3).
- Modify: `backend/src/main/java/com/webox/admin/service/AdminService.java` (`dashboard()`)
- Test: `backend/src/test/java/com/webox/admin/AdminServiceTest.java`

**Interfaces:**
- `AdminService.dashboard(): DashboardDTO`:
  - `LocalDate today = LocalDate.now(clock)`; `LocalDateTime todayStart = today.atStartOfDay()`, `todayEnd = today.plusDays(1).atStartOfDay()`.
  - todayOverview: `totalOrders = orderRepo.countOrdersBetween(todayStart, todayEnd)`; `totalRevenue = MoneyUtils.format(orderRepo.sumRevenueBetween(todayStart, todayEnd))`; status map from `countByStatusBetween`; `pending = Pending + Confirmed`; `completed = Completed`; `cancelled = Cancelled`.
  - topDishes: map `orderRepo.topDishes()` -> `TopDishDTO(name, qty, MoneyUtils.format(revenue))`.
  - mealDistribution: map `countByMealPeriodBetween(todayStart, todayEnd)` into Lunch/Dinner counts defaulting 0.
  - trend: range `today.minusDays(6).atStartOfDay()` to `todayEnd`; group `dailyStatsBetween` by date; for each of 7 dates ascending produce `TrendPointDTO(date.toString(), count or 0, MoneyUtils.format(revenue or 0))`.
  - lowStockDishes: `menuRepo.listLowStockRows(today, StockRules.LOW_STOCK_THRESHOLD)` map to `LowStockDishDTO(dishId, dishName, remaining, totalStock default 0, remaining <= 0)`.
  - All zeros formatted `"0.00"` (`MoneyUtils.format(BigDecimal.ZERO)`).

- [ ] **Step 1: Replace/update failing tests** in `AdminServiceTest`:
  - `dashboardAssemblesTodayOverview`: stub countOrdersBetween=4, sumRevenueBetween=88.00, countByStatusBetween(Pending 1, Confirmed 1, Completed 1, Cancelled 1) -> overview totalOrders 4, revenue `"88.00"`, pending 2, completed 1, cancelled 1, today string.
  - `dashboardTrendFillsMissingDaysWithZero`: stub dailyStatsBetween returns only one date with 2 orders/44.00 -> trend size 7, first date `today-6`, missing days count 0 revenue `"0.00"`, present day matches.
  - `dashboardMealDistributionDefaultsZero`: empty list -> lunch 0 dinner 0.
  - `dashboardTopDishesLimitedAndFormatted` / `dashboardLowStockIncludesSoldOut`: stub low stock rows remaining 0 and 2 -> DTO soldOut true/false, ints.
  - `dashboardWithNoOrdersReturnsZeros`: no stubs (`COALESCE` stub returns zero when explicitly stubbed); ensure no nulls.
  - Update existing `dashboardAssemblesAllStatusesAndFormatsRevenue` or remove old assertions replaced by new DTO.
- [ ] **Step 2: Run** `JAVA_HOME=/d/jdk17 mvn -q -f backend/pom.xml -Dtest=AdminServiceTest test`; expect failure.
- [ ] **Step 3: Implement** models/SQL/repo/AdminService dashboard. Remove unused old repo methods only if no longer referenced (keep if tests still reference; prefer clean removal and update callers).
- [ ] **Step 4: Run test**; expect PASS.

### Task 5: LLM client (`LlmRepo`) and AI recommendation backend

**Files:**
- Create: `backend/src/main/java/com/webox/ai/model/AiRecommendationRequest.java` (record `String query`)
- Create: `backend/src/main/java/com/webox/ai/model/AiRecommendationDTO.java` (record `Long dishId, String name, String description, String price, String category, String protein, String spiceLevel, List<String> allergens, String imageUrl, Integer remainingStock, boolean lowStock, boolean soldOut, List<OptionGroupDTO> optionGroups, String reason`)
- Create: `backend/src/main/java/com/webox/ai/model/AiErrorEvent.java` (record `String code, String message`)
- Create: `backend/src/main/java/com/webox/ai/model/AiDoneEvent.java` (record `int count`)
- Create: `backend/src/main/java/com/webox/ai/model/LlmMessage.java` (record `String role, String content`)
- Create: `backend/src/main/java/com/webox/ai/repo/LlmRepo.java` (`void streamChat(List<LlmMessage> messages, java.util.function.Consumer<String> onDelta)`)
- Create: `backend/src/main/java/com/webox/ai/repo/LlmException.java`
- Create: `backend/src/main/java/com/webox/ai/repo/impl/LlmRepoImpl.java`
- Create: `backend/src/main/java/com/webox/ai/service/LlmStreamParser.java` (pure parser for OpenAI SSE lines -> delta content)
- Create: `backend/src/main/java/com/webox/ai/service/NdjsonLineBuffer.java` (buffer chunks, return complete lines)
- Create: `backend/src/main/java/com/webox/ai/service/AiRecommendationService.java`
- Create: `backend/src/main/java/com/webox/ai/controller/AiRecommendationController.java`
- Modify: `backend/src/main/java/com/webox/order/dao/OrderMapper.java` + `OrderRepo.java` (add `List<Long> listRecentOrderedDishIds(@Param("userId") Long userId, @Param("since") LocalDateTime since)` SQL `SELECT DISTINCT oi.dish_id FROM order_items oi JOIN orders o ON o.id = oi.order_id WHERE o.user_id = #{userId} AND o.status != 'Cancelled' AND o.created_at >= #{since}`; repo wrapper)
- Modify: `backend/src/main/java/com/webox/config/AppConfig.java` (add `@Bean(destroyMethod = "shutdown") ExecutorService aiExecutor()` cached daemon thread pool)
- Modify: `backend/src/main/resources/application.yml` (`webox.ai.base-url: ${LLM_BASE_URL:https://api.deepseek.com/v1}`, `webox.ai.model: ${LLM_MODEL:deepseek-chat}`, `webox.ai.api-key: ${LLM_API_KEY:}`, `webox.ai.timeout-seconds: ${LLM_TIMEOUT_SECONDS:60}`)
- Test: `backend/src/test/java/com/webox/ai/AiRecommendationServiceTest.java`, `LlmStreamParserTest.java`, `NdjsonLineBufferTest.java`, `LlmRepoImplTest.java`

**Interfaces:**
- `LlmRepoImpl(@Value("${webox.ai.base-url:https://api.deepseek.com/v1}") String baseUrl, @Value("${webox.ai.model:deepseek-chat}") String model, @Value("${webox.ai.api-key:}") String apiKey, @Value("${webox.ai.timeout-seconds:60}") long timeoutSeconds, ObjectMapper objectMapper)`:
  - if `apiKey` blank -> throw `LlmException("AI_NOT_CONFIGURED", "AI assistant is not configured...")` (or service checks blank first).
  - POST `baseUrl` (strip trailing `/`) + `/chat/completions`, headers `Authorization: Bearer <key>`, `Content-Type: application/json`, body `{model, messages:[{role,content}], stream:true, temperature:0.4}`; use JDK `HttpClient` with connect timeout 10s, `HttpResponse.BodyHandlers.ofInputStream()`; if status != 200 throw `LlmException(AI_UPSTREAM_ERROR, "AI service returned an error")` without logging key/headers; read UTF-8 lines, for each line starting `data:` ignore `[DONE]`, parse `choices[0].delta.content` via `LlmStreamParser`; call `onDelta`; catch IOException/InterruptedException -> restore interrupt, throw LlmException.
- `LlmStreamParser.extractContent(String upstreamDataPayload, ObjectMapper mapper): String` returns delta content or `""`; returns `null` for `[DONE]`/blank/invalid JSON safely (do not throw).
- `NdjsonLineBuffer.feed(String chunk): List<String>` returns completed lines (trimmed, non-empty); `flush(): String` remaining buffer.
- `AiRecommendationService` constructor: `(MenuService menuService, PreferenceService preferenceService, OrderRepo orderRepo, LlmRepo llmRepo, ObjectMapper objectMapper, Clock clock, ExecutorService aiExecutor, @Value("${webox.ai.api-key:}") String apiKey)`.
  - public `List<MenuItemDTO> filterCandidates(List<MenuItemDTO> items, PreferenceDTO pref, Set<Long> recentDishIds)`: keep `!item.soldOut() && item.remainingStock() != null && item.remainingStock() > 0`; exclude if any dish allergen equalsIgnoreCase any pref allergen; exclude if recentDishIds contains id.
  - public `String buildUserPrompt(String query, PreferenceDTO pref, List<MenuItemDTO> candidates)` and constant system prompt instructing English NDJSON only (`{"dishId": number, "reason": "..."}`, 1-4 lines, IDs only from candidates, reason <=25 words English, no markdown).
  - public `void streamRecommendations(Long userId, String query, BiConsumer<String, Object> sink)`: validate via controller before (or here throw `BusinessException(VALIDATION_ERROR, "Please enter a request...")` if blank, `"Request must be at most 500 characters"` if >500); load today's menu `menuService.getDailyMenu(LocalDate.now(clock), null, null, false, userId).items()`; pref `preferenceService.get(userId)`; recent `new HashSet<>(orderRepo.listRecentOrderedDishIds(userId, LocalDateTime.now(clock).minusDays(7)))`; candidates filter; if empty -> `sink.accept("error", new AiErrorEvent("NO_AVAILABLE_DISHES", "No available dishes match your preferences and recent orders today."))`; if apiKey blank -> error `AI_NOT_CONFIGURED`; call `llmRepo.streamChat(List.of(system, user), delta -> ...)`; feed NDJSON buffer; parse each line leniently (strip ```json/code fences/leading text; find JSON object with dishId + reason via ObjectMapper), if `dishId` in candidate map -> send `recommendation` with `AiRecommendationDTO` built from candidate + sanitized reason (nonblank, else `"Recommended for you"`, truncate 300 chars); count; after stream flush remaining line; send `done` with `AiDoneEvent(count)`; catch `LlmException e` -> send `error` with `AiErrorEvent(e.getCode(), e.getMessage())`; catch Exception -> log error without key, send `error` `AI_UPSTREAM_ERROR` `"AI assistant is temporarily unavailable. Please try again."`.
  - public `SseEmitter recommend(Long userId, String query)` used by controller: validate query synchronously (throw BusinessException -> JSON 400); create `SseEmitter(60_000L)`; submit `aiExecutor.execute(() -> { streamRecommendations(userId, query, (name,payload) -> { try { emitter.send(SseEmitter.event().name(name).data(payload)); } catch (Exception ignore) {} }); emitter.complete(); })`; on unexpected exception completeWithError. Note `data(payload)` with Object uses Jackson converter; ensure `MediaType.TEXT_EVENT_STREAM`; return emitter.
- `AiRecommendationController`: `POST /api/menu/ai/recommendations`, `@RequestBody AiRecommendationRequest`, gets userId from `CurrentUser.userId(request)` (HttpServletRequest), returns `aiRecommendationService.recommend(userId, request.query())`.
- Test notes: for service tests use mocked MenuService/PreferenceService/OrderRepo/LlmRepo, fixed clock; `streamRecommendations` with fake sink; fake `llmRepo.streamChat` invokes onDelta with chunks (including split JSON line across chunks; unknown dish id; markdown fence) and verify emitted events. Ensure filter tests cover sold out, allergen case-insensitive, recent, cancelled-sql contract via OrderRepo mock returning ids.
- `LlmRepoImplTest` uses JDK `com.sun.net.httpserver.HttpServer` on ephemeral port returning SSE lines; verify deltas; 401 -> `LlmException`; blank key throws without network.

### Task 6: Frontend types, API error data, SSE helper

**Files:**
- Modify: `frontend/src/lib/api.ts`
- Modify: `frontend/src/lib/types.ts`
- Create: `frontend/src/lib/sse.ts`
- Test: none (verified via `npm run build` and runtime)

**Interfaces:**
- `ApiError` adds `data: unknown`; constructor `(message, status, code, data)`; in `apiRequest`, on error set `data: body?.data ?? null`.
- `types.ts`:
  - `MenuItem` add `lowStock: boolean`.
  - `Dashboard` replace with `{ today: string; todayOverview: { totalOrders: number; totalRevenue: string; completedOrders: number; pendingOrders: number; cancelledOrders: number }; topDishes: { name: string; quantity: number; revenue: string }[]; mealDistribution: { lunch: number; dinner: number }; trend: { date: string; orderCount: number; revenue: string }[]; lowStockDishes: { dishId: number; name: string; remainingStock: number; totalStock: number; soldOut: boolean }[] }`.
  - `AiRecommendation extends MenuItem { dishId: number; reason: string }` (or explicit fields matching AI DTO; note DTO field is `dishId` not `id`; use explicit interface).
  - `StockSnapshotItem { dishId: number; remainingStock: number; lowStock: boolean; soldOut: boolean }`, `StockSnapshot { date: string; items: StockSnapshotItem[] }`.
  - `StockShortage { dishId: number; dishName: string; requestedQuantity: number; remainingStock: number }`, `InsufficientStockData { items: StockShortage[] }`.
- `sse.ts`: export `async function streamSse(path: string, options: { method?: string; body?: unknown; signal?: AbortSignal }, onEvent: (event: string, data: string) => void): Promise<void>`:
  - includes `Authorization: Bearer ${token}` if token, Content-Type application/json when body; fetch with cache no-store + signal.
  - if !response.ok or !response.body: parse JSON Result -> throw `ApiError(msg, status, code, data)`.
  - read chunks with `TextDecoder('utf-8')`, accumulate, split frames on `\n\n` (normalize `\r\n`), parse lines starting `event:`/`data:` (support multiple data lines joined by `\n`; ignore comment `:` lines), call `onEvent(event || 'message', data)`. Flush leftover at end if non-empty.

- [ ] **Step 1: Implement** the above (types + api + sse.ts).
- [ ] **Step 2: Verify types compile later with Task 9** `npm run build`.

### Task 7: Frontend menu page low-stock UI, realtime stock subscription, AI assistant

**Files:**
- Create: `frontend/src/components/AiAssistant.tsx`
- Modify: `frontend/src/app/menu/page.tsx`
- Modify: `frontend/src/components/DishModal.tsx`
- Modify: `frontend/src/app/checkout/page.tsx`
- Modify: `frontend/src/app/globals.css` (add `.badge-orange` if missing, `.low-stock`, `.ai-panel`, `.ai-prompt-row`, `.ai-cards`, `.ai-card`, etc.)
- Modify: `frontend/src/lib/constants.ts` maybe add `LOW_STOCK_THRESHOLD = 3`

**Interfaces / behavior:**
- Menu page:
  - After loading menu, open `streamSse('/api/menu/stock/stream?date=' + todayString(), { signal }, (event, data) => { if event==='stock' parse StockSnapshot -> setItems(prev => prev.map(it => snapshotMap.get(it.id) ? {...it, remainingStock, soldOut, lowStock} : it)); })`; on stream end/error (not aborted) retry after 3s; cleanup abort + clear timer on unmount.
  - Card rendering: if `item.soldOut` -> red `Sold out`; else if `item.lowStock` -> orange badge `Low stock · {item.remainingStock} left`; else `{item.remainingStock} portion(s) left`.
  - AI assistant: render `<AiAssistant onOpenDish={(id) => setSelectedDishId(id)} onToast={showToast} />` (maybe above menu grid). AiAssistant:
    - state `query`, `results: AiRecommendation[]`, `streaming`, `error`.
    - example chips buttons set query: `I want something light today`, `A high-protein low-fat lunch`, `Nothing I ate yesterday`.
    - submit validates trimmed 1..500; `setError('')`, `setResults([])`, `setStreaming(true)`; AbortController ref; call `streamSse('/api/menu/ai/recommendations', { method:'POST', body:{query}, signal }, (event, data) => { parse JSON; if event==='recommendation' append if not duplicate dishId; if event==='error' setError(parsed.message); })`; catch ApiError -> setError(err.message); finally setStreaming(false).
    - render input + button `Get Recommendations` (disabled while streaming; button text `Finding dishes...`), error banner, result cards: image, name, price via formatPrice, category badge, reason, remaining stock/low-stock, `Add to Cart` button.
    - Add action: find if `item.optionGroups?.some(g => g.required)` -> `onOpenDish(item.dishId)` (opens existing DishModal); else call `addLine({dishId: item.dishId, name: item.name, imageUrl: item.imageUrl, basePriceCents: parseCents(item.price), options: [], quantity: 1})` from `useCart`; if `!res.ok` setError(res.message || 'Could not add to cart.'); else `onToast(`${item.name} added to cart`)`.
  - Parent `DishModal` for AI-open dish works because it fetches `/api/menu/dishes/{id}` (allergen check uses flaggedAllergens; AI candidates already exclude allergens, modal still harmless).
- DishModal: add low-stock warning banner/badge when `remaining > 0 && remaining <= 3`, e.g. `<span className="badge badge-orange">Low stock: {remaining} left</span>`; keep sold out behavior.
- Checkout page: catch `err`; if `err instanceof ApiError && err.code === 'INSUFFICIENT_STOCK' && err.data` parse `(err.data as InsufficientStockData).items`; store `shortages` state; render banner-danger with title `Some dishes are no longer available in the requested quantity:` and list `{dishName}: requested {requestedQuantity}, only {remainingStock} left`; add `Back to Cart` link/button (existing link present) and clear shortages on next submit; other errors use message.
- All copy English.

- [ ] **Step 1: Implement** components and page changes.
- [ ] **Step 2: Verify** later in Task 9 build.

### Task 8: Frontend Console dashboard charts and refresh

**Files:**
- Create: `frontend/src/components/TopDishesBarChart.tsx`
- Create: `frontend/src/components/TrendLineChart.tsx`
- Modify: `frontend/src/app/console/page.tsx`
- Modify: `frontend/src/app/globals.css` (chart styles)
- Modify: `frontend/src/lib/types.ts` (done in Task 6)

**Interfaces:**
- `TopDishesBarChart({ data }: { data: { name: string; quantity: number; revenue: string }[] })`: native SVG horizontal bar chart (or vertical) with bars scaled to max quantity, dish names, quantity labels, `role="img"` and `aria-label="Top 10 dishes by quantity sold"`; if empty show `No order data yet.`.
- `TrendLineChart({ data }: { data: { date: string; orderCount: number; revenue: string }[] })`: native SVG line chart with two polylines (orders + revenue scaled separately/dual axes), dots, date labels (MM-DD), legend `Orders` and `Revenue (¥)`, `aria-label="7-day orders and revenue trend"`; parse revenue with `parseCents`/display; handle all-zero safely (max denominator fallback 1).
- `console/page.tsx`: state `data`, `loading`, `error`, `refreshing`, `lastUpdated`; `load(silent = false)` fetch `/api/admin/dashboard`; initial `useEffect` load + `setInterval(() => void load(true), 15000)` + cleanup; header with `Refresh` button (calls load, disabled while refreshing) and `Last updated: HH:MM:SS`; sections:
  - Today's Overview cards: Today's Orders (`data.todayOverview.totalOrders`), Today's Revenue (`formatPrice`), Completed Orders, Pending Orders, Cancelled Orders.
  - Top 10 Dishes (Bar Chart) -> `TopDishesBarChart`.
  - Meal Period Distribution -> show Lunch count vs Dinner count with simple CSS bars (`Lunch`/`Dinner` labels, counts, width % of max).
  - 7-Day Trend -> `TrendLineChart`.
  - Low Stock Alerts -> table/list of `lossStockDishes` with dish name, remaining/total, badge `Sold out` if `soldOut` else `Low stock`; empty state `No low-stock dishes today.`.
  - All labels English.

- [ ] **Step 1: Implement** chart components and dashboard page.
- [ ] **Step 2: Verify** in Task 9 build.

### Task 9: Configuration, README, full verification, tasks.md update

**Files:**
- Modify: `backend/src/main/resources/application.yml` (add `webox.ai.*`, `webox.stock-stream-timeout-seconds`)
- Modify: `README.md` (document `LLM_BASE_URL`, `LLM_MODEL`, `LLM_API_KEY` env setup for local run without committing key; mention realtime stock SSE, AI assistant, dashboard features; keep existing MySQL/JDK startup steps complete; if Redis not used, already documented in-process cache)
- Update: `.aiwork/openspec/changes/2/tasks.md` checkboxes as tasks complete
- Append verification outputs to `.aiwork/logs/2/process-log.md`

**Steps:**
- [ ] **Step 1: Update `application.yml`** with env-driven `webox.ai.*` and stream timeout; ensure defaults match design (base-url `https://api.deepseek.com/v1`, model `deepseek-chat`, api-key empty). Do not put real key in yml.
- [ ] **Step 2: Update README** with LLM env vars example (`LLM_API_KEY=... LLM_MODEL=... LLM_BASE_URL=... JAVA_HOME=...`), note the AI assistant requires key, and describe stock realtime/AI/dashboard behavior.
- [ ] **Step 3: Backend tests**: run `JAVA_HOME=/d/jdk17 mvn -f backend/pom.xml test`; expect all tests PASS (including updated OrderServiceTest/AdminServiceTest/MenuServiceTest + new tests). If MySQL integration not needed for unit tests, do not require DB.
- [ ] **Step 4: Frontend build**: run `cd frontend && npm run build`; expect successful TypeScript check/build. If possible start backend/frontend and smoke-check pages (note any inability to run if MySQL unavailable in environment).
- [ ] **Step 5: Grep sanity**: ensure no `Double`/`Float` in new money code, no hardcoded API key in source/config, no non-English user-facing strings added, spec scenarios use `#### Scenario:`, tasks checkboxes updated.
- [ ] **Step 6: Log verification** command outputs to `.aiwork/logs/2/process-log.md`.

## Self-Review Notes

- Spec coverage: realtime-stock (Tasks 1, 2, 3, 7), ai-recommendation (Tasks 5, 6, 7), admin-console dashboard (Tasks 3, 4, 8), config/docs (Task 9), pre-existing behaviors preserved.
- Interfaces consistent across tasks: `MenuItemDTO.lowStock`, `StockSnapshotDTO/ItemDTO`, `StockEventPublisher.subscribe/publishSnapshot`, `InsufficientStockException.shortages`, `DashboardDTO` new fields, `AiRecommendationDTO` fields, `streamSse` signature.
- Review-focus failure modes each have tests in their owning task.
