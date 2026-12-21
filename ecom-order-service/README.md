# E-commerce Order Service

A work-in-progress Spring Boot service for learning microservice communication. It discovers Inventory through Eureka, calls it through Spring Cloud OpenFeign, and uses Spring Retry for inventory lookups.

## Runtime flow

```mermaid
sequenceDiagram
    actor Client
    participant Gateway as API Gateway :9090
    participant Order as Order Service :8081
    participant Eureka as Eureka :8761
    participant Inventory as Inventory Service :8082
    Client->>Gateway: POST /order/101
    Gateway->>Order: Route by lb://ecom-order-service
    Order->>Eureka: Resolve ecom-inventory-service
    Order->>Inventory: Feign GET /inventory/101 (retryable lookup)
    Inventory-->>Order: Inventory record
    Order->>Order: Subtract one from quantity
    Order->>Inventory: Feign POST /inventory
    Inventory-->>Order: Product Added
    Order-->>Client: Order response
```

The gateway order route requires Order to register in Eureka under `ecom-order-service`. Check the Eureka dashboard if routing fails. Requests can also target Order directly on port 8081.

## Feign client and retry configuration

- `EcomOrderServiceApplication` enables Feign clients and Spring Retry.
- `InventoryClient` discovers `ecom-inventory-service` by service ID. It declares `GET /inventory/{productId}` and `POST /inventory`.
- `InventoryService.getInventory` retries `RuntimeException` up to 3 attempts with a fixed 2-second delay.
- `customFeignConfig` configures Feign logging, an error decoder, and a Feign retryer with up to 3 attempts, a 1-second initial interval, and a 3-second maximum interval.
- `CustomErrorDecoder` maps downstream 404 and 500 responses to `ProductNotFoundException`. The global handler currently turns both into HTTP 404.

Review retry behavior and eligible exceptions before adding retries to stock updates. Retrying state-changing calls safely requires idempotency.

The previous RestClient code remains commented out, and RestClient/RestTemplate beans are still present. Active inventory calls use Feign.

## Run locally

Prerequisites: JDK 21, working `JAVA_HOME`, MongoDB, Eureka Server, and Inventory Service. Start Eureka (port 8761), Inventory (port 8082), Order (port 8081), then API Gateway (port 9090). Confirm service registration at [http://localhost:8761](http://localhost:8761).

From this directory, start Order:

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS/Linux, run `./mvnw spring-boot:run`. Dependencies are declared in this service's Maven POM.

## Order endpoint

| Method | URL | Result |
| --- | --- | --- |
| POST | `http://localhost:8081/order/{productId}` | Order success or out-of-stock text |
| POST | `http://localhost:9090/order/{productId}` | Gateway route, when Eureka service ID matches |

First add stock through Inventory:

```powershell
Invoke-RestMethod -Method Post -Uri 'http://localhost:8082/inventory' -ContentType 'application/json' -Body '{"productId":101,"quantity":5}'
Invoke-RestMethod -Method Post -Uri 'http://localhost:8081/order/101'
Invoke-RestMethod -Method Get -Uri 'http://localhost:8082/inventory/101'
```

The service currently fetches inventory, subtracts one and saves it, then checks the original quantity. A request made when quantity is zero can therefore decrement stock below zero before returning an out-of-stock message. Orders are not persisted.

## Source map

| File or folder | Purpose |
| --- | --- |
| `client/InventoryClient.java` | Declarative Feign requests to Inventory |
| `services/InventoryService.java` | Spring Retry around inventory lookup |
| `services/OrderService.java` | Order flow and stock update |
| `config/customFeignConfig.java` | Feign retryer, log level, and decoder |
| `config/CustomErrorDecoder.java` | Downstream 404/500 mapping |
| `exception/GlobalExceptionHandler.java` | HTTP responses for application exceptions |
| `src/main/resources/application.properties` | Port 8081 and Eureka configuration |

## Next steps

- Check Order's Eureka service ID against the gateway's `lb://ecom-order-service` route.
- Preserve downstream HTTP 500 instead of mapping it to 404.
- Check stock before decrementing and make the update atomic.
- Align the Feign stock update with Inventory's PUT route.
- Add idempotency, validation, order persistence, and focused tests.

The existing test only loads the application context; it does not verify the order flow.
