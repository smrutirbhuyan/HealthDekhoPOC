# HealthDekho Insurance Management

Full-stack insurance management application built with Java 21, Spring Boot 3.5.7, Spring Data JPA, PostgreSQL, Spring AI, and React. The current assessment scope includes customer and operator access, product discovery, policy recommendations, registration, premium payments, and policy search. Claim assessment is a future enhancement and is not included.

See the [HealthDekho capstone assessment](HealthDekho_Capstone_Assessment_Reconstructed.md) for the full functional requirements, architecture expectations, database design, and illustrative sample data.

## Local Setup

Install Java 21, Maven, Node.js/npm, and PostgreSQL 17. Start PostgreSQL as a local service and create the `healthdekho` database. Local datasource defaults are user `postgres` and password `postgres`; override them in the root `.env` if your PostgreSQL password differs. Spring Boot imports this file automatically. On PostgreSQL startup, Spring SQL initialization runs the repeat-safe `backend/src/main/resources/schema.sql` and conflict-safe `backend/src/main/resources/data.sql` scripts before Hibernate validates the schema. Test profiles disable SQL initialization and let Hibernate manage the H2 test schema.

`CREATE TABLE IF NOT EXISTS` does not change an existing table. When adding a column to a deployed schema, add a repeat-safe statement such as `ALTER TABLE customer ADD COLUMN IF NOT EXISTS middle_name VARCHAR(80)` to `schema.sql`; keep existing rows intact. Hibernate validation will fail startup if the database still does not match the entity mappings.

For a fresh checkout, copy `.env.example` to `.env`, set `ACTIVE_PROFILES=dev`, and then set your local database and demo passwords. The backend defaults to the `dev` profile, which uses local PostgreSQL defaults and enables demo seeding. Set `AI_PROVIDER` and the matching provider settings in `.env`; the example defaults to Bedrock. Start the backend from the repository root:

```powershell
mvn -f backend/pom.xml spring-boot:run
```

When `AI_PROVIDER=bedrock-converse`, the AWS CLI profile must already be configured locally; use `default` above or select your existing profile. Verify it with `aws sts get-caller-identity --profile default`. Its identity needs permission to invoke the selected Bedrock model. Do not put AWS credentials in `.env` or commit them. For `openai` or `azure-openai`, replace the matching placeholder key and model/deployment values instead.

In a second terminal, start the React development server:

```powershell
npm --prefix frontend ci
npm --prefix frontend run dev
```

Open `http://localhost:5173`. Vite proxies `/api` requests to the backend at `http://localhost:8080`. Sample customer emails are `aarav.sharma@example.com`, `meera.iyer@example.com`, and `rohan.verma@example.com`; use the local `DEMO_PASSWORD`.

Sample customer emails are `aarav.sharma@example.com`, `meera.iyer@example.com`, and `rohan.verma@example.com`. Their password is the local `DEMO_PASSWORD`. The operator email and password are the local values configured in `.env`.

## AI Provider

Recommendations use Spring AI's provider-neutral `ChatClient`. Set `AI_PROVIDER` to `bedrock-converse`, `openai`, `azure-openai`, or `none`; changing providers does not change recommendation business logic. The application filters products by active status, age eligibility for the submitted DOB, and existing ownership before sending its eligible catalog to the model. If the provider is unavailable, recommendation requests fail safely and do not return invented products.

- `bedrock-converse`: set `AWS_REGION` and `BEDROCK_CONVERSE_MODEL`. Locally, authentication uses the AWS SDK profile selected by `AWS_PROFILE`; when hosted, use the backend's IAM role with `bedrock:InvokeModel` permission. Never put AWS credentials in `.env`.
- `openai`: set `OPENAI_API_KEY` and `OPENAI_MODEL`. Set `OPENAI_BASE_URL` when using an OpenAI-compatible endpoint, including a compatible Azure AI Foundry deployment.
- `azure-openai`: set `AZURE_OPENAI_API_KEY`, `AZURE_OPENAI_ENDPOINT`, and `AZURE_OPENAI_DEPLOYMENT`.
- `none`: disables chat-model calls; recommendation requests with eligible products return an unavailable error.

The root `.env.example` contains placeholder examples for each provider. Replace the selected provider's placeholder values locally, and store real deployment credentials in a managed secret store.

For deployment, set `SPRING_PROFILES_ACTIVE=prod` in the hosting environment. The `prod` profile requires `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `CORS_ALLOWED_ORIGINS`, `AWS_REGION`, and `BEDROCK_CONVERSE_MODEL`. Production SQL initialization creates or safely updates the schema without dropping tables; redeployments keep existing customer, policy, payment, and recommendation data in the same database. Keep the RDS database and credentials unchanged between deployments, and back up the database before schema changes.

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

The API supports HTTP Basic for direct API clients and signed HS256 JWTs for the React app. Browser login/signup returns a JWT that the frontend stores in `localStorage` and sends as a Bearer token; refreshing restores the profile through `/api/auth/me`. Tokens expire after one hour. Signing out removes the token from this browser, but a copied token remains valid until it expires. Role changes are reflected after the token expires or the user signs in again. Never store passwords in browser storage. Because localStorage is accessible to JavaScript, an XSS vulnerability could expose the token; keep dependencies updated, avoid unsafe HTML rendering, use HTTPS, and configure a restrictive Content-Security-Policy for the deployed frontend. The development profile has a local-only signing key. Production must provide a strong, private `JWT_SECRET` of at least 32 bytes and must never reuse the development key. CORS remains restricted to the explicit `CORS_ALLOWED_ORIGINS` list. Do not expose demo accounts or local sample passwords in production.