# E-commerce Microservices

An e-commerce microservices project built with Java 21, Spring Boot, Spring Cloud, MongoDB, Netflix Eureka, OpenFeign, Spring Cloud Gateway, Spring Retry, and Resilience4j.

## Architecture

| Service | Port | Responsibility |
| --- | ---: | --- |
| `eureka-server` | `8761` | Service registry and Eureka dashboard |
| `ecom-api-gateway` | `9090` | Reactive Spring Cloud Gateway routing `/order/**` and `/inventory/**` via Eureka |
| `ecom-order-service` | `8081` | Places orders and calls Inventory using OpenFeign, Spring Retry, and Resilience4j (Rate Limiter, Circuit Breaker, Time Limiter) |
| `ecom-inventory-service` | `8082` | Inventory CRUD service backed by MongoDB |
| MongoDB | `27017` | Persistence for inventory documents (`microservices/inventory`) |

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
```

## What's New

- **Resilience4j Time Limiter (`ecom-order-service`)** *(currently active)*:
  - Updated `InventoryService.getInventory(Long productId)` to return `CompletableFuture<Inventory>` using `CompletableFuture.supplyAsync(...)` and annotated it with `@TimeLimiter(name = "inventoryServiceTimeLimiter", fallbackMethod = "timeLimiterFallbackMethod")`.
  - Updated `OrderService.placeOrder` to call `inventoryService.getInventory(productId).join()`.
  - Added `timeLimiterFallbackMethod(Long productId, Throwable throwable)` returning a completed future with quantity `0`.
  - Added Time Limiter properties (`timeout-duration=2s`, `cancel-running-future=true`).
- **Resilience4j Circuit Breaker (`ecom-order-service`)** *(configured, currently commented out)*:
  - Added `COUNT_BASED` circuit breaker configuration in `application.properties` (`sliding-window-size=6`, `minimum-number-of-calls=1`, `failure-rate-threshold=50`, `wait-duration-in-open-state=10s`, `permitted-number-of-calls-in-half-open-state=2`, auto-transition enabled, recording `RuntimeException`/`IOException`, ignoring `IllegalArgumentException`).
- **Inventory Controller Restored (`ecom-inventory-service`)**: Removed the simulated `"Inventory Service is Down"` exception in `InventoryController.checkInventory` and restored `return inventoryService.checkStock(productId);`.
- **Resilience4j Rate Limiter (`ecom-order-service`)** *(configured, currently commented out)*:
  - Added `resilience4j-spring-boot4` (`2.4.0`), `spring-boot-starter-aspectj`, and `spring-boot-starter-actuator`.
  - Configured limit: `2` requests per `10s` with `timeout-duration=0` under `inventoryService`.
- **Order Service Cleanup**: Removed unused `RestTemplate` and `RestClient` fields from `OrderService`.
- **API Gateway (`ecom-api-gateway`)**: Added Spring Cloud Gateway (WebFlux) on port `9090` with Eureka-backed load-balanced routes:
  - `/order/**` → `lb://ecom-order-service`
  - `/inventory/**` → `lb://ecom-inventory-service`
- **Spring Retry in Order Service** *(currently commented out)*: Added `spring-retry` (`2.0.13`) and `aspectjweaver`, enabled `@EnableRetry` on `EcomOrderServiceApplication`, and configured `@Retryable(retryFor = RuntimeException.class, maxAttempts = 3, backoff = @Backoff(delay = 2000))`.
- **Order Endpoint & Port Update**: Updated `OrderController` to `@PostMapping("/{productId}")` and moved `ecom-order-service` from port `8080` to `8081`.
- **Eureka Client Configuration**: Explicitly configured `eureka.client.service-url.defaultZone=http://localhost:8761/eureka/` and `eureka.instance.prefer-ip-address=true` across both `ecom-order-service` and `ecom-inventory-service`.

> **Configuration Notes:**
> - `@TimeLimiter` uses instance name `inventoryServiceTimeLimiter`, while `application.properties` configures `paymentService` (`resilience4j.timelimiter.instances.paymentService.*`). Rename one to match so the `2s` timeout applies instead of the `1s` default.
> - The commented-out `@CircuitBreaker` uses `inventoryServiceCircuitBreaker` and `circuitBreakerfallbackMethod`, whereas `application.properties` configures `inventoryService`. Align the name and add the fallback method before enabling it.

## Versions

| Module | Java | Spring Boot | Spring Cloud BOM | Extra |
| --- | ---: | ---: | ---: | --- |
| `eureka-server` | 21 | 4.2.0 | 2026.0.0 | — |
| `ecom-api-gateway` | 21 | 4.2.1 | 2026.0.1 | WebFlux Gateway |
| `ecom-inventory-service` | 21 | 4.2.0 | 2026.0.0 | MongoDB, Lombok |
| `ecom-order-service` | 21 | 4.0.0 | 2025.1.0 | OpenFeign, Spring Retry `2.0.13`, Resilience4j `2.4.0`, Actuator |

## Repository Structure

```text
microservices/
├── README.md
├── eureka-server/
├── ecom-api-gateway/
├── ecom-inventory-service/
│   └── README.md
└── ecom-order-service/
    └── README.md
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

Direct service URLs are also available on `http://localhost:8081` (`ecom-order-service`) and `http://localhost:8082` (`ecom-inventory-service`).

## Running Locally

### Prerequisites

- JDK 21 (`JAVA_HOME` configured)
- MongoDB running locally on `localhost:27017`

### Startup Order

Start each service in its own terminal in the following order:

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

On macOS/Linux, use `./mvnw spring-boot:run`.

Once started, open the Eureka dashboard at [http://localhost:8761](http://localhost:8761) to confirm `ECOM-API-GATEWAY`, `ECOM-INVENTORY-SERVICE`, and `ECOM-ORDER-SERVICE` are registered.

### Quick Test

```powershell
# Add inventory
curl.exe -X POST http://localhost:9090/inventory -H "Content-Type: application/json" -d "{\"productId\":101,\"quantity\":10}"

# Place an order through the API Gateway
curl.exe -X POST http://localhost:9090/order/101
```
