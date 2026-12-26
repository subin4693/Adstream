# Run AdStream locally

Use Docker with the Compose plugin. The stack runs a Java 21 Spring Boot application and PostgreSQL 17. The API binds to loopback and PostgreSQL stays inside the Compose network.

Create a local environment file once. The following commands generate credentials for the two management accounts.

```bash
(umask 077
  printf 'POSTGRES_PASSWORD=%s\n' "$(openssl rand -hex 24)"
  printf 'ADSTREAM_ADMIN_PASSWORD=%s\n' "$(openssl rand -hex 24)"
  printf 'ADSTREAM_VIEWER_PASSWORD=%s\n' "$(openssl rand -hex 24)"
  printf 'ADSTREAM_JWT_SECRET=%s\n' "$(openssl rand -base64 32)"
) > .env
docker compose up --build -d
docker compose logs -f app
```

Wait for Spring Boot to start, then call `curl -fsS http://localhost:8080/actuator/health`. Use `docker compose down` to stop the stack. Its named volume preserves database data. Leave `ADSTREAM_VIEWER_PASSWORD` empty to omit the viewer account.

## Authenticate and create a record

This example uses Bash and `jq`.

```bash
set -a
source ./.env
set +a
TOKEN=$(jq -n --arg password "$ADSTREAM_ADMIN_PASSWORD" \
  '{username:"admin", password:$password}' |
  curl -fsS http://localhost:8080/api/v1/auth/token \
    -H 'Content-Type: application/json' --data-binary @- |
  jq -er '.accessToken')

curl -fsS http://localhost:8080/api/v1/advertisers \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Acme","contactEmail":"ads@acme.example"}'
```

`admin` has catalog read and write access. The optional `viewer` can list and read any catalog resource. These are environment-configured management accounts. Their scope covers the whole catalog. The milestone has no advertiser or publisher sign-up or tenant isolation. JWTs expire in 15 minutes and are validated for signature, expiration, issuer and audience. The JWT signing secret must be Base64-encoded random data of at least 32 bytes before encoding. Keep the server bound to loopback for this local setup.

## CRUD endpoints

All resource routes use the prefix `/api/v1`.

| Method and path | Response |
|---|---|
| `POST /{resource}` | `201 Created` with a resource body and `Location` header |
| `GET /{resource}?page=0&size=20` | `200 OK` with items and pagination metadata. Page numbers start at zero and size is capped at 100. |
| `GET /{resource}/{id}` | `200 OK` with the resource |
| `PUT /{resource}/{id}` | `200 OK` with the updated resource. Send all writable fields. |
| `DELETE /{resource}/{id}` | `204 No Content` |

| Resource | Writable JSON fields |
|---|---|
| `advertisers` | `name`, `contactEmail` |
| `publishers` | `name`, `domain` (hostname only) |
| `campaigns` | `advertiserId`, `name`, `status` (`DRAFT`, `ACTIVE` or `PAUSED`), `startAt`, `endAt`, `bidCpmMicros`, optional `targetCountry` (two uppercase letters) and `targetDevice` (`MOBILE`, `DESKTOP` or `TABLET`) |
| `creatives` | `campaignId`, `name`, `imageUrl`, `destinationUrl`, `width`, `height` |
| `budgets` | Create with `campaignId` and a `limits` object containing `totalMicros` and `dailyLimitMicros`. Update with just those two limit fields at the top level. The resource ID is the campaign ID. Spend and reserved amounts are read-only. |

Use ISO 8601 timestamps such as `2027-01-01T00:00:00Z`. Money uses integer microdollars, so a $4 CPM bid is `4000000`. Omit targeting fields to allow any value on that dimension. Create the advertiser before its campaigns and create the campaign before its creatives or budget. Campaign and creative ownership is fixed after creation. Delete dependents before deleting the parent.

Errors use `application/problem+json`. Invalid input returns `400`, with field errors for rejected request bodies. Missing or invalid credentials return `401`, insufficient scope returns `403`, missing resources or parents return `404`, and conflicts such as duplicate budgets or deleting a referenced parent return `409`.

## Schema and transactions

Flyway applies the SQL migration at startup. Hibernate validates its mappings against that schema. Foreign keys protect parent references, a campaign ID can have only one budget, and PostgreSQL check constraints enforce schedule and budget invariants. Advertiser email and publisher domain are normalized to lowercase by the API and have unique indexes. Indexes on campaign advertiser and creative campaign IDs support parent lookups and foreign-key checks. The partial index on active campaigns supports the future serving query by end and start time. PostgreSQL must maintain those indexes on writes.

Java records describe request and response data. Bean Validation runs before business logic and the service defines transaction boundaries. Most writes use Spring Data JPA and JPA dirty checking. Budget creation uses a PostgreSQL insert that detects campaign-ID conflicts even when requests race. Budget updates and deletes lock the row before checking its balance. The daily limit is stored here for later enforcement by the auction and billing flow.

## Test

With Maven and Java 21 installed, run `mvn test` for unit tests or `mvn verify` for the full suite. The latter also needs Docker, because Testcontainers starts an isolated PostgreSQL instance for Flyway and HTTP integration tests. Compose builds the application image with the unit tests.

- The unit tests cover schedule, budget, and creative validation.
- The integration tests cover CRUD, access scopes, signature tampering, error responses, foreign keys and concurrent budget creation.
