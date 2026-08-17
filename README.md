# Library Microservices - Hybrid Sync/Async Communication on Kubernetes

A two-service library reservation system built to explore a specific architectural question:
**when should services talk synchronously, and when should they talk through a broker?**

The system deliberately uses *both* patterns on the same pair of services - a synchronous REST
call where the caller needs an immediate answer, and asynchronous RabbitMQ events where it
doesn't - so the trade-offs of each are visible side by side.

**Stack:** Java 24 · Spring Boot 3.5 · Spring Data JPA · MySQL 8.4 · RabbitMQ 4.2 · Docker · Kubernetes

---

## Architecture

```mermaid
graph LR
    Client([Client])

    subgraph k8s["Kubernetes Cluster"]
        RS["Reservation Service<br/>:8082"]
        BCS["Book Catalogue Service<br/>:8081"]
        MQ[("RabbitMQ<br/>availability-exchange")]
        DB1[("MySQL<br/>reservation_db")]
        DB2[("MySQL<br/>book_catalogue_db")]
    end

    Client -->|REST| RS
    Client -->|REST| BCS
    RS -->|"1. sync REST<br/>GET /{id}/available"| BCS
    RS -->|"2. async publish<br/>UpdateAvailabilityEvent"| MQ
    MQ -->|"3. @RabbitListener<br/>book-availability-queue"| BCS
    RS --- DB1
    BCS --- DB2
```

### The two communication paths

**Synchronous (REST):** before creating a reservation, `ReservationService` calls
`GET /api/books/{id}/available` on the catalogue. This *has* to be synchronous - the decision
to accept or reject the reservation depends on the answer, and there is no useful way to
proceed without it. The cost is temporal coupling: if the catalogue is down, reservations
stop.

**Asynchronous (RabbitMQ):** once the reservation is committed, an `UpdateAvailabilityEvent`
is published to a durable direct exchange and consumed by the catalogue's
`@RabbitListener`. The reservation is already valid at this point - decrementing the copy
count is a downstream consequence, not a precondition. Making it asynchronous means a
catalogue outage delays the update rather than failing the reservation.

The system is therefore **eventually consistent** on availability counts, by design. See the
ADRs below.

### Pattern trade-offs

| | Orchestration (sync) | Choreography (async) | Hybrid (both) |
|---|---|---|---|
| Coupling | High | Low | Medium |
| Latency | Low (immediate) | High (eventual) | Mixed |
| Error handling | Simple (return codes) | Complex | Moderate |
| Scalability | Lower (bottleneck risk) | Higher (decoupled) | High |
| Consistency | Strong | Eventual | Hybrid |
| Operational complexity | Lower | Higher | Higher |

The hybrid approach is chosen deliberately, not by default: it pays the cost of running two
communication mechanisms in exchange for strong consistency exactly where it matters
(the availability check) and loose coupling everywhere else.

---

## Service boundaries

| Service | Owns | Rationale |
|---|---|---|
| **Book Catalogue** | Book metadata, ISBN, copy counts | Read-heavy, low volatility. Catalogue data changes rarely; search traffic dominates. |
| **Reservation** | Reservation lifecycle (CONFIRMED → PICKED_UP / CANCELLED) | Write-heavy, higher volatility, distinct scaling profile. Business rules change far more often than catalogue schema. |

Each service owns its own database schema (`book_catalogue_db`, `reservation_db`) - no shared
tables, no cross-service joins. This is the main *granularity disintegrator* at work: differing
scalability needs and differing rates of code change. The main *integrator* pushing the other
way is the absence of a distributed transaction across "reserve" and "decrement availability" -
that's the consistency cost accepted in ADR-002.

---

## API

### Book Catalogue Service (`:8081`)

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/books` | List all books |
| `GET` | `/api/books/{id}` | Book by ID |
| `GET` | `/api/books/isbn/{isbn}` | Book by ISBN |
| `GET` | `/api/books/author/{author}` | Filter by author |
| `GET` | `/api/books/genre/{genre}` | Filter by genre |
| `GET` | `/api/books/search?title=` | Partial title search |
| `POST` | `/api/books` | Create a book |
| `GET` | `/api/books/{id}/available` | Availability check (called by Reservation Service) |
| `GET` | `/api/books/{id}/available-count` | Remaining copies |
| `GET` | `/api/books/health/status` | Health probe |

### Reservation Service (`:8082`)

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/reservations` | Create reservation (triggers sync check + async event) |
| `GET` | `/api/reservations/{id}` | Reservation by ID |
| `GET` | `/api/reservations/user/{userId}` | Reservations for a user |
| `GET` | `/api/reservations/book/{bookId}` | Reservations for a book |
| `GET` | `/api/reservations/active` | All CONFIRMED reservations |
| `PUT` | `/api/reservations/{id}/cancel` | Cancel (publishes +1 availability event) |
| `PUT` | `/api/reservations/{id}/pickup` | Mark as picked up |
| `GET` | `/api/reservations/health/status` | Health probe |

---

## Running it

### Prerequisites
- JDK 24 (services target Java 24 - `maven.compiler.source` is set accordingly)
- Docker Desktop with Kubernetes enabled, or Minikube / Kind
- Maven 3.9+ (only needed if building outside Docker)

### Option A - Docker Compose (fastest)

```bash
docker compose up --build
```

Waits on MySQL and RabbitMQ healthchecks before starting the services.

- Book Catalogue → http://localhost:8081/api/books
- Reservation → http://localhost:8082/api/reservations
- RabbitMQ management UI → http://localhost:15672 (guest / guest)

### Option B - Kubernetes

```bash
# Build images into the cluster's daemon
docker build -t book-catalogue-service:latest ./book_catalogue_service
docker build -t reservation-service:latest   ./reservation_service

# Apply in order - numbering reflects dependency order
kubectl apply -f kubernetes/01-mysql.yaml
kubectl apply -f kubernetes/02-rabbitmq.yaml
kubectl apply -f kubernetes/03-book-catalogue-service.yaml
kubectl apply -f kubernetes/04-reservation-service.yaml

kubectl get pods -n library-system -w
```

`01-mysql.yaml` also creates the `library-system` namespace, so apply order matters - it must
go first. Both application services are `ClusterIP` and reach each other by DNS name
(`http://book-catalogue-service:8081`). To reach them from the host (separate terminals):

```bash
kubectl port-forward -n library-system svc/book-catalogue-service 8081:8081
kubectl port-forward -n library-system svc/reservation-service    8082:8082
kubectl port-forward -n library-system svc/rabbitmq                15672:15672
```

### Smoke test

```bash
# Add a book
curl -X POST http://localhost:8081/api/books \
  -H 'Content-Type: application/json' \
  -d '{"title":"Dubliners","author":"James Joyce","isbn":"9780140186475","totalCopies":3,"genre":"Fiction"}'

# Reserve it
curl -X POST http://localhost:8082/api/reservations \
  -H 'Content-Type: application/json' \
  -d '{"bookId":1,"userId":42,"userName":"Test User","bookTitle":"Dubliners"}'

# Availability should now read 2 - via the async event, not the REST call
curl http://localhost:8081/api/books/1/available-count
```

---

## Architectural Decision Records

### ADR-001 - Database per service

**Context.** Both services need persistent state. A single shared schema would make the
"reserve and decrement" operation a trivial local transaction.

**Decision.** Each service owns a private schema. No cross-service table access.

**Consequences.** Services can be deployed, scaled, and schema-migrated independently, and
neither can be broken by the other's schema changes. The price is that atomicity across the
two is lost - handled in ADR-002 - and that any query spanning both requires an API call
rather than a join.

---

### ADR-002 - Hybrid synchronous + asynchronous communication

**Context.** Creating a reservation involves two interactions with the catalogue: checking
availability, and decrementing it. Both could plausibly be REST, or both could be events.

**Decision.** Availability check is synchronous REST; the decrement is an asynchronous event
on a durable RabbitMQ exchange.

**Consequences.** The read is synchronous because the reservation decision genuinely blocks on
it - an eventually-consistent read here would allow accepting reservations against stale
availability. The write is asynchronous because it is a *consequence* of an already-valid
reservation, so temporal coupling buys nothing. Net effect: a catalogue outage degrades the
system to "cannot create new reservations" rather than "cannot create reservations *and* loses
availability updates." The cost is eventual consistency - a brief window where the reservation
exists but the count hasn't been decremented - and the operational burden of running a broker.

---

### ADR-003 - Direct exchange with a durable queue

**Context.** The availability event needs to survive broker restarts and be delivered to
exactly one consumer.

**Decision.** A `DirectExchange` bound to a durable queue via routing key
`book.availability.update`, with a JSON message converter.

**Consequences.** Durability means events aren't lost if the catalogue is down when the
reservation is made - the queue holds them. A direct exchange keeps routing simple for a
single consumer, but if a second service later needs the same events (an analytics service,
say), this becomes a fanout/topic exchange change. JSON over a shared DTO keeps the contract
readable and language-agnostic at the cost of no schema enforcement.

---

## Known limitations

Honest list, since this was built as a learning exercise:

- **No retry or circuit breaker** on the synchronous REST hop - the `RestTemplate` has a 5s
  connect/response timeout (see `RabbitMQAndRestConfig`), so a slow catalogue fails the
  reservation after 5s rather than hanging forever, but there's no retry and no fallback
  beyond a caught exception. (Addressed separately in the resilience-patterns project.)
- **No consumer idempotency.** RabbitMQ delivers at-least-once; a redelivered availability
  event would decrement twice. A processed-event table keyed on event ID would fix this.
- **Single replica per service**, and MySQL runs as a single pod - neither is
  production-shaped.
- **No automated tests.**
- **Credentials are inline in the manifests and `application.yml`** (`root`/`password`,
  `guest`/`guest` - default demo values, not real secrets). In anything beyond local/coursework
  use these would move into a Kubernetes `Secret` referenced via `secretKeyRef`, or an external
  secrets manager, rather than living in plain YAML.
