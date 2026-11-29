# BookIt — Database Design

Each service owns its own PostgreSQL database (see [architecture.md](architecture.md)). No foreign keys cross databases — a `user_id` in `booking_db` is just a UUID, not an FK to `auth_db`.

## Conventions

| Thing | Choice | Why |
|-------|--------|-----|
| Primary keys | `UUID` | Safe to generate in any service; IDs don't reveal how many rows exist |
| Timestamps | `TIMESTAMPTZ`, stored in UTC | No time-zone bugs between services |
| Money | `NUMERIC(10,2)` + `currency CHAR(3)` (`INR`) | Never use `double` for money — rounding errors |
| Enums | `VARCHAR` + `CHECK` constraint, mapped with `@Enumerated(EnumType.STRING)` | Readable in the DB; adding a value is an easy migration |
| Table names | plural, `snake_case` | Postgres convention |
| Migrations | Flyway, `V1__init.sql`, `V2__...` | Schema is versioned with the code |

---

## 1. auth_db (Auth service)

```mermaid
erDiagram
    users ||--o{ refresh_tokens : has
    users {
        uuid id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar role "USER | ADMIN"
        timestamptz created_at
        timestamptz updated_at
    }
    refresh_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        timestamptz expires_at
        boolean revoked
        timestamptz created_at
    }
```

- `email` is stored lower-case with a unique index.
- Only a **hash** of the refresh token is stored, so a DB leak doesn't leak working tokens.
- Logout = set `revoked = true`.

---

## 2. event_db (Event service)

```mermaid
erDiagram
    venues ||--o{ shows : hosts
    events ||--o{ shows : scheduled_as
    shows ||--o{ show_seats : has
    venues {
        uuid id PK
        varchar name
        varchar city
        varchar address
        timestamptz created_at
    }
    events {
        uuid id PK
        varchar name
        text description
        varchar category "MOVIE | CONCERT | COMEDY | SPORTS | THEATRE"
        int duration_minutes
        varchar poster_url
        timestamptz created_at
    }
    shows {
        uuid id PK
        uuid event_id FK
        uuid venue_id FK
        timestamptz start_time
        varchar status "SCHEDULED | CANCELLED | COMPLETED"
        timestamptz created_at
    }
    show_seats {
        uuid id PK
        uuid show_id FK
        varchar row_label "A, B, C..."
        int seat_number
        varchar category "SILVER | GOLD | PLATINUM"
        numeric price
        varchar currency
    }
```

- `show_seats` has a unique constraint on `(show_id, row_label, seat_number)`.
- **Seats belong to a show, not a venue.** When an admin creates a show, its seat layout (rows, seats per row, category and price per row) is generated into `show_seats`. This lets the same venue have different prices per show, and keeps the MVP simple. (A bigger system would have a reusable venue layout + per-show pricing.)
- `show_seats` does **not** store whether a seat is booked — that's the Booking service's data.
- Indexes: `shows(event_id)`, `shows(start_time)`, `venues(city)` for the browse/filter APIs.

---

## 3. booking_db (Booking service)

```mermaid
erDiagram
    bookings ||--|{ booking_seats : contains
    bookings {
        uuid id PK
        uuid user_id
        uuid show_id
        varchar status "PENDING_PAYMENT | CONFIRMED | CANCELLED | EXPIRED"
        numeric total_amount
        varchar currency
        varchar idempotency_key UK
        timestamptz expires_at
        bigint version
        timestamptz created_at
        timestamptz updated_at
    }
    booking_seats {
        uuid id PK
        uuid booking_id FK
        uuid show_id
        uuid seat_id
        varchar seat_label "e.g. B7"
        numeric price
    }
    seat_reservations {
        uuid show_id PK
        uuid seat_id PK
        uuid booking_id
        timestamptz reserved_at
    }
    outbox_events {
        uuid id PK
        varchar aggregate_id "bookingId"
        varchar event_type
        jsonb payload
        timestamptz created_at
        timestamptz published_at "null = not sent yet"
    }
    processed_events {
        uuid event_id PK
        timestamptz processed_at
    }
```

- **`seat_reservations` is the final guard against double booking.** Its primary key is `(show_id, seat_id)`, so the database itself refuses a second row for the same seat. When payment succeeds, Booking inserts one row per seat in the same transaction that marks the booking `CONFIRMED`. If the insert hits a duplicate key, the transaction rolls back. On cancellation, the rows are deleted.
- `bookings.version` is for `@Version` optimistic locking on **status changes**, so two events (e.g. a late `payment.completed` and the expiry job) can't both change the same booking.
- `booking_seats` copies the price and label at booking time, so a later price change doesn't alter past bookings.
- `idempotency_key` is unique per booking request (US-17).
- `outbox_events`: written in the same transaction as the booking; a scheduled publisher sends rows where `published_at IS NULL` to Kafka, then sets `published_at`.
- `processed_events`: IDs of Kafka events already handled, so duplicates are skipped.
- Indexes: `bookings(user_id)` for My Bookings, `bookings(status, expires_at)` for the expiry job, `outbox_events(published_at)`.

---

## 4. payment_db (Payment service)

```mermaid
erDiagram
    payments {
        uuid id PK
        uuid booking_id UK
        uuid user_id
        numeric amount
        varchar currency
        varchar status "SUCCESS | FAILED"
        varchar failure_reason
        timestamptz created_at
    }
    processed_events {
        uuid event_id PK
        timestamptz processed_at
    }
```

- `booking_id` is unique: one payment per booking, even if `booking.created` arrives twice.

---

## 5. Redis (seat holds)

Not a database table, but part of the data design.

| Key | Value | TTL | Purpose |
|-----|-------|-----|---------|
| `hold:{showId}:{seatId}` | `holdId` | 600 s | One key per held seat; created with `SET NX` so only one user can hold it |
| `holdgroup:{holdId}` | JSON: userId, showId, seatIds | 600 s | Lets the user release or book all seats of a hold together |

Seat state for the seat map = **booked** if in `seat_reservations`, else **held** if the Redis key exists, else **available**.

---

## 6. Key decisions to remember

1. **Database per service, no cross-DB foreign keys** — services stay independent; consistency between them comes from events, not joins.
2. **Redis for temporary holds, PostgreSQL for permanent reservations** — Redis is fast and expires keys automatically; Postgres gives the hard guarantee.
3. **Unique key on `(show_id, seat_id)`** — the database makes double booking impossible even if application code has a bug.
4. **Copy price and seat label into the booking** — bookings are a historical record.
5. **Outbox + processed-events tables** — no lost events, no double processing.
