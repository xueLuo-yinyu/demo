# WeBox — Employee Meal Ordering Platform

WeBox is an internal meal ordering platform for employees with an admin **Console**. Employees browse the daily menu with real-time stock updates, configure dishes with options, manage a cart, place orders, track/cancel orders, set dietary preferences, and ask an AI meal assistant for streamed recommendations. Administrators manage dishes, daily menus and stock, orders, and view an order-driven dashboard.

- **Backend**: Java 17, Spring Boot 3, Maven, MyBatis, standalone MySQL 8
- **Frontend**: Next.js 14 (App Router), React 18, TypeScript
- **Cache**: in-process TTL cache (Redis is not required)
- **AI**: OpenAI-compatible streaming LLM endpoint configured via environment variables

## Prerequisites

- JDK 17 (`java -version`)
- Maven 3.9+
- MySQL 8.x running as a standalone server process (no embedded databases)
- Node.js 18+ and npm

## 1. Prepare MySQL

Start your local MySQL 8 server, then create the database:

```sql
CREATE DATABASE webox CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Optionally create a dedicated user:

```sql
CREATE USER 'webox'@'%' IDENTIFIED BY 'webox123';
GRANT ALL PRIVILEGES ON webox.* TO 'webox'@'%';
FLUSH PRIVILEGES;
```

Tables (`schema.sql`) and seed data (`data.sql` + `DataInitializer`) are created automatically on backend startup, including:

- 9 seed dishes with allergen and option data (images served from `/images/seed/`)
- Today's daily menu with 50 portions of stock per dish
- Demo accounts (created idempotently with BCrypt-hashed passwords):
  - Admin: `admin@webox.local` / `Admin123`
  - Employee: `employee@webox.local` / `Employee123`

## 2. Start the Backend (Spring Boot)

Defaults connect to `localhost:3306/webox` as `root` with the password shown below. Override with environment variables when needed:

| Variable | Default   | Description |
| ---- |-----------| ---- |
| `DB_HOST` | `localhost` | MySQL host |
| `DB_PORT` | `3306`    | MySQL port |
| `DB_NAME` | `webox`   | Database name |
| `DB_USERNAME` | `root`    | MySQL username |
| `DB_PASSWORD` | `684213975`    | MySQL password |
| `SERVER_PORT` | `8080`    | Backend HTTP port |
| `UPLOAD_DIR` | `./uploads` | Directory for uploaded dish images |
| `STOCK_STREAM_TIMEOUT_SECONDS` | `1800` | Real-time stock SSE connection timeout (seconds) |
| `LLM_BASE_URL` | `https://api.deepseek.com/v1` | OpenAI-compatible LLM API base URL |
| `LLM_MODEL` | `deepseek-chat` | LLM model ID |
| `LLM_API_KEY` | (empty) | LLM API key (required for the AI assistant) |
| `LLM_TIMEOUT_SECONDS` | `60` | LLM request read timeout (seconds) |

### Configure the AI meal assistant (LLM)

The AI assistant calls an OpenAI-compatible `POST {LLM_BASE_URL}/chat/completions` endpoint with streaming enabled. Set the key only through the `LLM_API_KEY` environment variable at runtime — never commit or hardcode it. The backend never returns or logs the key. If `LLM_API_KEY` is empty or the upstream service fails, the AI panel shows an English error message and the menu/ordering flow continues to work.

Windows (Git Bash / PowerShell example with env vars):

```bash
cd backend
mvn spring-boot:run
```

With a database password and LLM key:

```bash
cd backend
DB_USERNAME=root DB_PASSWORD=your_password LLM_API_KEY=your_api_key_here mvn spring-boot:run
```

PowerShell:

```powershell
cd backend
$env:DB_PASSWORD = "your_password"
$env:LLM_API_KEY = "your_api_key_here"
mvn spring-boot:run
```

Optional overrides: `LLM_BASE_URL` (defaults to `https://api.deepseek.com/v1`) and `LLM_MODEL` (defaults to `deepseek-chat`).

Or build and run the jar:

```bash
cd backend
mvn clean package -DskipTests
java -jar target/webox-backend-1.0.0.jar
```

The API is available at `http://localhost:8080`.

## 3. Start the Frontend (Next.js)

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:3000`. The frontend proxies `/api`, `/images`, and `/uploads` to `http://localhost:8080` (override with the `BACKEND_URL` environment variable).

Production build:

```bash
cd frontend
npm run build
npm start
```

## 4. Run Backend Tests

Unit tests use JUnit 5 + Mockito and do not require a running database:

```bash
cd backend
mvn test
```

## Key Behavior Notes

- **Authentication**: opaque session tokens persisted in `user_sessions`; send `Authorization: Bearer <token>`. Tokens survive page refresh via `localStorage`. Employees cannot access `/api/admin/**` (403).
- **Ordering rules** (timezone `Asia/Shanghai`):
  - Lunch cutoff is 10:00, Dinner cutoff is 15:00. Past a cutoff, orders auto-switch to the nearest bookable meal period: Dinner of the same day before 15:00, otherwise Lunch of the next day.
  - Maximum 5 portions per order (total quantity across items).
  - One active (`Pending` or `Confirmed`) order per employee per delivery date and meal period.
  - Order creation is idempotent via `idempotencyKey`; prices, option surcharges, and stock are validated and deducted atomically on the server.
- **Allergens**: flagged allergens trigger a confirmation modal when adding a dish to the cart; dishes are not filtered out.
- **Real-time stock**:
  - Dishes with 1–3 portions remaining are marked low stock; sold-out dishes (0 remaining) cannot be ordered.
  - The menu page subscribes to `GET /api/menu/stock/stream?date=YYYY-MM-DD` (SSE with Bearer token) for the initial stock snapshot and live updates after orders, cancellations, and admin menu changes; the connection reconnects automatically when dropped. No manual refresh is needed.
  - Order submission re-validates stock atomically, aggregates repeated dish lines, and returns every insufficient dish (`code=INSUFFICIENT_STOCK`, `data.items[]`) so the checkout page can show what to adjust.
  - Cancelling or changing an order's status uses conditional updates so stock is restored at most once.
- **AI meal assistant**:
  - Available from the menu page. Enter an English request (1–500 characters) or use a quick prompt.
  - Candidates are restricted on the server to today's on-shelf, non-sold-out dishes that do not contain your flagged allergens and were not ordered in your last 7 days of non-cancelled orders.
  - Recommendations stream as dish cards with personalized English reasons via `POST /api/menu/ai/recommendations` (SSE events: `recommendation`, `done`, `error`). Cards can be added to the cart directly, or open the options modal when a dish has required options.
- **Console dashboard**:
  - Shows today's overview (orders, revenue excluding cancelled orders, completed, pending = Pending + Confirmed, cancelled), Top 10 dishes bar chart, Lunch vs Dinner distribution, 7-day order/revenue trend, and low-stock warnings (remaining ≤ 3, including sold out).
  - Data comes from real orders and today's daily menu. The page supports manual Refresh and 15-second auto-refresh (toggleable).
- **Console**: log in as an admin; the Console is at `/console` with Dashboard, Dishes, Daily Menu, and Orders pages. Image uploads accept jpg/jpeg/png/webp and are stored under `backend/uploads`.
- All user-facing content is in English; prices are displayed in `¥` with two decimals.
