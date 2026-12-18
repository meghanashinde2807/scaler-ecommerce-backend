
# E-Commerce Backend Application

A production-oriented E-Commerce Backend REST API built using Java 17, Spring Boot 3.5.7, Spring Security, MySQL, Redis, Stripe, and Docker.

The application provides secure authentication, product and category management, shopping cart operations, order processing, payment integration, refunds, customer reviews, caching, and application monitoring.

## Key Features

- JWT-based authentication and role-based authorization.
- Product and category management.
- Shopping cart and order management.
- Inventory and stock management.
- Stripe Checkout payment integration.
- Stripe webhook event processing.
- Idempotent payment and refund operations.
- Payment reconciliation.
- Redis-based product caching.
- Prometheus metrics and Grafana dashboards.
- Swagger / OpenAPI documentation.
- Automated unit and integration tests.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Programming language |
| Spring Boot 3.5.7 | Backend framework |
| Spring Security | Authentication and authorization |
| JWT | Stateless authentication |
| Spring Data JPA | Database operations |
| Hibernate | ORM |
| MySQL 8.4 | Relational database |
| Redis 7 | Caching |
| Stripe | Payment processing |
| Docker | Containerization |
| Docker Compose | Multi-container orchestration |
| Prometheus | Metrics collection |
| Grafana | Monitoring dashboards |
| Spring Boot Actuator | Health checks and metrics |
| Swagger / OpenAPI | API documentation |
| Maven | Build and dependency management |
| JUnit 5 and Mockito | Automated testing |

## Application Modules

### 1. Authentication and Authorization
- Customer and administrator registration.
- User login and JWT token generation.
- Stateless authentication.
- Role-based access control.
- BCrypt password encryption.
- Protected API endpoints.

### 2. Product and Category Management
- Create, update, delete, and retrieve products.
- Category management.
- Product pagination and filtering.
- Product search using repository specifications.
- Redis product caching.

### 3. Shopping Cart
- Add products to cart.
- Update product quantities.
- Remove products from cart.
- Retrieve customer cart details.
- Role-based access control.

### 4. Order Management
- Place customer orders.
- Retrieve customer order history.
- Retrieve order details.
- Update order status.
- Inventory and stock management.
- Transactional order processing.

### 5. Payment and Refund Management
- Stripe Checkout integration.
- Payment status tracking.
- Stripe webhook event processing.
- Idempotency key support.
- Refund processing.
- Duplicate webhook event protection.
- Payment reconciliation.
- Payment and refund status tracking.

### 6. Customer Profile
- Retrieve customer profile.
- Update customer profile.
- Authenticated profile management.

### 7. Reviews and Ratings
- Submit product reviews.
- Retrieve product reviews.
- Update reviews.
- Delete reviews.
- Review validation and authorization.

### 8. Caching
- Redis-based product caching.
- Cache retrieval and storage.
- Cache eviction when products are updated.
- Improved performance for frequently accessed products.

### 9. Monitoring and Observability
- Spring Boot Actuator health checks.
- Application and JVM metrics.
- Prometheus metrics collection.
- Grafana dashboards.
- Database and Redis health indicators.

## System Architecture

The application follows a layered architecture.

```mermaid
flowchart TD
    A[Client / Swagger UI] --> B[Spring Security]
    B --> C[JWT Authentication Filter]
    C --> D[REST Controllers]
    D --> E[Service Layer]
    E --> F[Repository Layer]
    F --> G[(MySQL Database)]
    E --> H[(Redis Cache)]
    E --> I[Stripe Payment Gateway]
    I --> J[Stripe Webhooks]
    J --> E
    E --> K[Actuator Metrics]
    K --> L[Prometheus]
    L --> M[Grafana]
```

### Application Layers

- Controller Layer: Handles incoming REST API requests.
- Service Layer: Contains business logic.
- Repository Layer: Handles database operations.
- Entity Layer: Defines database entities.
- DTO Layer: Handles request and response objects.
- Security Layer: Handles JWT authentication and authorization.
- Configuration Layer: Manages application configuration and integrations.

## Docker Architecture

The application runs using Docker Compose.

| Container | Technology | Port |
|---|---|---|
| ecommerce-app | Spring Boot | 8081 |
| ecommerce-mysql | MySQL 8.4 | 3307 |
| ecommerce-redis | Redis 7 | 6380 |
| ecommerce-prometheus | Prometheus | 9091 |
| ecommerce-grafana | Grafana | 3001 |

### Application URLs

| Service | URL |
|---|---|
| Backend Application | http://localhost:8081 |
| Swagger UI | http://localhost:8081/swagger-ui/index.html |
| OpenAPI Documentation | http://localhost:8081/v3/api-docs |
| Application Health | http://localhost:8081/actuator/health |
| Prometheus Metrics | http://localhost:8081/actuator/prometheus |
| Prometheus Dashboard | http://localhost:9091 |
| Prometheus Targets | http://localhost:9091/targets |
| Grafana Dashboard | http://localhost:3001 |

## API Modules

The REST API provides endpoints for:

| Module | Base Path |
|---|---|
| Authentication | `/api/auth` |
| User Registration | `/api/users` |
| Products | `/api/products` |
| Categories | `/api/categories` |
| Shopping Cart | `/api/cart` |
| Orders | `/api/orders` |
| Payments | `/api/payments` |
| Stripe Webhooks | `/api/webhooks/stripe` |
| Reviews | `/api/reviews` |

Refer to Swagger UI for the complete endpoint list, request parameters, schemas, and response codes.

## Security

The application implements:

- Stateless JWT authentication.
- BCrypt password hashing.
- Role-based authorization for CUSTOMER and ADMIN.
- Protected business APIs.
- Public authentication and Stripe webhook endpoints.
- Public application health and Prometheus endpoints.
- Environment-based configuration for sensitive credentials.

Sensitive configuration such as database passwords, JWT secrets, and Stripe credentials must not be committed to GitHub.

## Payment Processing

Stripe Checkout is used to process payments.

The payment workflow includes:

1. Customer initiates checkout.
2. Backend validates the order and customer.
3. Backend creates a Stripe Checkout session.
4. Customer completes payment through Stripe.
5. Stripe sends webhook events to the backend.
6. Backend verifies and processes payment events.
7. Payment and order statuses are updated.
8. Payment reconciliation handles pending payment records.

Refund processing supports idempotency and refund status tracking.

## Running the Application

### Prerequisites

- Java 17 or later.
- Maven.
- Docker Desktop.
- Git.
- Stripe test account for payment testing.

### Clone Repository

```bash
git clone https://github.com/meghanashinde2807/scaler-ecommerce-backend.git

cd scaler-ecommerce-backend
```

### Environment Configuration

Create a `.env` file in the project root.

Configure the required database, JWT, Redis, and Stripe environment variables according to the application's configuration.

Use your own credentials and Stripe test keys.

**Important:** Never commit `.env`, database passwords, JWT secrets, or Stripe secret keys to GitHub.

### Start Application Using Docker

```bash
docker compose up -d --build
```

### Verify Running Containers

```bash
docker compose ps
```

### Check Application Health

```bash
curl http://localhost:8081/actuator/health
```

### Stop Application

```bash
docker compose down
```

To remove containers and the associated named volumes, use the appropriate volume-removal command only when you intentionally want to delete persisted data.

## Redis Cache Verification

Check Redis connectivity:

```bash
docker exec ecommerce-redis redis-cli PING
```

Expected response:

```text
PONG
```

List cached keys:

```bash
docker exec ecommerce-redis redis-cli --scan
```

Example product cache key:

```text
products::1
```

## Monitoring

Prometheus collects application metrics exposed through Spring Boot Actuator.

Grafana provides dashboards for monitoring application performance and metrics.

Monitoring components:

- Application health.
- JVM metrics.
- HTTP request metrics.
- Custom e-commerce business metrics.
- Payment and order metrics.

## Testing

The project includes automated tests using JUnit 5 and Mockito.

Run the complete test suite:

```bash
mvn clean test
```

Latest verified test results:

| Metric | Result |
|---|---:|
| Tests executed | 158 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Build status | SUCCESS |

## GitHub Repository

Source code:

https://github.com/meghanashinde2807/scaler-ecommerce-backend

## Future Enhancements

- Cloud deployment.
- CI/CD pipeline.
- Additional integration and performance testing.
- Advanced monitoring and alerting.

## Author

**Meghana Shinde**

Java Backend Developer

Skills: Java | Spring Boot | REST APIs | Spring Security | MySQL | Redis | Stripe | Docker | Prometheus | Grafana
