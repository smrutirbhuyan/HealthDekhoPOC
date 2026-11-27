# HealthDekho Insurance Management

Full-stack insurance management application built with Java 21, Spring Boot 3.5.7, Spring Data JPA, PostgreSQL, Spring AI, and React. It supports customer and operator access, product discovery, AI policy recommendations, policy registration, premium payments, policy search, and claim review.

Claim decisions use deterministic policy-validity, premium-compliance, and document-verification checks; claim details are not sent to the configured AI provider.

See the [HealthDekho capstone assessment](HealthDekho_Capstone_Assessment_Reconstructed.md) for the full functional requirements, architecture expectations, database design, and illustrative sample data.

For sign-in instructions and customer/operator workflows, see the [User Guide](USER_GUIDE.md).

## Local Setup

Install Java 21, Maven, Node.js/npm, and PostgreSQL. In the `dev` profile, Spring runs the supplied [`schema.sql`](backend/src/main/resources/schema.sql) and [`data.sql`](backend/src/main/resources/data.sql) against the database specified by `DATABASE_URL` before Hibernate validates the mappings. The `.env.example` targets the local `healthdekhoaws` database; if `DATABASE_URL` is unset, the application defaults to `healthdekho`. The schema uses repeat-safe `CREATE TABLE IF NOT EXISTS` statements, while seed inserts are conflict-safe. These scripts do not migrate or replace existing tables; use a fresh local database if your current tables use a different schema. Production and test profiles do not run these SQL resources; tests use an isolated H2 schema.

For local development, copy `.env.example` to `.env`, set `ACTIVE_PROFILES=dev`, and configure database credentials, `CUSTOMER_PASSWORD`, `OPERATOR_EMAIL`, and `INSURANCE_ADMIN_PASSWORD`. The `dev` profile imports `.env` from the repository root (or its parent when launched from `backend`) and creates and seeds the local database tables from the supplied SQL. Sample customer rows sign in with their email and the shared `CUSTOMER_PASSWORD`; customer signup is disabled because authentication uses the seeded customer rows. Set `AI_PROVIDER` and the matching provider settings in `.env`; the example selects Bedrock. If your shell already sets `SPRING_PROFILES_ACTIVE=prod`, override it to `dev` while developing so the production Secrets Manager configuration is not loaded. Start the backend from the repository root:

```powershell
mvn -f backend/pom.xml spring-boot:run
```

When `AI_PROVIDER=bedrock-converse`, the AWS CLI profile must already be configured locally; use `default` above or select your existing profile. Verify it with `aws sts get-caller-identity --profile default`. Its identity needs permission to invoke the selected Bedrock model. Do not put AWS credentials in `.env` or commit them. If switching to `openai` or `azure-openai`, add the matching API key and model/deployment settings described in the AI Provider section.

In a second terminal, start the React development server:

```powershell
npm --prefix frontend ci
npm --prefix frontend run dev
```

Open `http://localhost:5173`. Vite proxies `/api` requests to the backend at `http://localhost:8080`. The supplied sample customers include `rahul@gmail.com`, `priya@gmail.com`, `amit@gmail.com`, `neha@gmail.com`, and `vikas@gmail.com`; use the local `CUSTOMER_PASSWORD`.

The operator email and password are the local values configured in `.env`.

## AI Provider

Recommendations use Spring AI's provider-neutral `ChatClient`. Set `AI_PROVIDER` to `bedrock-converse`, `openai`, `azure-openai`, or `none`; changing providers does not change recommendation business logic. The application filters products by active status, age eligibility for the submitted DOB, and existing ownership before sending its eligible catalog to the model. If the provider is unavailable, recommendation requests fail safely and do not return invented products.

- `bedrock-converse`: set `AWS_REGION` and `BEDROCK_CONVERSE_MODEL`. Locally, authentication uses the AWS SDK profile selected by `AWS_PROFILE`; when hosted, use the backend's IAM role with `bedrock:InvokeModel` permission. Never put AWS credentials in `.env`.
- `openai`: set `OPENAI_API_KEY` and `OPENAI_MODEL`. Set `OPENAI_BASE_URL` when using an OpenAI-compatible endpoint, including a compatible Azure AI Foundry deployment.
- `azure-openai`: set `AZURE_OPENAI_API_KEY`, `AZURE_OPENAI_ENDPOINT`, and `AZURE_OPENAI_DEPLOYMENT`.
- `none`: disables chat-model calls; recommendation requests with eligible products return an unavailable error.

The root `.env.example` contains the local Bedrock configuration. If switching providers, add only that provider's required settings locally, and store real deployment credentials in a managed secret store.

For deployment, set `SPRING_PROFILES_ACTIVE=prod` in the hosting environment. The `prod` profile accepts database secret properties named `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` (or `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`), plus `CORS_ALLOWED_ORIGINS`, `AWS_REGION`, `BEDROCK_CONVERSE_MODEL`, `SECRET_NAME`, `CUSTOMER_PASSWORD`, and operator credentials. Use a reachable RDS endpoint in `DATABASE_URL`; `localhost` refers to the application host, not your development computer. Production SQL initialization remains disabled; provision the database schema and seed data separately before startup. Do not use a shared customer password for a public production application; replace this prototype authentication with per-customer credentials or an identity provider before launch.

## Manual AWS Hosting

The user-supplied **BMAD Activity Sprint 1 Walkthrough Guide** describes the deployment sequence. The HealthDekho adaptation is:

1. Create an AWS RDS PostgreSQL database in a private network. Allow inbound database traffic only from the Elastic Beanstalk backend security group.
2. Store database, operator, and selected AI provider secrets in AWS Secrets Manager and provide them to the backend through secure environment configuration. Set `SPRING_PROFILES_ACTIVE=prod` and `AI_PROVIDER` in the Elastic Beanstalk environment. For Bedrock, also set `AWS_REGION` and `BEDROCK_CONVERSE_MODEL`, and grant the backend instance role `bedrock:InvokeModel` for the selected model. Do not configure static AWS keys or upload a local `.env` file.
3. Configure an Elastic Beanstalk Java 21 environment. Set `SERVER_PORT=5000` and the database/operator/AI values through environment configuration. Set its health check path to `/api/health`; a healthy response is HTTP 200.
4. Build the backend locally with `mvn -f backend/pom.xml -DskipTests package`. In the Elastic Beanstalk console, upload `backend/target/insurance-management-1.0.0.jar` and confirm the environment has an HTTPS API URL. Run the backend test suite separately before production release.
5. Create a private S3 bucket and a CloudFront distribution with the bucket as its private origin. Configure CloudFront Origin Access Control so only the distribution can read the bucket, and redirect HTTP viewers to HTTPS.
6. Set `$env:VITE_API_URL` to the HTTPS API URL before building, then run `npm --prefix frontend ci` and `npm --prefix frontend run build`. In the S3 console, upload the contents of `frontend/dist` to the bucket, then create a CloudFront invalidation for `/*`.
7. Set `CORS_ALLOWED_ORIGINS` in the Elastic Beanstalk environment to the exact CloudFront origin, including scheme and host, then verify sign-in and API calls from the deployed site.

The guide's sample VPC, security-group, bucket, account, and BookMart values are examples only. Choose HealthDekho-specific AWS resources and never copy credentials. Do not enable HTTP as an accepted viewer protocol for a public customer application.

Run backend tests with `mvn -f backend/pom.xml test`; build the frontend with `npm --prefix frontend ci` followed by `npm --prefix frontend run build`.

## Security Notes

The API supports HTTP Basic for direct API clients and signed HS256 JWTs for the React app. Browser login returns a JWT that the frontend stores in `localStorage` and sends as a Bearer token; refreshing restores the profile through `/api/auth/me`. Tokens expire after one hour. All customer accounts share the environment-configured password in this schema-compatible prototype; this is not suitable for a public production service. Signing out removes the token from this browser, but a copied token remains valid until it expires. Never store passwords in browser storage. Because localStorage is accessible to JavaScript, an XSS vulnerability could expose the token; keep dependencies updated, avoid unsafe HTML rendering, use HTTPS, and configure a restrictive Content-Security-Policy for the deployed frontend. The development profile has a local-only signing key. Production must provide a strong, private `JWT_SECRET` of at least 32 bytes and must never reuse the development key. CORS remains restricted to the explicit `CORS_ALLOWED_ORIGINS` list.