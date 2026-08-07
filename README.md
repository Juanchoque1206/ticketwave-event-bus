# TicketWave Events

Plataforma monolítica modular (Spring Boot 4, Java 21) para gestión de eventos y venta de tickets, con un flujo unificado de **reserva + compra** basado en `TicketOrder` y un **event bus** desacoplado (en memoria o RabbitMQ).

## Arquitectura

La aplicación sigue una arquitectura hexagonal / limpia:

```
ticketwave-events/
 ├── src/main/java/com/ticketwave/
 │   ├── domain/          # Entidades, enums, puertos (repos, EventBus) y Domain Events
 │   ├── application/     # Servicios de aplicación + Use Cases (ReserveTicket, ConfirmOrder, RefundTicket, SearchEvents...)
 │   ├── infrastructure/  # Controllers, repos JPA, security/JWT, DTOs, adaptadores de bus, suscriptores, util
 │   ├── config/          # Security, JWT, OpenAPI, Cache, EventBus, DataSeeder
 │   └── modules/         # Fronteras modulares (preparación para extraer microservicios)
 ├── src/main/resources/  # application.yml, messages.properties
 └── src/test/
```

## Tecnologías

- **Java 21**
- **Spring Boot 4** (Spring Framework 7, Hibernate 7, Jackson 3)
- **Spring Data JPA** + PostgreSQL (H2 para desarrollo local)
- **Spring Security + JWT** (jjwt 0.12, BCrypt, sesiones stateless)
- **Redis** (detección de fraude, expiración de órdenes)
- **RabbitMQ** (event bus asíncrono, perfil `rabbitmq`)
- **Springdoc / Swagger UI**
- **Lombok**

## Requerimientos

- JDK 21
- Maven 3.9+
- PostgreSQL 15+ (o usa el perfil `local` con H2 embebida)
- Redis 7+ (solo en perfiles que usan Redis)
- RabbitMQ 4 (solo con el perfil `rabbitmq`)

## Perfiles

| Perfil       | Base de datos            | Cache / Redis | Event bus        |
|--------------|--------------------------|---------------|------------------|
| `local`      | H2 en memoria (create-drop) | simple (en memoria) | InMemory     |
| `test`       | H2 en memoria            | simple        | InMemory         |
| `rabbitmq`   | PostgreSQL               | Redis         | RabbitMQ         |
| *(default)*  | PostgreSQL               | Redis         | InMemory         |

## Ejecución

```bash
# Desarrollo local (H2 en memoria, sin Redis ni RabbitMQ)
mvn spring-boot:run -Dspring-boot.run.profiles=local

# Producción (PostgreSQL + Redis, configuración por variables de entorno)
DB_URL=jdbc:postgresql://localhost:5432/ticketwave-eb \
DB_USERNAME=postgres DB_PASSWORD=postgres \
REDIS_HOST=localhost REDIS_PORT=6379 \
JWT_SECRET=<secreto-de-32-bytes> \
mvn spring-boot:run

# Event bus sobre RabbitMQ
mvn spring-boot:run -Dspring-boot.run.profiles=rabbitmq
```

Swagger UI: http://localhost:8081/swagger-ui.html (el puerto se configura con `server.port`, por defecto `8081`).

### Variables de entorno

| Variable             | Default                | Descripción                              |
|----------------------|------------------------|------------------------------------------|
| `SPRING_PROFILES_ACTIVE` | `local`            | Perfil activo                            |
| `DB_URL`             | `jdbc:postgresql://localhost:5432/ticketwave-eb` | JDBC URL de PostgreSQL |
| `DB_USERNAME`        | `postgres`             | Usuario de la BD                         |
| `DB_PASSWORD`        | `postgres`             | Contraseña de la BD                      |
| `REDIS_HOST`         | `localhost`            | Host de Redis                            |
| `REDIS_PORT`         | `6379`                 | Puerto de Redis                          |
| `JWT_SECRET`         | (valor dev)            | Secreto JWT (mínimo 32 bytes)            |
| `JWT_EXPIRATION`     | `86400000`             | Expiración del token (ms)                |
| `ORDER_TTL_MINUTES`  | `15`                   | TTL de las órdenes `PENDING`             |

## Docker (dependencias externas)

```bash
# Redis (cache, bloqueo de tickets, detección de fraude)
docker run -d --name redis -p 6379:6379 redis:7-alpine

# RabbitMQ (event bus asíncrono; consola de gestión en http://localhost:15672, guest/guest)
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:4-management
```

## Event Bus

La aplicación publica y consume **domain events** a través de un puerto hexagonal `EventBus` (`publish` / `subscribe`), sin que el dominio dependa del transporte concreto.

![C3 Event Bus](./diagrams/c4model/ticketwave-c3-event-bus.drawio.svg)

### Domain Events (`com.ticketwave.domain.events`)

| Evento                   | Se publica cuando...                          |
|--------------------------|----------------------------------------------|
| `EventCreated`           | Se crea un evento                            |
| `EventUpdated`           | Se actualiza un evento                       |
| `EventCancelled`         | Se cancela un evento                         |
| `TicketOrderReserved`    | Se reserva una orden                         |
| `TicketOrderConfirmed`   | Se confirma la orden y el pago               |
| `TicketOrderCancelled`   | Se cancela una orden                         |
| `TicketRefunded`         | Se reembolsa un ticket                       |
| `PromotionApplied`       | Se aplica un código promocional              |
| `FraudDetected`          | Se detecta actividad sospechosa de fraude    |

### Transportes

- **`InMemoryEventBus`** (por defecto): entrega síncrona en el hilo de llamada. Ideal para desarrollo y tests.
- **`RabbitMQEventBusAdapter`** (perfil `rabbitmq`): publica en el exchange `ticketwave.events` (topic, durable) con binding `#` a la cola `ticketwave.events.all`, consumida vía `@RabbitListener`. La serialización usa JSON polimórfico (`JacksonJsonMessageConverter`).

### Suscriptores (`infrastructure`)

- `VenueEventSubscriber` — mantiene sincronizado el sistema de venues con eventos y órdenes.
- `NotificationEventSubscriber` — convierte eventos de ciclo de vida en notificaciones al usuario.
- `PaymentEventSubscriber` — refleja el ciclo de vida de la orden sobre el proveedor de pago.

El transporte se selecciona en `config/EventBusConfig` según el perfil; los productores (`EventService`, `TicketOrderService`, `ConfirmOrderUseCase`, `FraudService`, etc.) dependen solo del puerto `EventBus`.

## Credenciales de demostración (seed automático)

| Usuario | Contraseña | Rol   |
|---------|------------|-------|
| admin   | admin1234  | ADMIN |
| user    | user1234   | USER  |

## Endpoints principales

| Método | Ruta                          | Descripción                                        | Acceso   |
|--------|-------------------------------|----------------------------------------------------|----------|
| GET    | `/api/events`                 | Búsqueda (ciudad, artista, venue, rango de fechas) | Público  |
| GET    | `/api/events/{id}`            | Detalle de un evento                               | Público  |
| POST   | `/api/events`                 | Crear evento                                       | ADMIN    |
| PUT    | `/api/events/{id}`            | Actualizar evento                                  | ADMIN    |
| DELETE | `/api/events/{id}`            | Cancelar evento                                    | ADMIN    |
| POST   | `/api/orders`                 | Crear reserva (`TicketOrder`)                      | Usuario  |
| GET    | `/api/orders`                 | Mis órdenes                                        | Usuario  |
| GET    | `/api/orders/{orderId}`       | Detalle de orden                                   | Usuario  |
| POST   | `/api/orders/{orderId}/cancel`| Cancelar reserva antes del pago                    | Usuario  |
| POST   | `/api/payments`               | Confirmar reserva con pago (Stripe/PayPal)         | Usuario  |
| GET    | `/api/payments/order/{orderId}` | Pago de una orden                                | Usuario  |
| GET    | `/api/tickets/{id}`           | Detalle de ticket                                  | Usuario  |
| GET    | `/api/tickets/order/{orderId}`| Tickets de una orden                               | Usuario  |
| POST   | `/api/tickets/validate`       | Validar ticket QR en el venue                      | ADMIN    |
| POST   | `/api/tickets/{id}/refund`    | Reembolsar ticket                                  | Usuario  |
| POST   | `/api/users/register`         | Registro                                           | Público  |
| POST   | `/api/users/login`            | Login → JWT                                        | Público  |
| GET    | `/api/users/me`               | Perfil del usuario autenticado                     | Usuario  |
| GET    | `/api/users`                  | Listar usuarios                                    | ADMIN    |
| GET    | `/api/users/{id}`             | Detalle de usuario                                 | ADMIN    |
| GET    | `/api/notifications`          | Mis notificaciones                                 | Usuario  |
| PATCH  | `/api/notifications/{id}/read`| Marcar notificación como leída                     | Usuario  |
| POST   | `/api/promotions`             | Crear código promocional                           | ADMIN    |
| GET    | `/api/promotions`             | Promociones activas                                | Usuario  |
| GET    | `/api/fraud/check`            | Evaluación de riesgo de fraude                     | Usuario  |

## Flujo de adquisición (TicketOrder)

1. `POST /api/orders` → reserva temporal de tickets (bloqueo de capacidad en el evento) y se publica `TicketOrderReserved`.
2. `POST /api/payments` → pago simulado con Stripe/PayPal; al confirmarse se emiten los tickets digitales con código QR y se publica `TicketOrderConfirmed`.
3. `POST /api/orders/{id}/cancel` → cancela la reserva y libera capacidad (solo antes del pago) → `TicketOrderCancelled`.
4. `OrderExpiryJob` expira automáticamente las órdenes `PENDING` cuyo `expiresAt` ya pasó (TTL configurable con `ORDER_TTL_MINUTES`) y libera capacidad.

## Seguridad

- JWT bearer token emitido en `/api/users/login` y `/api/users/register`; filtro `JwtAuthenticationFilter` con sesiones stateless.
- Endpoints administrativos protegidos con `@PreAuthorize("hasRole('ADMIN')")`.
- Detección de fraude: límite de intentos por usuario/IP en Redis (`MAX_ATTEMPTS` en 10 minutos) y prevención de órdenes duplicadas; al detectar un bloqueo se publica `FraudDetected`.
- Documentación OpenAPI con esquema de seguridad `bearerAuth` para Swagger.

## Pruebas

```bash
mvn test
```

- `TicketOrderFlowIntegrationTest` — flujo completo reserva + confirmación + emisión.
- `EventBusPublishSubscribeTest` — publish/subscribe del event bus (en memoria).
