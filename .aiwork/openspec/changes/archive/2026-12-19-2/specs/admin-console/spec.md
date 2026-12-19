## MODIFIED Requirements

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
