# Process Log - REQ_ID: 1

## 2026-12-19

- 启动 `/start-dev`，读取 `.aiwork/STARTER.md`、`.qoder/skills/start-dev/SKILL.md`（实际正文位于 `.aiwork/skills/start-dev/SKILL.md`，`.qoder` 桩文件路径 `D:\code\compare\.aiwork` 不存在）。
- 变量设置：AIWORK_DIR=`D:\code\demo\.aiwork`，REQ_ID=`1`，DEV_MODE=`澄清模式`，REPO_DIR=`D:\code\demo`，KNOWLEDGE_DIR 为空，FEATURES 为空，REQ_DIR=`D:\code\demo\.aiwork\openspec\changes\1\`，REQ_LOG_DIR=`D:\code\demo\.aiwork\logs\1\`。
- 需求文件：`.aiwork/docs/reqmts/current/demo.md`（WeBox 企业员工餐食订购平台）。
- 知识仓库处理步骤：KNOWLEDGE_DIR 为空，跳过。
- 创建过程日志目录 `.aiwork/logs/1/` 与 process-log.md。
- 工具检查：openspec、node、mvn、java(JDK17) 均可用。
- 读取规则：architecture-rule.md、finance-security-rule.md。

## 2026-12-19 Implementation

- OpenSpec 澄清模式产物完成并通过 `openspec status --change 1` 校验：proposal、6 个 capability specs（user-auth/daily-menu/shopping-cart/order-management/dietary-preferences/admin-console）、design、implementation-plan、tasks。
- 后端实现（backend/）：Java 17 + Spring Boot 3.2.5 + MyBatis 注解 + MySQL 独立进程；分层 controller→service→repo→dao；`Result`/`PageView`；BigDecimal + HALF_UP（MoneyUtils）；BCrypt 密码哈希；opaque session token（`Authorization: Bearer`）；`AuthInterceptor` 校验登录与 `/api/admin/**` ADMIN 角色；进程内 `MenuCache` TTL 60s 主动失效；`CutoffPolicy`（Asia/Shanghai，Lunch 10:00 / Dinner 15:00）；订单事务内用户行锁、idempotencyKey 唯一索引幂等、有效订单唯一、单笔 5 份上限、服务端选项/金额重算、条件 UPDATE 原子扣库存、取消/管理员取消回补库存。
- 修复：`PreferenceService.save` 将枚举解析 `IllegalArgumentException` 包装为 `BusinessException(VALIDATION_ERROR)`；`DishMapper.listDailyMenuRows` 查询列别名修正为 `m.id/m.dish_id + d.name AS dish_name + d.description AS dish_description`（端到端冒烟测试发现菜单列表 id/name/description 为空的真实缺陷）。
- 后端单测（JUnit 5 + Mockito，不依赖数据库）：`mvn test` 55 个用例全部通过（Result、CutoffPolicy、AuthService、AuthInterceptor、PreferenceService、RecommendationService、MenuService、OrderService、AdminService）。
- 前端实现（frontend/）：Next.js 14 App Router + React 18 + TypeScript；`next.config.mjs` 将 `/api`、`/images`、`/uploads` 代理到后端（`BACKEND_URL` 可覆盖）；登录/注册/角色跳转与持久登录；员工端菜单（卡片、搜索≤50、菜系多选、Recommended for Me 高亮与英文推荐理由、售罄、详情弹窗选配实时计价、过敏原确认弹窗、5 份上限）、偏好设置、购物车（localStorage 按用户隔离、同菜品不同配置分行）、结算（日期/餐次/历史地址、截单自动切换提示、预算超限提醒、View Existing Order、幂等键）、订单成功/列表/详情/取消；Console（角色守卫、看板、菜品管理含图片上传/上下架/过敏原/选项组、每日菜单默认次日、订单筛选与状态流转）。
- 前端 `npm run build` 构建成功（16 个路由）。
- 文档：根 `README.md` 包含 JDK 17 + Maven + 独立 MySQL 8（建库/环境变量）+ Spring Boot + Next.js 完整本地启动步骤、演示账号与规则说明。
- 端到端冒烟验证：使用独立临时 MySQL 8 实例（port 3307，独立 datadir，退出后已清理）+ 后端 jar（8080）+ Next.js 生产服务（3000）。API 冒烟 42/42 通过：登录/角色/401/403、菜单与多选筛选/关键词/长度校验/图片、菜品 CRUD/上下架/图片上传、每日菜单设置、偏好与非法过敏原校验、推荐理由、截单自动切换（当日 19:40 提交当日 Lunch → 次日 Lunch）、服务端含加料计价（Beef Burger + Cheese = 41.00）、幂等重试、重复有效订单拒绝、6 份超限拒绝、库存扣减与取消回补、管理员确认/完成/非法流转拒绝、看板统计、注册/重复邮箱/弱密码/错误密码、登出失效；前端 12 个页面 HTTP 200、`/api` 代理登录与 `/images` 静态图片代理正常，并已验证前端构建产物启动。验证结束已停止临时服务并清理 `.smoke` 临时目录。
