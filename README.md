# SmartInventory

![Java 21](screenshots/badges/java.svg) ![JavaFX 21](screenshots/badges/javafx.svg) ![Spring Boot 4](screenshots/badges/spring-boot.svg) ![PostgreSQL 15](screenshots/badges/postgresql.svg) ![Docker Compose](screenshots/badges/docker.svg)

SmartInventory is a desktop application for small warehouse and workshop inventories. The JavaFX dashboard highlights items that need replenishment and shows how much capital is tied up in stock. The product workspace supports editing, combined filters, and CSV export for handoff.

> **61 automated tests passed locally** across the desktop and backend. GitHub Actions is configured for hosted verification.

![SmartInventory dashboard with synthetic stock levels, inventory value and replenishment priorities](screenshots/release-dashboard.png)

## Product walkthrough

![SmartInventory workflow showing a low-stock search, replenishment, updated metrics and a saved CSV](screenshots/release-walkthrough.gif)

[Watch the 49-second live application recording](screenshots/release-walkthrough.mp4)

The recording uses synthetic inventory. It follows one item from the low-stock filter through replenishment, updated dashboard metrics, and CSV export.

| Product workspace | Edit product |
| --- | --- |
| ![Product table with stock-status indicators and category filters](screenshots/release-products.png) | ![Edit form with the minimum stock field and both form actions](screenshots/release-edit.png) |

- **Replenishment** prioritizes zero-stock items, then orders low-stock items by the units needed to move above their minimum. Stock is low when it is positive and at or below the minimum.
- **Product management** supports create, edit and delete. The table combines name or ID, category and status filters with sorting.
- **CSV export** saves the filtered table in its current sort order. It uses UTF-8 with a BOM, semicolons and decimal commas for German Excel, with escaping for formula-like text.
- **Connection recovery** keeps the last successful inventory visible when a refresh fails. Network requests run outside the JavaFX application thread.

## Architecture and stack

~~~mermaid
flowchart TB
    subgraph desktop["Desktop module (Java 21)"]
        FX["JavaFX desktop"] --> CLIENT["InventoryClient"]
        CLI["Console"] --> CLIENT
        CLIENT -->|Default| HTTP["Java HTTP Client + Jackson"]
        CLIENT -.-> JDBC["JDBC fallback"]
    end

    subgraph backend["Backend module (Spring Boot 4)"]
        API["Spring MVC + validation"] --> SERVICE["Transactional product service"]
        SERVICE --> JPA["Spring Data JPA"]
        FLYWAY["Flyway"]
    end

    PG[("PostgreSQL 15")]
    HTTP -->|JSON over HTTP| API
    JPA --> PG
    FLYWAY -->|V1 and V2 migrations| PG
    JDBC -.->|Schema-aware SQL| PG
~~~

| Module | Responsibility |
| --- | --- |
| [desktop](desktop/) | Java 21, JavaFX 21 and CSS, desktop and console entry points, HTTP client, dashboard calculations, filtering and CSV export |
| [backend](backend/) | Spring Boot 4, REST controllers and validation, transactional service, Spring Data JPA, Flyway, Actuator and OpenAPI |
| [database](database/) | Original schema fixture for upgrade tests and a separate synthetic demo seed |
| [Verification workflow](.github/workflows/ci.yml) | Maven reactor on Java 21 with Docker-backed PostgreSQL integration tests |

Prices and inventory totals use `BigDecimal`. PostgreSQL stores unit prices as `NUMERIC(10,2)`. The application updates the desktop from completed asynchronous requests. The backend enforces product IDs and validates data at the API boundary.

## Run the synthetic demo

Install **JDK 21**, **Maven 3.9 or newer**, and **Docker with Compose v2**. Start Docker in Linux container mode. Run commands from the repository root.

### 1. Start PostgreSQL and the backend

Copy `.env.example` to `.env.demo` and set a unique local `POSTGRES_PASSWORD` in the copy. The example leaves it blank. An operating-system environment variable with the same name takes precedence over the file. The examples below use the default port of `8080`.

~~~sh
cp .env.example .env.demo
docker compose --env-file .env.demo -p smartinventory-demo up --build --wait
~~~

On PowerShell, use `Copy-Item .env.example .env.demo` for the first command. PostgreSQL has no published host port and stores its data in a volume scoped to `smartinventory-demo`. Only the API is published, on loopback. A different project name gives a separate database volume.

### 2. Load sample products

The seed assumes the default database and user in `.env.example`. Existing IDs are preserved if the seed is run again.

~~~sh
docker compose --env-file .env.demo -p smartinventory-demo exec -T db psql -v ON_ERROR_STOP=1 -U smartinventory -d smartinventory < database/demo-data.sql
~~~

On PowerShell, send UTF-8 to the container.

~~~powershell
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
Get-Content database/demo-data.sql -Raw -Encoding UTF8 |
  docker compose --env-file .env.demo -p smartinventory-demo exec -T db psql -v ON_ERROR_STOP=1 -U smartinventory -d smartinventory
~~~

### 3. Launch the desktop

~~~sh
mvn -pl desktop javafx:run
~~~

The JavaFX entry point is `org.example.InventoryApp`. The console entry point is `org.example.Main` in the desktop module. Both default to `http://localhost:8080`. When changing `API_PORT`, set `INVENTORY_API_BASE_URL` to the corresponding URL. The desktop uses REST by default and supports an explicit JDBC fallback via `INVENTORY_TRANSPORT=jdbc`. Leave that override unset for the demo.

Try filtering **Automatisierung** and **Niedriger Bestand** together, replenish the matching product above its minimum, and return to the dashboard to see the totals update. Closing JavaFX and running the following command removes the demo containers and keeps their inventory volume.

~~~sh
docker compose --env-file .env.demo -p smartinventory-demo down
~~~

### API and migrations

- [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html)
- [OpenAPI JSON](http://127.0.0.1:8080/v3/api-docs)
- [Health](http://127.0.0.1:8080/actuator/health)

| Method | Path | Success |
| --- | --- | --- |
| GET | `/api/v1/products` | 200, sorted by ID |
| GET | `/api/v1/products/{id}` | 200 |
| POST | `/api/v1/products` | 201 with a Location header |
| PUT | `/api/v1/products/{id}` | 200 |
| DELETE | `/api/v1/products/{id}` | 204 |

POST requires an ID. POST and PUT both accept a name, price and quantity, plus optional `category` and `minimumStock`. Omitted or null metadata defaults to `OTHER` and `0` on create and preserves existing values on update. Invalid requests, unknown products and duplicate IDs return problem details with status 400, 404 and 409 respectively.

Flyway V1 creates the original `products` table. V2 adds constrained category and minimum stock fields and preserves existing product values. Compose enables migrations for its own database. An unversioned V1 copy requires explicit `INVENTORY_BASELINE_EXISTING=true` after inspecting its schema. Hibernate validates the schema, and Flyway clean is disabled.

For a native backend run, set `DB_URL`, `DB_USER`, and `DB_PASSWORD` for a dedicated database, then run `mvn -pl backend spring-boot:run`. Native startup validates by default. Set `INVENTORY_MIGRATIONS_ENABLED=true` when initializing a dedicated empty database. The legacy JDBC fallback uses these same connection variables, supports V1 and V2, and leaves schema management to Flyway.

The Compose setup targets local evaluation. The API has no authentication or TLS, and the sample Compose database uses the PostgreSQL initialization account. Initialization credentials are applied when the volume is created. Editing the environment file alone does not rotate them.

## Build and test

Run the full suite in a fresh checkout with Docker running.

~~~sh
mvn clean verify
~~~

Desktop tests cover filters, exact monetary calculations, CSV encoding and escaping, input validation, loopback HTTP and legacy JDBC using H2. Backend tests exercise REST, persistence and Flyway with H2 and disposable PostgreSQL 15 Testcontainers, including an upgrade from V1 using synthetic records. GitHub Actions is configured to run the reactor on Java 21 on pushes and pull requests.
