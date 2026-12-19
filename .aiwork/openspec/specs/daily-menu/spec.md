# daily-menu Specification

## Purpose
TBD - created by archiving change 1. Update Purpose after archive.

## Requirements

### Requirement: Daily menu display
The authenticated employee's home page SHALL display the current day's available menu as cards. Each card SHALL include the dish image, name, price (to the cent, e.g. `¥22.50`), and category tag. Dishes set offline SHALL NOT be visible to employees.

#### Scenario: View daily menu
- **WHEN** an employee opens the menu page
- **THEN** the system shows only on-shelf dishes scheduled for the current day with image, name, price, and category

#### Scenario: Sold-out dish
- **WHEN** a scheduled dish has zero remaining daily supply
- **THEN** the dish is shown as unavailable and cannot be added to cart

### Requirement: Dish detail and custom options
Clicking a dish card SHALL open a detail view with description, protein source, allergens, spice level, and customization options. Option groups may be required or optional and may add extra cost; the displayed price SHALL update in real time when selections change.

#### Scenario: Required option not selected
- **WHEN** a dish has a required option group and the employee has not selected an option
- **THEN** the dish cannot be added to cart until a required selection is made

#### Scenario: Price updates with options
- **WHEN** an employee selects add-ons with extra cost
- **THEN** the displayed price increases by the sum of selected option prices using exact decimal arithmetic

### Requirement: Category multi-select filter
The menu page SHALL support filtering by multiple cuisine categories (`Chinese`, `Western`, `Japanese`, `Light Meal`, `Korean`, `Southeast Asian`).

#### Scenario: Multi-category filter
- **WHEN** an employee selects both `Chinese` and `Japanese`
- **THEN** the menu shows dishes in either category

### Requirement: Dish search
The menu page SHALL support searching dishes by keyword matching dish name or description.

#### Scenario: Search by name or description
- **WHEN** an employee enters a keyword in the search box
- **THEN** the menu shows dishes whose name or description contains the keyword

### Requirement: Menu read performance
The menu data SHALL remain responsive with a growing dish catalog (currently about 50 dishes) and high traffic during the 9:30-10:00 peak.

#### Scenario: High-concurrency reads
- **WHEN** many employees load menus concurrently during peak hours
- **THEN** menu reads are served via an in-process TTL cache (invalidated on dish/daily-menu/stock changes) without duplicating database load unsafely
