    # Flight Search Service

A flight search aggregation API that queries multiple GDS (Global Distribution System) providers concurrently, merges their responses, and returns ranked results. Built with **Spring Boot 3.3** and **Clean Architecture** (Hexagonal / Ports & Adapters).


## Table of Contents

- [System Requirements](#system-requirements)
- [Quick Start](#quick-start)
- [Architecture](#architecture)
- [External Provider Integration](#external-provider-integration)
- [How to Build](#how-to-build)
- [How to Run](#how-to-run)
- [Configuration](#configuration)
- [Swagger / OpenAPI](#swagger--openapi)
- [API Reference](#api-reference)
- [Sample Request & Response](#sample-request--response)
- [Design Decisions](#design-decisions)
- [AI Tool Usage](#ai-tool-usage)

---

## System Requirements

| Requirement       | Version       |
|-------------------|---------------|
| Java (JDK)        | 21+           |
| Maven             | 3.9+          |
| PostgreSQL        | 16+           |
| Docker            | 20.10+        |
| Docker Compose    | 2.0+          |
| Podman (optional) | 4.0+          |

---

## Quick Start

Get the app running in 3 commands:

```bash
# 1. Clone and enter the project
git clone <repo-url> && cd search-service

# 2. Start PostgreSQL + app (uses stub providers, no API keys needed)
docker compose up -d

# 3. Search for flights
curl -s -X POST http://localhost:8080/api/v1/flights/search \
  -H "Content-Type: application/json" \
  -d '{
    "origin": "JFK",
    "destination": "LAX",
    "departureDate": "2026-07-15",
    "tripType": "ONE_WAY",
    "passengers": { "adults": 1 },
    "cabinClass": "ECONOMY"
  }' | python3 -m json.tool
```

The response includes flights from both providers (Amadeus + Sabre stubs), ranked by a composite score. Check `X-Trace-Id` in the response header for log correlation.

**Explore the API:** Open http://localhost:8080/swagger-ui/index.html for interactive docs.

**Run tests locally:**

```bash
mvn test        # 71 unit tests across all layers
```

**Stop everything:**

```bash
docker compose down -v
```

> **No external API keys required.** The app starts with `stub` profile by default, which uses built-in stub providers that simulate realistic GDS behavior (latency, failures, cabin pricing).

---

## Understanding the Codebase

If you're reviewing this project, here's a suggested reading order:

1. **Start with the domain** — `domain/model/` contains pure business entities with no framework dependencies. `SearchCriteria` → `FlightOption` → `SearchResult` tells you what the system does.

2. **Read the service** — `application/service/FlightSearchService.java` is the core orchestration: validate airports, fan out to providers, filter, rank, return. This is where the business logic lives.

3. **Compare two providers** — Look at `AmadeusProviderAdapter` and `SabreProviderAdapter` side by side. They implement the same port but handle completely different response structures. This is why hexagonal architecture matters here.

4. **Check the tests** — `FlightSearchServiceTest.java` covers the most critical behavior (aggregation, filtering, ranking, fault tolerance). The test names read like a specification.

5. **Look for "why" comments** — Comments in this codebase explain reasoning, not what the code does. Search for `// ` in the service, adapters, and config classes.

### Project Structure at a Glance

```
src/main/java/com/wego/flight/search/
├── domain/          Pure business models — no Spring, no JPA, no HTTP
├── application/     Use cases and ports — orchestration logic
├── infrastructure/  Spring, JPA, external APIs — frameworks live here
└── presentation/    REST API — controllers, DTOs, validation, error handling
```

**Dependency rule:** Inner layers never import outer layers. `domain/` has zero Spring imports. `application/` depends only on `domain/`. This is enforced by package structure, not tooling.

---

## Architecture

The project follows **Clean Architecture** with clear separation between business logic and infrastructure concerns.

```
src/main/java/com/wego/flight/search/
├── domain/                         # Enterprise business rules
│   ├── model/                      #   Pure domain entities & value objects
│   │   ├── SearchCriteria          #   Search parameters
│   │   ├── SearchResult            #   Aggregated search output
│   │   ├── FlightOption            #   Individual flight with pricing & ranking
│   │   ├── FlightSegment           #   Single leg of a journey
│   │   ├── PricingInfo             #   Price breakdown
│   │   ├── PassengerPricing        #   Per-passenger-type pricing
│   │   ├── SearchMetadata          #   Execution metadata & warnings
│   │   ├── Airport / Airline       #   Master data entities
│   │   ├── TripType                #   ONE_WAY, ROUND_TRIP
│   │   └── CabinClass              #   ECONOMY, PREMIUM_ECONOMY, BUSINESS, FIRST
│   └── repository/                 #   Domain repository interfaces
│       ├── AirportRepository
│       └── AirlineRepository
│
├── application/                    # Application business rules
│   ├── port/
│   │   ├── input/                  #   Driving ports (use cases)
│   │   │   └── FlightSearchUseCase
│   │   └── output/                 #   Driven ports (provider abstraction)
│   │       └── FlightSearchProviderPort
│   ├── dto/
│   │   └── FlightSearchCommand     #   Command object for search
│   └── service/
│       └── FlightSearchService     #   Core orchestration logic
│
├── infrastructure/                 # Frameworks & drivers
│   ├── config/                     #   Spring configuration (ObjectMapper, OpenAPI)
│   ├── persistence/                #   Database adapters
│   │   ├── entity/                 #   JPA entities (AirportEntity, AirlineEntity)
│   │   ├── repository/             #   Spring Data JPA interfaces
│   │   └── adapter/                #   Hexagonal adapters (domain <-> JPA)
│   └── external/                   #   External system integrations
│       └── provider/               #   Flight search providers
│           ├── config/             #     Provider configuration properties
│           ├── amadeus/            #     Amadeus GDS integration
│           │   ├── AmadeusClient             (interface)
│           │   ├── StubAmadeusClient         (stub implementation)
│           │   ├── AmadeusProviderAdapter     (FlightSearchProviderPort impl)
│           │   └── dto/                       (Amadeus-shaped response DTOs)
│           └── sabre/              #     Sabre GDS integration
│               ├── SabreClient               (interface)
│               ├── StubSabreClient           (stub implementation)
│               ├── SabreProviderAdapter       (FlightSearchProviderPort impl)
│               └── dto/                       (Sabre-shaped response DTOs)
│
└── presentation/                   # Interface adapters (REST API)
    ├── controller/                 #   REST endpoints
    │   └── FlightSearchController
    ├── request/                    #   Request DTOs with validation
    │   ├── FlightSearchRequest
    │   ├── PassengerRequest
    │   └── FilterRequest
    ├── response/                   #   Response DTOs
    │   ├── FlightSearchResponse
    │   ├── FlightOptionResponse
    │   ├── FlightSegmentResponse
    │   ├── PricingResponse
    │   ├── PassengerPricingResponse
    │   └── SearchMetadataResponse
    ├── mapper/
    │   └── FlightSearchMapper      #   Request/Response <-> Domain mapping
    └── exception/
        └── GlobalExceptionHandler   #   Centralized error handling
```

### Request Flow

```
HTTP Request
    |
    v
FlightSearchController          (presentation)
    |  validates input, maps to command
    v
FlightSearchService             (application)
    |  validates airports
    |  fans out to providers concurrently (CompletableFuture)
    |  each provider has a 5-second timeout
    |
    +---> AmadeusProviderAdapter ---> AmadeusClient (stub/real)
    +---> SabreProviderAdapter   ---> SabreClient   (stub/real)
    |
    |  aggregates results from all providers
    |  applies filters (directOnly, maxStops, preferredAirlines)
    |  calculates ranking scores (40% price, 30% duration, 30% stops)
    |  sorts by score descending, limits to maxResults
    v
FlightSearchResponse             (presentation)
    |
    v
HTTP Response
```

---

## Design Decisions

### 1. Clean Architecture (Hexagonal / Ports & Adapters)

**Decision:** Organize the codebase into domain, application, infrastructure, and presentation layers with strict dependency rules — inner layers never depend on outer layers.

**Why:** Flight search is inherently multi-provider. The business logic (ranking, filtering, aggregation) must not be coupled to any specific GDS provider's API shape. With ports and adapters, adding a new provider (e.g., Travelport) means implementing one interface — zero changes to business logic or other providers.

**Trade-off:** More files and packages than a flat MVC structure. For a service this size, some might consider it over-engineered. However, the provider adapter pattern has already proven its value — Amadeus and Sabre have completely different response structures, yet the service layer handles them identically.

### 2. Concurrent Provider Querying with Fault Isolation

**Decision:** Use `CompletableFuture` with a fixed thread pool and per-provider timeouts (5 seconds), rather than sequential calls.

**Why:** GDS providers have unpredictable latency (100ms–5s). Sequential querying would mean total latency = sum of all providers. Concurrent querying means total latency = max of all providers. With a 5-second timeout, a slow or dead provider doesn't block the response.

**Trade-off:** Concurrency adds complexity. Thread pool sizing (4 threads) is a baseline — in production this would need tuning based on load testing. The `exceptionally()` handler swallows provider errors as warnings rather than failing the whole search, which is the right trade-off for a search aggregator.

### 3. Stub Clients over Mocks for Provider Simulation

**Decision:** Build full stub implementations (`StubAmadeusClient`, `StubSabreClient`) with realistic behavior — configurable latency, failure rates, cabin class pricing multipliers, distinct carriers/hubs per provider — activated via Spring `@Profile("stub")`.

**Why:** Real GDS APIs require paid credentials and are rate-limited. Mocking at the unit test level doesn't exercise the adapter mapping logic. Stubs that mimic real API response structures (Amadeus's traveler-level pricing vs Sabre's fare-based pricing) validate the full integration path and make the app runnable without external dependencies.

**Trade-off:** Stubs are code that needs maintenance. If the real API response structure changes, stubs drift. The mitigation is that stubs share the same DTO classes that the real client would use.

### 4. Composite Ranking Algorithm (40% Price, 30% Duration, 30% Stops)

**Decision:** Normalize price, duration, and stops to 0–1 scores and combine with fixed weights, rather than sorting by a single dimension.

**Why:** Users don't just want the cheapest flight — they want the best value. A flight that's slightly more expensive but 3 hours shorter and non-stop is often preferable. The weighted score captures this trade-off. Weights are configurable constants, easy to adjust.

**Trade-off:** Fixed weights assume all users have the same priorities. A more sophisticated system would let users set their own weight preferences or use ML-based personalization. For an MVP, fixed weights are a reasonable starting point.

### 5. Caffeine over Valkey (Redis) for Caching

**Decision:** Use Caffeine (in-memory JVM cache) for airport/airline master data, not Valkey/Redis.

**Why:** The cached data is 8 airports + 8 airlines — static reference data that fits in a few hundred bytes. Valkey would add an extra container, network hops (~1-2ms per lookup), connection pool management, and a new failure mode. Caffeine serves the same data in nanoseconds with zero infrastructure.

**Trade-off:** In-memory cache is per-instance — if running multiple app instances, each has its own cache. This is fine for static data (identical across instances). If we later need shared mutable state (rate limiting, session data) or cache flight search results across instances, Valkey becomes the right choice.

**Configurability:** TTL and max-size are externalized as environment variables (`CACHE_TTL_MINUTES`, `CACHE_MAX_SIZE`) to avoid redeployment for tuning.

### 6. Structured JSON Logging with Logstash Encoder

**Decision:** Use `logstash-logback-encoder` for JSON structured logging, with four output profiles (console, file, console-file, plain).

**Why:** JSON logs are machine-parseable — essential for log aggregation tools (ELK, Datadog, CloudWatch). Structured fields (`traceId`, `searchId`, `origin`, `destination`, `executionTimeMs`) enable filtering and alerting without regex parsing. The profile system lets the same image run in different environments — JSON to stdout in Docker, rolling files on VMs, plain text for local development.

**Trade-off:** JSON is harder to read in a terminal. The `plain` profile exists for local development. In production, readability is handled by the log aggregation UI, not the raw output.

### 7. Trace ID at Servlet Filter Level

**Decision:** Implement trace ID as a servlet filter (`TraceIdFilter`) at highest precedence, not as a Spring interceptor or controller concern.

**Why:** A servlet filter runs before Spring's DispatcherServlet. This means the trace ID is present in logs even for requests that fail validation, hit 404, or throw exceptions before reaching the controller. It also returns `X-Trace-Id` in error responses, which interceptors or controller-level logic would miss.

**Trade-off:** The filter accepts an incoming `X-Trace-Id` header for distributed tracing propagation. In a microservice mesh, this enables request correlation across services. If no header is provided, a UUID is generated.

### 8. OWASP Dependency-Check in Docker Build Pipeline

**Decision:** Add a security scan stage in the Dockerfile between test and build, failing the build on CVSS >= 7 (HIGH/CRITICAL).

**Why:** Vulnerabilities in transitive dependencies are invisible during normal development. Catching them at build time — before the image is pushed — prevents deploying known-vulnerable code. The CVSS 7 threshold avoids blocking on low-severity issues while catching anything exploitable.

**Trade-off:** The scan adds build time (~1-3 minutes depending on NVD database freshness). It's placed after tests so test failures still fail fast. The NVD API key is optional but recommended to avoid rate limiting.

### 9. Multi-Stage Docker Build (5 Stages)

**Decision:** `deps` -> `test` -> `security` -> `build` -> `runtime`, with the final image containing only the JRE and the JAR.

**Why:** Each stage serves a specific purpose and enables Docker layer caching. Dependencies are cached by `pom.xml` hash — source code changes don't re-download deps. The runtime image uses `eclipse-temurin:21-jre` (no compiler, no Maven, no source code), minimizing attack surface and image size.

**Trade-off:** More stages mean a longer Dockerfile. The benefit is that `docker build` on source-only changes skips the deps stage entirely, and the final image is as small as possible.

### 10. Resilience4j Circuit Breaker on Provider Adapters

**Decision:** Add Resilience4j circuit breakers to `AmadeusProviderAdapter` and `SabreProviderAdapter` only — not to database calls or internal services.

**Why:** Without a circuit breaker, a dead provider costs 5 seconds (timeout) on every single search request. With a circuit breaker, after 5 consecutive failures in a 10-call window, the circuit opens and subsequent calls fail immediately (0ms) for a 30-second cooldown. Then 3 probe calls test if the provider has recovered. This protects the system from wasting resources on a known-dead provider.

**Why only provider adapters?** Database calls are local infrastructure protected by connection pooling and already cached via Caffeine. Circuit breakers add value on **remote, unreliable calls with unpredictable latency** — which is exactly what GDS provider APIs are.

**Why Resilience4j over alternatives?** Netflix Hystrix is deprecated (no Spring Boot 3/Java 21 support). Spring Cloud Circuit Breaker is just an abstraction that delegates to Resilience4j anyway. Alibaba Sentinel is powerful but overkill for two provider integrations. Resilience4j is lightweight, modular, and the de facto standard in the Spring ecosystem.

**Trade-off:** Circuit breaker state is per-instance (in-memory). In a multi-instance deployment, each instance tracks failures independently — one instance's circuit may be open while another's is closed. For GDS providers this is acceptable since failures are typically systemic (provider-wide outages), not instance-specific.

### 11. Spring Actuator Health Endpoint

**Decision:** Expose `/actuator/health` with DB, disk space, and circuit breaker checks. Used as Docker healthcheck for the app container.

**Why:** A health endpoint enables container orchestrators (Docker Compose, Kubernetes) to detect when the app is unhealthy and restart it. Including circuit breaker state in health means an operator can see at a glance if a provider is being circuit-broken. The 30-second `start_period` in docker-compose gives the JVM time to boot before health checks begin.

**Trade-off:** Only `health`, `info`, `circuitbreakers`, and `circuitbreakerevents` are exposed — no sensitive endpoints like `env` or `beans`. `show-details: always` is appropriate for internal services; for public-facing APIs you'd set it to `when_authorized`.

### Design and Decision Summary

| # | Decision | Key Rationale |
|---|---|---|
| 1 | Clean Architecture (Hexagonal) | Decouple business logic from provider API shapes |
| 2 | Concurrent provider querying | Latency = max(providers), not sum(providers) |
| 3 | Stub clients over mocks | Exercise full adapter mapping without paid API credentials |
| 4 | Composite ranking (40/30/30) | Users want best value, not just cheapest |
| 5 | Caffeine over Valkey | 16 static rows don't need a distributed cache |
| 6 | Structured JSON logging | Machine-parseable for log aggregation tools |
| 7 | Trace ID at servlet filter | Covers all responses including errors and 404s |
| 8 | OWASP in Docker build | Catch vulnerable deps before image is pushed |
| 9 | Multi-stage Docker build (5 stages) | Layer caching + minimal runtime image |
| 10 | Resilience4j circuit breaker | Stop calling dead providers — fail fast instead of waiting 5s per request |
| 11 | Actuator health endpoint | Container orchestrator can detect and restart unhealthy instances |

---

## External Provider Integration

The system is designed as if real GDS providers (Amadeus, Sabre) exist, with stub implementations as test doubles.

### How It Works

Each provider integration follows a three-layer pattern:

```
FlightSearchProviderPort          <-- Domain port (what the app needs)
        |
ProviderAdapter                   <-- Maps provider DTOs to domain models
        |
ProviderClient (interface)        <-- External API contract
        |
    +---+---+
    |       |
  Stub    Real (future)
```

**1. Client Interface** defines the contract for talking to the external API:

```java
public interface AmadeusClient {
    AmadeusFlightResponse searchFlights(SearchCriteria criteria);
}
```

**2. Provider-Specific DTOs** mirror real API response structures. Amadeus uses `FlightOffer > Itinerary > Segment` with traveler-level pricing. Sabre uses `Itinerary > Leg > Schedule` with fare-based pricing. Each has distinct field names, nesting, and passenger type codes (`ADULT` vs `ADT`).

**3. Provider Adapter** implements `FlightSearchProviderPort` and handles the mapping between provider-specific DTOs and domain models:

```java
@Component
public class AmadeusProviderAdapter implements FlightSearchProviderPort {
    private final AmadeusClient amadeusClient;

    @Override
    public List<FlightOption> search(SearchCriteria criteria) {
        AmadeusFlightResponse response = amadeusClient.searchFlights(criteria);
        // Map Amadeus DTOs -> domain FlightOption
    }
}
```

**4. Stub Client** simulates realistic provider behavior, activated via `@Profile("stub")`:

| Behavior              | Amadeus Stub        | Sabre Stub          |
|-----------------------|---------------------|---------------------|
| Latency simulation    | 100-500ms           | 150-600ms           |
| Random failure rate   | 5%                  | 5%                  |
| Cabin class pricing   | Multiplied (1x-5.5x)| Multiplied (1x-5.5x)|
| Carriers              | BA, AF, LH, AA      | UA, DL, SQ, EK      |
| Hub airports          | LHR, CDG, FRA, ORD  | SIN, DXB, ATL, IAH  |
| Passenger type codes  | ADULT, CHILD, SEATED_INFANT | ADT, CNN, INF |

### Multi-Provider Aggregation

The `FlightSearchService` handles multiple providers with different characteristics:

- **Concurrent querying** -- all providers are queried in parallel using `CompletableFuture` with a shared thread pool
- **Timeout isolation** -- each provider has a 5-second timeout; slow providers don't block others
- **Fault tolerance** -- if a provider fails or times out, its error is captured as a warning in the response metadata; remaining providers still return results
- **Response aggregation** -- results from all providers are merged into a single list
- **Unified ranking** -- a composite score (40% price, 30% duration, 30% stops) ranks flights from different providers on equal footing

### Adding a New Provider

1. Create a new package under `infrastructure/external/provider/` (e.g., `travelport/`)
2. Define the client interface and provider-specific DTOs
3. Implement `FlightSearchProviderPort` in a provider adapter
4. Create a stub client with `@Profile("stub")`
5. Add configuration properties to `ProviderConfig` and `application.yml`

The adapter is automatically discovered by Spring and injected into `FlightSearchService` via `List<FlightSearchProviderPort>`.

---

## How to Build

### Maven (local)

```bash
mvn clean package
```

### Docker

```bash
# Build the image (runs tests during build)
docker build -t flight-search-service .

# Build without cache
docker build --no-cache -t flight-search-service .
```

The Dockerfile uses a 4-stage multi-stage build:

| Stage     | Purpose                                      |
|-----------|----------------------------------------------|
| `deps`    | Downloads Maven dependencies (cached by layer)|
| `test`    | Runs unit tests; fails build if any test fails|
| `build`   | Packages the JAR                             |
| `runtime` | Minimal JRE image with the JAR only          |

### Docker Compose

```bash
# Build and start all services
docker compose up --build

# Build only (without starting)
docker compose build
```

### Podman

```bash
# Build the image
podman build -t flight-search-service .

# Build without cache
podman build --no-cache -t flight-search-service .
```

### Podman Compose

```bash
# Install podman-compose if not already installed
pip install podman-compose

# Build and start all services
podman-compose up --build

# Build only
podman-compose build
```

> **Note:** The `docker-compose.yml` file is compatible with both Docker Compose and Podman Compose without modification.

---

## How to Run

### Using Docker Compose (recommended)

```bash
# Start PostgreSQL and the application
docker compose up -d

# View logs
docker compose logs -f app

# Stop
docker compose down

# Stop and remove volumes
docker compose down -v
```

### Using Podman Compose

```bash
podman-compose up -d
podman-compose logs -f app
podman-compose down
```

### Running Locally (without Docker)

1. Start a PostgreSQL instance:

```bash
docker run -d --name flight-db \
  -e POSTGRES_DB=flight_search \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  -p 5432:5432 \
  postgres:16-alpine
```

2. Run the application:

```bash
mvn spring-boot:run
```

Or with a packaged JAR:

```bash
mvn clean package -DskipTests
java -jar target/search-service-1.0.0.jar
```

The application starts on `http://localhost:8080` by default.

---

## Configuration

All configuration is in `src/main/resources/application.yml` and can be overridden via environment variables.

### Database

| Variable      | Default          | Description              |
|---------------|------------------|--------------------------|
| `DB_HOST`     | `localhost`      | PostgreSQL host          |
| `DB_PORT`     | `5432`           | PostgreSQL port          |
| `DB_NAME`     | `flight_search`  | Database name            |
| `DB_USERNAME` | `postgres`       | Database username        |
| `DB_PASSWORD` | `postgres`       | Database password        |

### Server

| Variable      | Default | Description          |
|---------------|---------|----------------------|
| `SERVER_PORT` | `8080`  | Application port     |

### Spring Profile

| Variable                 | Default | Description                                                   |
|--------------------------|---------|---------------------------------------------------------------|
| `SPRING_PROFILES_ACTIVE` | `stub`  | Active profile. Use `stub` for development with mock providers|

### Provider Configuration

| Variable              | Default                       | Description                |
|-----------------------|-------------------------------|----------------------------|
| `AMADEUS_BASE_URL`    | `https://api.amadeus.com`     | Amadeus API base URL       |
| `AMADEUS_API_KEY`     | _(empty)_                     | Amadeus API key            |
| `AMADEUS_API_SECRET`  | _(empty)_                     | Amadeus API secret         |
| `AMADEUS_TIMEOUT_MS`  | `5000`                        | Amadeus request timeout    |
| `SABRE_BASE_URL`      | `https://api.sabre.com`       | Sabre API base URL         |
| `SABRE_CLIENT_ID`     | _(empty)_                     | Sabre client ID            |
| `SABRE_CLIENT_SECRET` | _(empty)_                     | Sabre client secret        |
| `SABRE_TIMEOUT_MS`    | `5000`                        | Sabre request timeout      |

### OpenAPI

| Variable                     | Default                   | Description                   |
|------------------------------|---------------------------|-------------------------------|
| `OPENAPI_SERVER_URL`         | `http://localhost:8080`   | Server URL shown in Swagger   |
| `OPENAPI_SERVER_DESCRIPTION` | `Local Development`       | Server description in Swagger |

### .env File

Copy and modify the `.env` file for Docker Compose:

```env
DB_HOST=postgres
DB_PORT=5432
DB_NAME=flight_search
DB_USERNAME=postgres
DB_PASSWORD=postgres
SERVER_PORT=8080
OPENAPI_SERVER_URL=http://localhost:8080
OPENAPI_SERVER_DESCRIPTION=Local Development
SPRING_PROFILES_ACTIVE=stub
AMADEUS_BASE_URL=https://api.amadeus.com
AMADEUS_API_KEY=
AMADEUS_API_SECRET=
AMADEUS_TIMEOUT_MS=5000
SABRE_BASE_URL=https://api.sabre.com
SABRE_CLIENT_ID=
SABRE_CLIENT_SECRET=
SABRE_TIMEOUT_MS=5000
```

---

## Swagger / OpenAPI

Once the application is running, access the interactive API documentation at:

| Resource     | URL                                          |
|--------------|----------------------------------------------|
| Swagger UI   | http://localhost:8080/swagger-ui/index.html   |
| OpenAPI JSON | http://localhost:8080/v3/api-docs             |
| OpenAPI YAML | http://localhost:8080/v3/api-docs.yaml        |

---

## Health Check & Monitoring

The application exposes health and monitoring endpoints via Spring Boot Actuator.

| Endpoint | Description |
|---|---|
| `GET /actuator/health` | Overall health status — checks DB connectivity, disk space, and circuit breaker states |
| `GET /actuator/info` | Application info metadata |
| `GET /actuator/circuitbreakers` | Current state of all circuit breakers (CLOSED/OPEN/HALF_OPEN) |
| `GET /actuator/circuitbreakerevents` | Recent circuit breaker state transitions and failure events |

### Health Response Example

```json
{
  "status": "UP",
  "components": {
    "circuitBreakers": {
      "status": "UP",
      "details": {
        "amadeus": { "state": "CLOSED", "failureRate": "0%" },
        "sabre": { "state": "CLOSED", "failureRate": "0%" }
      }
    },
    "db": {
      "status": "UP",
      "details": { "database": "PostgreSQL", "validationQuery": "isValid()" }
    },
    "diskSpace": {
      "status": "UP"
    }
  }
}
```

The app container in `docker-compose.yml` uses `/actuator/health` as its healthcheck with a 30-second start period for JVM warmup.

---

## API Reference

### Search Flights

```
POST /api/v1/flights/search
Content-Type: application/json
```

#### Request Body

| Field                        | Type     | Required | Description                                     |
|------------------------------|----------|----------|-------------------------------------------------|
| `origin`                     | string   | Yes      | 3-letter IATA airport code                      |
| `destination`                | string   | Yes      | 3-letter IATA airport code                      |
| `departureDate`              | date     | Yes      | Departure date (`YYYY-MM-DD`)                   |
| `returnDate`                 | date     | No       | Return date for round trips                     |
| `tripType`                   | string   | Yes      | `ONE_WAY` or `ROUND_TRIP`                       |
| `passengers.adults`          | integer  | Yes      | Number of adults (min: 1)                       |
| `passengers.children`        | integer  | No       | Number of children (default: 0)                 |
| `passengers.infants`         | integer  | No       | Number of infants (default: 0)                  |
| `cabinClass`                 | string   | Yes      | `ECONOMY`, `PREMIUM_ECONOMY`, `BUSINESS`, `FIRST`|
| `filters.directOnly`         | boolean  | No       | Only return non-stop flights (default: false)   |
| `filters.maxStops`           | integer  | No       | Maximum number of stops                         |
| `filters.preferredAirlines`  | string[] | No       | Filter by carrier IATA codes                    |
| `filters.maxResults`         | integer  | No       | Max results to return (default: 20)             |

#### Available Airports (Master Data)

`LAX`, `JFK`, `LHR`, `CDG`, `DXB`, `SIN`, `ORD`, `SFO`

#### Available Airlines (Master Data)

`AA` (American), `UA` (United), `DL` (Delta), `BA` (British Airways), `LH` (Lufthansa), `AF` (Air France), `EK` (Emirates), `SQ` (Singapore Airlines)

---

## Sample Request & Response

### Request

```bash
curl -X POST http://localhost:8080/api/v1/flights/search \
  -H "Content-Type: application/json" \
  -d '{
    "origin": "JFK",
    "destination": "LAX",
    "departureDate": "2026-07-15",
    "tripType": "ONE_WAY",
    "passengers": {
      "adults": 2,
      "children": 1,
      "infants": 0
    },
    "cabinClass": "ECONOMY",
    "filters": {
      "directOnly": false,
      "maxStops": 1,
      "maxResults": 5
    }
  }'
```

### Response

```json
{
  "searchId": "a3f1b2c4-5d6e-7f8a-9b0c-1d2e3f4a5b6c",
  "results": [
    {
      "segments": [
        {
          "carrier": "UA",
          "flightNumber": "UA456",
          "departureAirport": "JFK",
          "arrivalAirport": "LAX",
          "departureTime": "2026-07-15T09:30:00",
          "arrivalTime": "2026-07-15T12:45:00",
          "duration": "PT5H15M",
          "aircraftType": "Boeing 787-10"
        }
      ],
      "pricing": {
        "totalPrice": 1285.60,
        "currency": "USD",
        "passengerBreakdown": [
          {
            "type": "ADULT",
            "count": 2,
            "pricePerPassenger": 480.00
          },
          {
            "type": "CHILD",
            "count": 1,
            "pricePerPassenger": 360.00
          }
        ],
        "taxes": 158.40,
        "fees": 22.00
      },
      "providers": ["sabre"],
      "rankingScore": 0.85
    },
    {
      "segments": [
        {
          "carrier": "BA",
          "flightNumber": "BA287",
          "departureAirport": "JFK",
          "arrivalAirport": "LAX",
          "departureTime": "2026-07-15T14:00:00",
          "arrivalTime": "2026-07-15T17:20:00",
          "duration": "PT5H20M",
          "aircraftType": "Boeing 777-300ER"
        }
      ],
      "pricing": {
        "totalPrice": 1342.80,
        "currency": "USD",
        "passengerBreakdown": [
          {
            "type": "ADULT",
            "count": 2,
            "pricePerPassenger": 502.00
          },
          {
            "type": "CHILD",
            "count": 1,
            "pricePerPassenger": 376.50
          }
        ],
        "taxes": 165.66,
        "fees": 25.00
      },
      "providers": ["amadeus"],
      "rankingScore": 0.72
    },
    {
      "segments": [
        {
          "carrier": "AA",
          "flightNumber": "AA512",
          "departureAirport": "JFK",
          "arrivalAirport": "ORD",
          "departureTime": "2026-07-15T07:00:00",
          "arrivalTime": "2026-07-15T09:30:00",
          "duration": "PT2H30M",
          "aircraftType": "Airbus A320neo"
        },
        {
          "carrier": "AA",
          "flightNumber": "AA789",
          "departureAirport": "ORD",
          "arrivalAirport": "LAX",
          "departureTime": "2026-07-15T11:00:00",
          "arrivalTime": "2026-07-15T13:15:00",
          "duration": "PT3H15M",
          "aircraftType": "Airbus A321neo"
        }
      ],
      "pricing": {
        "totalPrice": 1095.20,
        "currency": "USD",
        "passengerBreakdown": [
          {
            "type": "ADULT",
            "count": 2,
            "pricePerPassenger": 410.00
          },
          {
            "type": "CHILD",
            "count": 1,
            "pricePerPassenger": 307.50
          }
        ],
        "taxes": 135.30,
        "fees": 18.00
      },
      "providers": ["amadeus"],
      "rankingScore": 0.68
    }
  ],
  "metadata": {
    "providersQueried": ["amadeus", "sabre"],
    "providersResponded": ["amadeus", "sabre"],
    "searchExecutionTimeMs": 342,
    "warnings": []
  }
}
```

### Error Response (Validation)

```bash
curl -X POST http://localhost:8080/api/v1/flights/search \
  -H "Content-Type: application/json" \
  -d '{
    "destination": "LAX",
    "tripType": "ONE_WAY",
    "passengers": { "adults": 1 },
    "cabinClass": "ECONOMY"
  }'
```

```json
{
  "timestamp": "2026-07-15T10:30:00",
  "status": 400,
  "error": "Validation Failed",
  "messages": [
    "origin: Origin airport is required",
    "departureDate: Departure date is required"
  ]
}
```

### Error Response (Unknown Airport)

```json
{
  "timestamp": "2026-07-15T10:30:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Unknown origin airport: XXX"
}
```

---

## AI Tool Usage

This project was built with **Claude Code** (Anthropic's CLI agent) as a pair-programming partner. Below is an honest account of how AI was used, what worked well, what didn't, and how I steered the process.

### Tool & Model

- **Tool:** Claude Code (CLI), running Claude Opus as the backing model
- **Usage pattern:** Conversational — I described what I wanted at a high level, reviewed what was generated, then iterated with corrections and follow-up prompts

### Effective Prompts & Techniques

**1. Architecture-first, code-second**

Rather than asking "build me a flight search service," I started with structural decisions and let the code follow naturally:

> *"Create a Spring Boot flight search service using Clean Architecture (Hexagonal). Domain layer with pure models, application layer with ports and services, infrastructure layer with JPA persistence and external provider adapters, presentation layer with REST controller."*

This worked well because giving the AI the architectural pattern upfront meant every generated class landed in the right package and followed the right dependency direction. Without this, AI tends to produce flat/anemic structures.

**2. Incremental commits as checkpoints**

> *"I want to reset this project from scratch. If you can create git commit log for this project from the beginning to the end, that's good."*

I asked Claude to rebuild the entire project layer-by-layer with a commit at each logical step. This produced a clean 12-commit history that tells a story: project skeleton, domain models, application layer, persistence, config, Amadeus provider, Sabre provider, presentation layer, database migration, tests, Docker, documentation. Each commit is self-contained and reviewable.

**3. Asking "why" before accepting suggestions**

When Claude suggested `logstash-logback-encoder` for structured logging, instead of accepting blindly I asked:

> *"Is logstash-logback-encoder better than Log4j or SLF4J?"*

This surfaced an important clarification — SLF4J is the facade (already in use), Logback is the implementation (already included by Spring Boot), and logstash-logback-encoder is just a JSON formatter plugin. Understanding the layering helped me make an informed decision rather than cargo-culting a dependency.

**4. Security-conscious follow-up**

> *"How about vulnerabilities?"*

Before adding any dependency, I asked Claude to research its CVE history. This revealed that logstash-logback-encoder has zero direct CVEs, while Log4j2 had the infamous Log4Shell (CVE-2021-44228, CVSS 10.0). The comparison gave me confidence in the choice and is a habit I'd apply to any dependency decision.

**5. Specific, constraint-driven requests**

> *"Add structured logging (JSON). Logger can either output to console or to file with rolling log."*

> *"Use INFO not DEBUG, so only INFO and ERROR will be captured."*

> *"Add trace-id in the log and return it as header in the response."*

Short, specific prompts with clear constraints produced better results than vague ones. Each prompt maps to a single concern — the AI doesn't have to guess priorities.

### How AI Helped Solve Specific Challenges

| Challenge | How AI Helped |
|---|---|
| **Stub client design** | Generated realistic Amadeus/Sabre stub implementations with configurable latency, failure rates, cabin class multipliers, and distinct carrier/hub data per provider — simulating real GDS API behavior without access to actual APIs |
| **Provider DTO mapping** | Produced the tedious but critical mapping code between provider-specific DTOs (Amadeus's traveler-level pricing vs Sabre's fare-based pricing) and unified domain models, including passenger type code translation (ADULT/CHILD/SEATED_INFANT vs ADT/CNN/INF) |
| **71 unit tests** | Generated comprehensive test coverage across all layers in a single pass — testing happy paths, edge cases (unknown airports, same origin-destination), filtering logic, ranking algorithm bounds, provider failure handling, and MockMvc controller validation |
| **Logback configuration** | Produced a multi-profile logback-spring.xml with four output modes (JSON console, JSON rolling file, both, plain text) and MDC-based structured fields — would have taken significant trial-and-error to get right manually |
| **Trace ID propagation** | Implemented a servlet filter approach (rather than interceptor) ensuring trace ID appears in all responses including error responses, with MDC integration so every log line includes it automatically |
| **Health endpoint setup** | When I asked to add a healthcheck, Claude added Spring Actuator with DB and disk space checks, configured it to expose only safe endpoints (health, info), and wired it into docker-compose as the app container's healthcheck with a 30-second start period for JVM warmup — a detail I wouldn't have thought to add |
| **Circuit breaker integration** | I asked Claude to identify which components need circuit breakers. It correctly analyzed the architecture and recommended only the two provider adapters (external GDS calls), not database adapters (local, cached). When I asked to compare circuit breaker libraries, Claude produced a detailed comparison of Resilience4j vs Netflix Hystrix vs Spring Cloud Circuit Breaker vs Alibaba Sentinel — covering maintenance status, Spring Boot 3 compatibility, and right-sizing for our use case. The implementation included per-provider circuit breaker instances, configurable thresholds via env vars, actuator monitoring endpoints, and fallback methods that re-throw to integrate with the existing FlightSearchService warning system |

### Evaluating & Refining AI Suggestions

Not everything was accepted as-is. Key refinements I made:
1. **Downgraded log level from DEBUG to INFO:** Claude defaulted to `DEBUG` level for the app logger. I corrected this because in production you don't want debug noise — only `INFO` and `ERROR` should be captured.

2. **Questioned dependency choices:** Rather than blindly accepting `logstash-logback-encoder`, I asked Claude to justify it against alternatives and check for vulnerabilities. This is a general principle — AI suggestions are proposals, not decisions.

3. add **Guided the Docker build pipeline:** When I asked to add vulnerability checks, Claude added the OWASP dependency-check as a new stage between test and build in the Dockerfile. The pipeline went from 4 stages (deps, test, build, runtime) to 5 stages (deps, test, **security**, build, runtime) — I reviewed the stage ordering to ensure the build still fails fast on test failures before spending time on the slower CVE scan.

4. **Evaluated circuit breaker libraries before choosing:** When I asked to add a circuit breaker, I didn't accept the first suggestion. I asked Claude to compare Resilience4j vs Netflix Hystrix vs Spring Cloud Circuit Breaker vs Alibaba Sentinel. The comparison revealed Hystrix is deprecated (no Spring Boot 3 support), Spring Cloud CB is just an abstraction over Resilience4j, and Sentinel is overkill for two providers. This validated Resilience4j as the right choice — but the decision was mine, informed by the comparison, not blindly delegated.

5. **Chose Caffeine over Valkey for caching:** When I asked "do we need caches here?", Claude correctly identified that only airport/airline master data (16 static rows) benefits from caching — not flight search results which are real-time and volatile. When I asked about Valkey (Redis fork), Claude laid out a clear comparison: Valkey adds an extra container, network hops, and failure modes for data that fits in a few hundred bytes of JVM heap. The recommendation was Caffeine now, Valkey later if we scale to multiple instances or need shared state. I also pushed to make the TTL and max-size configurable via environment variables rather than hardcoded — because defaults that can't be changed without redeployment are a common operational pain point.

### Limitations Encountered

| Limitation | Workaround |
|---|---|
| **JDK 26 + Lombok incompatibility** | Claude's initial Lombok version (1.18.34 from Spring Boot parent) failed on JDK 26. After seeing the `ExceptionInInitializerError`, I had Claude pin Lombok to 1.18.38 with explicit annotation processor paths — the AI couldn't have predicted this without hitting the error first |
| **JDK 26 + Mockito limitations** | Mockito inline mocks cannot mock certain JDK 26 classes (e.g., `MethodArgumentNotValidException`). We worked around this by constructing real instances in tests instead of mocking, which is arguably better practice anyway |
| **No runtime verification** | AI can generate code and run tests, but it can't click through Swagger UI or verify the actual HTTP response in a browser. I had to start the app locally and test the API manually to confirm everything worked end-to-end |
| **Verbose by default** | Claude tends to over-explain and add trailing summaries. I had to tell it to be concise. It also defaults to adding docstrings and comments — I prefer code that speaks for itself |

### What I'd Do Differently

- **Start with a failing test:** In hindsight, a TDD approach — writing a controller test first, then building inward — would have been more disciplined than building layer-by-layer. AI is good at making tests pass once you have a failing test to anchor on.
- **More manual code review:** I reviewed all generated code, but some patterns (like the ranking algorithm) I accepted based on reading rather than deriving myself. In production, I'd want to validate the math with concrete examples.
