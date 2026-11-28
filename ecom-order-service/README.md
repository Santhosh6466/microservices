# E-commerce Order Service

A Spring Boot service built while learning microservices. It now uses **Spring Cloud OpenFeign** to call the companion Inventory Service, check stock, and request a one-unit quantity reduction.

## Feign update

- `EcomOrderServiceApplication` enables Feign with `@EnableFeignClients`.
- `client/InventoryClient.java` declares `@FeignClient(name = "inventory-service", url = "http://localhost:8082")`.
- `getInventory(Long productId)` calls `GET /inventory/{productId}`.
- `updateInventory(Inventory inventory)` currently calls `POST /inventory`.
- `OrderService` delegates both HTTP calls to `InventoryClient`.
- The POM declares Spring Boot `4.0.0`, the Spring Cloud `2025.1.0` BOM, and `spring-cloud-starter-openfeign`, targeting Java 21.

The previous RestClient calls remain commented out for reference. RestClient and RestTemplate beans are still configured and injected, but the active calls use Feign. The old `/inventory55` lookup is no longer active.

## Service flow

```mermaid
sequenceDiagram
    actor Client
    participant Order as Order Service :8080
    participant Inventory as Inventory Service :8082
    participant DB as MongoDB
    Client->>Order: GET /order/101
    Order->>Inventory: Feign GET /inventory/101
    Inventory->>DB: findById(101)
    DB-->>Inventory: Inventory record
    Inventory-->>Order: productId and quantity
    alt Stock available
        Order->>Order: Subtract one from quantity
        Order->>Inventory: Feign POST /inventory
        Inventory->>DB: save(updated record)
        Inventory-->>Order: Product Added
        Order-->>Client: ORDER PLACED
    else Stock zero or below
        Order-->>Client: OUT OF STOCK
    end
```

For a null inventory body, the service also returns `OUT OF STOCK`. Missing products and failed HTTP calls are error paths rather than guaranteed out-of-stock responses. No order record is saved yet.

The Feign save currently uses Inventory's POST endpoint, which calls `repository.save(...)`. Inventory also exposes a PUT endpoint; aligning the client with that update route is a next step.

## Run locally

1. Install JDK 21 and configure `JAVA_HOME` and `PATH`.
2. Configure and start MongoDB and the companion `ecom-inventory-service` on port `8082`. See the project overview for the existing MongoDB configuration caveat.
3. Open a terminal in this service directory and run:

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS/Linux, use `./mvnw spring-boot:run`. Maven and dependencies may be downloaded on the first run. The configured dependency versions have not been build-verified here.

## Endpoint

| Method | URL | Normal response |
| --- | --- | --- |
| `GET` | `http://localhost:8080/order/{productId}` | `ORDER PLACED` or `OUT OF STOCK` |

First create an inventory record in the companion service:

```powershell
Invoke-RestMethod -Method Post -Uri 'http://localhost:8082/inventory' -ContentType 'application/json' -Body '{"productId":101,"quantity":5}'
Invoke-RestMethod -Method Get -Uri 'http://localhost:8080/order/101'
Invoke-RestMethod -Method Get -Uri 'http://localhost:8082/inventory/101'
```

A successful order should reduce quantity from `5` to `4`. These are expected results, not a completed runtime verification.

## Code guide

| Location | Purpose |
| --- | --- |
| `EcomOrderServiceApplication.java` | Starts the app and enables Feign clients |
| `client/InventoryClient.java` | Declares inventory lookup and stock-save HTTP calls |
| `controller/OrderController.java` | Exposes `/order/{productId}` using a Long product ID |
| `services/OrderService.java` | Checks quantity and delegates inventory calls to Feign |
| `dto/Inventory.java` | Receives product ID and quantity from Inventory |
| `config/Config.java` | Retains the earlier HTTP client beans |
| `exception/MyCustomException.java` | Custom exception from the earlier implementation |
| `exception/GlobalExceptionHandler.java` | Handles MyCustomException; active Feign failures are not mapped to it yet |
| `src/main/resources/application.properties` | Sets service name and port `8080` |

## Next steps

- Add consistent Feign error handling and HTTP timeouts.
- Align the stock-save call with Inventory's PUT update endpoint.
- Externalize the Inventory base URL.
- Move order creation to POST, since it changes state.
- Persist orders and return an order ID.
- Move stock decrement into an atomic operation owned by Inventory.
- Add request validation and focused behavior tests.

Run the existing context-load test with `.\mvnw.cmd test`. It does not cover the order flow. Builds and runtime behavior were not verified during this documentation update because Java was unavailable on PATH and JAVA_HOME was unset.

The root README and the companion Inventory Service README contain the complete project overview, inventory API reference, configuration notes, and learning roadmap.
