# ai-recommendation Specification

## Purpose
TBD - created by archiving change 2. Update Purpose after archive.

## Requirements

### Requirement: AI meal assistant entry and natural language input
The menu page SHALL provide an AI meal assistant entry where an employee can describe in English what they want to eat (for example `I want something light today`, `A high-protein low-fat lunch`, `Nothing I ate yesterday`). The input MUST be validated (non-empty, at most 500 characters) and errors SHALL be shown in English.

#### Scenario: Open AI assistant and submit a request
- **WHEN** an employee enters an English request in the AI assistant and submits it
- **THEN** the system starts streaming personalized recommendations from the LLM

#### Scenario: Invalid AI request input
- **WHEN** the employee submits an empty or over-500-character request
- **THEN** the system rejects it with a clear English validation message

### Requirement: AI recommendation candidate constraints
The system SHALL build LLM recommendation candidates exclusively from today's available dishes with remaining stock greater than zero and on-shelf status. Dishes containing any allergen flagged by the employee MUST NOT appear in AI recommendations. Dishes ordered by the employee in the last 7 days in non-cancelled orders MUST be excluded to avoid repetition. Employee dietary preferences (allergens, preferred cuisines, spice level, flavor preference, per-meal budget) SHALL be provided as personalization context.

#### Scenario: Exclude sold-out dishes
- **WHEN** a today's dish has zero remaining stock
- **THEN** the AI assistant does not recommend that dish

#### Scenario: Exclude dishes with flagged allergens
- **WHEN** the employee has flagged `Egg` and a dish contains `Egg`
- **THEN** that dish is excluded from AI recommendation candidates even if the LLM would choose it

#### Scenario: Exclude recently ordered dishes
- **WHEN** the employee ordered a dish within the last 7 days in a non-cancelled order
- **THEN** that dish is excluded from AI recommendation candidates

#### Scenario: Cancelled order does not exclude a dish
- **WHEN** the employee's only order for a dish within the last 7 days was cancelled
- **THEN** that dish remains eligible for AI recommendations

#### Scenario: No eligible dishes
- **WHEN** no dish satisfies all candidate constraints
- **THEN** the assistant returns an English message explaining that no available dishes match instead of calling the LLM

### Requirement: Streaming LLM recommendations as dish cards
The AI assistant SHALL actually call an OpenAI-compatible LLM chat completion service with streaming enabled. Recommendations SHALL be streamed incrementally to the client and rendered as dish cards (image, name, price, remaining stock, and a personalized English recommendation reason), not as plain text. The backend MUST validate recommended dish IDs against the candidate list and ignore unknown IDs.

#### Scenario: Stream recommendation cards
- **WHEN** the LLM streams recommendation lines for eligible dishes
- **THEN** the client receives each recommendation incrementally as an SSE `recommendation` event and renders a dish card with its personalized English reason before the stream completes

#### Scenario: Reject hallucinated dish
- **WHEN** the LLM returns a dish ID that is not in the eligible candidate list
- **THEN** the backend ignores it and does not send a card for that dish

#### Scenario: Recommendation stream completes
- **WHEN** the LLM finishes streaming recommendations
- **THEN** the backend sends a `done` SSE event

### Requirement: Add AI-recommended dish directly to cart
Each AI recommendation card SHALL allow the employee to add the recommended dish to the cart directly from the assistant result. Dishes without required option groups SHALL be added immediately; dishes with required option groups SHALL open the dish customization dialog so required options can be selected before adding.

#### Scenario: Add recommendation without required options
- **WHEN** the employee clicks add on a recommended dish that has no required option groups
- **THEN** the dish is added to the cart respecting the per-order quantity limit and the card reflects the action with an English toast

#### Scenario: Add recommendation with required options
- **WHEN** the employee clicks add on a recommended dish that has required option groups
- **THEN** the dish detail dialog opens for option selection before the dish is added to the cart

### Requirement: LLM configuration and failure handling
The LLM base URL, model, and API key SHALL be configured via environment variables (`LLM_BASE_URL`, `LLM_MODEL`, `LLM_API_KEY`). The API key MUST NOT be hardcoded in source, returned to clients, or written to logs. When the key is missing or the upstream LLM fails or times out, the assistant SHALL emit an English SSE `error` event without affecting menu browsing, cart, ordering, or dashboard functionality.

#### Scenario: Missing API key
- **WHEN** the server runs without `LLM_API_KEY` and an employee submits an AI request
- **THEN** the assistant returns an English error event stating the AI assistant is not configured

#### Scenario: Upstream LLM failure
- **WHEN** the LLM service returns an error or times out
- **THEN** the assistant returns an English error event and the rest of the application continues to work normally

#### Scenario: API key not leaked
- **WHEN** the assistant calls the LLM or logs errors
- **THEN** the API key is never included in logs or client responses
