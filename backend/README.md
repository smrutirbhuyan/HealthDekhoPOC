# HealthDekho backend

## Architecture

The backend uses a domain-first, layered architecture that organizes code by business feature with clear separation of concerns:

```
src/main/java/com/healthdekho/insurance/
├── HealthDekhoApplication.java          # Spring Boot entry point
├── common/                               # Shared concerns
│   ├── ApiException.java                # Unified error handling
│   └── Constants.java                   # Shared constants
├── config/                              # Application configuration
│   ├── CorsConfiguration.java
│   └── ...
├── security/                            # Authentication and authorization
│   ├── config/
│   │   ├── JwtSigningKey.java          # JWT signing key management
│   │   └── SecurityConfiguration.java
│   └── controller/
│       └── AuthController.java          # Login/signup endpoints
├── customer/                            # Customer domain
│   ├── controller/
│   │   └── CustomerController.java
│   ├── dto/
│   │   ├── CustomerRegistrationRequest.java
│   │   ├── LoginRequest.java
│   │   ├── AuthResponse.java
│   │   └── Profile.java
│   ├── entity/
│   │   └── Customer.java
│   ├── repository/
│   │   └── CustomerRepository.java
│   └── service/
│       └── CustomerService.java
├── product/                             # Product domain (insurance products)
│   ├── controller/
│   ├── dto/
│   ├── entity/
│   ├── repository/
│   └── service/
├── policy/                              # Policy domain (customer policies)
│   ├── controller/
│   ├── dto/
│   ├── entity/
│   ├── repository/
│   └── service/
├── payment/                             # Payment domain
│   ├── controller/
│   │   └── PaymentController.java
│   ├── dto/
│   │   ├── PaymentRequest.java
│   │   ├── TransactionView.java
│   │   ├── PaymentResult.java
│   │   └── ...
│   ├── entity/
│   │   └── PremiumPayment.java
│   ├── repository/
│   │   └── PremiumPaymentRepository.java
│   └── service/
│       └── PaymentService.java
├── installment/                         # Installment domain (payment schedules)
│   ├── controller/
│   ├── dto/
│   ├── entity/
│   ├── repository/
│   └── service/
└── recommendation/                      # Recommendation domain (AI-powered recommendations)
    ├── controller/
    │   └── RecommendationController.java
    ├── dto/
    │   ├── RecommendationRequestDto.java
    │   ├── RecommendationView.java
    │   └── RecommendationResult.java
    ├── entity/
    ├── repository/
    └── service/
```

### Layer Responsibilities

- **Controller**: HTTP/REST endpoints, request validation and routing
- **DTO**: Request and response models, decoupled from persistence entities
- **Entity**: JPA persistence objects mapped to database tables
- **Repository**: Data access abstraction using Spring Data JPA
- **Service**: Business logic, transactions, and orchestration
- **Common**: Shared utilities, error handling, and constants
- **Security**: Authentication (JWT), authorization, and security configuration

Each domain is self-contained and independently testable. Cross-domain concerns are handled through service dependencies, not shared persistence entities.

## Run locally

Requirements: Java 21, Maven, and PostgreSQL.

From the repository root, copy `.env.example` to `.env` only if you do not already have a local `.env`, configure the local database and required application values, then start the API:

```powershell
if (-not (Test-Path .env)) {
    Copy-Item .env.example .env
}
mvn -f backend/pom.xml spring-boot:run
```

Run backend tests with:

```powershell
mvn -f backend/pom.xml test
```

## Build for AWS Elastic Beanstalk

From the repository root, run:

```powershell
.\backend\package-ebs.ps1
```

The script runs the Maven clean package lifecycle, including tests, and creates the stable upload artifact at `backend\target\healthdekho-api.jar`. Upload that JAR to an AWS Elastic Beanstalk Java platform using Corretto 21.

Set production environment properties in Elastic Beanstalk:

| Property | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `SERVER_PORT` | `5000` |
| `SECRET_NAME` | Name or ARN of the AWS Secrets Manager secret containing the database settings |
| `AWS_REGION` | AWS region containing the secret, such as `ap-south-1` |
| `CORS_ALLOWED_ORIGINS` | Exact HTTPS origin of the deployed frontend |
| `JWT_SECRET` | A unique secret of at least 32 bytes |

Store the database connection values in the secret as JSON properties named `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`. The production profile imports that secret and uses those values to configure the datasource; do not set the three datasource values separately in Elastic Beanstalk. Grant the instance profile permission to read the secret.

Generate a random JWT secret locally, then store it directly in AWS Secrets Manager for secure injection:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $rng.GetBytes($bytes)
    [Convert]::ToBase64String($bytes)
}
finally {
    $rng.Dispose()
}
```

Do not commit the generated value or put it in a deployment document.

## Database schema

`src/main/resources/schema.sql` is the canonical PostgreSQL schema for all seven application tables. It also creates the `policy_number_seq` sequence used to generate policy numbers. Production does not execute SQL initialization; Hibernate validates the existing schema at startup. Create or update the database schema separately before deploying an application version that requires schema changes.

The script uses `CREATE TABLE IF NOT EXISTS`, which does not reshape tables already created from an older schema. Back up existing data and reconcile those tables with the canonical DDL when applying schema changes. The test suite checks the DDL against PostgreSQL-compatible H2 and validates schema-backed persistence flows.

Configure the selected AI provider and AWS region as required by the production profile. Use an Elastic Beanstalk instance profile with least-privilege permissions for AWS services such as Bedrock; do not configure static AWS keys or a local AWS profile in production. Supply database credentials and `JWT_SECRET` through AWS Secrets Manager or secure environment-property injection; do not upload `.env` files or commit credentials. Keep RDS private and allow database ingress only from the backend security group. Serve public traffic over HTTPS and restrict CORS to the frontend's exact origin.

Configure the Elastic Beanstalk health check to request `/api/health` and expect HTTP 200. This is an application health endpoint and does not verify database or AI-provider availability.
