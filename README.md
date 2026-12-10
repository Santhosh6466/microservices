# E-commerce Microservices — Learning Project

A work-in-progress e-commerce backend built with Java 21, Spring Boot, MongoDB, Spring Cloud OpenFeign, and Eureka. Inventory owns product stock; Order looks up Inventory by service name and requests a one-unit stock reduction.

## Services and architecture

| Service | Port | Responsibility |
| --- | --- | --- |
| `eureka-server` | `8761` | Service registry and dashboard |
| `ecom-inventory-service` | `8082` | Inventory CRUD backed by MongoDB |
| `ecom-order-service` | `8080` | Check stock and request a stock update through Feign |

```mermaid
flowchart LR
    Client -->|GET /order/productId| Order[Order :8080]
    Order -->|Resolve inventory service| Eureka[Eureka :8761]
    Inventory[Inventory :8082] -->|Register| Eureka
    Order -->|Register| Eureka
    Order -->|Feign HTTP lookup and save| Inventory
    Inventory --> Mongo[(MongoDB :27017)]
```

Each application has its own Maven build. Order uses `@EnableFeignClients` and `@FeignClient(name = "ecom-inventory-service", configuration = customFeignConfig.class)`. The client has no fixed URL; the intended flow uses Eureka discovery. Verify the load-balancer dependency and successful Inventory registration before testing orders.

## Latest changes

- Added the Eureka client dependency to Inventory and Order.
- Changed the Feign client to address Inventory by its registered service name.
- Enabled Order registry registration, registry fetching, and discovery debug logging.
- Added a standalone Eureka server with `@EnableEurekaServer`, running on port 8761.
- Configured full Feign logging, a custom error decoder, and a retryer with a 1-second initial interval, a 3-second maximum interval, and 3 maximum attempts for retryable failures.

## Source configuration

| Component | Inventory | Order | Eureka |
| --- | --- | --- | --- |
| Java | 21 | 21 | 21 |
| Spring Boot | 4.2.0 | 4.0.0 | 4.2.0 |
| Spring Cloud BOM | 2026.0.0 | 2025.1.0 | 2026.0.0 |

These values describe the POM files. Dependency resolution and compatibility have not been verified. Order currently declares the Eureka client dependency twice.

Repository layout:

```text
microservices/
|-- README.md
|-- ecom-inventory-service/
|   |-- pom.xml
|   |-- mvnw / mvnw.cmd
|   `-- src/  # controller, service, Repository, model
|-- ecom-order-service/
|   |-- pom.xml
|   |-- mvnw / mvnw.cmd
|   `-- src/  # controller, services, client, config, dto, exception
`-- eureka-server/
    |-- pom.xml
    |-- mvnw / mvnw.cmd
    `-- src/
```

## Run locally

Prerequisites: JDK 21 with a valid `JAVA_HOME`, MongoDB on port 27017, and network access for Maven dependencies.

Inventory currently contains:

```properties
spring.application.name=ecom-inventory-service
server.port=8082
spring.data.mongodb.uri=mongodb://localhost:27017/microservices/inventory
```

The MongoDB URI needs verification: `microservices/inventory` has two path segments. Confirm the database name and MongoDB property supported by the configured Spring Boot version. Collections are selected by model mapping rather than a second database path segment.

Eureka runs with:

```properties
spring.application.name=eureka-server
server.port=8761
eureka.client.register-with-eureka=false
eureka.client.fetch-registry=false
eureka.instance.hostname=localhost
```

Order runs on port 8080, with registration and registry fetching enabled. No explicit registry URL is checked in. For an explicit local registry address, supply this property to both clients:

```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka/
```

Start each application in a separate PowerShell terminal, in this order:

```powershell
# From eureka-server
.\mvnw.cmd spring-boot:run

# From ecom-inventory-service
.\mvnw.cmd spring-boot:run

# From ecom-order-service
.\mvnw.cmd spring-boot:run
```

On macOS/Linux use `./mvnw spring-boot:run`. Open [the local Eureka dashboard](http://localhost:8761) and wait for both clients to register before placing an order.

## API reference

| Service | Method | Path | Body | Normal result |
| --- | --- | --- | --- | --- |
| Inventory | POST | `/inventory` | Inventory JSON | `Product Added` |
| Inventory | GET | `/inventory/{productId}` | None | Inventory JSON |
| Inventory | PUT | `/inventory` | Inventory JSON | `Product Updated` |
| Inventory | DELETE | `/inventory/{productId}` | None | `Product Deleted` |
| Order | GET | `/order/{productId}` | None | `ORDER PLACED` or `OUT OF STOCK` |

Inventory JSON:

```json
{"productId":101,"quantity":5}
```

Order fetches the inventory record. A null response or quantity at or below zero returns `OUT OF STOCK`. Otherwise, it subtracts one, saves through Feign's `POST /inventory`, and returns `ORDER PLACED`. No order record, payment, or shipment is created. Inventory POST and PUT both call `repository.save(...)`, so both currently have save/upsert behavior.

### Manual example

After resolving the configuration issues and starting all applications:

```powershell
Invoke-RestMethod -Method Post -Uri 'http://localhost:8082/inventory' -ContentType 'application/json' -Body '{"productId":101,"quantity":5}'
Invoke-RestMethod -Method Get -Uri 'http://localhost:8080/order/101'
# Expected after one successful order: quantity 4
Invoke-RestMethod -Method Get -Uri 'http://localhost:8082/inventory/101'

Invoke-RestMethod -Method Put -Uri 'http://localhost:8082/inventory' -ContentType 'application/json' -Body '{"productId":101,"quantity":0}'
# Expected: OUT OF STOCK
Invoke-RestMethod -Method Get -Uri 'http://localhost:8080/order/101'

Invoke-RestMethod -Method Delete -Uri 'http://localhost:8082/inventory/101'
```

These are expected outcomes, not results of an end-to-end test.

## Error handling and known limitations

- `CustomErrorDecoder` maps downstream 404 to `ProductNotFoundException("Product not found")` and downstream 500 to the same exception with `"Product service internal error"`. The global handler returns HTTP 404 for both; preserving server errors is still a next step.
- Other downstream HTTP statuses use Feign's default decoder.
- Inventory calls `Optional.get()` for missing records, so a missing product does not yet have an explicit Inventory 404 response.
- The old RestClient flow is commented out. RestTemplate and RestClient beans and injections remain; active calls use Feign.
- Stock reduction is a separate read and save, which can lose updates under concurrent orders.
- GET currently changes stock. Order creation should move to POST.
- Retry behavior needs idempotency review before relying on stock-changing requests.
- Product IDs and quantities lack input validation.
- Full Feign logging includes request and response details; adjust it before handling sensitive payloads.

## Next learning milestones

- Verify dependency versions, MongoDB settings, discovery registration, and Feign load balancing.
- Remove the duplicate Eureka client dependency from Order.
- Align the Feign stock update with Inventory's PUT route.
- Return clear missing-product errors and preserve downstream server-error status.
- Add atomic stock decrement, input validation, order persistence, and idempotency.
- Add focused tests for available stock, zero stock, missing products, and downstream failures.
- Explore Docker Compose, an API gateway, and observability.

## Tests and verification

Run from each service directory:

```powershell
.\mvnw.cmd test
```

The existing tests load application contexts; they do not verify endpoint behavior or cross-service communication. During the December 10, 2026 documentation update, the Inventory Maven Wrapper test command stopped before running tests because `JAVA_HOME` was not configured correctly. Build and runtime behavior remain unverified.

Generated `target/` output and IDE files are excluded from publication. Source, POM files, Maven Wrapper scripts, and wrapper properties are included.

Repository: [Santhosh6466/microservices](https://github.com/Santhosh6466/microservices).
