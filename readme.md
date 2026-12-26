# AdStream — Real-Time Bidding & Ad Serving Platform

[Run the catalog API with Docker Compose and explore the endpoints](docs/catalog-api.md).

We'll build AdStream as a **production-inspired backend engineering project** that you can demonstrate, benchmark, and confidently explain in interviews.

Since you're coming from MERN with one year of experience, I'll introduce Java and Spring Boot concepts progressively, relate them to concepts you already know, and explain why we're making each architectural decision.

Our goal is to develop your understanding of backend engineering, concurrency, distributed systems, and system design while building something substantial for your resume.

---

# 1. Project overview

Imagine you're reading an article on a news website. The website has an empty advertisement slot. Multiple advertisers want to display their advertisement in that slot.

AdStream will conduct an auction, select an eligible winner, return the advertisement, track user interactions, and calculate advertiser spending.

All of this happens while the webpage loads.

### Example scenario

A user from India visits a technology website using a mobile device.

Three advertisers participate in the auction.

| Advertiser   | Target country | Device  | Bid (CPM) | Status     |
| ------------ | -------------- | ------- | --------: | ---------- |
| Advertiser A | India          | Mobile  |     $2.50 | Eligible   |
| Advertiser B | India          | Mobile  |     $4.00 | Winner     |
| Advertiser C | USA            | Desktop |     $6.00 | Ineligible |

Advertiser B wins despite Advertiser C submitting a higher bid, because C does not match the targeting criteria.

We'll use a **first-price auction**, where the winner pays its own bid price.

### Important terminology

| Term       | Meaning                                                                    |
| ---------- | -------------------------------------------------------------------------- |
| Advertiser | Business that wants to display advertisements                              |
| Publisher  | Website or application displaying advertisements                           |
| Campaign   | Advertisement configuration containing targeting, budget and bidding rules |
| Creative   | Actual advertisement image and destination URL                             |
| Ad slot    | Space available for displaying an advertisement                            |
| Impression | Advertisement displayed to a user                                          |
| CTR        | Click-through rate                                                         |
| CPM        | Cost per thousand impressions                                              |
| RTB        | Real-time bidding                                                          |
| DSP        | Demand-side platform that bids on behalf of advertisers                    |
| SSP        | Supply-side platform that manages publisher inventory                      |

For example, a $4 CPM bid costs $0.004 per impression.

We'll take inspiration from the [IAB OpenRTB specification](https://github.com/InteractiveAdvertisingBureau/openrtb2.x/blob/main/2.6.md) while keeping our initial protocol manageable.

---

# 2. Functional requirements

## 2.1 Advertiser management

Advertisers should be able to:

- Register and log in.
- Create and manage campaigns.
- Configure campaign budgets.
- Set bid prices.
- Upload or register advertisement creatives.
- Pause and resume campaigns.
- View campaign performance.

## 2.2 Campaign management

Each campaign will contain the following information.

| Field           | Example          |
| --------------- | ---------------- |
| Campaign name   | Summer Sale 2026 |
| Advertiser      | Advertiser A     |
| Total budget    | $1,000           |
| Daily budget    | $100             |
| Bid CPM         | $3.50            |
| Target country  | India            |
| Target device   | Mobile           |
| Target category | Technology       |
| Start date      | January 1        |
| End date        | January 31       |
| Status          | Active           |

Campaigns must automatically become ineligible when their budget is exhausted or their scheduled duration ends.

## 2.3 Publisher management

Publishers should be able to:

- Register websites.
- Create advertisement slots.
- Configure supported advertisement dimensions.
- Set minimum acceptable bid prices.
- Generate API credentials.
- View advertisement performance.

## 2.4 Real-time bidding engine

The bidding engine will be the most important component of our application.

It must:

1. Receive an advertisement request.
2. Identify the publisher and advertisement slot.
3. Retrieve potential campaigns.
4. Apply targeting rules.
5. Validate campaign eligibility.
6. Collect eligible bids.
7. Reject bids below the publisher's minimum price.
8. Select the highest eligible bidder.
9. Reserve the required budget.
10. Return the winning advertisement.

If no campaign qualifies, the platform returns a no-fill response.

Initially, campaigns will generate bids internally using fixed bid prices. Later, we'll introduce independent simulated DSPs that submit bids over HTTP, allowing us to implement concurrent bidding, deadlines, and timeout handling.

## 2.5 Impression and click tracking

The platform will track:

- Advertisement requests.
- Successful auctions.
- Impressions.
- Clicks.
- Advertiser spending.
- Unfilled advertisement requests.

We'll also prevent duplicate tracking requests from charging advertisers multiple times.

## 2.6 Analytics and reporting

Advertisers should be able to retrieve performance reports.

| Metric            | Example |
| ----------------- | ------: |
| Ad requests       | 100,000 |
| Auctions won      |  75,000 |
| Impressions       |  70,000 |
| Clicks            |   1,400 |
| CTR               |      2% |
| Average CPM       |   $3.00 |
| Total expenditure |    $210 |

Analytics will support filtering by campaign, date, country, and device.

---

# 3. Non-functional requirements

These are the engineering requirements that will make AdStream valuable as a resume project.

| Requirement        | Initial target                                     |
| ------------------ | -------------------------------------------------- |
| Auction latency    | P95 below 100 ms                                   |
| Throughput         | 1,000 ad requests per second                       |
| Budget consistency | No overspending under concurrent requests          |
| Scalability        | Support multiple application instances             |
| Reliability        | Recover from temporary infrastructure failures     |
| Idempotency        | Prevent duplicate billing and reporting            |
| Observability      | Structured logs, metrics and health checks         |
| Security           | Role-based authorization and publisher credentials |
| Testability        | Unit, integration and concurrency tests            |
| Deployment         | Reproducible Docker Compose environment            |

These performance numbers are **benchmark targets**. We'll measure actual results using load tests before making any performance claims on your resume.

P95 below 100 ms means that 95% of requests should complete within 100 milliseconds under a defined workload.

---

# 4. Architecture decision

## Modular monolith with event-driven processing

I recommend starting with a **modular monolith**.

We'll build one Spring Boot application containing independently organized business modules. PostgreSQL, Redis and Kafka will run as separate infrastructure components.

### High-level architecture

```text
       Advertiser                  Publisher Website
           │                              │
           │ REST API                     │ Ad Request
           │                              │
           ▼                              ▼
┌─────────────────────────────────────────────────────┐
│                  AdStream API                       │
│                  Spring Boot                        │
│                                                     │
│  ┌──────────────┐  ┌──────────────┐  ┌───────────┐ │
│  │Authentication│  │  Advertiser  │  │ Publisher │ │
│  └──────────────┘  └──────────────┘  └───────────┘ │
│                                                     │
│  ┌──────────────┐  ┌──────────────┐  ┌───────────┐ │
│  │   Campaign   │  │  Targeting   │  │  Creative │ │
│  └──────────────┘  └──────────────┘  └───────────┘ │
│                                                     │
│  ┌───────────────────────────────────────────────┐  │
│  │             Real-Time Bidding Engine          │  │
│  │                                               │  │
│  │   Bid Collection → Auction → Budget Reserve   │  │
│  └───────────────────────────────────────────────┘  │
│                                                     │
│  ┌──────────────┐  ┌──────────────┐  ┌───────────┐ │
│  │  Ad Serving  │  │   Tracking   │  │ Analytics │ │
│  └──────────────┘  └──────────────┘  └───────────┘ │
│                                                     │
│             Event Publisher / Consumer              │
└───────────┬────────────────┬───────────────┬────────┘
            │                │               │
            ▼                ▼               ▼
     ┌────────────┐   ┌────────────┐   ┌───────────┐
     │ PostgreSQL │   │   Redis    │   │   Kafka   │
     │            │   │            │   │           │
     │ Persistent │   │ Campaign   │   │ Event     │
     │ Data       │   │ Cache      │   │ Streaming │
     └────────────┘   └────────────┘   └───────────┘

             All running through Docker Compose
```

## Why a modular monolith?

| Factor                            | Modular monolith   | Microservices         |
| --------------------------------- | ------------------ | --------------------- |
| Development complexity            | Lower              | Higher                |
| Deployment                        | Single application | Multiple applications |
| Debugging                         | Easier             | Distributed debugging |
| Database transactions             | Straightforward    | More complex          |
| Independent scaling               | Limited            | Excellent             |
| Network overhead                  | Lower              | Higher                |
| Operational overhead              | Lower              | Higher                |
| Suitability for our first version | Excellent          | Premature complexity  |

Microservices would introduce service discovery, network failures, distributed tracing, interservice communication, and additional deployment responsibilities immediately.

We'll first establish clear module boundaries. Later, we can extract the bidding engine or analytics processor into independent services when there is a measurable reason to do so.

This is an architectural decision you should be prepared to defend in interviews.

---

# 5. Technology stack

| Technology           | Responsibility                   | What you'll learn                                          |
| -------------------- | -------------------------------- | ---------------------------------------------------------- |
| Java 21              | Core programming language        | OOP, collections, records, streams, concurrency            |
| Spring Boot          | Application framework            | Dependency injection, configuration, application lifecycle |
| Spring Web MVC       | REST APIs                        | Controllers, request mapping, HTTP                         |
| Spring Data JPA      | Database access                  | ORM, repositories, entity relationships                    |
| Hibernate            | ORM implementation               | Persistence context, lazy loading, SQL generation          |
| PostgreSQL           | Primary database                 | SQL, indexes, transactions and locking                     |
| Redis                | Low-latency caching              | Cache strategies, expiration and atomic operations         |
| Apache Kafka         | Event streaming                  | Producers, consumers, partitions and offsets               |
| Spring Security      | Authentication and authorization | Security filters, JWT and roles                            |
| Flyway               | Database migrations              | Database schema versioning                                 |
| Maven                | Build and dependency management  | Java build lifecycle                                       |
| JUnit 5              | Testing                          | Unit and integration testing                               |
| Mockito              | Mocking dependencies             | Isolated business logic testing                            |
| Testcontainers       | Infrastructure testing           | Testing against real databases and brokers                 |
| Docker Compose       | Local infrastructure             | Containers, networking and volumes                         |
| Spring Boot Actuator | Application monitoring           | Health checks and metrics                                  |
| k6                   | Load testing                     | Throughput, latency and bottleneck analysis                |

We'll introduce these technologies incrementally as the project needs them.

---

# 6. Data flow

There are four main data flows in AdStream.

## 6.1 Campaign creation flow

```text
Advertiser
    │
    ▼
Campaign REST Controller
    │
    ▼
Request Validation
    │
    ▼
Campaign Service
    │
    ▼
Campaign Repository
    │
    ▼
PostgreSQL
    │
    ▼
Invalidate Relevant Redis Cache
    │
    ▼
Success Response
```

PostgreSQL will be the source of truth for campaign information.

Redis will accelerate repeated campaign lookups using a cache-aside strategy.

### MERN comparison

| MERN                         | Spring Boot                                         |
| ---------------------------- | --------------------------------------------------- |
| Express Router               | REST Controller                                     |
| Request middleware           | Filters and interceptors                            |
| Joi / Zod                    | Jakarta Bean Validation                             |
| Business logic service       | Spring Service                                      |
| Mongoose Model               | JPA Entity                                          |
| Mongoose database operations | Spring Data Repository                              |
| npm                          | Maven                                               |
| package.json                 | pom.xml                                             |
| Jest                         | JUnit                                               |
| dotenv                       | Application configuration and environment variables |

One important concept you'll learn is **dependency injection**. Spring creates and manages application components and supplies them to other components that depend on them.

---

## 6.2 Real-time advertisement request flow

This is our latency-sensitive request path.

```text
Publisher Website
        │
        ▼
Receive Ad Request
        │
        ▼
Validate Publisher and Ad Slot
        │
        ▼
Retrieve Candidate Campaigns
        │
        ├──── Redis Cache Hit
        │
        └──── Cache Miss → PostgreSQL → Populate Redis
        │
        ▼
Apply Targeting Rules
        │
        ▼
Collect Eligible Bids
        │
        ▼
Run First-Price Auction
        │
        ▼
Validate Winner and Reserve Budget
        │
        ├──── Failed → Try Next Eligible Bid
        │
        ▼
Generate Tracking Identifier
        │
        ▼
Return Advertisement
```

The response will contain:

- Auction identifier.
- Advertisement creative URL.
- Advertisement dimensions.
- Impression tracking URL.
- Click tracking URL.

We'll keep analytics processing outside this request path so the publisher doesn't have to wait for report generation.

---

## 6.3 Impression and billing flow

Winning an auction does not guarantee that the advertisement was displayed.

For example, a user might close the website before the advertisement finishes loading.

We'll therefore implement budget reservations.

```text
Auction Won
     │
     ▼
Reserve Budget
     │
     ▼
Return Advertisement
     │
     ├───────────────────────────┐
     │                           │
     ▼                           ▼
Impression Received        Reservation Expires
     │                           │
     ▼                           ▼
Confirm Expenditure        Release Budget
     │
     ▼
Record Impression Event
     │
     ▼
Publish Event to Kafka
```

We'll maintain three budget values.

| Budget property  | Example |
| ---------------- | ------: |
| Total budget     |    $100 |
| Spent budget     |     $60 |
| Reserved budget  |     $10 |
| Available budget |     $30 |

**Available budget = Total budget − Spent budget − Reserved budget**

We'll store monetary amounts using integer micro-units and use appropriate decimal arithmetic for conversions. This avoids floating-point rounding problems in billing.

### The concurrency problem

Imagine a campaign has $1 remaining.

Two application instances simultaneously receive requests that each require $0.80.

If both independently read the balance before updating it, they could approve $1.60 in spending.

We'll prevent this using atomic conditional database updates and transactions in PostgreSQL. Its transaction semantics allow competing updates to re-evaluate their conditions against the updated row. [PostgreSQL transaction isolation documentation](https://www.postgresql.org/docs/current/transaction-iso.html)

This feature alone will teach you several important backend engineering concepts:

- Race conditions.
- Thread safety.
- Transactions.
- Database locking.
- Atomic operations.
- Idempotency.
- Concurrent request handling.

---

## 6.4 Asynchronous analytics flow

We'll use Kafka to separate advertisement tracking from analytics processing.

```text
Impression / Click / Auction Event
                │
                ▼
       PostgreSQL Transaction
       ┌───────────────────┐
       │ Business Record   │
       │ Outbox Event      │
       └───────────────────┘
                │
                ▼
         Outbox Publisher
                │
                ▼
           Apache Kafka
                │
        ┌───────┼────────┐
        ▼       ▼        ▼
     Auction  Impression  Click
     Events    Events    Events
        │       │        │
        └───────┼────────┘
                ▼
        Analytics Consumer
                │
                ▼
       Aggregated Statistics
                │
                ▼
           PostgreSQL
                │
                ▼
           Reports API
```

### Why introduce an outbox?

Consider this failure scenario:

1. An impression is successfully recorded in PostgreSQL.
2. The application attempts to publish an event to Kafka.
3. Kafka is temporarily unavailable.
4. The analytics event is lost.

We'll address this using the **transactional outbox pattern**. The business record and pending event are saved within the same database transaction. A background publisher later delivers pending events to Kafka.

Consumers will handle duplicate events safely.

This provides reliable event delivery at the cost of additional database writes and background processing. You can read more in the [AWS transactional outbox guide](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html).

---

# 7. Database design

We'll begin with a relational database model.

### Core tables

| Table                 | Responsibility                         |
| --------------------- | -------------------------------------- |
| `users`               | Authentication and account information |
| `advertisers`         | Advertiser profiles                    |
| `publishers`          | Publisher profiles                     |
| `websites`            | Registered publisher websites          |
| `ad_slots`            | Advertisement placements               |
| `campaigns`           | Campaign configuration                 |
| `creatives`           | Advertisement assets                   |
| `targeting_rules`     | Campaign targeting restrictions        |
| `campaign_budgets`    | Allocated, spent and reserved amounts  |
| `budget_reservations` | Temporary spending reservations        |
| `auctions`            | Auction decisions                      |
| `impressions`         | Confirmed advertisement displays       |
| `clicks`              | Advertisement clicks                   |
| `campaign_statistics` | Aggregated reporting data              |
| `outbox_events`       | Pending Kafka events                   |
| `processed_events`    | Consumer deduplication records         |

### Simplified entity relationships

```text
User
 │
 ├── Advertiser
 │       │
 │       └── Campaign
 │              ├── Creatives
 │              ├── Targeting Rules
 │              ├── Budget
 │              ├── Budget Reservations
 │              └── Campaign Statistics
 │
 └── Publisher
         │
         └── Website
                │
                └── Ad Slot
                       │
                       └── Auction ─── Winning Campaign
                              │
                              └── Impression
                                     │
                                     └── Click
```

We'll design the detailed schema, constraints, indexes, and entity relationships when we reach the database implementation phase.

### Why PostgreSQL over MongoDB?

Your MERN experience makes this an especially useful learning opportunity.

AdStream contains highly related business entities and financial operations that benefit from relational constraints and transactional consistency.

PostgreSQL gives us a good foundation for:

- Foreign key constraints.
- Transactional budget management.
- Relational queries.
- Aggregation.
- Unique constraints for duplicate prevention.
- Row-level concurrency control.

The trade-off is that schema evolution requires more deliberate planning, and poorly designed joins can become expensive.

---

# 8. Redis design

Redis will primarily accelerate the bidding engine.

### Proposed cache structure

| Redis key pattern                 | Purpose                          |
| --------------------------------- | -------------------------------- |
| `campaign:{id}`                   | Campaign configuration           |
| `campaigns:active:{country}`      | Candidate campaign identifiers   |
| `creative:{id}`                   | Creative metadata                |
| `publisher:{id}`                  | Publisher configuration          |
| `adslot:{id}`                     | Advertisement slot configuration |
| `frequency:{userId}:{campaignId}` | Future frequency capping         |
| `ratelimit:{publisherId}`         | Publisher request rate limiting  |

### Cache strategy

We'll implement **cache-aside**.

1. Check Redis.
2. Return cached data when available.
3. Query PostgreSQL on a cache miss.
4. Populate Redis with an expiration time.
5. Invalidate relevant entries when campaign configuration changes.

Before reserving money, the winning campaign's critical eligibility and budget conditions will be validated against PostgreSQL.

### Trade-off

Redis reduces repeated database queries, but cached data can become stale.

We'll initially keep financial consistency in PostgreSQL. This introduces a database write on the auction path and can create contention for popular campaigns. Later, we'll benchmark whether moving selected operations to Redis would justify the additional recovery and consistency complexity.

---

# 9. Kafka design

We'll introduce the following Kafka topics.

| Topic                 | Purpose                                |
| --------------------- | -------------------------------------- |
| `auction-completed`   | Completed auction decisions            |
| `impression-recorded` | Confirmed impressions                  |
| `click-recorded`      | Advertisement clicks                   |
| `campaign-updated`    | Campaign configuration changes         |
| `ad-events-dlt`       | Events that repeatedly fail processing |

For campaign-related analytics, we'll generally partition events using the campaign identifier.

We'll cover:

- Kafka brokers.
- Topics and partitions.
- Producers and consumers.
- Consumer groups.
- Message offsets.
- Retry strategies.
- Dead-letter topics.
- At-least-once delivery.
- Idempotent consumers.
- Eventual consistency.

### Why Kafka?

An advertisement platform can generate a large volume of tracking events.

Kafka allows reporting workloads to process these events independently of the user-facing application.

The trade-offs include additional infrastructure, operational complexity, duplicate delivery handling, and delayed analytics updates.

---

# 10. Project folder structure

We'll use a **package-by-feature architecture** with layers inside each feature.

This will keep related business logic together as the application grows.

```text
AdStream/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/
│   │   │       └── adstream/
│   │   │           │
│   │   │           ├── AdStreamApplication.java
│   │   │           │
│   │   │           ├── config/
│   │   │           │   ├── security/
│   │   │           │   ├── redis/
│   │   │           │   └── kafka/
│   │   │           │
│   │   │           ├── common/
│   │   │           │   ├── exception/
│   │   │           │   ├── response/
│   │   │           │   └── validation/
│   │   │           │
│   │   │           ├── auth/
│   │   │           │   ├── controller/
│   │   │           │   ├── service/
│   │   │           │   ├── repository/
│   │   │           │   ├── entity/
│   │   │           │   └── dto/
│   │   │           │
│   │   │           ├── advertiser/
│   │   │           ├── publisher/
│   │   │           │
│   │   │           ├── campaign/
│   │   │           │   ├── controller/
│   │   │           │   ├── service/
│   │   │           │   ├── repository/
│   │   │           │   ├── entity/
│   │   │           │   ├── dto/
│   │   │           │   ├── mapper/
│   │   │           │   └── enums/
│   │   │           │
│   │   │           ├── creative/
│   │   │           ├── targeting/
│   │   │           │
│   │   │           ├── bidding/
│   │   │           │   ├── engine/
│   │   │           │   ├── strategy/
│   │   │           │   ├── model/
│   │   │           │   ├── service/
│   │   │           │   └── bidder/
│   │   │           │
│   │   │           ├── budget/
│   │   │           ├── adserving/
│   │   │           ├── tracking/
│   │   │           ├── analytics/
│   │   │           │
│   │   │           └── messaging/
│   │   │               ├── producer/
│   │   │               ├── consumer/
│   │   │               ├── event/
│   │   │               └── outbox/
│   │   │
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application-dev.yml
│   │       ├── application-prod.yml
│   │       └── db/
│   │           └── migration/
│   │
│   └── test/
│       ├── java/
│       │   └── com/
│       │       └── adstream/
│       │           ├── campaign/
│       │           ├── bidding/
│       │           ├── budget/
│       │           ├── tracking/
│       │           └── integration/
│       │
│       └── resources/
│           └── application-test.yml
│
├── docs/
│   ├── architecture/
│   ├── database/
│   └── decisions/
│
├── load-tests/
├── Dockerfile
├── compose.yml
├── pom.xml
├── .env.example
├── .gitignore
└── README.md
```

This is the target structure. We'll create packages as their functionality is implemented.

## Understanding the layers

| Layer      | Responsibility                                  |
| ---------- | ----------------------------------------------- |
| Controller | Receive HTTP requests and return responses      |
| Service    | Execute business operations                     |
| Repository | Access persistent data                          |
| Entity     | Represent database records                      |
| DTO        | Define API request and response data            |
| Mapper     | Convert between entities and DTOs               |
| Strategy   | Encapsulate interchangeable algorithms          |
| Config     | Configure infrastructure and Spring components  |
| Exception  | Handle application errors consistently          |
| Event      | Represent something that happened in the system |

### Why package by feature?

The traditional layered structure often looks like this:

```text
controller/
service/
repository/
entity/
dto/
```

This works well for small applications. As the application grows, a single campaign feature may require navigating several large, unrelated directories.

With package-by-feature organization, campaign-related components remain together.

The trade-off is that we'll need to enforce module boundaries carefully and avoid circular dependencies or unnecessary duplication.

---

# 11. Design patterns we'll learn

We'll introduce design patterns when they solve an actual problem.

| Pattern                 | AdStream use case                                |
| ----------------------- | ------------------------------------------------ |
| Dependency Injection    | Managing dependencies between components         |
| Repository              | Abstracting database access                      |
| DTO                     | Separating API contracts from persistence models |
| Strategy                | Supporting different auction algorithms          |
| Factory                 | Selecting appropriate bidding implementations    |
| Chain of Responsibility | Applying campaign eligibility checks             |
| Builder                 | Constructing complex auction requests            |
| Publish-Subscribe       | Distributing events through Kafka                |
| Transactional Outbox    | Reliable event publishing                        |
| Cache-Aside             | Accelerating campaign retrieval                  |

For example, the Strategy pattern will allow us to support first-price and second-price auctions without rewriting the entire bidding engine.

We'll also discuss SOLID principles through these implementations.

---

# 12. Failure handling

A good backend project should demonstrate how it behaves when things go wrong.

| Failure                               | Expected behaviour                             |
| ------------------------------------- | ---------------------------------------------- |
| Redis unavailable                     | Fall back to PostgreSQL with bounded requests  |
| Kafka unavailable                     | Retain pending events in the outbox            |
| PostgreSQL unavailable                | Reject operations requiring authoritative data |
| Bidder timeout                        | Ignore the late bid and continue the auction   |
| Duplicate impression                  | Ignore duplicate billing                       |
| Duplicate Kafka event                 | Skip already processed events                  |
| Budget exhausted                      | Attempt the next eligible bidder               |
| No eligible campaigns                 | Return HTTP 204                                |
| Application crashes after reservation | Release expired reservations during recovery   |
| Campaign paused while cached          | Reject it during final eligibility validation  |
| Excessive publisher requests          | Apply rate limiting                            |

We'll write automated tests for these scenarios as we implement the corresponding features.

---

# 13. Testing strategy

We'll use four levels of testing.

| Test type           | Tools                             | Example                                  |
| ------------------- | --------------------------------- | ---------------------------------------- |
| Unit testing        | JUnit 5, Mockito                  | Highest eligible bidder wins             |
| Integration testing | Spring Boot Test, Testcontainers  | Campaign persistence in PostgreSQL       |
| Concurrency testing | JUnit, Java concurrency utilities | Concurrent auctions cannot exceed budget |
| Performance testing | k6                                | Measure auction latency and throughput   |

### Important test cases

- Highest eligible bidder wins.
- Bids below the minimum price are rejected.
- Expired campaigns cannot participate.
- Paused campaigns cannot win.
- Targeting rules filter campaigns correctly.
- Duplicate impressions cannot cause double billing.
- Concurrent advertisement requests cannot overspend a campaign budget.
- Expired reservations release funds.
- Duplicate Kafka events do not inflate reports.
- Redis failures trigger the database fallback.

These tests will be part of the implementation itself.

---

# 14. Development roadmap

We'll build AdStream in manageable phases.

| Phase  | Implementation                              | Main concepts                                      |
| ------ | ------------------------------------------- | -------------------------------------------------- |
| **1**  | Project initialization and PostgreSQL setup | Maven, Spring Boot, IoC, Docker                    |
| **2**  | Advertiser and publisher management         | REST, DTOs, JPA, validation                        |
| **3**  | Authentication and authorization            | Spring Security, JWT, filters                      |
| **4**  | Campaign, creative and ad slot management   | Entity relationships, transactions, Flyway         |
| **5**  | Targeting and bidding engine                | Collections, streams, interfaces, Strategy pattern |
| **6**  | Ad serving API                              | Request lifecycle, auction orchestration           |
| **7**  | Budget management                           | Concurrency, locking, atomic updates               |
| **8**  | Redis integration                           | Caching, expiration, invalidation                  |
| **9**  | Impression and click tracking               | Idempotency, reservations                          |
| **10** | Kafka integration                           | Event-driven architecture, outbox                  |
| **11** | Analytics and reporting                     | Aggregation, SQL, asynchronous processing          |
| **12** | Simulated external bidders                  | Java 21 virtual threads, deadlines, resilience     |
| **13** | Monitoring and performance optimization     | Metrics, profiling, indexes, load testing          |
| **14** | Deployment and resume preparation           | Docker, documentation, architecture decisions      |

Every phase will include testing.

We'll keep the first version backend-focused. Your React experience can later be used to build an advertiser dashboard and a sample publisher website for demonstrating the complete system.

---

# 15. How I'll mentor you

For every implementation phase, I'll follow this structure.

1. **Objective** — What we're building and why.
2. **Concepts** — Java and Spring Boot concepts you'll need.
3. **MERN comparison** — How the concepts relate to your existing experience.
4. **Design decisions** — Alternatives and trade-offs.
5. **Complete runnable code** — Every required file with its location.
6. **Code walkthrough** — Explanation of important classes, annotations and methods.
7. **JUnit tests** — Positive cases, edge cases and failure scenarios.
8. **Execution** — Commands to build, run and test the application.
9. **Verification** — Expected responses and database changes.
10. **Interview preparation** — Questions based on the implemented functionality.
11. **Checkpoint** — Wait for your confirmation before proceeding.

We'll also maintain a professional README and document significant architectural decisions as we progress.

---

# 16. What will make this project stand out on your resume?

By the end of the project, you should be able to demonstrate:

- Low-latency advertisement auctions.
- Concurrent bidder execution with deadlines.
- Transaction-safe campaign budget management.
- Redis-backed campaign caching.
- Kafka-based event processing.
- Idempotent impression and click tracking.
- Reliable event delivery using the transactional outbox pattern.
- Integration testing with containerized infrastructure.
- Measured performance improvements under load.
- Containerized deployment.

The strongest interview discussion will be around questions such as:

> How did you prevent two concurrent auctions from overspending the same campaign budget?

> What happens when Kafka is unavailable after an impression is recorded?

> How do you prevent stale Redis data from causing incorrect advertisement decisions?

> Why did you choose a modular monolith?

> How did you measure and optimize auction latency?

Our implementation will give you practical answers backed by working software and tests.

---

## Next step — Phase 1

Once you confirm, we'll begin with:

- Java 21 environment verification.
- Spring Boot project initialization.
- Maven project structure.
- Dependency selection.
- PostgreSQL through Docker Compose.
- Spring Boot database configuration.
- Flyway integration.
- Application health endpoint.
- First JUnit integration test.
- Explanation of Spring Boot startup, beans, IoC and dependency injection.

The workspace is currently empty, and I've left it unchanged as requested.

**I'll wait for your confirmation before writing any code.**
