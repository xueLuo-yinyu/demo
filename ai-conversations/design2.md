# 详细设计技术方案 — WeBox 库存实时化、AI 选餐助手与经营看板（REQ_ID: 2）

## 一、需求或项目背景（必选）

| 序号 | 事项 | 描述 |
| ---- | ---- | ---- |
| 1 | 描述需求/项目背景 | 变更 1 已交付 WeBox 基础平台（登录、菜单、购物车、下单、Console 菜品/菜单/订单管理）。本需求补齐：① 每日库存的实时展示、并发防超卖、取消回补与库存不足明细提示；② 菜单页真实接入 LLM 的流式 AI 选餐助手；③ Console 基于真实订单的经营数据看板（今日概览、Top 10 柱状图、午晚餐分布、近 7 天趋势、低库存预警、刷新）。 |
| 2 | PRD 地址 | `.aiwork/docs/reqmts/current/demo.md` |
| 3 | DMPT 地址 | 无 |

## 二、Checklist事项（必选）

| 序号 | 检查项 | 是否涉及 | 备注 |
| ---- | ---- | ---- | ---- |
| 1 | 是否涉及新增应用，或新增接口 | 是 | 新增 SSE 库存流 `GET /api/menu/stock/stream`、AI 推荐流 `POST /api/menu/ai/recommendations`；内部本地 Demo 规模（约 200 员工），无需全链路压测。 |
| 2 | 是否涉及修改原有接口（出参字段、入参字段、结果码等） | 是 | `GET /api/menu` 返回项增加 `lowStock`；`GET /api/admin/dashboard` 响应重构为看板结构；下单接口库存不足时返回结构化明细（`Result.data` 携带 shortage 列表）。 |
| 3 | 是否新增枚举类型 | 是 | `StockEventType`（如菜单项库存快照/心跳不需要枚举，SSE 事件名即可）；不新增业务状态枚举；复用 `OrderStatus`、`ErrorCode` 增加 `AI_NOT_CONFIGURED`、`AI_UPSTREAM_ERROR`。 |
| 4 | 是否涉及新增外部二方/三方服务依赖 | 是 | LLM 服务（OpenAI 兼容 `/chat/completions`，流式）。弱依赖：AI 不可用时仅影响 AI 助手，不影响菜单/下单；配置连接与读取超时（10s/60s），失败以 SSE `error` 事件返回英文提示。API Key 仅来自环境变量 `LLM_API_KEY`，不写死、不打日志。 |
| 5 | 是否应用新接入 sentinel | 否 | — |
| 6 | 是否涉及安全敏感数据 | 是 | LLM API Key 属于敏感凭据：仅从环境变量读取，不写日志、不回传前端；提示词仅包含菜品目录、偏好与近 7 天菜品 ID，不含密码/token；所有用户输入做长度校验与转义。 |
| 7 | 是否涉及增加新 SQL，或原有 SQL 修改 | 是 | 扩展看板统计聚合 SQL（按时间范围、状态、餐次、Top 10、低库存）；库存扣减增加行锁查询 `SELECT ... FOR UPDATE` + 条件更新兜底；取消订单改为条件状态更新防重复回补。 |
| 8 | 是否涉及历史数据，或历史接口 | 是 | 现有 `orders/order_items/dish_daily_menu` 结构无需变更，兼容已有数据；dashboard 响应字段重构仅影响本项目前端。 |
| 9 | 是否使用 redis 缓存 | 否 | 沿用进程内 TTL 缓存 `MenuCache`；库存实时推送使用进程内 SSE 连接管理（单实例部署）。 |
| 10 | 是否增加了验签字段 | 否 | — |

## 三、功能拆解（必选）

| 功能模块 | 功能点 | 变更类型 | 改动内容 | 变更说明 | FTAPI（Rest/RPC） | 工作量 | 备注 |
| -------- | ------ | -------- | -------- | -------- | ----------------- | ------ | ---- |
| 库存实时化 | 菜单库存展示与低库存提示 | 修改 | `MenuItemDTO` 增加 `lowStock`；菜单卡片/详情展示剩余数量与低库存徽标 | 剩余 ≤3 显示低库存提示，售罄不可加购 | REST `GET /api/menu` | 0.5 | 阈值常量统一为 3 |
| 库存实时化 | SSE 库存实时推送 | 新增 | 新增 `StockEventPublisher`（SseEmitter 管理）+ `StockController`；菜单页订阅并按事件更新库存 | 下单/取消/管理员改菜单后推送最新库存快照，无需手动刷新 | SSE `GET /api/menu/stock/stream?date=` | 1 | 前端 `fetch` 流式读取，带 Bearer Token |
| 库存实时化 | 并发防超卖与不足明细 | 修改 | `OrderService.createOrder` 聚合同菜品数量、按 dishId 顺序加行锁校验、收集全部不足菜品；异常携带结构化 shortage | 库存不足告知具体菜品及剩余数量；事务回滚保证不超卖/不部分扣减 | REST `POST /api/orders` | 1 | 条件更新 `remaining_stock >= qty` 保留作兜底 |
| 库存实时化 | 取消订单幂等回补 | 修改 | 员工/管理员取消改为条件更新状态，仅成功转换为 Cancelled 时回补库存并推送 | 防止并发重复取消导致库存超补 | REST 取消订单/管理员改状态 | 0.5 | — |
| 库存实时化 | 结算页库存不足调整引导 | 修改 | `ApiError` 透出 `data`；结算页展示不足菜品列表与返回购物车调整入口 | 允许调整后重新提交 | 前端 | 0.5 | — |
| AI 智能推荐 | LLM 流式客户端 | 新增 | `LlmRepoImpl` 使用 JDK `HttpClient` 调用 OpenAI 兼容 `/chat/completions`（`stream:true`），解析上游 SSE delta；配置 base-url/model/key/timeout | 实际接入 LLM，Key 来自环境变量 | `LlmRepo.streamChat(...)` | 1 | 默认 `https://api.deepseek.com/v1`，模型可配 |
| AI 智能推荐 | 候选菜品过滤与上下文构建 | 新增 | 过滤今日可售（未售罄、上架）、排除含员工过敏原、排除近 7 天已点（非取消订单）；组装偏好与菜品目录提示词 | 保证推荐安全与多样性 | `GET /api/menu` 同日数据来源 | 1 | 服务端强约束，不依赖 LLM 自觉 |
| AI 智能推荐 | AI 推荐流式接口 | 新增 | `POST /api/menu/ai/recommendations` 接收英文 query（≤500 字符），SSE 流式返回 `recommendation`/`done`/`error` 事件；逐行解析 LLM NDJSON 并校验 dishId | 卡片式增量展示与个性化理由 | POST SSE | 1 | 出错返回英文错误事件 |
| AI 智能推荐 | 菜单页 AI 选餐助手 UI | 新增 | 菜单页入口、输入框与示例快捷语、流式推荐卡片（图片/名称/价格/理由）、直接加购 | 无必选项菜品直接加购；含必选组菜品打开规格弹窗选择后加购 | 前端 | 1 | 复用 `useCart`/`DishModal` |
| 经营看板 | 看板统计 SQL 与 DTO | 修改 | 扩展 `OrderMapper`/`DailyMenuMapper` 与 `DashboardDTO`：今日概览、Top10、午晚餐分布、近 7 天趋势、低库存列表 | 统计来自真实订单；金额 BigDecimal | REST `GET /api/admin/dashboard` | 1 | 时区 Asia/Shanghai |
| 经营看板 | Console 看板页面与图表 | 修改 | 看板页展示今日概览、Top10 柱状图、午晚餐对比、7 天折线图、低库存列表；手动刷新 + 15s 自动刷新 | 使用原生 SVG 图表，不引入新依赖 | 前端 | 1 | 全英文文案 |

## 四、架构设计（必选）

### 4.1 模块划分

```mermaid
flowchart LR
    subgraph Frontend["Next.js SPA"]
      MenuPage["/menu 菜单页 + AI 助手"]
      Checkout["/checkout 结算页"]
      Dashboard["/console 看板"]
      SseClient["lib/sse.ts 流式解析"]
    end
    subgraph Backend["Spring Boot (com.webox)"]
      MenuCtrl["menu.controller.MenuController / StockController / AiRecommendationController"]
      OrderCtrl["order.controller.OrderController"]
      AdminCtrl["admin.controller.AdminDashboardController"]
      MenuSvc["menu.service.MenuService / StockEventPublisher / AiRecommendationService"]
      OrderSvc["order.service.OrderService"]
      AdminSvc["admin.service.AdminService"]
      MenuRepo["menu.repo.MenuRepo / ai.repo.LlmRepo / order.repo.OrderRepo"]
      Dao["dao mappers (MyBatis)"]
    end
    subgraph Infra["Standalone Infra"]
      MySQL[("MySQL 8 webox")]
      LLM["OpenAI-compatible LLM"]
    end
    MenuPage --> MenuSvc
    MenuPage --> SseClient --> MenuSvc
    Checkout --> OrderCtrl
    Dashboard --> AdminCtrl
    MenuCtrl --> MenuSvc
    MenuCtrl --> MenuRepo
    OrderCtrl --> OrderSvc
    AdminCtrl --> AdminSvc
    MenuSvc --> MenuRepo
    MenuSvc --> MenuRepo
    OrderSvc --> MenuRepo
    OrderSvc --> OrderRepo
    AdminSvc --> MenuRepo
    AdminSvc --> OrderRepo
    MenuRepo --> MenuSvc
    MenuSvc --> Dao
    OrderSvc --> Dao
    AdminSvc --> Dao
    LLM <--> MenuSvc
    Dao --> MySQL
```

分层依赖严格遵循 `controller -> service -> repo -> dao`；`service` 不直接调用 Mapper。`LlmRepo` 封装外部 LLM HTTP 调用（防腐层），`AiRecommendationService` 负责候选过滤、提示词编排与 SSE 事件输出。SSE 推送由 `StockEventPublisher`（service 层组件）管理；各写操作在事务提交后发布库存变更事件，避免推送未提交数据。

### 4.2 分层依赖关系

- `menu.controller`：`MenuController`（查询菜单/详情）、`StockController`（SSE 库存流）、`AiRecommendationController`（AI 推荐流）。
- `menu.service`：`MenuService`、`RecommendationService`（原有本地偏好排序保留）、`StockEventPublisher`、`AiRecommendationService`。
- `menu.repo`：`MenuRepo`（库存行锁/扣减/回补/低库存查询封装）；`ai.repo.LlmRepo`（LLM 流式调用）。
- `order.service`：`OrderService` 增加库存不足聚合校验、条件取消、事务后推送。
- `admin.service`：`AdminService` 增加看板聚合查询与低库存查询、条件状态流转后推送。

## 五、领域模型设计（可选）

| 领域对象 | 类型 | 字段 | 领域行为 | 描述 |
| -------- | ---- | ---- | -------- | ---- |
| StockSnapshot | 值对象 | date, items[{dishId, remainingStock, lowStock, soldOut}] | 序列化为 SSE 事件 | 某日菜单库存快照 |
| StockShortage | 值对象 | dishId, dishName, requestedQuantity, remainingStock | — | 库存不足明细 |
| AiRecommendation | 值对象 | dishId, reason, dish(MenuItemDTO) | — | 流式返回的单条推荐 |
| DashboardOverview | 值对象 | date, totalOrders, totalRevenue, completedOrders, pendingOrders, cancelledOrders | — | 今日概览 |
| TrendPoint | 值对象 | date, orderCount, revenue | — | 近 7 天趋势点 |

## 六、核心流程设计（必选）

### 6.1 下单扣减库存（并发安全 + 不足明细）

**主流程：**

1. 事务开启，锁定用户（既有 `lockUser`），校验幂等键、餐次截单规则、5 份上限、有效订单唯一约束。
2. 校验菜品/选项/必选项并按服务端价格计算金额；按 `dishId` 聚合总需求数量（同菜品不同选项合并）。
3. 以 `dishId` 升序 `SELECT ... FOR UPDATE` 锁定当日菜单行，逐一校验 `remaining_stock >= 需求数量`，收集所有不足项。
4. 若存在不足项：抛出 `InsufficientStockException`（携带全部 shortage），事务回滚，接口返回 code=`INSUFFICIENT_STOCK`、msg 汇总、data=`{items:[StockShortage...]}`。
5. 全部充足：逐菜品执行条件扣减 `UPDATE ... SET remaining_stock = remaining_stock - qty WHERE menu_date=? AND dish_id=? AND remaining_stock >= qty`（兜底）；落库订单与订单项。
6. 事务提交后：清理菜单缓存并广播当日库存快照 SSE 事件。

```mermaid
sequenceDiagram
    participant E as Employee(SPA)
    participant O as OrderService
    participant M as MenuRepo/MySQL
    participant P as StockEventPublisher
    E->>O: POST /api/orders
    O->>M: SELECT ... FOR UPDATE (menu rows, dishId ASC)
    M-->>O: remaining stocks
    alt 任一菜品库存不足
        O-->>E: 400 INSUFFICIENT_STOCK + shortage items
        Note over O,M: 事务回滚，不扣减
    else 全部充足
        O->>M: UPDATE deduct_stock (conditional)
        O->>M: INSERT orders/order_items
        Note over O: AFTER_COMMIT: evict cache + broadcast
        O-->>P: publish StockSnapshot(date)
        P-->>E: SSE stock snapshot
        O-->>E: 200 OrderBO
    end
```

### 6.2 取消订单回补库存

员工取消：`UPDATE orders SET status='Cancelled', updated_at=? WHERE id=? AND user_id=? AND status='Pending'`，仅影响行数=1 时回补库存并提交后推送快照；否则抛出 `INVALID_ORDER_STATUS`。管理员状态流转同理使用 `WHERE id=? AND status=当前状态` 条件更新，防止并发重复回补。

### 6.3 实时库存推送

```mermaid
sequenceDiagram
    participant B1 as Employee Browser A
    participant B2 as Employee Browser B
    participant S as StockController/Publisher
    participant O as OrderService
    B1->>S: GET /api/menu/stock/stream?date=today (Bearer token, fetch stream)
    B2->>S: GET /api/menu/stock/stream?date=today
    B2->>O: place order (deduct stock)
    O->>S: AFTER_COMMIT publish snapshot(date)
    S-->>B1: event: stock {date, items:[...]}
    S-->>B2: event: stock {date, items:[...]}
```

- `SseEmitter` 超时 30 分钟，每 15 秒发送注释心跳；连接断开自动移除。
- 浏览器使用 `fetch` + `ReadableStream` 解析 SSE（可携带 `Authorization` 头，不使用无法加头的原生 EventSource）；断线后 3 秒重连。
- 消息体为当日已上架菜品库存快照（`dishId/remainingStock/lowStock/soldOut`）；前端按 `dishId` 合并更新，菜单缓存与服务端数据保持一致。

### 6.4 AI 选餐助手流式推荐

```mermaid
sequenceDiagram
    participant U as Employee(SPA)
    participant A as AiRecommendationController/Service
    participant R as MenuRepo/OrderRepo
    participant L as LlmRepo(OpenAI-compatible)
    U->>A: POST /api/menu/ai/recommendations {query}
    A->>R: today menu items + user preferences + last 7 days ordered dishIds
    A->>A: candidates = 当日可售(on shelf, remaining>0) - 含过敏原 - 近7天已点
    alt 无候选或未配置 Key
        A-->>U: SSE event: error (English message)
    else 有候选
        A->>L: stream chat completion (prompt + NDJSON instruction)
        loop upstream stream lines
            L-->>A: JSON line {"dishId":n,"reason":"..."}
            A->>A: 校验 dishId ∈ candidates, 组装菜品卡片
            A-->>U: SSE event: recommendation {dish, reason}
        end
        A-->>U: SSE event: done
    end
```

- 候选过滤全部在服务端完成：今日菜单项、`onShelf=true`、`remainingStock > 0`、菜品过敏原与员工标记过敏原无交集、排除员工近 7 天（`created_at >= now-7d` 且状态≠Cancelled）订单中的 `dishId`。
- 提示词要求模型以 **NDJSON** 输出 1~4 行，每行仅一个 JSON 对象 `{"dishId": <候选中的ID>, "reason": "<英文个性化理由≤25词>"}`，不得输出 Markdown/额外文字；后端仅采纳候选白名单内的 dishId，忽略异常行，保证卡片数据真实可控。
- 流式响应：`SseEmitter`（超时 60s），事件 `recommendation`（含完整菜品卡片字段与理由）、`done`、`error`（英文）。客户端断开时取消上游读取。
- 无候选时返回 `error` 事件：“No available dishes match your preferences and recent orders today.”；未配置 `LLM_API_KEY` 时返回 `AI_NOT_CONFIGURED` 英文提示；上游失败返回 `AI_UPSTREAM_ERROR` 英文提示，不影响其他功能。

### 6.5 经营看板统计

统计口径（时区 `Asia/Shanghai`，以 `Clock` 注入，按订单 `created_at` 归属日期）：

- **今日概览**：`created_at` 在 `[today 00:00, tomorrow 00:00)` 的订单；总订单数含全部状态；总收入排除 `Cancelled`；已完成=`Completed`；待处理=`Pending` + `Confirmed`；已取消=`Cancelled`。
- **菜品排行 Top 10**：全部非取消订单的 `order_items` 按 `SUM(quantity)` 降序取前 10（相同销量按收入降序、名称升序）。
- **时段分布**：今日非取消订单按 `meal_period` 分组统计 `Lunch` 与 `Dinner` 订单数（缺省为 0）。
- **趋势图**：最近 7 个自然日（含今日）按创建日期聚合非取消订单的订单数与收入，缺失日期补 0。
- **库存预警**：今日 `dish_daily_menu` 中 `remaining_stock <= 3` 的菜品列表（含 0 售罄与 1~3 低库存），按剩余数量升序、菜名升序；返回 `remainingStock/totalStock/soldOut`。
- 所有金额使用 `BigDecimal` 聚合，DTO 层以 `MoneyUtils.format` 输出两位小数字符串；前端仅做展示与字符串格式化，不做浮点金额运算。

## 七、代码设计（必选）

```mermaid
classDiagram
    class MenuController {
        +getDailyMenu(...)
        +getDishDetail(id)
    }
    class StockController {
        +streamStock(date, request) SseEmitter
    }
    class AiRecommendationController {
        +recommend(request) SseEmitter
    }
    class StockEventPublisher {
        +subscribe(date) SseEmitter
        +publishSnapshot(date)
    }
    class MenuService {
        +getDailyMenu(...)
        +getStockSnapshot(date)
    }
    class AiRecommendationService {
        +streamRecommendations(userId, query, emitter)
    }
    class LlmRepo {
        +streamChat(messages, onDelta) void
    }
    class OrderService {
        +createOrder(userId, request) OrderBO
        +cancelOrder(userId, orderId) OrderBO
    }
    class AdminService {
        +dashboard() DashboardDTO
        +updateOrderStatus(id, status) OrderBO
    }
    MenuController --> MenuService
    StockController --> StockEventPublisher
    StockController --> MenuService
    AiRecommendationController --> AiRecommendationService
    AiRecommendationService --> LlmRepo
    OrderService --> StockEventPublisher
    OrderService --> MenuRepo
    AdminService --> StockEventPublisher
    AdminService --> OrderMapper
```

### 7.1 伪代码：AI 推荐流

```
onRequest(userId, query):
    validate query length 1..500
    candidates = filterCandidates(todayMenu, pref, recent7dDishIds):
        for item in todayMenu:
            if item.soldOut or !item.onShelf: skip
            if intersects(item.allergens, pref.allergens): skip
            if item.id in recent7dDishIds: skip
            keep
    emit SSE open (headers text/event-stream)
    if candidates empty: emit error("No available dishes...") ; complete; return
    if llmApiKey blank: emit error("AI assistant is not configured...") ; complete; return
    prompt = buildPrompt(query, pref, candidates)
    try:
        buffer = ""
        llmRepo.streamChat(systemPrompt, userPrompt) with onDelta(delta):
            buffer += delta
            while buffer contains '\n':
                line = take line
                rec = parseLenientJson(line)
                if rec != null and rec.dishId in candidateMap:
                    emit("recommendation", buildCard(candidateMap[rec.dishId], rec.reason))
        flush remaining buffer similarly
        emit("done", {count})
    catch LlmException:
        emit("error", "AI assistant is temporarily unavailable. Please try again.")
    finally: complete emitter
```

### 7.2 伪代码：下单库存校验

```
@Transactional createOrder(userId, req):
    ... validate request, resolve meal, check active order ...
    demand = groupSum(req.items, dishId)
    rows = menuRepo.lockDailyMenuRows(resolved.date, sorted dishIds)  // SELECT ... FOR UPDATE ORDER BY dish_id
    shortages = []
    for dishId, qty in demand:
        row = rows.get(dishId)
        available = row == null ? 0 : row.remainingStock
        if available < qty: shortages.add(StockShortage(dishId, dishName, qty, available))
    if shortages not empty: throw InsufficientStockException(shortages)
    for dishId, qty in demand:
        if !menuRepo.deductStock(date, dishId, qty): throw InsufficientStockException(...)
    insert order + items
    registerAfterCommit(() -> { menuCache.evictAll(); stockPublisher.publishSnapshot(date); })
```

## 八、分层设计（必选）

### 8.1 Controller层（Rest接口）

#### 接口 1：查询菜单（修改）

**接口地址：** `GET /api/menu`

响应 item 新增字段：

| 参数名称 | 参数类型 | 是否必填 | 描述 | 新增/修改 |
| -------- | -------- | -------- | ---- | --------- |
| data.items[].lowStock | boolean | 是 | 剩余库存 1~3 时为 true（售罄 false） | 新增 |

#### 接口 2：库存实时流（新增）

**接口地址：** `GET /api/menu/stock/stream?date=YYYY-MM-DD`

**请求参数：**

| 参数名称 | 参数类型 | 参数长度 | 是否必填 | 描述 | 新增/修改 |
| -------- | -------- | -------- | -------- | ---- | --------- |
| date | LocalDate | 10 | 否（默认今日） | 菜单日期 | 新增 |
| Authorization | Header | - | 是 | `Bearer <token>` | 复用 |

**响应：** `Content-Type: text/event-stream`

| 事件名 | data 内容 | 说明 |
| ------ | --------- | ---- |
| stock | `{date, items:[{dishId, remainingStock, lowStock, soldOut}]}` | 连接建立后立即推送一次快照，库存变化后再次推送 |
| comment | `: ping` | 15 秒心跳 |

#### 接口 3：AI 选餐推荐流（新增）

**接口地址：** `POST /api/menu/ai/recommendations`

**请求参数：**

| 参数名称 | 参数类型 | 参数长度 | 是否必填 | 描述 | 新增/修改 |
| -------- | -------- | -------- | -------- | ---- | --------- |
| query | String | 1~500 | 是 | 英文自然语言需求 | 新增 |

**响应：** `Content-Type: text/event-stream`

| 事件名 | data 内容 |
| ------ | --------- |
| recommendation | `{dishId, name, description, price, category, imageUrl, remainingStock, lowStock, soldOut, optionGroups, reason}` |
| done | `{count}` |
| error | `{code, message}`（message 英文） |

#### 接口 4：创建订单（修改错误响应）

**接口地址：** `POST /api/orders`

库存不足响应（HTTP 400）：

```json
{
  "code": "INSUFFICIENT_STOCK",
  "success": false,
  "msg": "Insufficient stock for: Caesar Salad (requested 3, only 2 left)",
  "data": {
    "items": [
      { "dishId": 2, "dishName": "Caesar Salad", "requestedQuantity": 3, "remainingStock": 2 }
    ]
  }
}
```

#### 接口 5：Console 经营看板（修改）

**接口地址：** `GET /api/admin/dashboard`

**响应参数：**

| 参数名称 | 参数类型 | 是否必填 | 描述 | 新增/修改 |
| -------- | -------- | -------- | ---- | --------- |
| data.today | string | 是 | 今日日期（YYYY-MM-DD） | 新增 |
| data.todayOverview.totalOrders | long | 是 | 今日订单数（全部状态） | 新增 |
| data.todayOverview.totalRevenue | string | 是 | 今日收入（非取消，`¥` 两位小数格式字符串由前端 formatPrice 展示，或返回"123.45"与现有约定一致） | 新增 |
| data.todayOverview.completedOrders | long | 是 | 今日已完成订单数 | 新增 |
| data.todayOverview.pendingOrders | long | 是 | 今日待处理（Pending+Confirmed） | 新增 |
| data.todayOverview.cancelledOrders | long | 是 | 今日已取消订单数 | 新增 |
| data.topDishes[] | array | 是 | Top 10：`{name, quantity, revenue}` | 修改（原 Top 5 无收入排序） |
| data.mealDistribution.lunch | long | 是 | 今日午餐订单数（非取消） | 新增 |
| data.mealDistribution.dinner | long | 是 | 今日晚餐订单数（非取消） | 新增 |
| data.trend[] | array | 是 | 近 7 天：`{date, orderCount, revenue}` | 新增 |
| data.lowStockDishes[] | array | 是 | `{dishId, name, remainingStock, totalStock, soldOut}` | 新增 |

> 金额字段沿用现有 DTO 约定：后端以 `MoneyUtils.format` 返回不带 `¥` 的两位小数字符串，前端用 `formatPrice` 展示为 `¥xx.xx`。

### 8.2 Facade层（Rpc接口）

不涉及（单体应用无 RPC 接口）。

### 8.3 Service层

- `StockEventPublisher`：维护 `Map<LocalDate, Set<SseEmitter>>`；`subscribe(date)` 注册并发送初始快照；`publishSnapshot(date)` 异步发送最新快照并清理失效连接；`heartbeat` 定时发送注释。
- `AiRecommendationService`：`streamRecommendations(userId, query, emitter)` 完成参数校验、候选过滤、提示词构建、LLM 流解析、事件发送与异常处理。
- `OrderService`：`createOrder` 增加库存聚合校验与不足明细异常；`cancelOrder` 条件更新；两者提交后触发缓存清理与库存推送。
- `AdminService`：`dashboard()` 组装看板 DTO；`updateOrderStatus` 条件更新并在取消时提交后推送。
- `MenuService`：`getDailyMenu` 填充 `lowStock`；新增 `getStockSnapshot(date)` 供 SSE 使用。

### 8.4 Repo层

- `MenuRepo`：新增 `lockDailyMenuRowsForUpdate(date, dishIds)`、`listLowStockRows(date, threshold)`、`listStockRowsByDate(date)`。
- `OrderRepo`：新增 `cancelByUserIfPending(id, userId, updatedAt)`、`updateStatusIfCurrent(id, currentStatus, nextStatus, updatedAt)`、看板统计查询（今日汇总、状态计数、Top10、餐次分布、7 天聚合）及近 7 天已点菜品 ID 查询。
- `LlmRepo` / `LlmRepoImpl`：OpenAI 兼容流式对话调用，使用 JDK `HttpClient` 异步/流式读取，按行解析 `data:` SSE 帧，提取 `choices[0].delta.content` 回调；定义 `LlmException`；日志不输出 Authorization 头与 API Key。

### 8.5 依赖RPC（可选）

| 序号 | 接口地址 | 提供方 | 是否强依赖 | 超时时间 | 异常处理 | SLA要求 | 备注 |
| ---- | -------- | ------ | ---------- | -------- | -------- | ------- | ---- |
| 1 | `{LLM_BASE_URL}/chat/completions` | OpenAI 兼容 LLM（默认 DeepSeek） | 否（弱依赖） | 连接 10s / 响应 60s | 返回 SSE `error` 英文提示，不影响菜单/下单 | 无 | Key 仅环境变量 |

## 九、数据库模型设计（可选）

不涉及表结构变更。沿用现有表：

- 库存扣减/回补使用 `dish_daily_menu.remaining_stock`。
- 看板数据来自 `orders`、`order_items`、`dish_daily_menu`、`dishes`；通过 `created_at` 范围与 `status` 聚合（MySQL 8 独立进程）。

## 十、MQ设计（可选）

不涉及（沿用进程内事件/SSE，不引入 RocketMQ，避免额外部署复杂度）。

## 十一、JOB设计（可选）

不涉及。

## 十二、Redis设计（可选）

不涉及（沿用进程内 `MenuCache` 与 SSE 连接管理）。

## 十三、配置设计（可选）

| 序号 | 应用 | Key | Value（默认/本地） | Value（生产） | 值说明 | 变更类型 | 备注 |
| ---- | ---- | --- | ------------------ | ------------- | ------ | -------- | ---- |
| 1 | webox-backend | `LLM_BASE_URL` (`webox.ai.base-url`) | `https://api.deepseek.com/v1` | 按实际网关配置 | OpenAI 兼容 API base | 新增 | 去除末尾 `/` 后拼接 `/chat/completions` |
| 2 | webox-backend | `LLM_MODEL` (`webox.ai.model`) | `deepseek-chat` | 按实际模型 ID 配置（如 DeepSeek V4.1 Flash 对应 ID） | 模型名 | 新增 | 可配置为需求提供的模型 ID |
| 3 | webox-backend | `LLM_API_KEY` (`webox.ai.api-key`) | 空（未配置时 AI 返回英文未配置提示） | 环境变量注入 | LLM API Key | 新增 | **禁止写入日志、禁止提交到代码库**；README 说明启动时通过环境变量传入 |
| 4 | webox-backend | `webox.ai.timeout-seconds` | 60 | 60 | LLM 读取超时 | 新增 | 连接超时 10s 固定 |
| 5 | webox-backend | `webox.stock-stream-timeout-seconds` | 1800 | 1800 | SSE 连接超时 | 新增 | 15s 心跳 |
| 6 | backend | 既有 DB 配置 | 沿用 | 沿用 | — | — | 不改动 |

## 十四、测试策略（必选）

| 测试场景 | 验证点 |
| -------- | ------ |
| 菜单低库存标记 | 剩余 1~3 时 `lowStock=true`，售罄为 false 且 `soldOut=true`，>3 为 false |
| 下单库存聚合校验 | 同菜品多行合并总量；多菜品不足时异常携带全部 shortage（菜品名/请求量/剩余量）；库存不足不落单、不扣减 |
| 并发扣减兜底 | 条件更新影响行数为 0 时抛 `INSUFFICIENT_STOCK` 并回滚 |
| 取消订单回补 | 仅 Pending 可取消；条件更新失败不重复回补；成功回补并触发库存快照推送 |
| 库存 SSE 快照 | 订阅收到初始快照；库存变更后收到更新快照；失效连接被清理 |
| AI 候选过滤 | 排除售罄、含员工过敏原、近 7 天非取消订单已点菜品；保留可售安全菜品 |
| AI 流式解析 | LLM NDJSON 分片（含跨 chunk 换行）正确解析并只输出白名单 dishId 卡片；非法行忽略 |
| AI 异常处理 | 未配置 Key、上游失败、无候选、空/超长 query 返回正确英文错误事件 |
| 看板统计 | 今日概览/状态分类（Pending+Confirmed 计入待处理）、Top10 排序、午晚餐分布、近 7 天补零、低库存 ≤3（含 0）、金额精确到分 |
| 前端构建与类型检查 | `npm run build` 通过；SSE 流解析、AI 卡片加购、结算页 shortage 展示、看板图表渲染与刷新按钮工作 |

## 十五、稳定性设计（必选）

### 15.1 发布方案

- 单应用后端 + 前端 SPA + 独立 MySQL；发布顺序：数据库无需变更 → 后端 → 前端。
- LLM 配置通过环境变量注入；未配置或上游不可用时 AI 降级为错误提示，主流程不受影响。
- 新增接口按上述契约联调；旧接口仅扩展字段（`lowStock`、错误 `data`），兼容当前前端。

### 15.2 回滚方案

- 后端可回滚至上一版本 JAR；无数据库 DDL 变更，无数据迁移风险。
- 前端可回滚至上一构建；看板/SSE/AI 功能独立，回滚不影响基础订餐流程。

### 15.3 监控方案

| 风险点 | 监控方案 | 告警策略 |
| ------ | -------- | -------- |
| LLM 上游超时/失败 | 日志记录失败原因（不含 Key）、SSE error 事件 | 错误率升高时人工排查，必要时关闭入口 |
| SSE 连接泄漏 | 连接超时自动回收、心跳失败清理、连接数日志 | 连接数异常增长告警 |
| 库存并发/超卖 | 条件扣减失败计数、日志记录库存不足明细 | 出现扣减失败异常时排查 |
| 看板查询慢 SQL | 观察接口耗时；数据量扩大后为 `created_at` 增加索引 | 耗时阈值告警 |
| 密钥泄露 | Review 检查、日志脱敏、配置仅环境变量 | 发现泄露立即轮换 Key |

## 十六、防资损设计（必选）

| 序号 | 资损场景 | 资金流 | 防控方案 | 资损监控方案 | 备注 |
| ---- | -------- | ------ | -------- | ------------ | ---- |
| 1 | 并发超卖导致有单无餐 | 员工支付金额 vs 实际备餐数量 | 事务内按 dishId 排序加行锁校验 + 条件更新 `remaining_stock >= qty` 兜底；失败整体回滚 | 记录库存不足/扣减失败日志 | 现有金额为订单金额 |
| 2 | 重复取消导致库存超补 | 库存恢复异常 | 条件状态更新仅成功一次才回补；事务隔离 | 状态流转失败日志 | 员工/管理员双入口均走条件更新 |
| 3 | 金额精度误差 | 订单/看板收入 | 全程 `BigDecimal`，聚合后 `MoneyUtils.format` 两位小数；禁止 Double/Float | 单元测试校验精确金额 | 除法使用 HALF_UP（如需） |
| 4 | 重复下单 | 重复扣款/扣库存 | 沿用幂等键唯一索引 + 用户行锁 + 重复提交返回已有订单 | 已有幂等测试 | — |
| 5 | 库存不足部分扣减 | 部分扣减导致账实不符 | 库存不足抛业务异常触发事务回滚，确保整单不扣 | 单元测试覆盖 | — |

## 十七、其他风险/遗留问题（可选）

- LLM 返回格式不稳定：提示词强约束 NDJSON，后端仅采纳白名单 dishId；必要时前端展示空结果提示，不影响主流程。
- 默认模型名需按实际可用模型 ID 通过 `LLM_MODEL` 配置（需求给出 "DeepSeek V4.1 Flash"，网关实际模型 ID 由部署环境确定）。
- SSE 依赖单实例进程内连接管理；若未来多实例部署需引入 Redis Pub/Sub 或 MQ 广播（本次不涉及）。
- 菜品数量当前为 9 个种子菜品，设计上不限制菜品数量（Top 10 等查询与 SSE 快照按集合处理）。

## AI编码指南（遵循模板要求）

- 必选章节均已填写：需求背景、Checklist、功能拆解、架构设计、核心流程、代码设计、分层设计、测试策略、稳定性设计、防资损设计。
- 所有面向用户文案为英文；金额仅 `BigDecimal`；日志不含 API Key/token/敏感信息。
- 仅修改 `D:\code\demo` 内代码；沿用现有分层与命名约定。
