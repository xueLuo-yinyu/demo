# WeBox 企业员工餐食订购平台 — 详细技术方案设计

## 一、需求或项目背景

| 序号 | 事项 | 描述 |
| ---- | ---- | ---- |
| 1 | 描述需求/项目背景 | WeBox 是公司内部约 200 名员工使用的餐食订购平台：员工提前浏览每日菜单、选配菜品、下单订餐；管理员通过 Console 管理菜品、每日菜单与库存、订单及经营数据。每日 9:30-10:00 为订餐高峰，菜品持续扩充（当前约 50 个）。 |
| 2 | PRD 地址 | `.aiwork/docs/reqmts/current/demo.md` |
| 3 | DMPT 地址 | 无 |

### 设计决策与方案选择

- **架构**：单仓库前后端分离。`backend/`（Java 17 + Spring Boot 3 + Maven + MyBatis + 独立 MySQL）+ `frontend/`（Next.js App Router + React + TypeScript）。因 PRD 强制 `前端 SPA → Spring Boot → 独立 MySQL`，不采用单体服务端渲染或内嵌数据库。
- **缓存**：PRD 允许 Redis 可选。采用进程内 TTL 缓存（`ConcurrentHashMap` + 过期时间），在菜品/每日菜单变更时主动失效；不引入 Redis 以降低本地启动门槛。
- **认证**：服务端生成随机 opaque token 存入 `user_sessions` 表，前端保存于 `localStorage` 并通过 `Authorization: Bearer <token>` 发送；支持页面刷新保持登录。密码使用 BCrypt 哈希。
- **购物车**：保存在前端 `localStorage`（按用户隔离），不落库；结算提交时由后端重新校验菜品、选项、库存与金额，防止前端篡改。
- **幂等**：前端每次进入结算生成 `idempotencyKey`（UUID），订单表 `(user_id, idempotency_key)` 唯一索引 + 事务内唯一约束兜底。
- **时间**：后端使用 `Asia/Shanghai` 时区，注入 `Clock` 便于测试截单时间切换规则。
- **AI 推荐**：无外部模型依赖，基于员工偏好（菜系、辣度、口味、预算）计算匹配分并生成英文推荐理由，保证可离线演示。
- **图片**：种子菜品图片从 `data/product_images/` 复制到后端静态资源目录 `/images/seed/`；管理员上传图片保存到 `backend/uploads/`，通过 `/uploads/**` 访问。

## 二、Checklist 事项

| 序号 | 检查项 | 是否涉及 | 备注 |
| ---- | ------ | -------- | ---- |
| 1 | 新增应用或接口 | 是 | 全新应用与 REST 接口；单机本地运行，无需容量评估 |
| 2 | 修改原有接口 | 否 | 全新项目 |
| 3 | 新增枚举类型 | 是 | Category、SpiceLevel、Allergen、OrderStatus、MealPeriod、Role、FlavorPreference；固定英文枚举 |
| 4 | 新增外部二/三方依赖 | 否 | 不依赖外部服务；AI 推荐本地规则实现 |
| 5 | 接入 sentinel | 否 | 无 |
| 6 | 安全敏感数据 | 是 | 密码 BCrypt 哈希；日志不输出明文密码/未脱敏敏感信息；输入长度与格式校验 |
| 7 | 新增/修改 SQL | 是 | 全新建表；禁止 `select *`，指定字段；为高频查询建索引 |
| 8 | 历史数据/接口兼容 | 否 | 全新项目 |
| 9 | 使用 Redis 缓存 | 否 | 使用进程内缓存，降低部署复杂度 |
| 10 | 增加验签字段 | 否 | 无 |

## 三、功能拆解

| 功能模块 | 功能点 | 变更类型 | 改动内容 | 变更说明 | FTAPI | 工作量 | 备注 |
| -------- | ------ | -------- | -------- | -------- | ----- | ------ | ---- |
| 用户认证 | 注册/登录/会话/角色 | 新增 | 用户表、会话表、BCrypt、拦截器、登录注册页 | 企业邮箱格式校验、密码强度、角色区分 | REST | 1 | |
| 每日菜单 | 菜单展示/详情/筛选/搜索 | 新增 | 菜品/过敏原/选项组/选项表、菜单接口、菜单页与详情 | 高频读取加进程内缓存 | REST | 1 | |
| 购物车 | 购物车与过敏原提醒/上限 | 新增 | 前端购物车 Context + localStorage、过敏原弹窗、5 份上限 | 同菜品不同配置分行 | 前端 | 1 | |
| 下单 | 结算/幂等/截单切换/订单列表取消 | 新增 | 订单/订单项/地址表、截单规则、幂等、库存扣减 | 事务 + 行锁 + 唯一索引 | REST | 2 | |
| 饮食偏好 | 偏好设置/推荐排序高亮/预算提示 | 新增 | 偏好表、推荐打分与英文理由 | 过敏原仅提醒不过滤 | REST | 1 | |
| Console | 菜品管理/每日菜单/订单处理/看板 | 新增 | 管理员接口、图片上传、Console 页面 | 角色鉴权 | REST | 2 | |
| 基础设施 | 种子数据/建表/启动文档 | 新增 | schema.sql/data.sql、README、启动脚本 | 预置当日菜单与库存 | - | 1 | |

## 四、架构设计

### 4.1 模块划分

```
D:\code\demo
├─ backend/                         # Spring Boot 后端（Maven 工程）
│  ├─ src/main/java/com/webox/
│  │  ├─ common/                    # Result、PageView、异常、全局异常处理、枚举、工具
│  │  ├─ config/                    # Web/CORS/拦截器/静态资源/Clock/缓存配置
│  │  ├─ auth/                      # controller/service/repo/dao
│  │  ├─ menu/                      # 菜品、每日菜单、选项、推荐
│  │  ├─ order/                     # 结算、订单、地址
│  │  ├─ preference/                # 饮食偏好
│  │  └─ admin/                     # Console 管理与看板
│  └─ src/main/resources/
│     ├─ application.yml
│     ├─ schema.sql / data.sql      # 建表与种子数据
│     └─ static/images/seed/        # 菜品种子图片
├─ frontend/                        # Next.js + React + TypeScript
│  ├─ src/app/                      # 页面路由
│  ├─ src/components/               # 组件
│  └─ src/lib/                      # API 客户端、购物车、类型
├─ data/                            # 原始菜品数据与图片（只读）
└─ README.md                        # 本地启动步骤
```

### 4.2 分层依赖关系

`controller -> service -> repo -> dao`，严格单向依赖；`controller` 仅做参数校验/鉴权与组装 `Result`，`service` 负责业务编排，`repo` 封装持久化与防腐，`dao` 为 MyBatis Mapper。禁止 `service` 直接调用 `dao`、禁止低层依赖高层。

## 五、领域模型设计

| 领域对象 | 类型 | 关键字段/行为 | 描述 |
| -------- | ---- | ------------- | ---- |
| User | 聚合根 | email, passwordHash, role | 员工/管理员 |
| Dish | 聚合根 | name, description, price, category, protein, spiceLevel, imageUrl, onShelf, allergens, optionGroups | 菜品 |
| OptionGroup | 实体 | name, required, options | 选项组（必选/可选） |
| Option | 值对象 | name, priceDelta | 选项及加价 |
| DailyMenu | 聚合根 | menuDate, dishId, totalStock, remainingStock | 每日菜单与库存 |
| CartLine | 值对象（前端） | dishId, optionIds, quantity, unitPrice | 购物车行，不同配置分行 |
| Order | 聚合根 | orderNo, userId, deliveryDate, mealPeriod, address, status, totalAmount, idempotencyKey | 订单 |
| OrderItem | 实体 | dishId, dishName, unitPrice, options, optionsPrice, quantity, subtotal | 订单项快照 |
| DietaryPreference | 聚合根 | userId, allergens, preferredCuisines, spicePreference, flavorPreference, budgetMin, budgetMax, recommendEnabled | 饮食偏好 |

枚举取值：
- `Category`: Chinese / Western / Japanese / Light Meal / Korean / Southeast Asian
- `SpiceLevel`: None / Mild / Medium / Hot
- `Allergen`: Peanuts / Dairy / Egg / Gluten / Soy / Fish / Shellfish
- `OrderStatus`: Pending / Confirmed / Completed / Cancelled
- `MealPeriod`: Lunch / Dinner
- `Role`: EMPLOYEE / ADMIN
- `FlavorPreference`: Light / Medium / Rich

## 六、核心流程设计

### 6.1 下单流程（幂等 + 截单 + 库存）

**主流程：**
1. 鉴权获取用户，参数校验（菜品、数量、地址、日期、餐次、幂等键）。
2. 事务内 `SELECT ... FOR UPDATE` 锁用户行，串行化同一用户的下单。
3. 按 `idempotencyKey` 查已有订单，存在则直接返回（幂等）。
4. 计算实际可下单餐次：所选餐次已截单时，按规则自动切换（当日 <15:00 → 当日晚餐；否则次日午餐），并相应调整配送日期。
5. 校验每单总份数 ≤ 5、同一天同一餐次无 `Pending`/`Confirmed` 有效订单。
6. 校验菜品在售、属于当日菜单、剩余库存足够，并重新计算单价/加价/小计/总价（`BigDecimal`）。
7. 原子扣减库存 `UPDATE daily_menu SET remaining_stock = remaining_stock - ? WHERE id = ? AND remaining_stock >= ?`，失败则抛业务异常回滚。
8. 写入 `orders` 与 `order_items` 快照（`(user_id, idempotency_key)` 唯一索引兜底，冲突时返回已有订单）。

```mermaid
sequenceDiagram
    participant C as 前端结算页
    participant Ctl as OrderController
    participant S as OrderService
    participant R as OrderRepo
    participant DB as MySQL

    C->>Ctl: POST /api/orders {idempotencyKey, items, date, meal, address}
    Ctl->>S: createOrder(userId, request)
    S->>R: lockUser(userId) / findByUserIdAndKey
    R->>DB: SELECT ... FOR UPDATE / SELECT orders
    S->>S: 截单规则切换 + 数量/唯一有效订单校验
    S->>R: deductStock(menuId, qty)
    R->>DB: UPDATE dish_daily_menu ... WHERE remaining_stock >= qty
    S->>R: save(order, items)
    R->>DB: INSERT orders / order_items
    S-->>Ctl: OrderBO
    Ctl-->>C: Result.success(order)
```

### 6.2 截单时间自动切换

```mermaid
flowchart TD
    A[提交订单: 餐次 + 日期] --> B{所选餐次截单?}
    B -- 否 --> H[使用所选餐次/日期]
    B -- 是 --> C{当日时间 < 15:00?}
    C -- 是 --> D[切换为当日晚餐 Dinner]
    C -- 否 --> E[切换为次日午餐 Lunch, 日期+1]
```

### 6.3 每日菜单读取与缓存

菜单接口读取当日可下单菜单（仅上架菜品 + 当日 `dish_daily_menu`），结果缓存于进程内（TTL 60 秒）；管理员修改菜品、上下架、设置每日菜单或订单扣减库存时主动失效相关缓存。

### 6.4 推荐排序

`Recommended for Me` 开启时，对菜品按偏好打分：菜系匹配 + 辣度匹配 + 口味/预算启发式；返回排序结果及英文推荐理由（如 `Matches your Japanese preference and Mild spice level`）。

## 七、代码设计

```mermaid
classDiagram
    class AuthController { +register() +login() +me() +logout() }
    class MenuController { +getDailyMenu() +getDishDetail() +search() }
    class OrderController { +checkoutQuote() +createOrder() +listOrders() +cancelOrder() }
    class PreferenceController { +getPreferences() +savePreferences() }
    class AdminDishController { +list() +create() +update() +toggleOnShelf() +uploadImage() }
    class AdminMenuController { +setDailyMenu() }
    class AdminOrderController { +list() +updateStatus() }
    class AdminDashboardController { +stats() }
    class AuthService
    class MenuService
    class OrderService
    class PreferenceService
    class AdminService
    AuthController --> AuthService
    MenuController --> MenuService
    OrderController --> OrderService
    PreferenceController --> PreferenceService
    AdminDishController --> AdminService
    AdminMenuController --> AdminService
    AdminOrderController --> AdminService
    AdminDashboardController --> AdminService
```

### 7.1 伪代码：创建订单

```
// 参数校验
validateCreateOrder(request)

return transactionTemplate.execute {
    userRepo.lockUser(userId)

    existing = orderRepo.findByUserIdAndIdempotencyKey(userId, request.idempotencyKey)
    if (existing != null) return toBO(existing, items)

    // 截单自动切换
    resolved = cutoffPolicy.resolve(request.deliveryDate, request.mealPeriod, clock.now())
    effectiveDate = resolved.date
    effectiveMeal = resolved.mealPeriod

    // 有效订单唯一
    active = orderRepo.findActiveOrder(userId, effectiveDate, effectiveMeal)
    if (active != null) throw BusinessException(ORDER_ALREADY_EXISTS, active.orderNo)

    // 单次总份数 <= 5
    if (sum(request.items.quantity) > 5) throw BusinessException(ORDER_QUANTITY_LIMIT)

    // 加载当日菜单与菜品，重算金额
    for item in request.items:
        menu = dailyMenuRepo.findByDateAndDishIdForUpdate(effectiveDate, item.dishId)
        dish = dishRepo.findById(item.dishId)
        if menu == null || !dish.onShelf: throw BusinessException(DISH_UNAVAILABLE)
        price = dish.price + sum(validated options priceDelta)
        subtotal = price * item.quantity (BigDecimal)
        if !dailyMenuRepo.deductStock(menu.id, item.quantity):
            throw BusinessException(INSUFFICIENT_STOCK)

    orderNo = idGenerator.nextOrderNo()
    order = save(orderNo, userId, effectiveDate, effectiveMeal, request.address, total, request.idempotencyKey)
    saveItems(order.id, items with snapshots)
    evictMenuCache()
    return toBO(order)
}
```

## 八、分层设计

### 8.1 Controller 层（REST 接口）

统一响应 `Result<T>`：`{code:10000, success:true, msg:"success", data:...}`；分页使用 `PageView<T>`。统一异常由 `@RestControllerAdvice` 处理。

#### 认证 `/api/auth`
| 方法 | 路径 | 说明 |
| ---- | ---- | ---- |
| POST | `/api/auth/register` | 注册（email, password） |
| POST | `/api/auth/login` | 登录，返回 token 与用户信息 |
| GET | `/api/auth/me` | 当前用户 |
| POST | `/api/auth/logout` | 注销会话 |

#### 员工端菜单与偏好
| 方法 | 路径 | 说明 |
| ---- | ---- | ---- |
| GET | `/api/menu?date=&categories=&keyword=&recommended=` | 当日菜单（支持分类多选、关键词、推荐开关） |
| GET | `/api/menu/dishes/{id}` | 菜品详情（含选项组） |
| GET | `/api/preferences` | 获取偏好 |
| PUT | `/api/preferences` | 保存偏好 |

#### 员工端订单 `/api/orders`（需登录）
| 方法 | 路径 | 说明 |
| ---- | ---- | ---- |
| GET | `/api/orders/checkout-info?date=&meal=` | 结算信息：可用餐次、已有有效订单、历史地址、预算 |
| POST | `/api/orders` | 创建订单（idempotencyKey, deliveryDate, mealPeriod, address, items） |
| GET | `/api/orders` | 我的订单列表 |
| GET | `/api/orders/{id}` | 订单详情 |
| POST | `/api/orders/{id}/cancel` | 取消 `Pending` 订单 |

#### 管理端 `/api/admin/**`（需 ADMIN）
| 方法 | 路径 | 说明 |
| ---- | ---- | ---- |
| GET | `/api/admin/dishes?keyword=&category=` | 菜品表格（含下架） |
| POST | `/api/admin/dishes` | 新增菜品 |
| PUT | `/api/admin/dishes/{id}` | 编辑菜品 |
| PATCH | `/api/admin/dishes/{id}/shelf` | 上架/下架 |
| POST | `/api/admin/dishes/upload-image` | 图片上传 |
| GET | `/api/admin/daily-menu?date=` | 查询指定日期菜单与库存 |
| PUT | `/api/admin/daily-menu` | 设置指定日期菜品与供应数量 |
| GET | `/api/admin/orders?status=&date=` | 订单列表 |
| PATCH | `/api/admin/orders/{id}/status` | 更新订单状态 |
| GET | `/api/admin/dashboard` | 经营看板（订单数、营业额、状态分布、热销菜品） |

金额字段在 JSON 中以保留两位小数的字符串返回（如 `"22.00"`），前端以分为单位整数运算展示。

### 8.2 Service 层
- `AuthService`：注册校验、BCrypt 加密、登录签发 token、会话校验、角色权限。
- `MenuService`：当日菜单读取与缓存、菜品详情、筛选/搜索、推荐排序与理由、缓存失效。
- `OrderService`：结算信息、截单规则、幂等创建、库存扣减、订单查询/取消（取消回补库存）。
- `PreferenceService`：偏好读写、过敏原提醒匹配。
- `AdminService`：菜品 CRUD/上下架、每日菜单设置、订单状态处理、看板统计、种子数据补齐。
- `CutoffPolicy`：纯函数组件，按当前时间计算最近可订餐次与配送日期。

### 8.3 Repo 层
`UserRepo`、`SessionRepo`、`DishRepo`、`DailyMenuRepo`、`OrderRepo`、`PreferenceRepo`、`AddressRepo`、`AdminStatsRepo`，封装 MyBatis Mapper 与模型转换。

### 8.4 Dao 层（MyBatis）
Mapper 接口 + XML/注解 SQL，禁止 `select *`，显式列名；库存扣减使用条件更新保证并发安全。

## 九、数据库模型设计

| 序号 | 表结构变更语句 | 变更类型 | 变更说明 |
| ---- | -------------- | -------- | -------- |
| 1 | `CREATE TABLE users (id BIGINT AUTO_INCREMENT PRIMARY KEY, email VARCHAR(200) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL, role VARCHAR(20) NOT NULL, created_at DATETIME NOT NULL)` | 新增 | 用户 |
| 2 | `CREATE TABLE user_sessions (token VARCHAR(64) PRIMARY KEY, user_id BIGINT NOT NULL, expires_at DATETIME NOT NULL, created_at DATETIME NOT NULL, INDEX idx_user_id (user_id))` | 新增 | 登录会话 |
| 3 | `CREATE TABLE dishes (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100) NOT NULL, description VARCHAR(500) NOT NULL, price DECIMAL(10,2) NOT NULL, category VARCHAR(30) NOT NULL, protein VARCHAR(100), spice_level VARCHAR(20) NOT NULL, image_url VARCHAR(300), on_shelf TINYINT(1) NOT NULL DEFAULT 1, created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, INDEX idx_category (category), INDEX idx_on_shelf (on_shelf))` | 新增 | 菜品 |
| 4 | `CREATE TABLE dish_allergens (dish_id BIGINT NOT NULL, allergen VARCHAR(20) NOT NULL, PRIMARY KEY (dish_id, allergen))` | 新增 | 菜品过敏原 |
| 5 | `CREATE TABLE dish_option_groups (id BIGINT AUTO_INCREMENT PRIMARY KEY, dish_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, required TINYINT(1) NOT NULL DEFAULT 0, sort_order INT NOT NULL DEFAULT 0, INDEX idx_dish (dish_id))` | 新增 | 选项组 |
| 6 | `CREATE TABLE dish_options (id BIGINT AUTO_INCREMENT PRIMARY KEY, group_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, price_delta DECIMAL(10,2) NOT NULL DEFAULT 0.00, sort_order INT NOT NULL DEFAULT 0, INDEX idx_group (group_id))` | 新增 | 选项 |
| 7 | `CREATE TABLE dish_daily_menu (id BIGINT AUTO_INCREMENT PRIMARY KEY, menu_date DATE NOT NULL, dish_id BIGINT NOT NULL, total_stock INT NOT NULL, remaining_stock INT NOT NULL, UNIQUE KEY uk_date_dish (menu_date, dish_id), INDEX idx_date (menu_date))` | 新增 | 每日菜单与库存 |
| 8 | `CREATE TABLE user_preferences (user_id BIGINT PRIMARY KEY, allergens VARCHAR(300) NOT NULL DEFAULT '', preferred_cuisines VARCHAR(300) NOT NULL DEFAULT '', spice_preference VARCHAR(20), flavor_preference VARCHAR(20), budget_min DECIMAL(10,2), budget_max DECIMAL(10,2), recommend_enabled TINYINT(1) NOT NULL DEFAULT 0)` | 新增 | 饮食偏好 |
| 9 | `CREATE TABLE user_addresses (id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, address VARCHAR(200) NOT NULL, created_at DATETIME NOT NULL, INDEX idx_user (user_id))` | 新增 | 历史地址 |
| 10 | `CREATE TABLE orders (id BIGINT AUTO_INCREMENT PRIMARY KEY, order_no VARCHAR(40) NOT NULL UNIQUE, user_id BIGINT NOT NULL, delivery_date DATE NOT NULL, meal_period VARCHAR(20) NOT NULL, address VARCHAR(200) NOT NULL, status VARCHAR(20) NOT NULL, total_amount DECIMAL(10,2) NOT NULL, idempotency_key VARCHAR(64) NOT NULL, created_at DATETIME NOT NULL, updated_at DATETIME NOT NULL, UNIQUE KEY uk_user_idem (user_id, idempotency_key), INDEX idx_user_date (user_id, delivery_date), INDEX idx_status (status))` | 新增 | 订单 |
| 11 | `CREATE TABLE order_items (id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, dish_id BIGINT NOT NULL, dish_name VARCHAR(100) NOT NULL, image_url VARCHAR(300), unit_price DECIMAL(10,2) NOT NULL, options_json VARCHAR(1000), options_price DECIMAL(10,2) NOT NULL DEFAULT 0.00, quantity INT NOT NULL, subtotal DECIMAL(10,2) NOT NULL, INDEX idx_order (order_id))` | 新增 | 订单项快照 |

种子数据：`data.sql` 与 `DataInitializer`（幂等）写入 9 个菜品及其过敏原与选项组、种子管理员账号 `admin@webox.local / Admin123`、演示员工账号 `employee@webox.local / Employee123`、当日每日菜单（库存如 50 份）及示例偏好。种子菜品以 `data/data.md` 英文数据为准，金额使用 DECIMAL。

## 十、MQ 设计（不涉及）

不涉及。

## 十一、JOB 设计（不涉及）

不涉及。

## 十二、Redis 设计（不涉及，采用进程内 TTL 缓存）

| 场景 | Key | TTL | 失效 |
| ---- | --- | --- | --- |
| 当日菜单 | `menu:date:{date}` | 60s | 菜品/每日菜单/库存变更时主动失效 |

## 十三、配置设计

`backend/src/main/resources/application.yml` 支持环境变量覆盖：`DB_HOST`(localhost)、`DB_PORT`(3306)、`DB_NAME`(webox)、`DB_USERNAME`(root)、`DB_PASSWORD`、`SERVER_PORT`(8080)、`UPLOAD_DIR`(./uploads)。前端通过 `next.config` rewrite 将 `/api` 代理到 `http://localhost:8080`。

## 十四、测试策略（TDD）

| 测试场景 | 验证点 |
| -------- | ------ |
| 价格与选项计算 | 必选/可选选项加价，`BigDecimal` 精确到分 |
| 截单规则 | 10:30 午餐→当日晚餐；15:01→次日午餐；10:00/15:00 边界 |
| 订单校验 | 超过 5 份拒绝；同餐次有效订单拒绝；取消非 Pending 拒绝 |
| 幂等下单 | 相同 idempotencyKey 仅创建一个订单 |
| 过敏原匹配 | 标记过敏原与菜品过敏原相交触发提醒 |
| 偏好推荐 | 菜系/辣度匹配排序与英文理由 |
| 认证校验 | 邮箱格式、密码强度、重复邮箱、密码哈希非明文 |
| 库存扣减 | 库存不足拒绝；扣减原子性（条件更新） |
| 权限 | 员工访问 Console 接口 401/403 |

后端测试命令：`cd backend && mvn test`（JUnit 5 + Mockito，不依赖数据库）。前端检查：`cd frontend && npm run build`。

## 十五、稳定性设计

### 15.1 发布方案
本地/演示环境：初始化 MySQL 数据库后启动 Spring Boot（自动执行 schema.sql/data.sql 或 DataInitializer），再 `npm run dev`/`npm run build && npm start` 启动前端。首次启动幂等补齐种子数据。

### 15.2 回滚方案
代码基于 Git 管理，可回退版本；数据库种子初始化幂等，重复执行不产生重复数据。

### 15.3 监控方案

| 风险点 | 监控方案 | 告警策略 |
| ------ | -------- | -------- |
| 峰值访问菜单缓慢 | 进程内缓存 + 接口日志耗时 | 演示环境人工观察 |
| 并发下单超卖/重复 | 条件更新扣减 + 唯一索引 + 事务 | 业务异常日志 |
| 下单重复提交 | idempotencyKey 唯一索引 | 幂等命中日志 |

## 十六、防资损设计

| 序号 | 资损场景 | 资金流 | 防控方案 | 资损监控方案 |
| ---- | -------- | ------ | -------- | ------------ |
| 1 | 前端篡改价格/加价 | 员工支付 | 服务端根据数据库菜品与选项重新计算全部金额 | 金额不一致日志 |
| 2 | 重复提交重复扣款 | 员工支付 | idempotencyKey 唯一索引 + 事务内幂等返回 | 重复请求日志 |
| 3 | 超卖导致履约失败 | 库存 | 条件 UPDATE 扣减剩余库存，失败回滚 | 库存不足异常日志 |
| 4 | 浮点精度误差 | 金额计算 | 全链路 `BigDecimal` + DECIMAL(10,2) + `HALF_UP` | 单元测试覆盖 |

## 十七、其他风险/遗留问题

- 无外部 AI 模型密钥，推荐使用本地偏好规则生成英文推荐理由。
- 本地需保证独立 MySQL 实例运行，README 写明建库与连接步骤。
