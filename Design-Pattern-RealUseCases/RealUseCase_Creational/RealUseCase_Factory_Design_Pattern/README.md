# Factory Method Design Pattern (Creational)

> One abstract creator per database backend, each of which both **builds** and **uses** its own `ICrudService` implementation — the caller never calls `new` on a concrete service.

---

## Intent

Define an abstract creator that declares a *factory method* for producing a product, and let one concrete creator subclass per product override that single method to supply its own implementation. The creator's own logic (not just the factory method) is written once against the abstract product and works for every subclass unchanged.

---

## How it mirrors production code

In real microservices it is common to support multiple backing stores — a document store (MongoDB) for flexible schemas, a relational store (PostgreSQL) for transactional data, and a graph store (Neo4j) for relationship queries. Application code that needs to read a record should never hardcode `new MongoCrudService()` or maintain an `if (db == MONGO) ... else if (db == POSTGRES) ...` chain at every call-site. Instead, each backend gets its own creator (`MongoCrudServiceCreator`, `PostgresCrudServiceCreator`, `Neo4jCrudServiceCreator`) that knows how to build *and* invoke its own `ICrudService`. A caller that needs Mongo data picks `MongoCrudServiceCreator` and calls `fetch(id)` — it never sees `MongoCrudService` directly. Adding a fourth backend (say Cassandra) means adding one product class and one creator class; no existing file changes. This is the same shape as a Spring `@Component`-per-adapter setup where each adapter both constructs its low-level client and wraps calls to it — the construction and the usage travel together instead of being split across a registry and a caller.

---

## How the pattern works

There are three moving parts:

1. **Product interface** (`ICrudService`) — declares the contract every concrete database service must honour.
2. **Concrete products** (`MongoCrudService`, `PostgresCrudService`, `Neo4jCrudService`) — implement the contract for one specific database.
3. **Creator hierarchy** (`AbstractCrudServiceCreator` abstract class + `MongoCrudServiceCreator` / `PostgresCrudServiceCreator` / `Neo4jCrudServiceCreator`) — the abstract creator declares `createCrudService()` as the factory method and implements `fetch(id)` as a template method that calls the factory method and then **uses** the returned product by invoking `read(id)` on it. Each concrete creator overrides only `createCrudService()`.

The client (`FactoryDesignPattern.main`) never constructs a product directly — it constructs a **creator**, and the creator both makes and uses the product.

---

## UML class diagram (ASCII)

```
        <<abstract>> AbstractCrudServiceCreator    <<interface>> ICrudService
        +----------------------+            +-------------------+
        | +createCrudService() |  - uses -> | +dbType(): DBType |
        |   : ICrudService     |            | +read(id): String |
        | +fetch(id): String   |            +---------^---------+
        +-----------^----------+                      | implements
                    | extends
              +------------------+-------------------+
              |                  |                   |
              MongoCrudServiceCreator  PostgresCrudServiceCreator  Neo4jCrudServiceCreator
              |                  |                   |
              createCrudService()  createCrudService()  createCrudService()
               -> new MongoCrudService()  -> new PostgresCrudService()  -> new Neo4jCrudService()
```

---

## The players

- **`ICrudService`** — product interface; defines `dbType()` (self-identification) and `read(String id)` (data retrieval) that every database service must implement.
- **`DBType`** — enum acting as a type-safe self-identifier for each product; not consulted by the creator flow, but keeps a product's key with the product itself (see *Why these design decisions*).
- **`MongoCrudService` / `PostgresCrudService` / `Neo4jCrudService`** — concrete products, one per backing store, each living under `factory/concrete`.
- **`AbstractCrudServiceCreator`** — the abstract creator; declares the factory method `createCrudService()` and owns the template method `fetch(String id)`.
- **`MongoCrudServiceCreator` / `PostgresCrudServiceCreator` / `Neo4jCrudServiceCreator`** — concrete creators, one per product, each overriding `createCrudService()`.
- **`FactoryDesignPattern`** — client and entry point; picks creators, never products.

---

## Code walkthrough — every line explained

### `ICrudService.java`

```java
package com.realusecase.patterns.factory;

public interface ICrudService {

	DBType dbType();

	String read(String id);
}
```

- `package com.realusecase.patterns.factory;` — the product interface and its enum key live in the top-level `factory` package, the public surface both the creators and the client depend on.
- `public interface ICrudService {` — a public contract so any package can implement or reference it.
- `DBType dbType();` — self-identification hook; each product returns the enum constant that names it, mirroring the sibling GO4 module's `Shape.getDesignType()`.
- `String read(String id);` — the real operation whose behaviour varies per backend; kept as a plain `String` return to stay self-contained (production code would return a domain entity).

### `DBType.java`

```java
package com.realusecase.patterns.factory;

public enum DBType {
	MONGO, POSTGRES, NEO4J;
}
```

- Three constants, one per supported backend. Used only for each product's self-description; nothing in the creator/factory-method flow needs it.

### `MongoCrudService.java` / `PostgresCrudService.java` / `Neo4jCrudService.java` — concrete products

```java
package com.realusecase.patterns.factory.concrete;

import com.realusecase.patterns.factory.DBType;
import com.realusecase.patterns.factory.ICrudService;

public class MongoCrudService implements ICrudService {

	@Override
	public DBType dbType() {
		return DBType.MONGO;
	}

	@Override
	public String read(String id) {
		return "mongo document " + id;
	}
}
```

- `package com.realusecase.patterns.factory.concrete;` — all concrete products live together, one directory below the abstract product/creator API, mirroring GO4's `factory/contract/concrete`.
- `dbType()` returns the constant that identifies this product; `read(String id)` simulates the backend-specific fetch (in production this would call the MongoDB driver, a JDBC/JPA repository, or a Neo4j `Session`, respectively). `PostgresCrudService` and `Neo4jCrudService` are identical in shape, differing only in the constant returned and the string prefix.

### `AbstractCrudServiceCreator.java` — the abstract creator

```java
package com.realusecase.patterns.factory;

public abstract class AbstractCrudServiceCreator {

	public abstract ICrudService createCrudService();

	public String fetch(String id) {
		ICrudService crudService = createCrudService();
		return crudService.read(id);
	}
}
```

- `public abstract class AbstractCrudServiceCreator {` — abstract because it never decides which product to build itself; that decision is deferred to subclasses.
- `public abstract ICrudService createCrudService();` — **the factory method**. It returns the abstract `ICrudService`, so this class never names a concrete product.
- `public String fetch(String id) {` — **the template method**, and the reason this is genuine Factory Method rather than an inert factory: it contains the creator's real algorithm.
- `ICrudService crudService = createCrudService();` — calls the deferred factory method to obtain the product.
- `return crudService.read(id);` — **uses** the product it just created by calling `read(id)` on it, rather than merely handing the product back to the caller. If `fetch` later grew (validate id → read → audit-log → return), every creator would gain those steps for free, with zero changes to the subclasses.

### `MongoCrudServiceCreator.java` (Postgres/Neo4j are identical in shape)

```java
package com.realusecase.patterns.factory.creators;

import com.realusecase.patterns.factory.AbstractCrudServiceCreator;
import com.realusecase.patterns.factory.ICrudService;
import com.realusecase.patterns.factory.concrete.MongoCrudService;

public class MongoCrudServiceCreator extends AbstractCrudServiceCreator {

	@Override
	public ICrudService createCrudService() {
		return new MongoCrudService();
	}
}
```

- One line of real logic: `new MongoCrudService()`. This is the **only place in the module where this concrete product is constructed.** `PostgresCrudServiceCreator` and `Neo4jCrudServiceCreator` are byte-for-byte identical except for the product they `new` and the class they import.
- The return type stays `ICrudService`, not `MongoCrudService` — even the concrete creator hands back the abstraction.

### `FactoryDesignPattern.java` — the client

```java
package com.realusecase.patterns;

import java.util.List;

import com.realusecase.patterns.factory.AbstractCrudServiceCreator;
import com.realusecase.patterns.factory.creators.MongoCrudServiceCreator;
import com.realusecase.patterns.factory.creators.Neo4jCrudServiceCreator;
import com.realusecase.patterns.factory.creators.PostgresCrudServiceCreator;

public class FactoryDesignPattern {

	public static void main(String[] args) {
		List<AbstractCrudServiceCreator> creators = List.of(new MongoCrudServiceCreator(), new PostgresCrudServiceCreator(),
				new Neo4jCrudServiceCreator());

		creators.forEach(creator -> System.out.println(creator.fetch("42")));
	}
}
```

- `List<AbstractCrudServiceCreator> creators = List.of(...)` — the client instantiates the three **creators**, typed as the abstract `AbstractCrudServiceCreator`; it never names a concrete `ICrudService` type here.
- `creators.forEach(creator -> System.out.println(creator.fetch("42")))` — each creator is asked to `fetch("42")`; internally each one builds its own product and reads through it, and the client prints whatever comes back without knowing which backend answered.

---

## Why these design decisions

### Why replace the map-based registry with an abstract creator?

A `Map<DBType, ICrudService>` registry (the module's previous shape) is a **Simple Factory**, not Factory Method: the map is built once by the client, and the "factory" itself is an inert lookup with no logic of its own — nothing in it ever *uses* a product, it only stores and returns one. Factory Method requires an abstract creator whose own algorithm depends on the product it creates. Moving the construction *and* the usage (`fetch`) into the creator hierarchy is what makes this a genuine Factory Method rather than a keyed lookup table.

### Why does `fetch()` live in the abstract creator?

That is the point of the pattern: **the creator is a user of its own product, not just a maker of it.** `fetch()` is written once against `ICrudService` and works for every current and future creator subclass; the factory method exists purely so this shared algorithm can obtain the right product without knowing its class.

### Why does `createCrudService()` return `ICrudService` and not the concrete type?

So `fetch()` — and any caller reading the creator's source — stays coupled only to the abstraction. The concrete class name appears exactly once, inside its own creator.

### Why do products still carry `dbType()` if the creator flow never calls it?

Each product self-describes its identity, keeping its key with itself rather than in an external mapping table. Nothing in the current creator flow needs it, but it is a cheap, harmless anchor point if a lookup-by-key or serialization concern is ever layered on top later — and it mirrors the equivalent `getDesignType()` decision in the sibling GO4 Factory Method module.

### Why `List.of(...).forEach(...)` in the client instead of a switch on `DBType`?

Because the variation point is *which creator to run*, not *which branch of a conditional to take*. Adding a fourth backend means adding one product class and one creator class — no existing file, including the client, needs to change its logic (only its creator list).

---

## Execution flow (as run from `main`)

```
FactoryDesignPattern.main
        │
        ├── List.of(new MongoCrudServiceCreator(), new PostgresCrudServiceCreator(), new Neo4jCrudServiceCreator())
        │        └── the client chooses CREATORS, never products
        │
        └── creators.forEach(creator -> println(creator.fetch("42")))
                 ├── MongoCrudServiceCreator.fetch("42")
                 │        └── createCrudService() → new MongoCrudService() → read("42") → "mongo document 42"
                 ├── PostgresCrudServiceCreator.fetch("42")
                 │        └── createCrudService() → new PostgresCrudService() → read("42") → "postgres row 42"
                 └── Neo4jCrudServiceCreator.fetch("42")
                          └── createCrudService() → new Neo4jCrudService() → read("42") → "neo4j node 42"
```

---

## Expected output

```
mongo document 42
postgres row 42
neo4j node 42
```

---

## How to run

```bash
# From the module root
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile

JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp target/classes com.realusecase.patterns.FactoryDesignPattern
```

The `-o` (offline) flag works once the parent reactor and dependencies are already in your local Maven cache; drop it on a first build.

---

## Other real-world problems this pattern can solve

1. **Payment gateway routing** — `StripeGatewayCreator`, `PayPalGatewayCreator`, and `RazorpayGatewayCreator` each build and immediately validate/configure their own gateway client; the checkout service picks a creator by the user's selected provider and never imports a concrete gateway class.
2. **Notification channel dispatch** — an `EmailSenderCreator`, `SmsSenderCreator`, and `PushSenderCreator` each construct their sender and wrap the send call with channel-specific retry/backoff logic in their own template method.
3. **Storage backend abstraction** — an `S3StorageCreator`, `AzureBlobStorageCreator`, or `LocalFsStorageCreator` each build their client and immediately wrap read/write calls with backend-specific error translation.
4. **Report renderer selection** — a `PdfRendererCreator`, `CsvRendererCreator`, and `ExcelRendererCreator` each construct their renderer and drive a shared "render then stream to output" template method.
5. **Protocol adapter selection** — a `RestHandlerCreator`, `GrpcHandlerCreator`, and `KafkaHandlerCreator` each build their handler and wrap dispatch with protocol-specific deserialization before handing the payload to shared processing logic.
6. **Authentication strategy selection** — a `JwtAuthCreator`, `ApiKeyAuthCreator`, and `OAuth2AuthCreator` each construct their strategy and wrap `authenticate()` with strategy-specific token refresh logic.
