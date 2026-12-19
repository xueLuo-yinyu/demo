# dietary-preferences Specification

## Purpose
TBD - created by archiving change 1. Update Purpose after archive.

## Requirements

### Requirement: Allergen preferences
Employees SHALL configure flagged allergens using the fixed enum: `Peanuts`, `Dairy`, `Egg`, `Gluten`, `Soy`, `Fish`, `Shellfish`. Flagged allergens trigger the cart confirmation dialog described in `shopping-cart`; dishes are not filtered out.

#### Scenario: Save allergen preferences
- **WHEN** an employee selects `Egg` and `Dairy` and saves preferences
- **THEN** the preferences persist and apply to subsequent add-to-cart actions

### Requirement: Cuisine preferences
Employees SHALL select preferred cuisines. When the `Recommended for Me` switch is on, the menu SHALL prioritize dishes from preferred cuisines; when off, default ordering is used.

#### Scenario: Recommendation switch on
- **WHEN** the employee enables `Recommended for Me` and has preferred cuisine `Japanese`
- **THEN** `Japanese` dishes are prioritized in the menu ordering

#### Scenario: Recommendation switch off
- **WHEN** the switch is off
- **THEN** the menu uses the default order regardless of cuisine preference

### Requirement: Taste preferences
Employees SHALL configure spice preference (`None`/`Mild`/`Medium`/`Hot`) used for menu sorting/highlighting, and flavor strength preference (light/medium/rich) used as personalization input for AI recommendations.

#### Scenario: Spice preference applied
- **WHEN** an employee sets spice preference `Mild` and enables recommendations
- **THEN** matching dishes are highlighted or sorted accordingly

### Requirement: Per-meal budget
Employees SHALL set a per-meal budget range (e.g. `¥15-¥30`). When the cart total exceeds the upper bound, checkout SHALL show a warning but SHALL NOT block ordering.

#### Scenario: Cart exceeds budget
- **WHEN** the cart total exceeds the configured budget upper bound
- **THEN** checkout displays a warning and still allows `Place Order`

### Requirement: Recommended for Me
The menu page SHALL provide a `Recommended for Me` switch that sorts and highlights dishes matching the employee's preferences when enabled.

#### Scenario: Highlight matched dishes
- **WHEN** the switch is enabled
- **THEN** dishes matching preferences are highlighted with an English AI recommendation reason
