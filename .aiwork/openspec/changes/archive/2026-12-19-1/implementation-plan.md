# WeBox Employee Meal Ordering Platform Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the WeBox employee meal ordering platform (Java 17 Spring Boot + standalone MySQL backend, Next.js React frontend) matching the demo PRD.

**Architecture:** Single repository with `backend/` (Spring Boot 3, MyBatis, layered controller→service→repo→dao, process-local menu cache, opaque token auth) and `frontend/` (Next.js App Router + TypeScript, cart in localStorage, English UI). MySQL initialized via `schema.sql`/`data.sql` plus idempotent `DataInitializer`.

**Tech Stack:** Java 17, Spring Boot 3.x, MyBatis, Maven, MySQL 8, JUnit 5 + Mockito, Next.js (App Router), React, TypeScript.

**Spec:** `.aiwork/openspec/changes/1/design.md` (and capability specs in `.aiwork/openspec/changes/1/specs/`)

## Global Constraints

- All user-facing text (UI, dish data, errors, recommendations) MUST be English.
- Backend MUST use Java 17 + Spring Boot; persistence MUST use standalone MySQL (no H2/SQLite/embedded DB, including tests — unit tests use Mockito only).
- Money: Java `BigDecimal` only; division `RoundingMode.HALF_UP`; API JSON money fields are strings with 2 decimals; MySQL `DECIMAL(10,2)`.
- Only modify files under `D:\code\demo`. Do not touch files in `data/` (read-only source).
- Never log unmasked card numbers/ID numbers/CVV/payment passwords; never log passwords/tokens.
- Layering: `controller -> service -> repo -> dao`; no `select *` in SQL; REST responses wrapped in `Result<T>` (`code:10000, success:true, msg:"success", data`), pagination in `PageView<T>`.
- Frontend must compile (`npm run build`); backend must pass `mvn test` and start.
- English enums: Category `Chinese|Western|Japanese|Light Meal|Korean|Southeast Asian`, SpiceLevel `None|Mild|Medium|Hot`, Allergen `Peanuts|Dairy|Egg|Gluten|Soy|Fish|Shellfish`, OrderStatus `Pending|Confirmed|Completed|Cancelled`, MealPeriod `Lunch|Dinner`, Role `EMPLOYEE|ADMIN`, FlavorPreference `Light|Medium|Rich`.

## Review Focus

- Cutoff boundaries at exactly 10:00 and 15:00 and timezone (`Asia/Shanghai`).
- Double-submit concurrency: same `idempotencyKey` and concurrent stock deduction never create duplicate orders or negative stock.
- Server-side re-computation of item and order totals ignores any client-sent prices; tampered client prices have no effect.
- Required option groups are enforced on both add-to-cart UI and server order creation; unknown/invalid option ids rejected.
- Cancel only `Pending`; cancelling restores stock exactly once; `Confirmed`/`Completed`/`Cancelled` rejected.

---

### Task 1: Backend scaffold and common infrastructure

**Files:**
- Create: `backend/pom.xml`
- Create: `backend/src/main/java/com/webox/WeboxApplication.java`
- Create: `backend/src/main/java/com/webox/common/api/Result.java`, `PageView.java`
- Create: `backend/src/main/java/com/webox/common/exception/BusinessException.java`, `ErrorCode.java`, `GlobalExceptionHandler.java`
- Create: `backend/src/main/java/com/webox/common/enums/{Role,Category,SpiceLevel,Allergen,OrderStatus,MealPeriod,FlavorPreference}.java`
- Create: `backend/src/main/java/com/webox/config/{ClockConfig,WebConfig,AuthInterceptor}.java` (interceptor stub filled in Task 3)
- Create: `backend/src/main/resources/application.yml`
- Test: `backend/src/test/java/com/webox/common/ResultTest.java`

**Interfaces:**
- Produces: `Result.success(T)`, `Result.failed(String code, String msg)`, `Result.failed(String msg)`; `PageView<T>` with `total,page,size,pages,list`; enums with exact English values; `BusinessException(ErrorCode, String)`; `Clock` bean in `Asia/Shanghai`.
- `ErrorCode` includes `VALIDATION_ERROR`, `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `ORDER_QUANTITY_LIMIT`, `ORDER_ALREADY_EXISTS`, `INSUFFICIENT_STOCK`, `DISH_UNAVAILABLE`, `INVALID_ORDER_STATUS`.

- [ ] **Step 1: Write failing test** `ResultTest` asserting `Result.success("x").isSuccess()==true`, `getCode()==10000`, and `Result.failed("ERR","msg")` has `isSuccess()==false`, `getCode()=="ERR"`, `getMsg()=="msg"`.
- [ ] **Step 2: Run** `cd backend && mvn -q test -Dtest=ResultTest` — expect compile failure.
- [ ] **Step 3: Implement** `pom.xml` (Spring Boot 3.2.x parent, deps: web, mybatis-spring-boot-starter 3.0.x, mysql-connector-j, spring-security-crypto, validation, test; Java 17) and common classes. `GlobalExceptionHandler` maps `BusinessException`, `MethodArgumentNotValidException`/`ConstraintViolationException` to `Result.failed`, others to generic English message.
- [ ] **Step 4: Run** `cd backend && mvn -q test -Dtest=ResultTest` — expect PASS.
- [ ] **Step 5: Commit** `git add backend && git commit -m "feat(backend): scaffold Spring Boot app and common API types"`

---

### Task 2: Database schema, seed data, and MyBatis configuration

**Files:**
- Create: `backend/src/main/resources/schema.sql` (tables from design §9, `CREATE TABLE IF NOT EXISTS`)
- Create: `backend/src/main/resources/data.sql` (seed admin `admin@webox.local` / BCrypt of `Admin123`, employee `employee@webox.local` / `Employee123`, 9 dishes from `data/data.md` with allergens/options, today's daily menu stock 50 per dish, sample preferences/addresses)
- Create: `backend/src/main/java/com/webox/config/DataInitializer.java` (idempotent; ensures today's daily menu exists based on `LocalDate.now(Clock)` and refreshes seed if empty)
- Create: `backend/src/main/resources/mapper/` directory for future XML
- Modify: `backend/src/main/resources/application.yml` (datasource from `DB_HOST/DB_PORT/DB_NAME/DB_USERNAME/DB_PASSWORD`, `spring.sql.init.mode=always`, `continue-on-error=true` for idempotent seeds; `mybatis.mapper-locations`)
- Copy: `data/product_images/*.jpg` → `backend/src/main/resources/static/images/seed/` and map dish images to the closest seed filenames (9 dishes; use first 9 images).

**Interfaces:**
- Produces: MySQL schema matching design §9; seed credentials `admin@webox.local/Admin123`, `employee@webox.local/Employee123`; dish names/prices/categories/allergens/options exactly matching `data/data.md` (e.g. Kung Pao Chicken ¥22.00 Chinese Chicken Peanuts Medium; Caesar Salad ¥28.50 Light Meal None Dairy/Egg None with add-ons Grilled Chicken +6 / Bacon +5 / Avocado +4; Tomato Pasta with required Pasta Type Spaghetti/Fusilli/Penne and add-ons Bacon +5/Cheese +3; Chicken Quinoa Bowl required Base Quinoa/Brown Rice/Mixed Grains; Korean Bibimbap add-ons Cheese +3/Fried Egg +2/Beef Slices +8; Classic Beef Burger required Bun Plain/Whole Wheat and Sauce Ketchup/Mustard/Mayo/BBQ plus add-ons Cheese +3/Bacon +5/Fried Egg +2).

- [ ] **Step 1:** Write `schema.sql` and `data.sql`; run `mysql` apply manually later during integration verification.
- [ ] **Step 2:** Implement `DataInitializer` using `ApplicationRunner` that checks `dish_daily_menu` for today and inserts rows if absent, and checks dish count before seeding dishes.
- [ ] **Step 3: Verify** `cd backend && mvn -q compile` PASS.
- [ ] **Step 4: Commit** `git add backend && git commit -m "feat(backend): add MySQL schema and seed data"`

---

### Task 3: Authentication, sessions, and role guard

**Files:**
- Create: `backend/src/main/java/com/webox/auth/controller/AuthController.java`
- Create: `backend/src/main/java/com/webox/auth/service/AuthService.java`
- Create: `backend/src/main/java/com/webox/auth/repo/AuthRepo.java`
- Create: `backend/src/main/java/com/webox/auth/dao/{UserMapper,SessionMapper}.java` (+ XML if needed)
- Create: `backend/src/main/java/com/webox/auth/model/{UserDO,UserSessionDO,RegisterRequest,LoginRequest,LoginResponse,UserDTO}.java`
- Create: `backend/src/main/java/com/webox/config/CurrentUser.java` (request attribute holder) and `AuthInterceptor.java` (validate Bearer token, set userId/role; enforce `/api/admin/**` requires ADMIN; allow `/api/auth/register`, `/api/auth/login`, static resources)
- Modify: `backend/src/main/java/com/webox/config/WebConfig.java` (register interceptor)
- Test: `backend/src/test/java/com/webox/auth/AuthServiceTest.java`

**Interfaces:**
- Produces: `AuthService.register(RegisterRequest) -> UserDTO`, `login(LoginRequest) -> LoginResponse{token,user}`, `me(String token) -> UserDTO`, `logout(String token)`, `authenticate(String token) -> AuthUser{userId,role}`; validation: email regex, password length>=8 with letter+digit; duplicate email throws `BusinessException(VALIDATION_ERROR,...)`; BCrypt hashing via `BCryptPasswordEncoder`; token = 64-char random UUID-derived hex; session expires in 7 days.
- Controller endpoints per design §8.1 (`/api/auth/*`).

- [ ] **Step 1: Write failing tests** in `AuthServiceTest` (Mockito mocks for AuthRepo): `registerRejectsInvalidEmail`, `registerRejectsWeakPassword`, `registerRejectsDuplicateEmail`, `registerHashesPassword`, `loginRejectsWrongPassword`, `loginCreatesSessionToken`, `authenticateRejectsExpiredSession`, `adminGuardRejectsEmployee` (for interceptor logic helper).
- [ ] **Step 2: Run** `cd backend && mvn -q test -Dtest=AuthServiceTest` — expect FAIL.
- [ ] **Step 3: Implement** service, repo, mappers, controller, interceptor.
- [ ] **Step 4: Run** `cd backend && mvn -q test -Dtest=AuthServiceTest` — expect PASS.
- [ ] **Step 5: Commit** `git add backend && git commit -m "feat(backend): implement auth, sessions, and role guard"`

---

### Task 4: Menu, dish detail, preferences, and recommendations

**Files:**
- Create: `backend/src/main/java/com/webox/menu/{controller/MenuController,service/MenuService,repo/MenuRepo,dao/{DishMapper,DailyMenuMapper},model/{DishDO,DishDetailDTO,OptionGroupDTO,OptionDTO,DailyMenuDO,DailyMenuItemDTO,MenuResponse}}.java`
- Create: `backend/src/main/java/com/webox/menu/service/MenuCache.java` (ConcurrentHashMap with expiry + evict/evictAll)
- Create: `backend/src/main/java/com/webox/menu/service/RecommendationService.java`
- Create: `backend/src/main/java/com/webox/preference/{controller/PreferenceController,service/PreferenceService,repo/PreferenceRepo,dao/PreferenceMapper,model/{PreferenceDO,PreferenceRequest,PreferenceDTO}}.java`
- Test: `backend/src/test/java/com/webox/menu/MenuServiceTest.java`, `RecommendationServiceTest.java`, `backend/src/test/java/com/webox/preference/PreferenceServiceTest.java`

**Interfaces:**
- `MenuService.getDailyMenu(LocalDate date, Set<String> categories, String keyword, boolean recommended, Long userId) -> MenuResponse` (only on-shelf dishes with daily menu row, includes `soldOut` when remainingStock<=0, included options, and when recommended=true sorted by `RecommendationService` with English reason; search filters name/description case-insensitive; 4+ categories multi-select).
- `MenuService.getDishDetail(Long dishId) -> DishDetailDTO` (allergens, protein, spiceLevel, optionGroups with required flag and options priceDelta).
- `PreferenceService.get(Long userId) -> PreferenceDTO`, `save(Long userId, PreferenceRequest) -> PreferenceDTO`; `findMatchedAllergens(Long userId, Set<Allergen> dishAllergens) -> Set<Allergen>`.
- `RecommendationService.scoreAndReason(DishDO dish, Set<String> allergens, PreferenceDO pref) -> Recommendation{score, reason}`: reason English e.g. `Matches your Japanese preference and Mild spice level`; allergens flagged adds no filter, only preference matching; budget used heuristically.
- Menu cache key `menu:date:{date}:{all}` plus per-filter computed; evict on preference save? No, menu cache stores dish data; recommendation applied after cache.
- Money values in DTO as `String` formatted `toPlainString()` with scale 2.

- [ ] **Step 1: Write failing tests** covering: category multi-filter, keyword matching name/description, off-shelf hidden, sold-out flag, cache reuse + evict, price delta strings, recommendation ordering and English reason, preference save/get, allergen intersection.
- [ ] **Step 2: Run tests** — expect FAIL.
- [ ] **Step 3: Implement** controllers/services/repos/mappers per design §8.1 endpoints.
- [ ] **Step 4: Run tests** — expect PASS.
- [ ] **Step 5: Commit** `git add backend && git commit -m "feat(backend): add menu, preferences, and recommendations"`

---

### Task 5: Orders, checkout rules, idempotency, stock, and admin operations

**Files:**
- Create: `backend/src/main/java/com/webox/order/{controller/OrderController,service/OrderService,service/CutoffPolicy,repo/OrderRepo,dao/{OrderMapper,AddressMapper},model/{OrderDO,OrderItemDO,OrderItemRequest,CreateOrderRequest,OrderBO,OrderItemBO,CheckoutInfoDTO,OrderMapperXml?}}.java`
- Create: `backend/src/main/java/com/webox/order/model/ResolvedMeal.java` (`LocalDate date`, `MealPeriod mealPeriod`)
- Create: `backend/src/main/java/com/webox/admin/{controller/{AdminDishController,AdminMenuController,AdminOrderController,AdminDashboardController},service/AdminService,repo/AdminRepo,dao/AdminMapper,model/{DishSaveRequest,SetDailyMenuRequest,DashboardDTO}}.java`
- Create: `backend/src/main/resources/mapper/{OrderMapper.xml,AdminMapper.xml}` (explicit columns, atomic stock deduct)
- Test: `backend/src/test/java/com/webox/order/{CutoffPolicyTest,OrderServiceTest}.java`, `backend/src/test/java/com/webox/admin/AdminServiceTest.java`

**Interfaces:**
- `CutoffPolicy.resolve(LocalDate selectedDate, MealPeriod selectedMeal, LocalDateTime now) -> ResolvedMeal`:
  - If selectedMeal=Lunch and now < 10:00 → same date Lunch (also if selectedDate is future, keep date).
  - If cutoff passed for selected meal: if now < 15:00 → selected date Dinner; else → selectedDate+1 Lunch.
  - Dinner before 15:00 → same date Dinner; after 15:00 → date+1 Lunch.
  - Boundary: at exactly 10:00 lunch is closed; exactly 15:00 dinner closed.
- `OrderService.getCheckoutInfo(userId, date, meal) -> CheckoutInfoDTO{effectiveDate, effectiveMeal, existingOrderId/orderNo (active), addresses, budgetMin, budgetMax, now}`.
- `OrderService.createOrder(userId, CreateOrderRequest{idempotencyKey, deliveryDate, mealPeriod, address, items:[{dishId, optionIds, quantity}]}) -> OrderBO` per design pseudo-code: transaction, lock user row, idempotent lookup, cutoff resolve, active unique check, total quantity <= 5, validate dish on-shelf in daily menu, validate option ids belong to dish and required groups selected, server-side price = dish.price + sum(option.priceDelta), subtotal, total; atomic deduct stock; save order/items; insert address history if new; evict menu cache; handle duplicate key race by re-querying.
- `OrderService.listOrders(userId)`, `getOrder(userId, orderId)`, `cancelOrder(userId, orderId)` (only Pending → Cancelled, restore stock).
- Admin: `listDishes(keyword,category)`, `createDish`, `updateDish`, `setOnShelf(id,boolean)`, `uploadImage(MultipartFile)`, `setDailyMenu(date, items)`, `listOrders(status,date)`, `updateOrderStatus(id, status)` (valid transitions allowed: Pending→Confirmed/Cancelled, Confirmed→Completed/Cancelled; restore stock on cancel from Pending/Confirmed if stock was deducted), `dashboard() -> {totalOrders, totalRevenue, ordersByStatus, topDishes}`.
- All admin changes evict menu cache.

- [ ] **Step 1: Write failing tests** `CutoffPolicyTest` (boundaries 09:59/10:00/10:30/14:59/15:00/15:01), `OrderServiceTest` (quantity limit, required option validation, duplicate active order, idempotency returns existing, server-side total ignores client fields, cancel non-pending rejected, cancel restores stock, insufficient stock, concurrent duplicate key re-query), `AdminServiceTest` (status transitions, dashboard revenue excludes Cancelled, dish on-shelf toggle evicts cache).
- [ ] **Step 2: Run tests** — expect FAIL.
- [ ] **Step 3: Implement** all order + admin classes and mapper XML.
- [ ] **Step 4: Run** `cd backend && mvn test` — expect PASS.
- [ ] **Step 5: Commit** `git add backend && git commit -m "feat(backend): implement orders, checkout rules, and Console admin APIs"`

---

### Task 6: Frontend scaffold, auth pages, and API client

**Files:**
- Create: `frontend/package.json`, `next.config.mjs` (rewrite `/api/:path*` → `http://localhost:8080/api/:path*`, images unoptimized or allow localhost), `tsconfig.json`, `frontend/src/app/layout.tsx`, `globals.css`
- Create: `frontend/src/lib/api.ts` (fetch wrapper with Bearer token from localStorage, `Result` unwrap, English error handling), `auth.tsx` (AuthContext, login/register/logout, refresh restore via `/api/auth/me`), `types.ts`, `money.ts` (format cents as `¥xx.xx`, parse decimal string to integer cents)
- Create: `frontend/src/app/login/page.tsx`, `register/page.tsx`, `page.tsx` (redirect based on role: EMPLOYEE → `/menu`, ADMIN → `/console`)
- Create: `frontend/src/components/Nav.tsx` (employee nav), `ConsoleNav.tsx` (admin nav)

**Interfaces:**
- `api.get<T>(path)`, `api.post<T>(path, body)`, `api.put<T>`, `api.patch<T>`, `api.delete<T>`, `api.upload(path, file)` unwrap `Result`; on 401 clear token and redirect `/login`.
- `money.ts`: `formatPrice(cents: number): string` → `¥22.50`; `parsePriceToCents(s: string): number`; cart math in integer cents.
- Auth pages English labels; validation messages English; role-based redirect; token persists refresh.

- [ ] **Step 1:** Create scaffold files and `npm install` deps (`next`, `react`, `react-dom`, `typescript`, `@types/*`).
- [ ] **Step 2:** Implement API client, auth context, login/register pages and nav components.
- [ ] **Step 3: Verify** `cd frontend && npm run build` — expect PASS.
- [ ] **Step 4: Commit** `git add frontend && git commit -m "feat(frontend): scaffold Next.js app with auth"`

---

### Task 7: Frontend menu, dish detail, preferences, and recommendations

**Files:**
- Create: `frontend/src/app/menu/page.tsx` (employee home: category multi-select chips, search input max 50, `Recommended for Me` toggle, dish cards with image/name/price/category, sold-out state, add-to-cart; allergen confirm modal; 5-portion limit disabled state with reason)
- Create: `frontend/src/components/DishDetailModal.tsx` (description, protein, allergens, spice level, option groups required/optional, live price update in cents, quantity, Add to Cart)
- Create: `frontend/src/app/settings/page.tsx` (allergen checkboxes, cuisine preferences multi-select, spice/falvor preferences, budget min/max, save)
- Create: `frontend/src/lib/cart.tsx` (CartContext + localStorage per user; line key = dishId + sorted optionIds; add/increment/decrement/remove; total quantity & cents; max 5)
- Create: `frontend/src/app/page.tsx` redirect handling

**Interfaces:**
- Cart line: `{key, dishId, name, imageUrl, unitPriceCents, optionIds, optionNames, quantity}`; `cart.add(dish, options, qty)` refuses when total quantity > 5; `cart.totalCents`, `cart.totalQuantity`.
- All UI strings English; toast/modal messages English (e.g. `This dish contains an allergen you flagged: [Egg]. Add anyway?`).

- [ ] **Step 1:** Implement cart context and money helpers integration.
- [ ] **Step 2:** Implement menu page, detail modal, settings page.
- [ ] **Step 3: Verify** `cd frontend && npm run build` — expect PASS.
- [ ] **Step 4: Commit** `git add frontend && git commit -m "feat(frontend): add menu, dish detail, cart, and preferences"`

---

### Task 8: Frontend cart, checkout, and orders

**Files:**
- Create: `frontend/src/app/cart/page.tsx` (line items with options and subtotals, qty +/- with 5 limit, remove, total, Checkout button)
- Create: `frontend/src/app/checkout/page.tsx` (order summary, delivery date default today, meal period Lunch/Dinner, address select from history or new input max 200, budget warning when total > budgetMax not blocking, `Place Order` → `View Existing Order` when existing active; generates idempotencyKey per checkout session; disables submit while pending)
- Create: `frontend/src/app/orders/page.tsx` (order history with status labels English)
- Create: `frontend/src/app/orders/[id]/page.tsx` (items with options, subtotal, total, address, delivery, Cancel button only when Pending)
- Create: `frontend/src/app/order-success/page.tsx` (order number, delivery date, meal period, address)

**Interfaces:**
- Checkout calls `/api/orders/checkout-info?date=&meal=`; on existing order shows `View Existing Order` linking `/orders/{id}`; submits `/api/orders` with `idempotencyKey` (crypto.randomUUID generated per cart/checkout open, kept across retries); success navigates `/order-success?orderNo=...` and clears cart.
- Order detail cancel calls `/api/orders/{id}/cancel` and refreshes.

- [ ] **Step 1:** Implement cart page and checkout page with all rules.
- [ ] **Step 2:** Implement orders list, detail, success pages.
- [ ] **Step 3: Verify** `cd frontend && npm run build` — expect PASS.
- [ ] **Step 4: Commit** `git add frontend && git commit -m "feat(frontend): add cart, checkout, and order pages"`

---

### Task 9: Frontend Console admin module

**Files:**
- Create: `frontend/src/app/console/layout.tsx` (ConsoleNav, admin guard redirect non-admin)
- Create: `frontend/src/app/console/page.tsx` (dashboard: total orders, revenue, orders by status, top dishes)
- Create: `frontend/src/app/console/dishes/page.tsx` (table with search/category filter, create/edit form incl. name/description/price/category/protein/spice/allergens/image upload/options editing, on-shelf toggle)
- Create: `frontend/src/app/console/menu/page.tsx` (date picker default tomorrow, select on-shelf dishes with supply quantity, save; lists existing date menu)
- Create: `frontend/src/app/console/orders/page.tsx` (status/date filters, status update actions)

**Interfaces:**
- Uses `/api/admin/*` endpoints from Task 5; English UI labels; admin guard checks role from AuthContext.

- [ ] **Step 1:** Implement Console layout/dashboard/dishes/menu/orders pages.
- [ ] **Step 2: Verify** `cd frontend && npm run build` — expect PASS.
- [ ] **Step 3: Commit** `git add frontend && git commit -m "feat(frontend): add Console admin pages"`

---

### Task 10: README, integration verification, and end-to-end smoke test

**Files:**
- Create: `README.md` at repo root (English/Chinese acceptable, commands exact: MySQL setup `CREATE DATABASE webox`, env vars, `cd backend && mvn spring-boot:run`, `cd frontend && npm install && npm run dev`, demo accounts, stack architecture, seed data notes)
- Modify: any startup config needed.

**Steps:**
- [ ] **Step 1:** Write README with complete JDK 17 + Spring Boot + MySQL startup steps (and frontend).
- [ ] **Step 2:** Run `cd backend && mvn test` — expect all PASS.
- [ ] **Step 3:** Start MySQL (if available), create `webox` database, start backend, verify schema/seed applied and login works via curl; start frontend, verify pages build/serve; test key flows (login, menu, cart allergen modal, order create idempotency, cutoff switch, cancel, admin dish toggle/menu/dashboard).
- [ ] **Step 4:** Record validation commands/results in `.aiwork/logs/1/process-log.md`.
- [ ] **Step 5: Commit** `git add README.md && git commit -m "docs: add local setup and run instructions"`

---

## Self-Review

- **Spec coverage:** user-auth (Task 3, 6), daily-menu (Task 4, 7), shopping-cart (Task 4/5 server validation + Task 7/8), order-management (Task 5, 8), dietary-preferences (Task 4, 7), admin-console (Task 2, 5, 9), seed data (Task 2), README (Task 10).
- **Type consistency:** money as decimal strings in API with frontend integer cents; `Result<T>`/`PageView<T>`; enums exact values; `CutoffPolicy.resolve` used by `OrderService`.
- **Review Focus tests:** cutoff boundaries in `CutoffPolicyTest`; idempotency/stock/tamper/cancel in `OrderServiceTest`; required options in `OrderServiceTest` and detail modal; role guard in `AuthServiceTest`/interceptor. Since no DB integration tests run in unit suite (MySQL required), integration smoke is verified in Task 10 with real MySQL.
