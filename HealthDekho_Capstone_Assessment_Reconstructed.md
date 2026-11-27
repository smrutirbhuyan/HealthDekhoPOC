# HealthDekho Insurance Management System

## Java Full-Stack with AI: Capstone Assessment

**Application:** HealthDekho Insurance Management System  
**Technology stack:** Java 21, Spring Boot 3.5.7, Spring Data JPA, PostgreSQL, Spring AI, React  
**Assessment objective:** Design and develop a full-stack, enterprise-oriented insurance management application.

> This Markdown document is the readable project copy of the reconstructed assessment. It preserves current-scope requirements FR-1 through FR-5 and the explicitly future-scope FE-1 claim requirements.

## 1. Business Scenario

HealthDekho, an insurance service provider, intends to modernize its insurance operations through a centralized web-based Insurance Management System. Manual processes for customer information, policy registration, premium collection, policy search, recommendations, and claim processing have caused operational inefficiencies, made premium compliance difficult to track, limited customer insight, and delayed claim assessment.

The application automates insurance operations and provides AI-assisted personalized product recommendations. It must demonstrate enterprise application practices, architectural separation, data integrity, business-rule enforcement, and effective frontend/backend integration.

Required capabilities:

- Customer authentication and secure application access.
- A personalized dashboard showing registered insurance policies.
- Available insurance products that the customer has not already registered for.
- AI-based policy recommendations based on customer information and preferences.
- Policy registration from product listings and AI recommendations.
- Premium payment management and payment-history tracking.
- Customer insurance policy search.

## 2. Technology and Implementation Requirements

### Backend

- Java 21 (mandatory).
- Spring Boot 3.5.7 and Spring Web for REST APIs.
- Spring Security for authentication and authorization.
- Spring Data JPA and PostgreSQL for relational persistence.
- Spring AI for AI-powered functionality.
- Bean Validation for request validation.
- Appropriate exception handling and HTTP status codes.

### Frontend

- React.js functional components and React Hooks.
- Form handling and validation.
- REST API integration using Axios.
- Search, filtering, and tabular data presentation.
- Appropriate loading indicators, success messages, and error handling.

### Architecture Guidelines

- Use a layered architecture: Controller, Service, Repository, Entity/DTO, and AI Integration.
- Use DTOs for communication between frontend and backend; do not expose JPA entities through REST APIs.
- Maintain appropriate entity relationships and database constraints.
- Keep business logic in the service layer.
- Maintain environment-specific configuration through appropriate properties.
- Apply transaction management where required.
- Persist AI-generated insurance recommendations where specified.
- AI must not replace deterministic business validation or financial calculation.

## 3. Functional Requirements

### FR-1: Customer Dashboard, Policy Discovery, and Registration

**Business objective:** Give customers a personalized dashboard to review their policies, explore available insurance products, and initiate registration for suitable products.

#### Customer Authentication

- Develop a React login interface and authenticate customers using Spring Security and configured customer credentials.
- On successful authentication, direct the customer to the dashboard.
- Display an appropriate error for invalid credentials.
- Restrict customer-specific dashboard information to the authenticated customer.

#### Customer Dashboard

- Retrieve policies associated with the authenticated customer.
- Display the following fields in a table:

| Field | Description |
| --- | --- |
| Policy Identifier | Unique policy number |
| Policy Name | Registered insurance product |
| Policy Type | Insurance category |
| Policy Term | Policy duration |
| Policy Start Date | Policy commencement date |
| Policy Maturity Date | Policy maturity date |
| Premium Frequency | Monthly, quarterly, half-yearly, or yearly |
| Premium Amount | Premium payable per installment |
| Sum Insured | Insurance coverage amount |
| Policy Status | Current policy status |

- Show an appropriate empty state when the customer has no registered policies.

#### Available Insurance Products

- Retrieve active products from PostgreSQL and the authenticated customer's existing policies.
- Exclude products already registered by the customer according to the duplicate-registration rule.
- Display remaining products in a table:

| Field | Description |
| --- | --- |
| Product Code | Unique insurance product code |
| Policy Name | Product name |
| Policy Type | Insurance category |
| Policy Term | Product duration |
| Sum Insured | Insurance coverage amount |
| Premium Frequency | Premium payment frequency |
| Premium Amount | Premium payable per installment |
| Action | Register button |

- Provide a Register action for every available product. Selecting it opens registration with that product pre-populated.

### FR-2: AI Insurance Recommendation

**Business objective:** Generate personalized, explainable recommendations using Spring AI while restricting recommendations to eligible products in the application database.

- Let customers provide one or more of: date of birth (DOB), insurance goals/preferences, preferred policy term, and insurance type where applicable.
- Calculate customer age automatically using the Java Time API.
- Retrieve active products and the customer's existing policies; exclude products the customer already owns.
- Use Spring AI to generate recommendations from customer inputs and available products. Recommendations must reference only products retrieved from the database.
- Display recommendations in a table:

| Field | Description |
| --- | --- |
| Product Code | Unique insurance product code |
| Policy Name | Recommended product |
| Policy Type | Insurance category |
| Policy Term | Product duration |
| Sum Insured | Insurance coverage amount |
| Premium Frequency | Premium payment frequency |
| Premium Amount | Premium payable per installment |
| Recommendation Reason | AI-generated rationale |
| Suitability | Fit for the customer's goals |
| Action | Register button |

- A Register action opens registration with the selected product pre-populated.
- Save generated recommendations against the customer.

#### Java 21 Expectations

Use records for request/response DTOs, `LocalDate` and Java Time APIs for dates, `Optional` for repository lookups, Stream API for filtering products and excluding existing policies, and Collectors/appropriate collection operations. Use pattern matching with `instanceof` wherever appropriate.

### FR-3: Insurance Policy Registration

**Business objective:** Register new policies and automatically calculate policy financial and date information.

#### Registration Interface

| Field | Expected behavior |
| --- | --- |
| Customer Name | Populate from the logged-in customer's details |
| Date of Birth | Populate from customer details |
| Contact Information | Populate from customer details |
| Policy Type | Retrieve from selected product |
| Policy Name | Pre-populate from selected product |
| Policy Term | Populate from selected product |
| Policy Start Date | Default to current date |
| Policy Maturity Date | Calculate from policy term |
| Premium Payment Frequency | Populate from selected product |
| Premium Amount | Retrieve from selected product |
| Sum Insured | Populate from selected product |
| Total Premium Payable | Calculate from premium amount, frequency, and policy term |

#### Business and Validation Requirements

- Validate mandatory fields before submitting.
- Ensure the customer's DOB is not in the future.
- Enforce the selected product's configured minimum and maximum entry age.
- Validate logical consistency of start and maturity dates.
- Require positive premium amount, sum insured, and policy term.
- Generate a unique policy identifier for each registration.
- Prevent duplicate registration of the same product for the same customer according to the defined business rule.
- Calculate total premium based on premium frequency and policy term.
- Generate the policy's premium installment schedule.

#### Java 21 Expectations

Use `LocalDate` and Java Time APIs for date calculations/validation, `BigDecimal` for financial calculations, `Optional` for repository lookups, and appropriate Stream API and collection operations.

### FR-4: Insurance Premium Payment Management

**Business objective:** Retrieve an existing policy, show its payment schedule, and update payment information when a customer pays.

#### Policy Search and Summary

Provide a React interface to search by unique policy identifier and display:

- Policy identifier.
- Customer name.
- Policy name and term.
- Policy start and maturity dates.
- Total premium payable, total premium paid, and total remaining premium.

#### Premium Payment Schedule

Display all installments in a table:

| Field | Description |
| --- | --- |
| Installment Number | Sequential installment number |
| Premium Amount | Scheduled premium amount |
| Due Date | Installment due date |
| Grace Period End Date | Last date of the grace period |
| Payment Status | `PAID`, `PENDING`, `PARTIALLY_PAID`, or `OVERDUE` |
| Payment Selection | Checkbox for selecting eligible pending installments |

#### Payment Processing

- Allow users to select one or multiple eligible installments and submit payment information.
- Capture the amount paid.
- On successful payment, update payment status and record payment date and transaction details.
- Apply a 10% penalty to outstanding premium when payment occurs after the one-month grace period.
- Recalculate the outstanding premium and maintain accurate payment history.
- Prevent duplicate payments against the same scheduled installment and prevent payment above the outstanding amount.
- Support partial payments where applicable.
- Mark a policy fully paid only when all applicable installments are paid.

#### Java 21 Expectations

Use records for payment request/response DTOs, `YearMonth` for payment periods, `BigDecimal` for financial calculations, switch expressions or pattern matching for payment-status processing, Stream API/collection operations for payment records, and transaction management for payment processing.

### FR-5: Customer Insurance Policy Search

**Business objective:** Retrieve customer policies by supported search criteria.

#### Search Interface

Provide fields for customer name, policy identifier, and date of birth. Support these search combinations:

- Policy identifier.
- Customer name.
- Policy identifier and date of birth.

#### Search Results

Display matching policies in a table:

| Field | Description |
| --- | --- |
| Policy Identifier | Unique policy reference |
| Customer Name | Customer's name |
| Date of Birth | Customer's date of birth |
| Policy Name | Registered product |
| Policy Type | Insurance category |
| Policy Start Date | Policy commencement date |
| Policy Maturity Date | Policy maturity date |
| Total Premium Payable | Total policy premium |
| Premium Payment Status | Current payment status |
| Total Premium Paid | Cumulative paid amount |
| Remaining Premium | Outstanding premium amount |

#### Additional Requirements

- Show an appropriate message when no records match.
- Validate search criteria before processing.
- Use efficient Spring Data JPA queries.
- Support pagination or bounded results where appropriate.

#### Java 21 Expectations

Use records for search response DTOs, Streams to transform entities into DTOs, `Collectors.groupingBy()` or other suitable collectors, `Optional` for single-record lookups, and pagination for larger result sets.

## 4. Future Enhancement

### FE-1: AI-Assisted Claim Assessment and Approval

**Future objective:** Introduce intelligent claim processing in a later release by combining deterministic business validations with AI-assisted assessment and controlled approval. FE-1 is excluded from the current implementation and assessment scope.

#### Claim Registration Interface

Capture claim identifier, policy identifier, customer identifier, claim date, claim amount, description, and whether supporting documents are available. Actual document upload, storage, and document-content analysis are not required; capture document availability and verification status only.

#### AI-Assisted Assessment

Use Spring AI tool calling to retrieve policy details and payment history, verify premium compliance as of the claim date, verify payment/default status, check document availability/verification, and generate an assessment summary based on the claim and retrieved policy/payment information.

#### Mandatory Approval Rules

- All premiums due on or before the claim date must have been paid.
- No outstanding or overdue premium may exist as of the claim date.
- The policy must be valid on the claim date.
- Mandatory supporting documents must be available and satisfy verification requirements.
- Approve only when every mandatory condition is satisfied; never approve if a condition fails.
- Possible claim statuses: `APPROVED`, `REJECTED`, `PENDING_DOCUMENTS`, and `PENDING_REVIEW`.
- Record reasons associated with the outcome.

#### Claim Persistence and Safety

Persist claim, policy, and customer identifiers; claim date/amount; document availability and verification; premium compliance; AI assessment summary; final status; approval/rejection reasons; decision timestamp; and approver/processing user where applicable. AI failure must never automatically approve a claim. AI assessments must not override mandatory rule failures. Keep AI output separate from deterministic validations, return meaningful errors, and persist the final assessment and decision.

## 5. Database Design

### Principles

- Use PostgreSQL with normalized relational tables, explicit primary/foreign keys, unique constraints, and indexes for frequently searched fields.
- Use UUID or BIGINT identifiers consistently; store money as `NUMERIC(19,2)`, dates as `DATE`, and audit timestamps as `TIMESTAMP WITH TIME ZONE`.
- Keep product master data separate from customer policy transactions. Do not duplicate premium, term, or coverage rules across transactional tables.
- Persist recommendation requests and items separately so prompts, model metadata, rationale, and selected products remain auditable.
- Claim tables belong to FE-1 and must not be required for the current assessment.

### Current-Scope Tables

Physical names may vary, while preserving the relationships, constraints, and auditability described here.

| Table | Purpose and key columns | Core constraints / indexes |
| --- | --- | --- |
| `customer` | `customer_id` PK, email, password hash, full name (120), DOB, phone (20), status, created/updated timestamps | Email unique and case-insensitively unique; DOB no later than current date; status indexed |
| `insurance_product` | `product_id` PK, product code, policy name/type, term, premium frequency/amount, sum insured, entry-age range, active | Product code unique; positive term, premium and sum insured; active indexed |
| `customer_policy` | `policy_id` PK, unique policy number, customer/product FKs, dates, frequency, premium, coverage, total payable, status, created timestamp | Unique `(customer_id, product_id)`; customer and status indexed |
| `premium_installment` | `installment_id` PK, policy FK, installment number, due/grace dates, scheduled and paid amounts, status | Unique `(policy_id, installment_number)`; positive scheduled amount and non-negative paid amount |
| `premium_payment` | `payment_id` PK, installment FK, unique transaction reference (80), payment date, amount, penalty, method, created timestamp | Positive amount; non-negative penalty; installment/payment-date indexed |
| `ai_recommendation_request` | Request PK, customer FK, goals, preferred term (50), preferred type, calculated age, model name/version, prompt version, request timestamp | Non-negative age; customer and request time indexed |
| `ai_recommendation_item` | Item PK, recommendation-request FK, product FK, rank, rationale (2,000), suitability, selected-for-registration | Unique `(recommendation_request_id, product_id)` and `(recommendation_request_id, rank_order)`; suitability HIGH/MEDIUM/LOW |

### Entity Relationships

```mermaid
erDiagram
    CUSTOMER ||--o{ CUSTOMER_POLICY : owns
    INSURANCE_PRODUCT ||--o{ CUSTOMER_POLICY : selected_for
    CUSTOMER_POLICY ||--|{ PREMIUM_INSTALLMENT : schedules
    PREMIUM_INSTALLMENT ||--o{ PREMIUM_PAYMENT : receives
    CUSTOMER ||--o{ AI_RECOMMENDATION_REQUEST : submits
    AI_RECOMMENDATION_REQUEST ||--o{ AI_RECOMMENDATION_ITEM : contains
    INSURANCE_PRODUCT ||--o{ AI_RECOMMENDATION_ITEM : recommended
```

The assessment's current-scope diagram specifies one customer to many policies and recommendation requests; one policy to many installments; one installment to many payment transactions; and recommendations that reference products from the product master. PK means primary key, FK foreign key, and UQ unique.

### Future-Enhancement Tables

Add these only when FE-1 is implemented.

| Table | Purpose | Key columns |
| --- | --- | --- |
| `insurance_claim` | Claim header and submitted information | Claim ID, unique claim number, policy/customer FKs, claim date/amount, description, document status, claim status, submitted timestamp |
| `claim_assessment` | Separates deterministic validations from AI output | Assessment ID, claim FK, premium compliance, policy validity, document verification, AI summary, model name/version, assessment timestamp |
| `claim_decision` | Records controlled approval or rejection | Decision ID, claim FK, final status, reasons, processing user ID, decision timestamp |

## 6. Illustrative Sample Data

These records are illustrative and may be used for seeding, API demonstrations, and functional testing. Password values are placeholders and must be replaced with BCrypt hashes in implementation.

### Customers

| ID | Email | Password hash placeholder | Name | DOB | Phone | Status |
| ---: | --- | --- | --- | --- | --- | --- |
| 1001 | aarav.sharma@example.com | `{bcrypt}$2a$10$sample01` | Aarav Sharma | 1990-04-15 | 9876501001 | ACTIVE |
| 1002 | meera.iyer@example.com | `{bcrypt}$2a$10$sample02` | Meera Iyer | 1985-09-22 | 9876501002 | ACTIVE |
| 1003 | rohan.verma@example.com | `{bcrypt}$2a$10$sample03` | Rohan Verma | 2000-01-10 | 9876501003 | ACTIVE |

### Insurance Products

| ID | Product code | Policy name | Type | Term months | Frequency | Premium | Sum insured | Entry age | Active |
| ---: | --- | --- | --- | ---: | --- | ---: | ---: | --- | --- |
| 201 | HD-TERM-001 | HealthDekho Secure Term | TERM | 240 | MONTHLY | 1250.00 | 5000000.00 | 18-60 | TRUE |
| 202 | HD-HEALTH-001 | HealthDekho Family Health | HEALTH | 12 | YEARLY | 18000.00 | 1000000.00 | 18-65 | TRUE |
| 203 | HD-SAV-001 | HealthDekho Smart Savings | SAVINGS | 120 | QUARTERLY | 7500.00 | 1500000.00 | 21-55 | TRUE |

### Policies

| ID | Policy number | Customer ID | Product ID | Start date | Maturity date | Frequency | Premium | Sum insured | Total premium | Status |
| ---: | --- | ---: | ---: | --- | --- | --- | ---: | ---: | ---: | --- |
| 3001 | HDP-2026-0001 | 1001 | 201 | 2026-11-20 | 2046-11-19 | MONTHLY | 1250.00 | 5000000.00 | 300000.00 | ACTIVE |
| 3002 | HDP-2026-0002 | 1002 | 202 | 2026-11-20 | 2027-11-19 | YEARLY | 18000.00 | 1000000.00 | 18000.00 | ACTIVE |

### Installments

| ID | Policy ID | Number | Due date | Grace ends | Scheduled | Paid | Status |
| ---: | ---: | ---: | --- | --- | ---: | ---: | --- |
| 4001 | 3001 | 1 | 2026-11-20 | 2026-12-20 | 1250.00 | 1250.00 | PAID |
| 4002 | 3001 | 2 | 2026-12-20 | 2027-01-20 | 1250.00 | 500.00 | PARTIALLY_PAID |
| 4003 | 3001 | 3 | 2027-01-20 | 2027-02-20 | 1250.00 | 0.00 | PENDING |
| 4004 | 3002 | 1 | 2026-11-20 | 2026-12-20 | 18000.00 | 18000.00 | PAID |

### Payments

| ID | Installment ID | Transaction reference | Payment date | Amount paid | Penalty | Method |
| ---: | ---: | --- | --- | ---: | ---: | --- |
| 5001 | 4001 | TXN-HD-000001 | 2026-11-20 | 1250.00 | 0.00 | UPI |
| 5002 | 4002 | TXN-HD-000002 | 2026-12-20 | 500.00 | 0.00 | NET_BANKING |
| 5003 | 4004 | TXN-HD-000003 | 2026-11-20 | 18000.00 | 0.00 | CARD |

### Recommendation Requests and Items

| Request ID | Customer ID | Goals | Preferred term | Preferred type | Calculated age | Model | Version | Prompt | Requested at |
| ---: | ---: | --- | --- | --- | ---: | --- | --- | --- | --- |
| 6001 | 1001 | Family income protection | 20 years | TERM | 36 | configured-chat-model | deployment-v1 | rec-v1 | 2026-11-20 10:15:00+05:30 |
| 6002 | 1003 | Health coverage for self and parents | 1 year | HEALTH | 26 | configured-chat-model | deployment-v1 | rec-v1 | 2026-11-20 10:30:00+05:30 |

| Item ID | Request ID | Product ID | Rank | Recommendation reason | Suitability | Selected |
| ---: | ---: | ---: | ---: | --- | --- | --- |
| 7001 | 6001 | 201 | 1 | Long-term protection aligned with income-replacement goal | HIGH | TRUE |
| 7002 | 6001 | 203 | 2 | Savings option supports a secondary wealth goal | MEDIUM | FALSE |
| 7003 | 6002 | 202 | 1 | Annual family health cover matches stated preference | HIGH | FALSE |

### Future-Enhancement Sample Records

These examples are FE-1 only and must not be loaded for the current assessment unless claim functionality is implemented.

| Table | Sample record |
| --- | --- |
| `insurance_claim` | Claim 8001, `CLM-2027-0001`, policy 3002, customer 1002, date 2027-03-15, amount 85000.00, documents AVAILABLE, status PENDING_REVIEW |
| `claim_assessment` | Assessment 8101 for claim 8001: premium COMPLIANT, policy VALID, documents verified TRUE; summary: “Policy and payment checks passed; manual review required.”; model deployment-v1 |
| `claim_decision` | Decision 8201 for claim 8001: APPROVED; reason “All mandatory deterministic conditions satisfied.”; user OPS-USER-101; 2027-03-16 14:30:00+05:30 |

## 7. Submission Template Reference

The assessment references `FDE_Capstone_Solution_Submission_Template.pptx` as the solution submission template. This is a separate presentation artifact, not part of this Markdown assessment.
