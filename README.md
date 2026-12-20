# Revo: Second-Hand Marketplace API

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-database-336791)
![Tests](https://img.shields.io/badge/integration_tests-30%2B-brightgreen)
![Docker](https://img.shields.io/badge/Docker-ready-2496ED)

Revo is a backend for a second-hand marketplace where people list items (books, clothes, electronics, furniture), request to buy, negotiate privately with the seller in real time, and complete the sale. It includes moderation, reviews and privacy-respecting account deletion.

It is built to be **correct under real conditions**: concurrent buyers, stolen tokens, rolled-back transactions and abusive clients are all handled and tested.

![Swagger overview](docs/images/swagger-overview.png)

## Table of contents

1. [The idea](#the-idea)
2. [Features](#features)
3. [How a sale works](#how-a-sale-works)
4. [Architecture](#architecture)
5. [Database design](#database-design)
6. [Engineering decisions](#engineering-decisions)
7. [API overview](#api-overview)
8. [Testing](#testing)
9. [Screenshots](#screenshots)
10. [Run it locally](#run-it-locally)
11. [Project structure](#project-structure)
12. [Limitations and roadmap](#limitations-and-roadmap)
13. [About this project](#about-this-project)

## The idea

Students and families in Nepal often buy and sell used course books, clothes and household items through informal chats. That is slow, and neither side can tell who is serious or trustworthy.

Revo gives that process a clear structure:

- Every account can both **buy and sell**. There are no separate roles.
- A seller sees **everyone interested**, ranked by who is in the same district, and chooses one buyer to talk to.
- The two of them **chat privately**. The sale is finalized by the seller. No payment is processed: people arrange payment and delivery directly.
- After a sale, both sides can **review** each other, which builds trust. Users can also **report** bad listings, and admins moderate.

Prices are in NPR.

## Features

| Area | What it does |
|---|---|
| **Accounts** | Registration with email verification, login, rotating refresh tokens, change password, profile with interests, account deletion |
| **Listings** | Create, edit, remove; up to 5 images each; condition, delivery option and location |
| **Discovery** | Keyword search, filters (category, district, municipality, price, condition, delivery), sorting, pagination, interest-based recommendations |
| **Cart** | A personal collection. It does **not** reserve an item |
| **Buying flow** | Purchase requests, ranked applicant list, select / reject / release / cancel, atomic "mark as sold" |
| **Chat** | Real-time messaging over authenticated WebSocket (STOMP), message history, read receipts |
| **Notifications** | In-app notifications for every step of the flow, unread count |
| **Trust and safety** | Reviews after completed sales, listing reports, admin dashboard, suspend users, remove listings |
| **Documentation** | Interactive Swagger UI, exported OpenAPI file and Postman collection |

## How a sale works

```mermaid
stateDiagram-v2
    [*] --> PENDING: buyer requests
    PENDING --> SELECTED: seller selects
    PENDING --> REJECTED: seller rejects
    PENDING --> CANCELLED: buyer cancels
    PENDING --> CLOSED_SOLD: item sold to someone else
    SELECTED --> RELEASED: seller releases
    SELECTED --> CANCELLED: buyer cancels
    SELECTED --> COMPLETED: seller marks as sold
```

1. A buyer sends a **purchase request** and the seller is notified.
2. The seller picks **one** applicant. Selecting does not sell the item, and the other applicants are not told.
3. A private **chat** opens for the seller and the selected buyer.
4. If the deal falls through, the seller **releases** the buyer (or the buyer cancels) and can pick someone else.
5. When both agree, the seller **marks the item as sold**. In one transaction the item becomes `SOLD`, the request `COMPLETED`, other applicants' requests `CLOSED_SOLD` (and they are notified), and the chat becomes read-only.

## Architecture

```mermaid
flowchart LR
    C["Client: Swagger UI, Postman, future frontend"] -->|"REST (JSON)"| S
    C -->|"WebSocket (STOMP)"| S
    subgraph S["Spring Boot application"]
        direction TB
        F["Security: JWT filter"] --> K["Controllers"]
        K --> V["Services: business rules, transactions"]
        V --> R["Repositories: Spring Data JPA"]
    end
    R --> D[("PostgreSQL")]
    V --> I["Cloudinary: images"]
    V --> M["Email: verification"]
```

- **Layered, package-by-feature.** Each feature (auth, product, purchase, messaging, and so on) has its own controller, service, repository, entity and DTO packages.
- **Business rules live in services**, with database constraints as a second line of defence.
- **Entities never leave the service layer.** Every response is a DTO, and the user performing an action always comes from the token.
- **Flyway** migrations are the single source of truth for the schema.
- **One consistent response format** for success, errors, validation failures and pagination.

## Database design

15 tables across 12 Flyway migrations.

```mermaid
erDiagram
    USERS ||--o{ PRODUCTS : sells
    CATEGORIES ||--o{ PRODUCTS : classifies
    PRODUCTS ||--o{ PRODUCT_IMAGES : has
    USERS ||--o{ USER_INTERESTS : selects
    CATEGORIES ||--o{ USER_INTERESTS : "chosen in"
    USERS ||--o{ CUSTOM_INTERESTS : adds
    USERS ||--o{ CART_ITEMS : saves
    PRODUCTS ||--o{ CART_ITEMS : "saved in"
    PRODUCTS ||--o{ PURCHASE_REQUESTS : receives
    USERS ||--o{ PURCHASE_REQUESTS : makes
    PURCHASE_REQUESTS ||--o| CONVERSATIONS : opens
    CONVERSATIONS ||--o{ MESSAGES : contains
    USERS ||--o{ MESSAGES : sends
    USERS ||--o{ NOTIFICATIONS : receives
    PRODUCTS ||--o{ REPORTS : "reported in"
    USERS ||--o{ REPORTS : files
    PRODUCTS ||--o{ REVIEWS : "reviewed for"
    USERS ||--o{ REVIEWS : writes
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ EMAIL_VERIFICATION_TOKENS : owns
```

Rules enforced **by the database itself**:

- One active request per buyer per listing, and one selected request per listing (partial unique indexes)
- A sold listing must record its buyer and time (check constraint)
- Ratings are 1 to 5, and one review per reviewer per sale
- One pending report per user per listing
- No blank chat messages

![Database schema](docs/images/database-schema.png)

## Engineering decisions

| Problem | Decision |
|---|---|
| Two people select, request or buy the same item at once | A row lock on the product (`SELECT ... FOR UPDATE`) in every workflow, plus partial unique indexes as the final safeguard |
| Stolen refresh token | **Rotation with reuse detection**: replaying an old token revokes every session of that user |
| Suspended user still holds a valid JWT | The JWT filter loads the account on every request, so suspension takes effect immediately |
| Password guessing and account discovery | Lockout per email and IP, constant-time check for unknown emails, identical error messages |
| Signup that rolls back after the email is sent | The email is sent **after commit**, through a transactional event listener |
| Image uploaded but database save fails | Uploads are removed on rollback; deletions happen only after commit; file type verified from the file's bytes, not the client's claim |
| Slow list pages (N+1 queries) | Fetch joins and one batched query per page, about three queries per list |
| Money rounding errors | `NUMERIC(12,2)` with `BigDecimal` |
| Deleting an account without breaking history | Anonymization instead of hard delete; email reserved as a hash; sales and reviews kept |
| Privacy of private resources | Outsiders get **404**, not 403, so IDs can't be probed |
| Client-controlled fields | Roles, statuses, owners and buyers are never accepted from the client |
| Chat security | JWT checked on the WebSocket `CONNECT`, sender taken from the session, allowed destinations whitelisted, messages saved **before** being pushed |

## API overview

Base path `/api/v1`. Full interactive documentation is in Swagger UI (`/swagger-ui.html`), and the exported description is in [`docs/openapi.json`](docs/openapi.json).

| Group | Main endpoints |
|---|---|
| Auth | `POST /auth/register`, `/verify-email`, `/resend-verification`, `/login`, `/refresh`, `/logout`, `GET /auth/me`, `PATCH /auth/change-password` |
| Users | `GET/PUT /users/me`, `/users/me/interests`, `PATCH /users/me/profile-image`, `GET /users/{id}`, `DELETE /users/me` |
| Categories | `GET /categories`, admin: `POST/PUT/PATCH /admin/categories` |
| Products | `POST /products`, `GET /products` (search, filter, sort), `GET/PUT/DELETE /products/{id}`, `/products/me`, `/products/recommended`, images, `POST /products/{id}/mark-sold` |
| Cart | `GET /cart`, `POST/DELETE /cart/items/{productId}`, `DELETE /cart` |
| Purchase flow | `POST /products/{id}/purchase-requests`, `GET /purchase-requests/me`, `/received`, `GET /products/{id}/applicants`, `PATCH /purchase-requests/{id}/select`, `/reject`, `/release`, `/cancel` |
| Chat | `GET /conversations`, `/conversations/{id}/messages`, `PATCH .../read`; WebSocket `/ws`, send to `/app/chat.send` |
| Notifications | `GET /notifications`, `/unread-count`, `PATCH .../read`, `/read-all`, `DELETE` |
| Reviews | `POST /reviews`, `GET /users/{id}/reviews`, `/reviews/me`, `/products/{id}/reviews` |
| Reports | `POST /products/{id}/reports`; admin: list, detail, resolve, dismiss |
| Admin | `GET /admin/dashboard`, `/admin/users`, `PATCH /admin/users/{id}/status`, `/admin/products`, `PATCH /admin/products/{id}/remove` |

Standard response:

```json
{ "success": true, "message": "Products retrieved", "data": { }, "timestamp": "2026-11-28T12:00:00Z" }
```

Errors use the same envelope with a field-level `errors` list for validation problems.

## Testing

More than 30 integration tests start the **real application** against a **real PostgreSQL database** and talk to it over real HTTP and a real WebSocket client. Every test starts from an empty database.

| Test class | What it protects |
|---|---|
| `AuthFlowTest`, `AuthSecurityTest` | Register, verify, login, refresh and replay detection, logout, lockout, permissions, instant suspension |
| `MarketplaceWorkflowTest` | Duplicate requests, one selected applicant, release and cancel, atomic sale, removal cleanup |
| `MarketplaceConcurrencyTest` | Competing requests fired at the same instant: exactly one wins and the data stays consistent |
| `ReviewRulesTest` | Reviews only after a sale, once each, never spoofable |
| `AccountDeletionTest` | Anonymization, deal cleanup, lockout, reserved email |
| `ChatWebSocketTest` | Real STOMP client: authentication, delivery to participants only, read-only chats, rejected input |
| `ApiDocsTest` | API documentation is served |

```bash
./mvnw test
```

Requires a separate `revo_test` database (see below). A safety guard refuses to run against any other database.

![All tests passing](docs/images/junit-all-green.png)

## Screenshots

| | |
|---|---|
| ![Swagger try it](docs/images/swagger-try-it.png) | ![Postman workflow](docs/images/postman-workflow.png) |
| Swagger UI: authenticated request | Postman collection for the full flow |
| ![Mark as sold](docs/images/postman-mark-sold.png) | ![Error format](docs/images/postman-error-format.png) |
| Completing a sale | Consistent error responses |
| ![Concurrency tests](docs/images/junit-concurrency.png) | ![Verification email](docs/images/email-verification.png) |
| Concurrency tests | Email verification |

A ready-made Postman collection is in [`docs/postman/`](docs/postman/Revo.postman_collection.json).

## Run it locally

**Requirements:** Java 21, PostgreSQL, a free [Cloudinary](https://cloudinary.com) account. Optional: [Mailpit](https://github.com/axllent/mailpit) to view emails.

1. Create two databases: `revo` and `revo_test`.
2. Set environment variables:

   | Variable | Purpose |
   |---|---|
   | `DB_PASSWORD` | PostgreSQL password |
   | `JWT_SECRET` | Base64 value of at least 32 bytes (`openssl rand -base64 32`) |
   | `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Image storage |
   | `TEST_DB_PASSWORD` | Password for the test database (tests only) |

3. Start the app:

   ```bash
   ./mvnw spring-boot:run
   ```

   Flyway creates every table on first start.
4. Open **http://localhost:8080/swagger-ui.html**.
5. **Email verification:** with Mailpit running, verification emails appear at http://localhost:8025. The link points to a frontend that doesn't exist yet, so copy the `token=` value and send it to `POST /auth/verify-email`. Setting `MAIL_ENABLED=false` prints the link in the console instead.
6. **First admin:** admins are created by hand:

   ```sql
   UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
   ```

**With Docker:** copy `.env.example` to `.env`, fill it in, then `docker compose up --build`.

## Project structure

```
src/main/java/com/revo
├── auth            registration, login, tokens
├── user            profiles, interests, account deletion
├── category, product, cart
├── purchase        requests, selection workflow, sale completion
├── messaging       REST history and STOMP chat
├── notification, report, review
├── admin           dashboard, user and listing moderation
├── security        JWT filter, security configuration
└── common          response format, exceptions, storage, mail, utilities
src/main/resources/db/migration     12 Flyway migrations
src/test/java                       integration tests
docs/                               screenshots, OpenAPI file, Postman collection, development log
```

## Limitations and roadmap

- No frontend yet. A React app is the next step.
- Runs as a single instance: rate limiters and the chat broker are in memory (Redis and an external broker are the path to scaling out).
- No scheduled cleanup jobs (old notifications, unverified accounts).
- Custom interests are stored but not yet used by recommendations.
- No online payments: by design, payment and delivery are arranged directly.

## About this project

I built Revo as a portfolio project to learn how to design a secure, transactional backend: concurrency, authentication, real-time messaging and data privacy, not just CRUD endpoints. It was developed locally in 12 stages (see [`docs/DEVELOPMENT_LOG.md`](docs/DEVELOPMENT_LOG.md)) and published to GitHub once it was complete, which is why the commit history is short.

I used an AI assistant (Claude) as a pair-programming and review tool. I made the design decisions described above and can explain any part of the code.

# Development log

Revo was built locally in 12 stages, each finished and tested before the next began. The repository was created afterwards, so history here is summarized instead of committed.

| Stage | Work | Key idea |
|---|---|---|
| 1 | Project setup, Flyway, common response and error handling | One consistent API envelope; schema owned by migrations |
| 2 | Authentication: registration, email verification, JWT, refresh rotation, rate limits | Reuse detection; email sent only after commit |
| 3 | Categories, profiles, interests | Clients can never set roles or statuses |
| 4 | Products, image upload, search, filters, recommendations | Fetch joins and batched queries to avoid N+1 |
| 5 | Cart | A saved item is not a reservation |
| 6 | Purchase requests and ranked applicant list | Partial unique indexes enforce the rules in the database |
| 7 | Select / reject / release / cancel and atomic sale | Product row locking in every workflow |
| 8 | Conversations and WebSocket chat | Authenticated STOMP; persist before push |
| 9 | Notifications | Created inside the same transaction as the event |
| 10 | Reports and admin tools | Suspension takes effect instantly |
| 11 | Reviews and account deletion | Anonymize instead of delete; keep history |
| 12 | Integration tests, API docs, Docker | Concurrency tests; safety guard on the test database |


**Author:** [Your Name] · [LinkedIn](https://linkedin.com/in/YOUR-PROFILE) · [Email](mailto:you@example.com)
