    # Flight Search Service

A flight search aggregation API that queries multiple GDS (Global Distribution System) providers concurrently, merges their responses, and returns ranked results. Built with **Spring Boot 3.3** and **Clean Architecture** (Hexagonal / Ports & Adapters).

---

## Table of Contents

- [System Requirements](#system-requirements)
- [Architecture](#architecture)
- [External Provider Integration](#external-provider-integration)
- [How to Build](#how-to-build)
- [How to Run](#how-to-run)
- [Configuration](#configuration)
- [Swagger / OpenAPI](#swagger--openapi)
- [API Reference](#api-reference)
- [Sample Request & Response](#sample-request--response)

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
