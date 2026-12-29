# 🛒 E-commerce Microservices Demo

Core microservice patterns in a small order and inventory system, built with **Java 21** and **Spring Boot / Spring Cloud**.

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.x-6DB33F)
![MongoDB](https://img.shields.io/badge/MongoDB-database-47A248)
![OpenTelemetry](https://img.shields.io/badge/OpenTelemetry-tracing-425CC7)

## 📑 Contents

- [Architecture](#-architecture)
- [Patterns](#-patterns)
- [Getting Started](#-getting-started)
- [API Reference](#-api-reference)
- [Tech Versions](#-tech-versions)
- [Project Structure](#-project-structure)
- [Known Issues](#-known-issues)

## 🏗 Architecture

```mermaid
flowchart LR
    Client --> GW[API Gateway :9090]
    GW --> Order[Order Service :8081]
    GW --> Inv[Inventory Service :8082]
    Order -- OpenFeign --> Inv
    Inv --> DB[(MongoDB :27017)]
    Order -. traces .-> OTel[OTel Collector :4318]
    OTel --> Zipkin[Zipkin :9411]
    GW -. registers .-> Eureka[Eureka Server :8761]
    Order -. registers .-> Eureka
    Inv -. registers .-> Eureka
```

| Component | Port | Responsibility |
|---|---|---|
| `eureka-server` | 8761 | Service registry and dashboard |
| `ecom-api-gateway` | 9090 | Single entry point, routes requests via Eureka |
| `ecom-order-service` | 8081 | Places orders and calls Inventory |
| `ecom-inventory-service` | 8082 | Inventory CRUD |
| MongoDB | 27017 | Stores inventory (`microservices/inventory`) |
| OTel Collector | 4317, 4318 | Receives and exports traces |
| Zipkin | 9411 | Trace storage and UI |

## 🧩 Patterns

| Pattern | Implementation | Status |
|---|---|---|
| Service Discovery | Netflix Eureka | ✅ Active |
| API Gateway | Spring Cloud Gateway (WebFlux) | ✅ Active |
| Inter-service Calls | OpenFeign with logging and error handling | ✅ Active |
| Time Limiter | Resilience4j | ✅ Active |
| Distributed Tracing | OpenTelemetry, Micrometer, Zipkin | ✅ Active |
| Circuit Breaker | Resilience4j | 💤 Configured, commented out |
| Rate Limiter | Resilience4j | 💤 Configured, commented out |
| Retry | Spring Retry | 💤 Configured, commented out |

<details>
<summary><b>Resilience settings</b></summary>

- **Time Limiter:** `inventoryServiceTimeLimiter` on `InventoryService.getInventory()`, with a fallback method. `OrderService.placeOrder` awaits the result using `.join()`.
- **Circuit Breaker:** count-based window of 6, minimum 1 call, 50% failure threshold, 10s open wait, 2 half-open calls, auto-transition enabled.
- **Rate Limiter:** 2 requests per 10s, no waiting (`timeout-duration=0`).
- **Retry:** 3 attempts with a 2s delay on `RuntimeException`.

</details>

<details>
<summary><b>Tracing settings</b></summary>

- Added to the order service: `spring-boot-starter-opentelemetry` and `feign-micrometer`.
- 100% trace sampling and Feign Micrometer instrumentation enabled.
- Traces go over OTLP HTTP to `http://localhost:4318/v1/traces`, then in batches to Zipkin.

</details>

## 🚀 Getting Started

### Prerequisites

- JDK 21 with `JAVA_HOME` set
- MongoDB running on `localhost:27017`
- Docker (optional, for tracing)

### 1. Clone

```bash
git clone https://github.com/Santhosh6466/microservices.git
cd microservices
```

### 2. Start tracing (optional)

```bash
cd ecom-order-service/src/main/java/com/microservices/ecomorderservice/observability
docker compose up -d
```

### 3. Start the services

Run each in its own terminal, from the project root, **in this order**:

1. `eureka-server`
2. `ecom-inventory-service`
3. `ecom-order-service`
4. `ecom-api-gateway`

```bash
cd <service-folder>
./mvnw spring-boot:run        # macOS / Linux
.\mvnw.cmd spring-boot:run    # Windows
```

Check that the gateway, order and inventory services appear at http://localhost:8761.

### 4. Try it out

**macOS / Linux**

```bash
# Add inventory
curl -X POST http://localhost:9090/inventory \
  -H "Content-Type: application/json" \
  -d '{"productId":101,"quantity":10}'

# Place an order
curl -X POST http://localhost:9090/order/101
```

**Windows (PowerShell)**

```powershell
curl.exe -X POST http://localhost:9090/inventory -H "Content-Type: application/json" -d "{\"productId\":101,\"quantity\":10}"
curl.exe -X POST http://localhost:9090/order/101
```

Then open http://localhost:9411 and click **Run Query** to view the trace.

## 📡 API Reference

Base URL: `http://localhost:9090`

| Method | Path | Description |
|---|---|---|
| `POST` | `/order/{productId}` | Place an order |
| `GET` | `/inventory/{productId}` | Check stock |
| `POST` | `/inventory` | Add a product |
| `PUT` | `/inventory` | Update a product |
| `DELETE` | `/inventory/{productId}` | Delete a product |

## 🛠 Tech Versions

All modules use Java 21.

| Module | Spring Boot | Spring Cloud | Key dependencies |
|---|---|---|---|
| `eureka-server` | 4.2.0 | 2026.0.0 | Eureka Server |
| `ecom-api-gateway` | 4.2.1 | 2026.0.1 | WebFlux Gateway, Eureka Client |
| `ecom-inventory-service` | 4.2.0 | 2026.0.0 | Web MVC, MongoDB, Eureka Client, Lombok |
| `ecom-order-service` | 4.0.0 | 2025.1.0 | Web MVC, OpenFeign, Eureka Client, Spring Retry 2.0.13, Resilience4j 2.4.0, Actuator, OpenTelemetry, Feign Micrometer |

## 📁 Project Structure

```text
microservices/
├── eureka-server/
├── ecom-api-gateway/
├── ecom-inventory-service/
├── ecom-order-service/
│   └── src/main/java/com/microservices/ecomorderservice/observability/
│       ├── docker-compose.yml
│       └── otel-collector-config.yml
└── README.md
```

## ⚠️ Known Issues

- **Time Limiter name mismatch:** the code uses `inventoryServiceTimeLimiter`, but the properties configure `paymentService`. The 1s default applies instead of 2s.
- **Circuit Breaker name mismatch:** the code uses `inventoryServiceCircuitBreaker`, but the properties configure `inventoryService`. Align them and add `circuitBreakerfallbackMethod` before enabling.
