# order-management Specification

## Purpose
TBD - created by archiving change 1. Update Purpose after archive.

## Requirements

### Requirement: Checkout page
Employees SHALL check out from the cart with an order summary (dishes, options, quantity, subtotal including options, total), delivery date (default today), meal period (`Lunch` or `Dinner`), and delivery address (select from history or enter a new one).

#### Scenario: Default checkout values
- **WHEN** an employee opens checkout
- **THEN** the delivery date defaults to today and meal period/address can be selected or entered

### Requirement: Idempotent order submission
Submitting an order MUST create at most one order per request sequence, even if the employee clicks `Place Order` multiple times due to network latency.

#### Scenario: Double submit
- **WHEN** an employee rapidly submits the same checkout twice
- **THEN** only one order is created and both responses refer to the same order

### Requirement: Order confirmation
After successful submission the system SHALL show an order success page containing the order number and expected delivery information (delivery date, meal period, delivery address).

#### Scenario: Order success page
- **WHEN** an order is created successfully
- **THEN** the success page displays the order number, delivery date, meal period, and delivery address in English

### Requirement: Order cutoff and automatic meal switching
Lunch orders MUST be submitted before 10:00 and dinner orders before 15:00 on the same day. Past cutoff, the system SHALL automatically switch to the nearest orderable meal period: same-day dinner if before 15:00, otherwise next-day lunch.

#### Scenario: Lunch cutoff passed before dinner cutoff
- **WHEN** an employee submits a lunch order at 10:30
- **THEN** the order automatically switches to same-day `Dinner`

#### Scenario: Dinner cutoff passed
- **WHEN** an employee submits an order after 15:00
- **THEN** the order automatically switches to next-day `Lunch`

### Requirement: One active order per day and meal period
An employee SHALL have at most one active order (`Pending` or `Confirmed`) per delivery day and meal period. If an active order exists, the checkout `Place Order` button SHALL become `View Existing Order` and navigate to it.

#### Scenario: Duplicate active order blocked
- **WHEN** an employee already has a `Pending` or `Confirmed` order for the selected day and meal period
- **THEN** the checkout shows `View Existing Order` instead of allowing a new order

### Requirement: Order history, detail, and cancellation
Employees SHALL view all historical orders, open order details (options, quantity, subtotal, total), and cancel orders only when status is `Pending`. Statuses SHALL be `Pending`, `Confirmed`, `Completed`, `Cancelled`.

#### Scenario: View order detail
- **WHEN** an employee opens an order from My Orders
- **THEN** the detail shows each dish with selected options, quantity, subtotal, and total

#### Scenario: Cancel pending order
- **WHEN** an employee cancels a `Pending` order
- **THEN** the order status becomes `Cancelled` and the ordered quantities are restored to the daily supply

#### Scenario: Cancel non-pending order
- **WHEN** an employee attempts to cancel a `Confirmed`, `Completed`, or `Cancelled` order
- **THEN** the system rejects the cancellation

### Requirement: Daily supply deduction
Placing an order SHALL deduct ordered quantities from the dish's daily supply, and prevent ordering quantities exceeding remaining supply.

#### Scenario: Insufficient daily supply
- **WHEN** requested quantity exceeds the dish's remaining daily supply
- **THEN** the order is rejected with an English error message
