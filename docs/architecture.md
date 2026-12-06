# BookIt — Architecture

## 1. System overview

```mermaid
flowchart LR
    UI[React SPA] -->|HTTPS + JWT| GW[API Gateway<br/>Spring Cloud Gateway]

    GW --> AUTH[Auth Service]
    GW --> EVT[Event Service]
    GW --> BKG[Booking Service]

    AUTH --> AUTHDB[(auth_db<br/>PostgreSQL)]
    EVT --> EVTDB[(event_db<br/>PostgreSQL)]
    BKG --> BKGDB[(booking_db<br/>PostgreSQL)]
    BKG --> REDIS[(Redis<br/>seat holds)]
    GW --> REDIS

    BKG -->|REST: seat & price info| EVT

    BKG <-->|events| KAFKA{{Kafka}}
    PAY[Payment Service] <-->|events| KAFKA
    NOTIF[Notification Service] -->|consumes| KAFKA

    PAY --> PAYDB[(payment_db<br/>PostgreSQL)]
    NOTIF --> MAIL[Mailpit / SMTP]
```

## 2. Services

| Service | Responsibility | Data store | Talks to |
|---------|----------------|------------|----------|
| **API Gateway** | Single entry point, routing, JWT validation, CORS, rate limiting | Redis (rate limits) | All HTTP services |
| **Auth** | Register, login, refresh tokens, roles | `auth_db` | — |
| **Event** | Venues, events, shows, seat layouts, prices | `event_db` | — |
| **Booking** | Seat holds, bookings, booking lifecycle, saga coordination | `booking_db`, Redis | Event (REST), Kafka |
| **Payment** | Mock payments, payment records | `payment_db` | Kafka |
| **Notification** | Emails for booking outcomes | none | Kafka, SMTP |

Each service owns its database (**database per service**); no service reads another's tables.

## 3. Communication

- **Synchronous (REST):** client → gateway → services; Booking → Event to read seat layout and prices.
- **Asynchronous (Kafka):** the booking/payment flow, so a slow or failed payment never blocks the booking API.

### Kafka topics

| Topic | Producer | Consumers | Key |
|-------|----------|-----------|-----|
| `booking.created` | Booking | Payment | bookingId |
| `payment.completed` | Payment | Booking | bookingId |
| `payment.failed` | Payment | Booking | bookingId |
| `booking.confirmed` | Booking | Notification | bookingId |
| `booking.cancelled` | Booking | Notification | bookingId |

Keying by `bookingId` keeps all events for one booking in order on the same partition.

## 4. Booking flow (choreography saga)

```mermaid
sequenceDiagram
    actor U as User
    participant B as Booking
    participant R as Redis
    participant K as Kafka
    participant P as Payment
    participant N as Notification

    U->>B: POST /holds (seats)
    B->>R: SET NX seat keys, TTL 10 min
    R-->>B: all acquired
    B-->>U: hold OK + expiry

    U->>B: POST /bookings (Idempotency-Key)
    B->>B: save booking PENDING_PAYMENT + outbox row
    B-->>U: 202 Accepted
    B->>K: booking.created (via outbox)

    K->>P: booking.created
    P->>P: mock charge
    alt success
        P->>K: payment.completed
        K->>B: payment.completed
        B->>B: CONFIRMED, insert seat_reservations (unique key)
        B->>K: booking.confirmed
    else failure
        P->>K: payment.failed
        K->>B: payment.failed
        B->>R: release seat holds
        B->>B: CANCELLED
        B->>K: booking.cancelled
    end
    K->>N: booking.confirmed / cancelled
    N->>U: email
```

## 5. Key design decisions

| Problem | Decision | Why |
|---------|----------|-----|
| Two users grab the same seat | Redis `SET NX` with TTL for holds + unique key on `seat_reservations(show_id, seat_id)` at confirmation; `@Version` on bookings for status changes | Fast, auto-expiring holds; DB is the final guard against double booking (see [database.md](database.md)) |
| Distributed transaction across Booking & Payment | Choreography saga with compensating action (release seats, cancel booking) | No 2PC; services stay independent |
| Event lost if service crashes after DB commit | Transactional outbox in Booking | DB write and event publish become atomic |
| Same event delivered twice | Idempotent consumers (processed-event table) | Kafka is at-least-once |
| User double-clicks "Pay" | `Idempotency-Key` header on booking creation | One request → one booking |
| Service discovery | Kubernetes Services (DNS); Docker Compose service names locally | No Eureka needed on K8s |
| Auth across services | Gateway validates JWT, forwards user id & roles as headers | Services stay simple; one place to secure |

## 6. Tech stack

- **Backend:** Java 21, Spring Boot 4.1, Spring Cloud 2025.1, Spring Security, Spring Data JPA, Spring Cloud Gateway, Spring Kafka, Flyway, Resilience4j
- **Data:** PostgreSQL, Redis, Apache Kafka (KRaft)
- **Frontend:** React, TypeScript, Vite, React Router, React Query, Tailwind CSS
- **Testing:** JUnit 5, Mockito, Testcontainers, Vitest, Playwright, k6
- **Infra:** Docker, Docker Compose, Kubernetes (kind/minikube), Helm, GitHub Actions
- **Observability:** Micrometer, Prometheus, Grafana, OpenTelemetry, Zipkin/Jaeger

## 7. Repository layout

```
bookit-platform/
├── services/
│   ├── common/          # shared DTOs, event classes
│   ├── gateway/
│   ├── auth-service/
│   ├── event-service/
│   ├── booking-service/
│   ├── payment-service/
│   └── notification-service/
├── frontend/            # React app
├── infra/
│   ├── docker/          # docker-compose files
│   └── k8s/             # manifests / Helm chart
└── docs/
```
