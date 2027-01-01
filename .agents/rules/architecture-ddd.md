<!-- isys:managed Fragment/architecture/architecture-ddd@v1 via Fragment/architecture/architecture-ddd@v1. Change it in the GitOps catalog, not here. -->

# Architecture — Domain-Driven Design (DDD)

Model the problem as a rich domain, not as CRUD over tables. Use a ubiquitous language (the same terms in
code, tests and docs) and keep the domain free of frameworks.

Structure the backend around the domain:
- **Bounded contexts** — one module per context; a context owns its model and does not reach into another's.
- **Aggregates** — a consistency boundary with a single root entity; outside code references the aggregate
  only through its root. Keep aggregates small.
- **Entities vs Value Objects** — entities have identity and a lifecycle; value objects are immutable and
  compared by value (money, dates, ranges). Prefer value objects.
- **Domain services** — behaviour that doesn't belong to a single entity.
- **Repositories** — an interface in the domain, implementation in infrastructure; they return aggregates,
  not rows.
- **Application services / use cases** — orchestrate a unit of work over the domain; no business rules here.
- **Domain events** — communicate across aggregates/contexts instead of hidden coupling.

Rules:
- The domain layer depends on NOTHING outside it (no web, no ORM annotations leaking rules). Infrastructure
  depends on the domain, never the reverse.
- No business logic in controllers or in persistence code.
- Suggested layout under `backend/`: `domain/` (model + repository interfaces), `application/` (use cases),
  `infrastructure/` (repository impls, framework), `api/` (controllers mapping to use cases).
