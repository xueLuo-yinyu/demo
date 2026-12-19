# realtime-stock Specification

## Purpose
TBD - created by archiving change 2. Update Purpose after archive.

## Requirements

### Requirement: Daily stock display and low-stock indication
The daily menu SHALL display each dish's remaining supply quantity for the selected day. When a dish has 1 to 3 portions remaining, the UI SHALL show a low-stock visual indicator. When a dish has 0 portions remaining, the UI SHALL mark it as sold out and SHALL NOT allow ordering it.

#### Scenario: Display remaining stock
- **WHEN** an employee loads today's menu
- **THEN** each dish card shows its remaining portion count for today

#### Scenario: Low stock visual hint
- **WHEN** a dish has 1, 2, or 3 portions remaining
- **THEN** the dish card and dish detail show a low-stock warning style and the menu item reports `lowStock` as true

#### Scenario: Sold-out dish cannot be ordered
- **WHEN** a dish has 0 portions remaining
- **THEN** the dish is shown as sold out and cannot be added to the cart

#### Scenario: Sufficient stock has no low-stock hint
- **WHEN** a dish has more than 3 portions remaining
- **THEN** the dish is shown normally without a low-stock warning

### Requirement: Real-time stock updates
Menu stock changes SHALL be pushed to employees currently viewing the menu without manual page refresh. The system SHALL provide an authenticated stream endpoint `GET /api/menu/stock/stream` that sends an initial stock snapshot on connect and a new snapshot whenever stock changes.

#### Scenario: Receive stock update after another employee orders
- **WHEN** employee A is viewing today's menu and employee B places an order that reduces stock
- **THEN** employee A's menu updates the affected dish's remaining quantity and sold-out/low-stock state automatically without refreshing

#### Scenario: Receive stock update after cancellation
- **WHEN** an order is cancelled and its stock is restored
- **THEN** connected menu viewers receive the restored remaining quantity automatically

#### Scenario: Stream requires authentication
- **WHEN** an unauthenticated client calls `GET /api/menu/stock/stream`
- **THEN** the system rejects the request with an authorization error

#### Scenario: Initial snapshot on connect
- **WHEN** an authenticated employee opens the stock stream
- **THEN** the stream immediately sends the current stock snapshot for the requested date

### Requirement: Concurrent-safe stock deduction without overselling
Order submission MUST deduct daily stock atomically so multiple employees ordering the same dish concurrently can never reduce remaining stock below zero or oversell. If any ordered dish has insufficient stock, the entire order MUST fail and no stock may be partially deducted.

#### Scenario: Concurrent orders for the last portions
- **WHEN** two employees simultaneously submit orders whose combined quantity exceeds the remaining stock of a dish
- **THEN** at most the available quantity is sold and no order is created with oversold stock

#### Scenario: Whole-order rollback on shortage
- **WHEN** an order contains one dish with sufficient stock and another dish with insufficient stock
- **THEN** the order fails and stock for the sufficient dish remains unchanged

### Requirement: Specific insufficient-stock feedback at order submission
At order submission the system MUST re-validate stock. When stock is insufficient, the response MUST inform the employee which specific dishes are short, including the requested quantity and remaining quantity, and the checkout UI SHALL display those details and allow the employee to adjust the cart and submit again.

#### Scenario: Report all insufficient dishes
- **WHEN** an employee submits an order containing multiple dishes with insufficient stock
- **THEN** the error response lists every insufficient dish with its requested quantity and remaining quantity in English

#### Scenario: Adjust and resubmit after shortage
- **WHEN** the checkout page receives an insufficient-stock error
- **THEN** it shows the shortage details and a way to return to the cart, and the employee can adjust quantities and place a new order successfully

### Requirement: Cancellation restores stock exactly once
Cancelling an order SHALL restore the ordered quantities to the daily menu stock for the delivery date. Stock MUST be restored at most once per order even if cancellation requests arrive concurrently or from both employee and admin interfaces.

#### Scenario: Cancel restores stock
- **WHEN** an employee or admin cancels a `Pending` order
- **THEN** the ordered quantities are added back to the delivery date's daily menu stock and connected menu viewers are notified

#### Scenario: Concurrent or repeated cancellation
- **WHEN** two cancellation requests target the same order concurrently, or cancellation is attempted twice
- **THEN** only one succeeds and stock is restored exactly once; the other receives an invalid-status error
