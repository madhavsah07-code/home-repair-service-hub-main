# Home Repair Service Hub (Spring Boot Lab 02)

Spring Boot REST API for **Home Repair Service Hub**, managing `CustomerProfile` records and `RepairRequest` listings backed by PostgreSQL and Spring Data JPA.

## Tech Stack

- **Java 21**
- **Spring Boot 4.1.2** (Spring Web MVC, Spring Data JPA, Jakarta Bean Validation)
- **PostgreSQL** (runtime persistence)
- **H2 (PostgreSQL mode)** (`test` scope for automated integration tests)
- **Maven Wrapper** (`./mvnw`)

## Project Structure

Base package: `edu.sst.homerepairservicehub`

- `HomeRepairServiceHubApplication` — Spring Boot entry point
- `entity/` — `CustomerProfile`, `RepairRequest`
- `dto/` — separate `*CreateRequest`, `*ReplaceRequest`, `*PatchRequest`, and `*Response` records
- `repository/` — `CustomerProfileRepository`, `RepairRequestRepository`
- `service/` — `CustomerProfileService`, `RepairRequestService`, `RequestInputSupport`
- `controller/` — `CustomerProfileController` (`/api/profiles`), `RepairRequestController` (`/api/listings`)

## Setup and Database Instructions

### 1. Start PostgreSQL

**Option A: Local PostgreSQL**

Create the database once:

```bash
createdb home_repair_service_hub
```

By default, `src/main/resources/application.properties` connects to:

- `DB_URL`: `jdbc:postgresql://localhost:5432/home_repair_service_hub`
- `DB_USERNAME`: `${USER:postgres}`
- `DB_PASSWORD`: *(empty by default)*

Override with environment variables when needed:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/home_repair_service_hub
export DB_USERNAME=postgres
export DB_PASSWORD=postgres
```

**Option B: Docker Compose**

```bash
docker compose up -d
export DB_USERNAME=postgres
export DB_PASSWORD=postgres
```

### 2. Run the Application

```bash
./mvnw spring-boot:run
```

The API listens on `http://localhost:8080`. Schema tables (`customer_profiles`, `customer_profile_tags`, `repair_requests`, `repair_request_tags`) are maintained with `spring.jpa.hibernate.ddl-auto=update` so records persist across application restarts.

### 3. Run Automated Tests

```bash
./mvnw test
```

Tests run against an in-memory H2 database configured in PostgreSQL compatibility mode (`src/test/resources/application.properties`).

## Endpoints & Walkthrough Examples

### Customer Profiles (`/api/profiles`)

| Method | Path | Handler | Status Codes |
|---|---|---|---|
| `POST` | `/api/profiles` | `create` | `201`, `400`, `409` |
| `GET` | `/api/profiles` | `findAll` | `200` |
| `GET` | `/api/profiles/{id}` | `findById` | `200`, `404` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200`, `400`, `404`, `409` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200`, `400`, `404`, `409` |
| `GET` | `/api/profiles/search?tag=...` | `searchByTag` | `200`, `400` |

Create **Sam Patel**:

```bash
curl -i -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Sam Patel",
    "email": "sam@example.test",
    "description": "Customer in North District",
    "tags": ["north-district"]
  }'
```

Search by tag (case-insensitive, complete tag match):

```bash
curl -s "http://localhost:8080/api/profiles/search?tag=NORTH-DISTRICT"
```

Replace (`PUT`) and partial update (`PATCH`):

```bash
curl -i -X PUT http://localhost:8080/api/profiles/1 \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Sam Patel",
    "email": "sam@example.test",
    "description": "Customer in North District",
    "tags": ["north-district", "weekend"]
  }'

curl -i -X PATCH http://localhost:8080/api/profiles/1 \
  -H "Content-Type: application/json" \
  -d '{
    "name": null,
    "description": "Customer in North District (available evenings)"
  }'
```

### Repair Requests (`/api/listings`)

| Method | Path | Handler | Status Codes |
|---|---|---|---|
| `POST` | `/api/listings` | `create` | `201`, `400`, `404` |
| `GET` | `/api/listings` | `findAll` | `200` |
| `GET` | `/api/listings/{id}` | `findById` | `200`, `404` |
| `PUT` | `/api/listings/{id}` | `replace` | `200`, `400`, `404` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200`, `400`, `404` |
| `GET` | `/api/listings/search?tag=...` | `searchByTag` | `200`, `400` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200`, `404` |

Create **Leaking kitchen tap** under Sam Patel (`customerId = 1`):

```bash
curl -i -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Leaking kitchen tap",
    "description": "Kitchen tap leaks at the base",
    "tags": ["plumbing"],
    "customerId": 1
  }'
```

Search listings by tag and fetch listings by owner:

```bash
curl -s "http://localhost:8080/api/listings/search?tag=PLUMBING"
curl -s "http://localhost:8080/api/listings/by-owner/1"
```

## DTO & Update Design Decisions

1. **Entities stay out of controllers**: Controllers only accept `*CreateRequest`, `*ReplaceRequest`, and `*PatchRequest` DTOs and return `*Response` DTOs. All entity mapping happens inside the `@Transactional` service layer.
2. **Generated IDs & immutable ownership**:
   - Database-generated `id` values are exposed only in `*Response` DTOs and preserved on `PUT`/`PATCH`.
   - `RepairRequestCreateRequest` requires `customerId` (verifying the `CustomerProfile` exists and returning `404` otherwise). `RepairRequestReplaceRequest` and `RepairRequestPatchRequest` omit `customerId` so listing ownership cannot be reassigned once created.
3. **PUT vs PATCH & Explicit `null` handling**:
   - `PUT` requires all editable fields (`name`/`email`/`description`/`tags` for profiles; `title`/`description`/`tags` for listings) and replaces the record's full editable state.
   - `PATCH` uses nullable optional fields. Both omitted fields and explicit `"field": null` values deserialize as `null` and are **ignored** so existing persisted values remain untouched (since every core domain field is required). Non-null fields provided in `PATCH` are validated—blank strings, malformed emails, or empty/blank tag arrays return `400 Bad Request`, and conflicting profile emails return `409 Conflict`.
4. **Tag normalization & JPQL matching**:
   - Tags are trimmed, deduplicated case-insensitively, and persisted in `@ElementCollection` join tables.
   - `findDistinctByTag` uses custom JPQL (`SELECT DISTINCT ... JOIN ... t WHERE LOWER(t) = LOWER(:tag)`) with bound parameters to match complete tags case-insensitively and return each matching record once.
   - `findByOwnerId` verifies `customerProfileRepository.existsById(ownerId)` before calling `findByOwner_Id(ownerId)`, returning `404` for an unknown owner and `200 []` for an existing owner with no listings.
5. **Error status codes (no global error handler)**:
   - Services throw Spring's `ResponseStatusException` (`400`, `404`, `409`), and Jakarta Bean Validation handles DTO constraint failures (`400`) via Spring Boot's default error handling.

## Verification Results

- **Automated integration suite (`./mvnw test`)**: All 7 tests across `HomeRepairApiIntegrationTest` and `HomeRepairServiceHubApplicationTests` pass (`0` failures, `0` errors), covering empty lists/no-match searches, the full walkthrough sample, `PUT`/`PATCH` including explicit `null` handling, mixed-case exact tag search (verifying partial tags return `[]`), owner lookups (existing with listings, existing with zero listings, unknown owner `404`), `400`/`404`/`409` error handling, and direct repository queries.
- **Live PostgreSQL & restart persistence verification**:
  - Created `Sam Patel` (`201`) and `Leaking kitchen tap` (`201`).
  - Verified mixed-case tag search (`NORTH-DISTRICT` / `PLUMBING` -> `200`), owner lookup (`/api/listings/by-owner/1` -> `200`), `PATCH` with `"name": null` preserving `"Sam Patel"` while updating `description` (`200`), `PUT` on `/api/listings/1` preserving `customerId: 1` (`200`), duplicate email `SAM@EXAMPLE.TEST` (`409`), invalid payload (`400`), missing profile (`404`), unknown owner (`404`), and empty search (`200 []`).
  - Stopped the application process, started a fresh JVM against PostgreSQL `home_repair_service_hub`, and confirmed `GET /api/profiles`, `GET /api/listings`, and `GET /api/listings/by-owner/1` returned the updated persisted DTO records.

## Postman Collection

Import [`postman/Home_Repair_Service_Hub_Lab02.postman_collection.json`](postman/Home_Repair_Service_Hub_Lab02.postman_collection.json) into Postman. It sets `baseUrl` (`http://localhost:8080`), saves created `profileId` and `listingId` collection variables automatically, and includes requests for all CRUD, search, owner-lookup, and error-handling test cases.
