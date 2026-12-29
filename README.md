# E-commerce Microservices Demo

A complete demonstration of core microservices patterns built with **Java 21**, **Spring Boot**, **Spring Cloud**, **MongoDB**, **Netflix Eureka**, **OpenFeign**, **Spring Cloud Gateway**, **Spring Retry**, **Resilience4j**, and **OpenTelemetry + Zipkin**.

## Architecture

| Component | Port(s) | Responsibility |
| --- | ---: | --- |
| `eureka-server` | `8761` | Service registry and Eureka dashboard |
| `ecom-api-gateway` | `9090` | Reactive Spring Cloud Gateway (WebFlux) routing `/order/**` and `/inventory/**` via Eureka |
| `ecom-order-service` | `8081` | Places orders, calls Inventory via OpenFeign, applies resilience patterns, exports OTLP traces |
| `ecom-inventory-service` | `8082` | Inventory CRUD service backed by MongoDB |
| MongoDB | `27017` | Persistence for inventory documents (`microservices/inventory`) |
| OpenTelemetry Collector | `4317`, `4318` | Receives OTLP traces (gRPC/HTTP), batches, and exports to Zipkin |
| Zipkin | `9411` | Distributed tracing UI and span storage |

```mermaid
flowchart LR
    Client[Client] -->|"HTTP /order/** or /inventory/**"| Gateway["API Gateway :9090"]
    Gateway -->|"lb://ecom-order-service"| Order["Order Service :8081"]
    Gateway -->|"lb://ecom-inventory-service"| Inventory["Inventory Service :8082"]
    Gateway -.->|Discovery| Eureka["Eureka Server :8761"]
    Order -->|"OpenFeign + Resilience4j"| Inventory
    Order -.->|Register / Fetch| Eureka
    Inventory -.->|Register / Fetch| Eureka
    Inventory --> Mongo[(MongoDB :27017)]
    Order -->|"OTLP HTTP :4318"| Otel["OTel Collector :4317/:4318"]
    Otel -->|"Zipkin v2 spans"| Zipkin["Zipkin :9411"]
```

## Microservice Patterns Demonstrated

- **Service Discovery (Netflix Eureka)** — `eureka-server` acts as the central registry; `ecom-api-gateway`, `ecom-order-service`, and `ecom-inventory-service` register using `prefer-ip-address=true` and discover each other dynamically.
- **API Gateway (Spring Cloud Gateway WebFlux)** — Single entry point on port `9090` with load-balanced routes:
  - `/order/**` → `lb://ecom-order-service`
  - `/inventory/**` → `lb://ecom-inventory-service`
- **Inter-Service Communication (OpenFeign)** — Declarative REST client (`InventoryClient`) in `ecom-order-service` with full request/response logging and a custom `ErrorDecoder` + `GlobalExceptionHandler`.
- **Resilience & Fault Tolerance (Spring Retry + Resilience4j)**:
  - **Time Limiter** *(active)* — `@TimeLimiter(name = "inventoryServiceTimeLimiter", fallbackMethod = "timeLimiterFallbackMethod")` on `InventoryService.getInventory(Long productId)` returning `CompletableFuture<Inventory>`; `OrderService.placeOrder` awaits it via `.join()`.
  - **Circuit Breaker** *(configured, commented out)* — `COUNT_BASED` window (`sliding-window-size=6`, `minimum-number-of-calls=1`, `failure-rate-threshold=50`, `wait-duration-in-open-state=10s`, `permitted-number-of-calls-in-half-open-state=2`, auto-transition enabled).
  - **Rate Limiter** *(configured, commented out)* — `2` requests per `10s` with `timeout-duration=0` under instance `inventoryService`.
  - **Spring Retry** *(configured, commented out)* — `@EnableRetry` enabled with `@Retryable(retryFor = RuntimeException.class, maxAttempts = 3, backoff = @Backoff(delay = 2000))`.
- **Distributed Tracing & Observability (OpenTelemetry + Zipkin + Micrometer)**:
  - Added `spring-boot-starter-opentelemetry` and `feign-micrometer` to `ecom-order-service`.
  - Enabled 100% trace sampling (`management.tracing.sampling.probability=1.0`) and OpenFeign Micrometer instrumentation (`spring.cloud.openfeign.micrometer.enabled=true`).
  - Configured OTLP HTTP export to `http://localhost:4318/v1/traces`.
  - Provided Docker Compose stack (`otel-collector` + `zipkin`) exporting batched OTLP traces to `http://zipkin:9411/api/v2/spans`.

> **Configuration Notes:**
> - `@TimeLimiter` references instance `inventoryServiceTimeLimiter`, while `application.properties` configures `paymentService` (`resilience4j.timelimiter.instances.paymentService.*`). Align the names so the `2s` timeout applies instead of the `1s` default.
> - The commented-out `@CircuitBreaker` references `inventoryServiceCircuitBreaker` and `circuitBreakerfallbackMethod`, while `application.properties` configures `inventoryService`. Align the name and add the fallback method before re-enabling.

## Versions

| Module | Java | Spring Boot | Spring Cloud BOM | Key Dependencies |
| --- | ---: | ---: | ---: | --- |
| `eureka-server` | 21 | 4.2.0 | 2026.0.0 | Eureka Server |
| `ecom-api-gateway` | 21 | 4.2.1 | 2026.0.1 | WebFlux Gateway, Eureka Client |
| `ecom-inventory-service` | 21 | 4.2.0 | 2026.0.0 | Web MVC, MongoDB, Eureka Client, Lombok |
| `ecom-order-service` | 21 | 4.0.0 | 2025.1.0 | Web MVC, OpenFeign, Eureka Client, Spring Retry `2.0.13`, Resilience4j `2.4.0`, Actuator, OpenTelemetry, Feign Micrometer |

## Repository Structure

```text
microservices/
├── README.md
├── eureka-server/
├── ecom-api-gateway/
├── ecom-inventory-service/
│   └── README.md
└── ecom-order-service/
    ├── README.md
    └── src/main/java/com/microservices/ecomorderservice/observability/
        ├── docker-compose.yml
        └── otel-collector-config.yml
```

## API Endpoints

### Via API Gateway (`http://localhost:9090`)

| Method | Path | Routed Service | Description |
| --- | --- | --- | --- |
| `POST` | `/order/{productId}` | `ecom-order-service` | Place an order for a product |
| `GET` | `/inventory/{productId}` | `ecom-inventory-service` | Check inventory stock for a product |
| `POST` | `/inventory` | `ecom-inventory-service` | Add a new product to inventory |
| `PUT` | `/inventory` | `ecom-inventory-service` | Update an existing product |
| `DELETE` | `/inventory/{productId}` | `ecom-inventory-service` | Delete a product by ID |

Direct service URLs: `http://localhost:8081` (`ecom-order-service`) and `http://localhost:8082` (`ecom-inventory-service`).

## Running Locally

### Prerequisites

- **JDK 21** (`JAVA_HOME` configured)
- **MongoDB** running locally on `localhost:27017`
- **Docker** (optional, required for the OpenTelemetry Collector + Zipkin tracing stack)

### 1. Start Observability Stack (Optional)

```powershell
cd ecom-order-service/src/main/java/com/microservices/ecomorderservice/observability
docker compose up -d
```

- Zipkin UI: [http://localhost:9411](http://localhost:9411)
- OTel Collector OTLP endpoints: `localhost:4317` (gRPC), `localhost:4318` (HTTP)

### 2. Start Services (in order)

Run each service in its own terminal (on macOS/Linux, use `./mvnw spring-boot:run`):

1. **Eureka Server** (`:8761`)
   ```powershell
   cd eureka-server
   .\mvnw.cmd spring-boot:run
   ```
2. **Inventory Service** (`:8082`)
   ```powershell
   cd ecom-inventory-service
   .\mvnw.cmd spring-boot:run
   ```
3. **Order Service** (`:8081`)
   ```powershell
   cd ecom-order-service
   .\mvnw.cmd spring-boot:run
   ```
4. **API Gateway** (`:9090`)
   ```powershell
   cd ecom-api-gateway
   .\mvnw.cmd spring-boot:run
   ```

Confirm `ECOM-API-GATEWAY`, `ECOM-INVENTORY-SERVICE`, and `ECOM-ORDER-SERVICE` are registered on the Eureka dashboard at [http://localhost:8761](http://localhost:8761).

### 3. Quick Test

```powershell
# Add inventory
curl.exe -X POST http://localhost:9090/inventory -H "Content-Type: application/json" -d "{\"productId\":101,\"quantity\":10}"

# Place an order through the API Gateway
curl.exe -X POST http://localhost:9090/order/101
```

Then open [http://localhost:9411](http://localhost:9411) and click **Run Query** to inspect the distributed trace for the order request.
