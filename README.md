# E-Commerce Backend Application

A full-stack-ready E-Commerce Backend REST API built using Java, Spring Boot, Spring Security, MySQL, Redis, Stripe, and Docker.

## Technologies Used

- Java 17
- Spring Boot 3.5.7
- Spring Security and JWT Authentication
- Spring Data JPA and Hibernate
- MySQL 8
- Redis
- Stripe Payment Integration
- Docker and Docker Compose
- Prometheus and Grafana
- Swagger / OpenAPI
- Maven

## Features

### 1. Authentication and Authorization
- User registration and login
- JWT-based authentication
- Role-based access control
- BCrypt password encryption

### 2. Product and Category Management
- Create, update, delete, and retrieve products
- Category management
- Pagination and filtering
- Redis caching

### 3. Shopping Cart
- Add products to cart
- Update product quantities
- Remove products from cart
- Retrieve cart details

### 4. Order Management
- Place orders
- Retrieve customer orders
- Order status management
- Stock management

### 5. Payment Integration
- Stripe Checkout integration
- Payment status tracking
- Stripe webhook processing
- Idempotency support
- Refund processing
- Payment reconciliation

### 6. Customer Profile and Reviews
- View and update customer profiles
- Submit product reviews
- Retrieve product reviews
- Review validation

### 7. Caching
- Redis-based product caching
- Cache eviction on product updates

### 8. Monitoring and Observability
- Spring Boot Actuator
- Prometheus metrics
- Grafana dashboards
- Application health monitoring

## Project Architecture

The application follows a layered architecture:

- Controller Layer
- Service Layer
- Repository Layer
- Entity Layer
- DTO Layer
- Configuration and Security Layer

## Running the Application

### Prerequisites

- Java 17 or later
- Maven
- Docker Desktop
- Git

### Clone the Repository

```bash
git clone https://github.com/meghanashinde2807/scaler-ecommerce-backend.git
cd scaler-ecommerce-backend
```

### Configure Environment Variables

Create a `.env` file in the project root.

Configure the required database, JWT, and Stripe environment variables using your own credentials.

**Never commit `.env` or expose API secrets in GitHub.**

### Start the Application

```bash
docker compose up -d --build
```

### Verify Containers

```bash
docker compose ps
```

## Application URLs

| Service | URL |
|---|---|
| Application | http://localhost:8081 |
| Swagger UI | http://localhost:8081/swagger-ui/index.html |
| OpenAPI Docs | http://localhost:8081/v3/api-docs |
| Prometheus | http://localhost:9091 |
| Grafana | http://localhost:3001 |

## API Modules

- Authentication
- Products
- Categories
- Cart
- Orders
- Payments
- Stripe Webhooks
- Customer Profile
- Reviews

## Testing

Run the test suite using:

```bash
mvn clean test
```

## Author

Meghana Shinde

Java Backend Developer | Spring Boot | REST APIs | MySQL | Redis | Docker