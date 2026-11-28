# BookIt — Requirements (MVP)

## 1. Overview

BookIt is an event ticket booking platform. Users browse events, pick seats on a live seat map, hold them for a short time, pay, and get a confirmation. Admins manage venues, events and shows.

The main engineering goal is **correct seat booking under concurrency**: no seat is ever sold twice, even when many users try to book it at the same moment.

## 2. Roles

| Role  | Description |
|-------|-------------|
| Guest | Not logged in. Can browse and search events. |
| User  | Registered customer. Can hold seats, pay and manage bookings. |
| Admin | Manages venues, events, shows and seat layouts. |

## 3. User stories

### Authentication
- **US-01** As a guest, I can register with name, email and password.
  - Email must be unique; password at least 8 characters; stored hashed (BCrypt).
- **US-02** As a user, I can log in and receive an access token (JWT) and a refresh token.
- **US-03** As a user, my session is refreshed silently while the refresh token is valid.
- **US-04** As a user, I can log out.

### Browsing
- **US-05** As a guest, I can see a paginated list of upcoming events.
- **US-06** As a guest, I can filter events by city, date and category, and search by name.
- **US-07** As a guest, I can open an event and see its shows (date, time, venue).
- **US-08** As a guest, I can see the seat map for a show, with each seat marked *available*, *held* or *booked*, and its price category.

### Booking
- **US-09** As a user, I can select up to 6 seats and hold them.
  - The hold is all-or-nothing: if any seat is already held or booked, none are held.
  - Held seats are reserved for me for **10 minutes**, then released automatically.
- **US-10** As a user, I see a countdown of how long my hold lasts.
- **US-11** As a user, I can release my hold before it expires.
- **US-12** As a user, I can proceed to payment for held seats; a booking is created with status `PENDING_PAYMENT`.
- **US-13** As a user, after payment my booking becomes `CONFIRMED`, or `CANCELLED` if payment fails (seats are released).
- **US-14** As a user, I receive an email when my booking is confirmed or cancelled.
- **US-15** As a user, I can see my bookings (upcoming and past) and their details.
- **US-16** As a user, I can cancel a confirmed booking up to 2 hours before the show.
- **US-17** As a user, submitting the same booking request twice (e.g. double click, retry) creates only one booking.

### Administration
- **US-18** As an admin, I can create, edit and delete venues.
- **US-19** As an admin, I can create events (name, description, category, duration, poster URL).
- **US-20** As an admin, I can schedule shows for an event at a venue and define its seat layout (rows, seats per row, category and price per row).
- **US-21** As an admin, I cannot delete a show that has confirmed bookings.

## 4. Business rules

| ID    | Rule |
|-------|------|
| BR-01 | A seat can be in exactly one state per show: available, held, or booked. |
| BR-02 | Hold duration is 10 minutes; expired holds are released automatically. |
| BR-03 | Maximum 6 seats per booking. |
| BR-04 | A `PENDING_PAYMENT` booking that is not paid within its hold window is cancelled. |
| BR-05 | Cancellation allowed until 2 hours before show start. |
| BR-06 | Payment is mocked (configurable success rate) — no real payment provider. |

## 5. Non-functional requirements

- **Consistency:** zero double-bookings — verified by a test with 50 concurrent requests for the same seat.
- **Performance:** seat map loads in under 300 ms (p95) for a 500-seat venue on a local cluster.
- **Reliability:** no booking or payment events lost if a service restarts (outbox pattern + idempotent consumers).
- **Security:** JWT validated at the gateway; passwords hashed; secrets never committed; role-based access for admin APIs; rate limiting on public endpoints.
- **Observability:** health checks, metrics (Prometheus) and distributed tracing across services.
- **Deployability:** whole system runs with one command locally (Docker Compose) and on Kubernetes.

## 6. Out of scope (MVP)

- Real payment gateway, refunds to a card
- Discounts, coupons, loyalty points
- Recommendations and full-text search engine
- Multiple languages and currencies
- Mobile app

## 7. Definition of done (per feature)

- Code merged to `main` with tests passing
- API documented in Swagger
- Tracker updated
