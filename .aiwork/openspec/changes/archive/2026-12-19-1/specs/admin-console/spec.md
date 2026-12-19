## ADDED Requirements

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
Console SHALL provide a dashboard showing platform operating metrics (e.g. order counts, revenue, popular dishes) in English.

#### Scenario: View dashboard
- **WHEN** an admin opens the dashboard
- **THEN** the dashboard displays current order and revenue statistics using exact decimal amounts

### Requirement: Seed data initialization
The system SHALL pre-load the dish catalog from `data/data.md`, dish images from `data/product_images/`, and today's orderable menu and stock seed data so orders, stock deduction, and dashboard statistics work on the demo day.

#### Scenario: Start with today's menu ready
- **WHEN** the system is initialized fresh with seed data
- **THEN** the current day's menu is available with dishes, images, prices, categories, allergens, spice levels, options, and stock
