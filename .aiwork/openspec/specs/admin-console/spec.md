# admin-console Specification

## Purpose
TBD - created by archiving change 1. Update Purpose after archive.

## Requirements

### Requirement: Console access and layout
Admins SHALL access the admin module labeled `Console` in English with a different navigation layout from the employee side. Employees SHALL NOT access Console.

#### Scenario: Admin opens Console
- **WHEN** an authenticated `ADMIN` logs in
- **THEN** the user enters `Console` with the admin navigation layout

### Requirement: Dish management
Console SHALL display all dishes in a table with search and category filtering, and allow creating a dish (name, description, price, category, allergens, image upload), editing a dish, and toggling on-shelf/off-shelf status. Off-shelf dishes SHALL be hidden from employees.

#### Scenario: Create dish
- **WHEN** an admin submits a new dish with required fields and an image
- **THEN** the dish appears in the management table

#### Scenario: Toggle off-shelf
- **WHEN** an admin sets a dish off-shelf
- **THEN** employees no longer see the dish on the menu

#### Scenario: Search and filter dishes
- **WHEN** an admin searches or filters by category in the dish table
- **THEN** the table shows matching dishes

### Requirement: Daily menu scheduling and stock
Console SHALL allow admins to select which dishes appear on a specified date (default next day) and set each dish's supply quantity for that date. Scheduling SHALL support both next-day and current-day menu initialization/adjustment.

#### Scenario: Schedule menu for a date
- **WHEN** an admin selects dishes and supply quantities for a date
- **THEN** the daily menu for that date reflects those dishes and stocks

### Requirement: Order handling in Console
Console SHALL allow admins to view and process orders (e.g. update status among `Pending`, `Confirmed`, `Completed`, `Cancelled`).

#### Scenario: Confirm order
- **WHEN** an admin confirms a `Pending` order
- **THEN** the order status becomes `Confirmed`

### Requirement: Business dashboard
Console SHALL provide a dashboard showing platform operating metrics derived from real orders in English: today's overview (today's order count, today's total revenue, completed/pending/cancelled order counts), top 10 dishes by quantity sold as a bar chart, Lunch vs Dinner order volume distribution, a 7-day order count and revenue trend line chart, and a low-stock warning list of current dishes with remaining stock of 3 or fewer (sold out = 0, low stock = 1 to 3). The dashboard SHALL support manual refresh and automatic periodic refresh. All monetary values MUST use exact decimal arithmetic and be displayed in `¥` to the cent.

#### Scenario: Today's overview
- **WHEN** an admin opens the dashboard
- **THEN** it shows today's total orders, today's total revenue (excluding cancelled orders), and today's completed, pending (Pending + Confirmed), and cancelled order counts in English

#### Scenario: Top 10 dishes bar chart
- **WHEN** an admin views the dish ranking
- **THEN** the dashboard displays a bar chart of up to 10 dishes sorted by quantity sold from non-cancelled orders

#### Scenario: Meal period distribution
- **WHEN** an admin views the meal period distribution
- **THEN** the dashboard compares today's non-cancelled Lunch and Dinner order counts

#### Scenario: Seven-day trend chart
- **WHEN** an admin views the trend chart
- **THEN** the dashboard displays a line chart of order count and revenue for the last 7 calendar days including today, with days without orders shown as zero

#### Scenario: Low-stock warning list
- **WHEN** an admin views the inventory warning list
- **THEN** it lists today's dishes whose remaining stock is 3 or fewer, including sold-out dishes with 0 remaining, showing each dish's remaining quantity

#### Scenario: Refresh dashboard data
- **WHEN** the admin clicks the Refresh button or waits for the automatic refresh interval
- **THEN** the dashboard reloads the latest real order statistics and updates the charts and lists

### Requirement: Seed data initialization
The system SHALL pre-load the dish catalog from `data/data.md`, dish images from `data/product_images/`, and today's orderable menu and stock seed data so orders, stock deduction, and dashboard statistics work on the demo day.

#### Scenario: Start with today's menu ready
- **WHEN** the system is initialized fresh with seed data
- **THEN** the current day's menu is available with dishes, images, prices, categories, allergens, spice levels, options, and stock
