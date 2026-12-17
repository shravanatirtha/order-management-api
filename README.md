# Order Management API

## Working on the Project (using Gradle)

Compile the application
gradlew.bat compileJava

Run the application
gradlew.bat bootRun

Clean the application
./gradlew clean

Debugging
gradlew.bat bootRun > output.txt 2>&1

gradlew.bat bootRun --stacktrace

Test the application
./gradlew test

Build the jar
./gradlew build


## Architecture
The system is one stateless API in front of one PostgreSQL primary, with a cache, a replica and a queue added around it for specific jobs.
Project is a modular monolith, one deployable app with clear internal packages (product, order).  Teams split into microservices only when separate teams or very different scaling needs justify the cost.

## Scale estimate
At 1 million orders per day, a single PostgreSQL primary with one read replica is enough, so you do not need sharding or microservices yet.

## API Design

POST   /api/v1/products
GET    /api/v1/products?page=0&size=20
GET    /api/v1/products/{id}
PUT    /api/v1/products/{id}
DELETE /api/v1/products/{id}

POST   /api/v1/orders          (header: Idempotency-Key)
GET    /api/v1/orders/{id}
GET    /api/v1/orders?page=0&size=20
POST   /api/v1/orders/{id}/cancel

## Data model

products(id, name, price, stock_quantity, version)
orders(id, status, created_at)
order_items(id, order_id, product_id, quantity, unit_price)

Why a relational database?
orders and stock need ACID transactions (all-or-nothing updates), and the data is structured. Add:

Indexes on order_items(order_id) and orders(created_at).

A status field as a state machine: PLACED → PAID → SHIPPED, or PLACED → CANCELLED. Only certain transitions are allowed.

Money as DECIMAL, never floating point.

unit_price copied at purchase time, so old orders don't change



## High-level architecture

 Client ──► Load balancer ──► App instance 1 ─┐
                         └──► App instance 2 ─┼──► PostgreSQL primary ──► Read replica
                                              │            ▲
                                              ├──► Redis cache (product reads)
                                              └──► Message queue ──► Notification worker

Stateless app servers behind a load balancer. Any instance can handle any request, so you scale by adding instances.

PostgreSQL primary takes all writes, and a read replica serves order history and reporting.

Redis cache for product lookups, which are read-heavy and rarely change.

Message queue (Kafka, RabbitMQ or AWS SQS) for work that shouldn't block the order, such as confirmation emails.

## What happens when a customer places an order:
1.  The client sends POST /api/v1/orders with an Idempotency-Key. The load balancer picks a healthy instance.
2.  The order module checks whether it has seen that key. If so, it returns the existing order and stops.
3.  It opens one transaction. For each item, sorted by product id, it runs the atomic stock update. If a product has too little stock, zero rows change, the transaction rolls back, and the client gets a 409.
4.  It inserts the order and its items (with unit_price copied from the product) and an OrderPlaced row in the outbox table, then commits once.
5.  It returns 201 Created with the order.
6.  Later, the outbox relay publishes the event to the queue. The notification worker sends the confirmation email and ignores the event if it has already handled it.

### Why each component exists:
• Load balancer: Spreads traffic across instances, ends HTTPS, and stops sending requests to an instance whose /actuator/health check fails.
• Stateless API instances: Hold no session data and no local files, so any instance can serve any request, and you scale by adding more. Products and orders are separate modules in one codebase, so they can be split into services later without a rewrite.
• PostgreSQL primary: Holds products, orders, order items, the outbox and idempotency keys. Transactions and constraints here are what guarantee correctness.
• Redis cache: Answers repeated product reads without touching the database. It is an optimisation: if Redis is down, the API falls back to the database.
• Read replica: A copy of the primary that serves order history and reports, so heavy reads do not slow down order placement.
• Message queue and notification worker: Take slow work such as email off the request path, so a slow email provider cannot slow down or fail an order.
• Outbox relay: Moves events from the database to the queue without losing them, as described in the section on reliability of writes.






