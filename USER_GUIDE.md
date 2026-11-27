# HealthDekho User Guide

This guide covers the customer and operator workflows and explains which business checks pass or fail in the current prototype. A “pass” means the application accepts the action; it is not a guarantee of insurance coverage or a real-world claim decision.

## Start the application

1. Configure the local values in `.env`. Replace the `CUSTOMER_PASSWORD` placeholder with a local password. All seeded customers use that shared password.
2. Start the backend from the repository root:

   ```powershell
   mvn -f backend\pom.xml spring-boot:run
   ```

   The `dev` profile loads `.env`, then initializes the local PostgreSQL database using [`schema.sql`](backend/src/main/resources/schema.sql) and [`data.sql`](backend/src/main/resources/data.sql).
3. In another terminal, start the frontend:

   ```powershell
   npm --prefix frontend ci
   npm --prefix frontend run dev
   ```

4. Open <http://localhost:5173>. The backend runs on port 8080 by default.

## Sign in

### Customer accounts

Use any seeded customer email:

- `rahul@gmail.com`
- `priya@gmail.com`
- `amit@gmail.com`
- `neha@gmail.com`
- `vikas@gmail.com`

All use the `CUSTOMER_PASSWORD` value from `.env`. Customer sign-up is not available; the account must already exist in the database.

### Operator account

Use the operator email and password configured in `.env` (`OPERATOR_EMAIL` and `INSURANCE_ADMIN_PASSWORD`). Operators can search policies and review all claims. Customers see their own dashboard, recommendations, payments, claims, and policies only.

The login session expires after one hour. Sign in again if the app asks you to.

## Customer workflows

### 1. Review your cover

After signing in, **My dashboard** shows your policies, combined sum insured, remaining premiums, and available products. Select a policy to manage its payments, or browse a product to preview registration.

Seeded products are:

| Code | Product | Term | Premium | Sum insured | Entry age |
|---|---|---:|---:|---:|---:|
| `LIFE001` | Secure Life Plan | 10 years | ₹850 monthly | ₹10,00,000 | 18–60 |
| `HEALTH001` | Health Plus Plan | 5 years | ₹1,200 monthly | ₹5,00,000 | 18–65 |
| `MOTOR001` | Motor Shield Plan | 1 year | ₹1,500 monthly | ₹5,00,000 | 18–80 |
| `HEALTH002` | Family Health Plan | 5 years | ₹2,000 monthly | ₹10,00,000 | 18–65 |

Availability depends on the customer’s database date of birth, the product’s active status and entry-age limits, and whether that customer already owns that product.

### 2. Get a recommendation

Open **Recommendations**, enter your date of birth, and optionally describe your goal and preferred term/type. The app filters the product catalog by age eligibility and products you already own before asking the configured AI provider for explanations.

- Recommendations can only include products in the eligible catalog.
- AI suitability (`HIGH`, `MEDIUM`, or `LOW`) is guidance, not an eligibility decision or premium calculation.
- If no products are eligible, the app returns no matches without calling the AI provider.
- If an eligible catalog exists but the AI provider is unavailable, the request reports an error; the app does not invent fallback recommendations.

### 3. Register a policy

From the dashboard or a recommendation, open the product, review the registration preview, choose a start date, and select **Confirm registration**.

**Accepted:** active product, start date today or later, customer age within the product’s inclusive entry-age range on the start date, and no existing policy for that same product.

**Rejected:** start date in the past, age outside the entry range, inactive/unknown product, or an existing policy for that customer and product. One customer may hold different products, but not a second policy for the same product.

The preview displays the maturity date, installment schedule, and total premium. Total premium is the installment premium multiplied by the number of installments.

### 4. Pay premiums

Open **Premium payments**, select one of your policies (or enter its policy number), select one or more unpaid installments, enter an amount, and choose a payment method. Payments are allocated to the earliest due selected installment first.

Supported methods are `UPI`, `NET_BANKING`, `CARD`, `CASH`, and `OTHER`.

| Scenario | Expected result |
|---|---|
| Positive payment for selected installments belonging to the policy | Accepted; payment history and installment status update |
| Partial payment before the grace period ends | Accepted; installment remains partially paid |
| Payment after the grace period | A 10% penalty is added to the remaining premium |
| Late payment covers the premium but not the full penalty | Rejected; the remaining premium and penalty must be settled together |
| Amount exceeds the selected installments’ outstanding balance | Rejected |
| Installment is already fully paid, selected twice, or belongs to another policy | Rejected |

The schedule shows due date, grace-period end date, current status, and payment history. An overdue installment can still be paid; the late penalty applies.

### 5. Submit a claim

Open **Insurance claims**, select one of your policies, enter a claim date (today or earlier), a positive amount and description, and indicate whether supporting documents are available. Submit the claim and check its status in claim history.

The checkbox only records whether documents are available; the current UI does **not** upload document files.

#### Claim checks

The app checks that:

1. The claim date is on or after the policy start date and before its maturity date.
2. The policy is not marked `LAPSED`.
3. Every installment due on or before the claim date has its full premium paid on or before that claim date. A later payment does not make an earlier claim date compliant. This check uses installment due dates; it does not wait until the grace period ends.
4. Supporting documents are marked available and then verified by an operator before approval.

| Scenario | Initial outcome |
|---|---|
| Policy is valid on the claim date, premiums due by that date are paid, and documents are available | `PENDING_REVIEW` |
| Same policy and premium checks pass, but documents are not available | `PENDING_DOCUMENTS` |
| Policy has not started, is matured on the claim date, or is lapsed | Automatically `REJECTED` |
| A premium due by the claim date is unpaid or underpaid | Automatically `REJECTED` |

The claim amount must be positive, but the current prototype does not enforce a maximum against the policy’s sum insured.

## Operator workflows

### Search policies

Open **Policy search**. Search using exactly one of:

- Policy number
- Customer name
- Policy number plus date of birth

Operators can search across customers. Customer sessions are restricted to that customer’s own policies. Search results provide a payment-management action.

### Review claims

Open **Insurance claims** to see all customer claims. For a non-final claim:

- Select **Approve** to verify the documents and approve the claim if the policy and premium checks pass.
- Select **Reject** to record a rejection.

If documents were not marked available when the customer submitted the claim, document verification fails; the current interface has no later upload/attachment step. Approved and rejected claims are final and cannot be reviewed again.

Claim assessment is deterministic in this prototype; claim details are not sent to an AI provider.

## Seeded examples to verify outcomes

- **Rahul Sharma — `HDK-2026-1001`**: Health Plus Plan. The seeded claim `CLM-1001` is `APPROVED`. To exercise a new successful review, submit a claim for this policy dated `2026-02-15` with documents available, then sign in as the operator and approve it. The first two installments were paid by that claim date.
- **Priya Verma — `HDK-2026-1002`**: Secure Life Plan. The seeded claim `CLM-1002` is `REJECTED`: the April installment was due by the claim date but was not paid by then.
- **Amit Kumar — `HDK-2026-1003`**: Motor Shield Plan. Use this policy to view the seeded payment schedule and payment history.

Seeded customer policy numbers and claim records are in [`data.sql`](backend/src/main/resources/data.sql). Seed inserts skip conflicting unique keys; the script also recalculates installment payment totals from recorded payments when it runs.

## Common reasons an action does not pass

- **Login fails:** check the email exists in the `customers` table and use the shared `CUSTOMER_PASSWORD` from `.env`.
- **No eligible products:** the customer may already own the available products or be outside their entry-age ranges.
- **Registration fails:** check the selected start date, age range, product active status, and existing policies.
- **Payment fails:** check installment selection, remaining balance, payment precision, and any late penalty.
- **Claim is rejected:** review policy dates/status and whether all premiums due by the claim date were already paid by that date.
- **Recommendation fails:** verify that an AI provider and its local credentials/configuration are available.
