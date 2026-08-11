# TicketWave Events

Modular monolithic platform (Spring Boot 4, Java 21) for event management and ticket sales, with a unified **reservation + purchase** flow based on `TicketOrder` and a decoupled **event bus** (in-memory or RabbitMQ).

## Architecture

The application follows a hexagonal / clean architecture:

```
ticketwave-events/
 ├── src/main/java/com/ticketwave/
 │   ├── domain/          # Entities, enums, ports (repos, EventBus) and Domain Events
 │   ├── application/     # Application services + Use Cases (ReserveTicket, ConfirmOrder, RefundTicket, SearchEvents...)
 │   ├── infrastructure/  # Controllers, JPA repos, security/JWT, DTOs, bus adapters, subscribers, util
 │   ├── config/          # Security, JWT, OpenAPI, Cache, EventBus, DataSeeder
 │   └── modules/         # Modular boundaries (preparation for extracting microservices)
 ├── src/main/resources/  # application.yml, messages.properties
 └── src/test/
```

## Technologies

- **Java 21**
- **Spring Boot 4** (Spring Framework 7, Hibernate 7, Jackson 3)
- **Spring Data JPA** + PostgreSQL (H2 for local development)
- **Spring Security + JWT** (jjwt 0.12, BCrypt, stateless sessions)
- **Redis** (fraud detection, order expiration)
- **RabbitMQ** (asynchronous event bus, `rabbitmq` profile)
- **Springdoc / Swagger UI**
- **Lombok**

## Requirements

- JDK 21
- Maven 3.9+
- PostgreSQL 15+ (or use the `local` profile with embedded H2)
- Redis 7+ (only in profiles that use Redis)
- RabbitMQ 4 (only with the `rabbitmq` profile)

### Prerequisites (Docker containers)

```bash
# RabbitMQ
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:4-management
```

## Profiles

| Profile     | Database                 | Cache / Redis | Event bus     |
|-------------|--------------------------|---------------|---------------|
| `local`     | H2 in-memory (create-drop) | simple (in-memory) | InMemory |
| `test`      | H2 in-memory             | simple        | InMemory      |
| `rabbitmq`  | PostgreSQL               | Redis         | RabbitMQ      |
| *(default)* | PostgreSQL               | Redis         | InMemory      |

## Running

```bash
# Local development (in-memory H2, no Redis or RabbitMQ)
mvn spring-boot:run -Dspring-boot.run.profiles=local

# Production (PostgreSQL + Redis, configured via environment variables)
DB_URL=jdbc:postgresql://localhost:5432/ticketwave-eb \
DB_USERNAME=postgres DB_PASSWORD=postgres \
REDIS_HOST=localhost REDIS_PORT=6379 \
JWT_SECRET=<32-byte-secret> \
mvn spring-boot:run

# Event bus over RabbitMQ
mvn spring-boot:run -Dspring-boot.run.profiles=rabbitmq
```

Swagger UI: http://localhost:8081/swagger-ui/index.html#/event-bus-test-controller/publishTicketOrderReserved (the port is configured with `server.port`, default `8081`).

### Environment variables

| Variable             | Default                | Description                              |
|----------------------|------------------------|------------------------------------------|
| `SPRING_PROFILES_ACTIVE` | `local`            | Active profile                           |
| `DB_URL`             | `jdbc:postgresql://localhost:5432/ticketwave-eb` | PostgreSQL JDBC URL |
| `DB_USERNAME`        | `postgres`             | Database username                        |
| `DB_PASSWORD`        | `postgres`             | Database password                        |
| `REDIS_HOST`         | `localhost`            | Redis host                               |
| `REDIS_PORT`         | `6379`                 | Redis port                               |
| `JWT_SECRET`         | (dev value)            | JWT secret (minimum 32 bytes)            |
| `JWT_EXPIRATION`     | `86400000`             | Token expiration (ms)                    |
| `ORDER_TTL_MINUTES`  | `15`                   | TTL for `PENDING` orders                 |

## Docker (external dependencies)

**Independent** containers (you can start them separately or together):

```bash
#rabbitmq
# docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:4-management

#redis
#docker run -d --name redis -p 6379:6379 redis:7-alpine
```

## Event Bus

The application publishes and consumes **domain events** through a hexagonal `EventBus` port (`publish` / `subscribe`), without the domain depending on the concrete transport.

![C3 Event Bus](./diagrams/c4model/ticketwave-c3-digital-ticket-service.drawio.svg)

### Domain Events (`com.ticketwave.domain.events`)

| Event                   | Published when...                        |
|-------------------------|------------------------------------------|
| `EventCreated`          | An event is created                      |
| `EventUpdated`          | An event is updated                      |
| `EventCancelled`        | An event is cancelled                    |
| `TicketOrderReserved`   | An order is reserved                     |
| `TicketOrderConfirmed`  | The order and payment are confirmed      |
| `TicketOrderCancelled`  | An order is cancelled                    |
| `TicketRefunded`        | A ticket is refunded                     |
| `PromotionApplied`      | A promotional code is applied            |
| `FraudDetected`         | Suspicious fraud activity is detected    |

### Transports

- **`InMemoryEventBus`** (default): synchronous delivery on the calling thread. Ideal for development and tests.
- **`RabbitMQEventBusAdapter`** (`rabbitmq` profile): publishes to the `ticketwave.events` exchange (topic, durable) with a `#` binding to the `ticketwave.events.all` queue, consumed via `@RabbitListener`. Serialization uses polymorphic JSON (`JacksonJsonMessageConverter`).

### Subscribers (`infrastructure`)

- `VenueEventSubscriber` — keeps the venue system in sync with events and orders.
- `NotificationEventSubscriber` — turns lifecycle events into user notifications.
- `PaymentEventSubscriber` — mirrors the order lifecycle onto the payment provider.

The transport is selected in `config/EventBusConfig` based on the profile; the producers (`EventService`, `TicketOrderService`, `ConfirmOrderUseCase`, `FraudService`, etc.) depend only on the `EventBus` port.

## Demo credentials (automatic seed)

| Username | Password | Role   |
|----------|----------|--------|
| admin    | admin1234| ADMIN |
| user     | user1234 | USER   |

## Main endpoints

| Method | Route                           | Description                                        | Access  |
|--------|---------------------------------|----------------------------------------------------|---------|
| GET    | `/api/events`                   | Search (city, artist, venue, date range)           | Public  |
| GET    | `/api/events/{id}`              | Event details                                      | Public  |
| POST   | `/api/events`                   | Create event                                       | ADMIN   |
| PUT    | `/api/events/{id}`              | Update event                                       | ADMIN   |
| DELETE | `/api/events/{id}`              | Cancel event                                       | ADMIN   |
| POST   | `/api/orders`                   | Create reservation (`TicketOrder`)                 | User    |
| GET    | `/api/orders`                   | My orders                                          | User    |
| GET    | `/api/orders/{orderId}`         | Order details                                      | User    |
| POST   | `/api/orders/{orderId}/cancel`  | Cancel reservation before payment                  | User    |
| POST   | `/api/payments`                 | Confirm reservation with payment (Stripe/PayPal)   | User    |
| GET    | `/api/payments/order/{orderId}` | Payment for an order                               | User    |
| GET    | `/api/tickets/{id}`             | Ticket details                                     | User    |
| GET    | `/api/tickets/order/{orderId}`  | Tickets of an order                                | User    |
| POST   | `/api/tickets/validate`         | Validate ticket QR at the venue                    | ADMIN   |
| POST   | `/api/tickets/{id}/refund`      | Refund ticket                                      | User    |
| POST   | `/api/users/register`           | Register                                           | Public  |
| POST   | `/api/users/login`              | Login → JWT                                        | Public  |
| GET    | `/api/users/me`                 | Profile of the authenticated user                  | User    |
| GET    | `/api/users`                    | List users                                         | ADMIN   |
| GET    | `/api/users/{id}`               | User details                                       | ADMIN   |
| GET    | `/api/notifications`            | My notifications                                   | User    |
| PATCH  | `/api/notifications/{id}/read`  | Mark notification as read                          | User    |
| POST   | `/api/promotions`               | Create promotional code                            | ADMIN   |
| GET    | `/api/promotions`               | Active promotions                                  | User    |
| GET    | `/api/fraud/check`              | Fraud risk evaluation                              | User    |

## Purchase flow (TicketOrder)

1. `POST /api/orders` → temporary ticket reservation (capacity lock on the event) and `TicketOrderReserved` is published.
2. `POST /api/payments` → simulated payment with Stripe/PayPal; on confirmation the digital tickets with QR code are issued and `TicketOrderConfirmed` is published.
3. `POST /api/orders/{id}/cancel` → cancels the reservation and releases capacity (only before payment) → `TicketOrderCancelled`.
4. `OrderExpiryJob` automatically expires `PENDING` orders whose `expiresAt` has passed (TTL configurable with `ORDER_TTL_MINUTES`) and releases capacity.

## Security

- JWT bearer token issued at `/api/users/login` and `/api/users/register`; `JwtAuthenticationFilter` with stateless sessions.
- Admin endpoints protected with `@PreAuthorize("hasRole('ADMIN')")`.
- Fraud detection: attempt limit per user/IP in Redis (`MAX_ATTEMPTS` in 10 minutes) and duplicate order prevention; when a block is detected, `FraudDetected` is published.
- OpenAPI documentation with `bearerAuth` security scheme for Swagger.

## Tests

```bash
mvn test
```

- `TicketOrderFlowIntegrationTest` — full reserve + confirm + issuance flow.
- `EventBusPublishSubscribeTest` — event bus publish/subscribe (in-memory).
