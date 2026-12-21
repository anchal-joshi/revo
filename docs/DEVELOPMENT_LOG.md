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