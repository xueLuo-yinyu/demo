# user-auth Specification

## Purpose
TBD - created by archiving change 1. Update Purpose after archive.

## Requirements

### Requirement: Employee registration
The system SHALL allow an employee to register with an email address and password. Email MUST be validated for format and MUST NOT be duplicated across accounts; specific company domain is NOT required. Password MUST be at least 8 characters and contain both letters and digits, and MUST be stored hashed (never plaintext).

#### Scenario: Successful registration
- **WHEN** a user registers with a valid unused email and a password of at least 8 characters containing letters and digits
- **THEN** the account is created with role `EMPLOYEE` and the user can log in

#### Scenario: Duplicate email registration
- **WHEN** a user registers with an email already registered
- **THEN** the system rejects registration and shows a clear English error message

#### Scenario: Weak password rejected
- **WHEN** a user registers with a password shorter than 8 characters or missing letters or digits
- **THEN** the system rejects registration with a clear English validation message

### Requirement: Login and session persistence
The system SHALL authenticate users with email and password, return a session/token that survives page refresh, and distinguish `EMPLOYEE` and `ADMIN` roles.

#### Scenario: Successful login
- **WHEN** a registered user submits correct credentials
- **THEN** the system establishes an authenticated session/token and redirects according to role (`EMPLOYEE` to menu, `ADMIN` to Console)

#### Scenario: Wrong credentials
- **WHEN** a user submits an invalid email or password
- **THEN** the system rejects login and displays a clear English error without revealing which field is wrong

#### Scenario: Session survives refresh
- **WHEN** a logged-in user refreshes the page
- **THEN** the user remains logged in and does not lose session state

### Requirement: Input validation and length limits
The system SHALL validate and limit all text inputs, with reasonable maximum lengths (e.g. email/address <= 200 characters, search keyword <= 50 characters), and safely handle special characters.

#### Scenario: Overlong input
- **WHEN** a user submits text exceeding the configured limit
- **THEN** the system rejects the input with an English validation message

### Requirement: Role-based access control
The system SHALL prevent employees from accessing Console admin functions while allowing admins to access them.

#### Scenario: Employee accesses Console
- **WHEN** an authenticated `EMPLOYEE` attempts to call or open a Console admin endpoint/page
- **THEN** the system denies access with an authorization error
