# shopping-cart Specification

## Purpose
TBD - created by archiving change 1. Update Purpose after archive.

## Requirements

### Requirement: Cart item management
Employees SHALL be able to add dishes to a cart, increment quantity of the same item, adjust quantities, and remove items. A dish with customization options SHALL treat each distinct option combination as a separate line item.

#### Scenario: Add same dish repeatedly
- **WHEN** an employee adds the same dish with the same options again
- **THEN** its cart quantity increases by one

#### Scenario: Different options are separate lines
- **WHEN** an employee adds the same dish with two different customization combinations
- **THEN** the cart shows two separate line items with their selected options

### Requirement: Real-time cart total
The cart SHALL display the selected customization options per line item and compute the total price in real time, including option surcharges.

#### Scenario: Total reflects options and quantity
- **WHEN** cart items or quantities change
- **THEN** each line's subtotal (unit price plus options times quantity) and the cart total update immediately using exact decimal arithmetic

### Requirement: Allergen warning on add to cart
When an employee adds a dish containing an allergen they have flagged in dietary preferences, the system SHALL prompt a confirmation dialog (English, e.g. `This dish contains an allergen you flagged: [Egg]. Add anyway?`) and allow the employee to proceed or cancel. Dishes SHALL NOT be hidden automatically.

#### Scenario: Allergen warning shown
- **WHEN** an employee with flagged allergen `Egg` adds a dish containing `Egg`
- **THEN** the system shows the allergen confirmation dialog before adding

#### Scenario: Employee proceeds despite allergen
- **WHEN** the employee confirms `Add anyway?`
- **THEN** the dish is added to the cart

### Requirement: Per-order quantity limit
Each order SHALL contain at most 5 meal portions in total (sum of quantities, not distinct dishes). Once the limit is reached, add-to-cart on the menu and the "+" button in the cart SHALL be disabled with an explanation.

#### Scenario: Limit reached
- **WHEN** the cart total quantity reaches 5
- **THEN** the system disables adding more portions and displays the reason

#### Scenario: Total portions exceed limit
- **WHEN** cart has 3 portions of one dish and the employee attempts to add 3 portions of another
- **THEN** the system blocks the addition exceeding 5 total portions
