## 1. Backend Foundation

- [x] 1.1 Scaffold backend Maven project (Java 17, Spring Boot 3, MyBatis, MySQL) and common API types (`Result`, `PageView`, exceptions, enums, `Clock` config)
- [x] 1.2 Create MySQL `schema.sql` and `data.sql` seed data (dishes from `data/data.md`, demo accounts, today's daily menu/stock, sample preferences) and idempotent `DataInitializer`
- [x] 1.3 Copy seed dish images from `data/product_images/` into backend static resources

## 2. Backend Business Modules

- [x] 2.1 Implement authentication: register/login/me/logout, BCrypt password hashing, session tokens, role-based interceptor (ADMIN for `/api/admin/**`)
- [x] 2.2 Implement menu module: daily menu, dish detail, category multi-select filter, keyword search, in-process TTL cache with eviction, sold-out state
- [x] 2.3 Implement dietary preferences and recommendations: allergen/cuisine/spice/flavor/budget settings, local scoring with English recommendation reasons
- [x] 2.4 Implement order module: checkout info, cutoff auto-switch policy, idempotent order creation, active-order uniqueness, 5-portion limit, server-side pricing, atomic stock deduction, cancel with stock restore
- [x] 2.5 Implement Console admin APIs: dish CRUD/on-shelf/image upload, daily menu scheduling with stock, order list/status updates, dashboard statistics
- [x] 2.6 Write backend unit tests (JUnit 5 + Mockito) covering cutoff boundaries, order validation/idempotency/stock/cancel, auth validation, menu filtering/cache, recommendation, admin transitions and run `mvn test`

## 3. Frontend Employee Experience

- [x] 3.1 Scaffold Next.js app with TypeScript, API client with Bearer token and `/api` rewrite, auth context, login/register pages and role redirect
- [x] 3.2 Implement menu page (cards, search max 50, category multi-select, `Recommended for Me` toggle/highlight, sold-out, 5-portion limit), dish detail modal with options and live price, and settings page
- [x] 3.3 Implement cart context (localStorage, config-distinct lines, allergen confirm modal, 5-portion limit), cart page, checkout page (date/meal/address, budget warning, `View Existing Order`, idempotency key), order success/list/detail/cancel pages

## 4. Frontend Console Admin

- [x] 4.1 Implement Console layout/nav with role guard and dashboard page
- [x] 4.2 Implement Console dish management page (table, search, category filter, create/edit, allergens/options, image upload, on-shelf toggle)
- [x] 4.3 Implement Console daily menu page (date default tomorrow, dish selection + supply quantity) and order management page (filters, status updates)

## 5. Verification and Documentation

- [x] 5.1 Write root `README.md` with complete JDK 17 + Spring Boot + MySQL (+ frontend) local startup steps and demo accounts
- [x] 5.2 Run `cd backend && mvn test` and `cd frontend && npm run build`; fix all failures
- [x] 5.3 Run end-to-end smoke verification with real MySQL and local servers (login, menu, cart, order idempotency/cutoff, admin Console), record results in `.aiwork/logs/1/process-log.md`
