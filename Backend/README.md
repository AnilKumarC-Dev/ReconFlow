# ReconFlow backend

Spring Boot 4 microservices for the reconciliation MVP. The functional requirements describe a modular application; this backend uses independently runnable service applications to follow the requested microservice architecture.

## Services

| Service | Owns | Local port | PostgreSQL schema |
| --- | --- | ---: | --- |
| Run | Run lifecycle and orchestration | 8081 | `reconflow_run` |
| Import | Feed files, validation and normalization | 8082 | `reconflow_import` |
| Matching | Comparison results and match rules | 8083 | `reconflow_matching` |
| Exception | Exception review, notes and review history | 8084 | `reconflow_exception` |
| Reporting | Run history queries and CSV exports | 8085 | `reconflow_reporting` |
| Analysis | Dashboard aggregates and analysis | 8086 | `reconflow_analysis` |

Each service has its own Flyway migration and `audit_log` table. Local development uses one PostgreSQL instance with a separate schema per service. Production deployments should give each service its own database and credentials. Services will communicate through explicit APIs; a broker and service registry are intentionally omitted from the MVP foundation.

Generative AI suggestions are not enabled. The analysis service provides deterministic local suggestions from exception reason codes; no trade data is sent to an external model.

## Run, import, matching, exception, reporting and analysis APIs (Backend 2–6)

- `POST /api/runs` creates a `PENDING` run.
- `GET /api/runs?page=0&size=20` lists runs newest first (page size 1–100).
- `GET /api/runs/{runId}` returns run state and attached file IDs.
- `POST /api/runs/{runId}/files?feedType=INTERNAL|EXTERNAL` accepts multipart field `file`; replacements are allowed only while the run is `PENDING`.
- `POST /api/runs/{runId}/start` accepts only when both current feeds passed server validation, atomically changes `PENDING` to `RUNNING`, executes matching, and records `COMPLETED` or `FAILED`.
- `GET /api/runs/{runId}/results?page=0&size=100` returns paginated, immutable comparison results for completed runs.
- `GET /api/runs/{runId}/exceptions?status=OPEN&page=0&size=100` returns run exceptions; `status` may be `OPEN`, `IN_REVIEW`, or `RESOLVED`.
- `GET /api/exceptions/{exceptionId}` returns comparison details and review status.
- `PATCH /api/exceptions/{exceptionId}` accepts `status`, `note`, and/or `reason`; resolution and reopening require a reason.
- `GET /api/exceptions/{exceptionId}/history?page=0&size=100` returns the ordered note and status-change history.
- `GET /api/reports/runs?page=0&size=20` returns the run history through the reporting service.
- `GET /api/runs/{runId}/report.csv` downloads one row per distinct trade reference, including original source fields, comparison reasons, and the latest exception review status.
- `GET /api/dashboard` returns latest/recent runs, completed-run match rates, global review counts, and exception reason counts.
- `GET /api/exceptions/{exceptionId}/suggestions` returns local, rule-based review suggestions for that exception.

The run service proxies uploads to the import service. The import service keeps each original CSV immutable, stores its SHA-256, returns row/field validation issues, and saves normalized trades only when the entire file is valid. Supported currencies are ISO 4217 codes recognized by the Java runtime. Prices allow up to 8 fractional digits after trailing zeroes are removed. Uploads are limited to 25 MB; responses include up to 1,000 issues plus the total count and a truncation flag.

The matching service reads normalized trades through the import service's internal paginated endpoint `GET /internal/files/{fileId}/trades?page=0&size=1000`, compares by exact trade ID and all six required fields, and persists one result per distinct trade reference. Matched results use `MATCHED`; exceptions include machine-readable difference or missing-record reason codes and both source snapshots. The service exposes internal execution and results endpoints for run orchestration. Matching uses the run's versioned `exact-v1` rule.

After matching, the exception service creates one `OPEN` review item per `EXCEPTION` result before the run can complete. Notes, status changes, resolutions, and reopen reasons are retained in exception history and the service audit log. Reopening a `RESOLVED` exception is allowed only as `OPEN` and requires a reason. The demo actor is `demo-operator` until authentication is added.

CSV exports include one row per distinct trade reference, both original source-field maps, comparison status/reasons, and the latest review status (blank for matches). Formula-like text cells are marked as text for spreadsheet safety. Each export is recorded with its row count and SHA-256 in the reporting service audit log.

The analysis service derives dashboard metrics from run and exception APIs. Exception suggestions are deterministic local rules keyed by reason code, not generative AI; no trade data is sent to an external model. Suggestions are advisory and never change exception status or source records.

The `/internal/**` endpoints are service-to-service contracts and must not be exposed publicly. Authentication and deployment network policy are not yet implemented; this is a demo MVP foundation, not a production-ready fintech deployment. Matching currently executes synchronously during the start request; asynchronous processing is deferred until the core workflow is complete.

## Prerequisites

- Java 21
- Docker Compose for local PostgreSQL

## Build and run

```sh
docker compose up -d postgres
./mvnw test
./mvnw -pl services/run-service spring-boot:run
```

Run other services with the corresponding module path, for example `services/import-service`. Service ports and schema names can be overridden with `SERVER_PORT` and `DB_SCHEMA`. Database connection settings can be overridden with `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. The run service uses `IMPORT_SERVICE_URL`, `MATCHING_SERVICE_URL`, `EXCEPTION_SERVICE_URL`, `REPORTING_SERVICE_URL`, and `ANALYSIS_SERVICE_URL`; the matching service uses `IMPORT_SERVICE_URL`; the exception service uses `MATCHING_SERVICE_URL`; the reporting service uses `RUN_SERVICE_URL`; and the analysis service uses `RUN_SERVICE_URL` and `EXCEPTION_SERVICE_URL`. The local Compose credentials are for development only.

All services expose health and info at `/actuator/health` and `/actuator/info`. Database migrations run at startup; a service fails startup if its database is unavailable.
