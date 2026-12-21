# E-commerce Microservices — Learning Project

A work-in-progress e-commerce backend built with Java 21, Spring Boot, MongoDB, Spring Cloud OpenFeign, Eureka discovery, Spring Cloud Gateway, and Spring Retry.

## Services and request flow

| Component | Port | Responsibility |
| --- | ---: | --- |
| API Gateway | 9090 | Routes `/order/**` and `/inventory/**` using Eureka service IDs |
| Eureka Server | 8761 | Service registry and dashboard |
| Inventory Service | 8082 | Inventory CRUD backed by MongoDB |
| Order Service | 8081 | Places an order request and calls Inventory through Feign |
| MongoDB | 27017 | Inventory persistence |

```mermaid
flowchart LR
    Client[Client] -->|HTTP /order/** or /inventory/**| Gateway[Gateway :9090]
    Gateway -->|lb:// service route| Order[Order Service :8081]
    Gateway -->|lb:// service route| Inventory[Inventory Service :8082]
    Gateway --> Eureka[Eureka :8761]
    Order -->|Feign service discovery| Inventory
    Order --> Eureka
    Inventory --> Eureka
    Inventory --> Mongo[(MongoDB)]
```

Gateway routes order traffic to `lb://ecom-order-service` and inventory traffic to `lb://ecom-inventory-service`. Order's Feign client also looks up `ecom-inventory-service`. **Check the Order Eureka instance name before using gateway order routes:** its application is named `ecom-order-service`, but its POM artifact ID is `ecom-order-service`; verify the actual registered ID in Eureka.

## What has been added

- Four independently runnable Spring applications.
- Inventory CRUD endpoints and Spring Data MongoDB persistence.
- Declarative inventory HTTP calls with Spring Cloud OpenFeign.
- Eureka clients and server for service registration and discovery.
- Spring Cloud Gateway routes for order and inventory endpoints.
- A Feign retryer configured for 3 attempts, a 1-second initial interval, and a 3-second maximum interval.
- Spring Retry on Order's inventory lookup, configured for up to 3 attempts with a fixed 2-second delay on `RuntimeException`.
- A custom Feign error decoder and global exception handling.

## Configuration versions

| Component | Java | Spring Boot | Spring Cloud BOM |
| --- | ---: | ---: | ---: |
| Inventory | 21 | 4.2.0 | 2026.0.0 |
| Order | 21 | 4.0.0 | 2025.1.0 |
| Eureka Server | 21 | 4.2.0 | 2026.0.0 |
| API Gateway | 21 | 4.2.1 | 2026.0.1 |

These are the versions declared in the POM files. Dependency resolution and compatibility have not been verified.

## Repository layout

```text
microservices/
|-- README.md
|-- ecom-api-gateway/
|-- eureka-server/
|-- ecom-inventory-service/
|   |-- pom.xml
|   |-- mvnw / mvnw.cmd
|   `-- src/   # controller, service, Repository, model
`-- ecom-order-service/
    |-- pom.xml
    |-- mvnw / mvnw.cmd
    `-- src/   # controller, services, client, config, DTO, exception
```

## Run locally

Prerequisites: JDK 21, a working `JAVA_HOME`, MongoDB on port 27017, and network access to download Maven dependencies.

Inventory's checked-in MongoDB URI is `mongodb://localhost:27017/microservices/inventory`. Verify this setting: it contains two path segments, while MongoDB URIs ordinarily identify one database in the path. Choose the intended database and configure the collection separately through Spring Data mapping.

Start each application from its own directory in this order:

```powershell
# Eureka Server
.\mvnw.cmd spring-boot:run

# Inventory Service
.\mvnw.cmd spring-boot:run

# Order Service
.\mvnw.cmd spring-boot:run

# API Gateway
.\mvnw.cmd spring-boot:run
```

On macOS/Linux, use `./mvnw spring-boot:run`. Open [Eureka](http://localhost:8761) and confirm that Inventory, Order, and Gateway have registered. Then try the direct Order endpoint at `http://localhost:8081` and the gateway endpoint at `http://localhost:9090`. If gateway routing fails, check the Order service ID in Eureka against the gateway's configured `lb://ecom-order-service` route.

## API reference

| Service | Method | Path | Body | Normal response |
| --- | --- | --- | --- | --- |
| Inventory | POST | `/inventory` | Inventory JSON | `Product Added` |
| Inventory | GET | `/inventory/{productId}` | None | Inventory JSON |
| Inventory | PUT | `/inventory` | Inventory JSON | `Product Updated` |
| Inventory | DELETE | `/inventory/{productId}` | None | `Product Deleted` |
| Order | POST | `/order/{productId}` | None | Order success or out-of-stock text |

Gateway exposes the same paths on port 9090, subject to Eureka route matching.

Inventory example:

```json
{"productId":101,"quantity":5}
```

Order calls the retryable inventory lookup, subtracts one, saves via Feign `POST /inventory`, then checks the original quantity. As currently implemented, a zero-stock request can save quantity `-1` before returning an out-of-stock message. No order record, payment, or shipment is created. Inventory POST and PUT both call `repository.save(...)`.

### Example requests

After resolving MongoDB and starting the applications:

```powershell
Invoke-RestMethod -Method Post -Uri 'http://localhost:8082/inventory' -ContentType 'application/json' -Body '{"productId":101,"quantity":5}'
Invoke-RestMethod -Method Post -Uri 'http://localhost:8081/order/101'
Invoke-RestMethod -Method Get -Uri 'http://localhost:8082/inventory/101'

# Gateway equivalent, after verifying Eureka routes:
Invoke-RestMethod -Method Post -Uri 'http://localhost:9090/order/101'
```

These are example requests and expected behavior, not a report of a completed end-to-end test.

## Retry and error behavior

The inventory lookup in Order has Spring `@Retryable(retryFor = RuntimeException.class, maxAttempts = 3, backoff = @Backoff(delay = 2000))`. The Feign client also has a custom `Retryer.Default` configured for up to 3 attempts, starting at 1 second and capped at 3 seconds. The exact interaction and which failures Feign considers retryable should be reviewed. Do not assume retrying stock-changing operations is safe without idempotency protection.

`CustomErrorDecoder` converts a downstream 404 to `ProductNotFoundException("Product not found")` and a downstream 500 to `ProductNotFoundException("Product service internal error")`. The global exception handler responds with HTTP 404 for both, so downstream server errors currently lose their status. Inventory also uses `Optional.get()` for missing products and does not explicitly return a 404.

## Learning roadmap and known limitations

- Confirm the MongoDB URI and validate all service registration, gateway routes, and dependency versions.
- Preserve HTTP 500 for downstream server errors.
- Check stock before decrementing to prevent negative inventory.
- Align Feign's stock update with Inventory's PUT endpoint.
- Add validation and atomic stock decrement for concurrent orders.
- Add order persistence, order IDs, and idempotency.
- Add focused behavior and service communication tests.
- Explore Docker Compose and observability.

Existing tests only load application contexts and do not verify the complete order flow. Generated `target/` output and IDE files are excluded from publication.

Repository: [Santhosh6466/microservices](https://github.com/Santhosh6466/microservices).
