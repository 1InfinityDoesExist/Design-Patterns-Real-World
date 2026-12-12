# Facade Design Pattern (Structural)

A single entry-point that hides the complexity of coordinating multiple subsystems behind one clean method call.

---

## Intent

A client that needs to drive several independent subsystems must know each subsystem's API, call them in the right order, and wire their outputs together — coupling the client tightly to every implementation detail. The Facade pattern places a single object in front of all those subsystems and exposes only the high-level operation the client actually cares about. The client calls one method on the Facade; the Facade privately orchestrates all the subsystems and returns the final result.

---

## How it mirrors production code (RealUseCase)

This project models a real microservice scenario: a caller wants to run two database queries, intersect their result sets (as though the intersection were computed via Redis `SINTERSTORE`), and resolve which schema version to use before executing. In a real platform:

- `VersionResolver` would call a schema-registry service (Confluent Schema Registry, AWS Glue, or a custom HTTP endpoint) to resolve the active version for a given schema ID.
- `QueryService` would submit queries to MongoDB (or any pluggable database) and return document IDs.
- `RedisSetMerger` would push both result lists into Redis sets and call `SINTERSTORE` to compute the intersection server-side, benefiting from Redis's O(N) set intersection.

The caller (`FacadeDesignPattern.main`) needs none of that complexity. It calls `QueryFacade.executeAndIntersect` with three strings and receives a `Set<String>` — everything else is encapsulated.

---

## How the pattern works

The Facade pattern involves three kinds of participants:

| Participant | Role |
|---|---|
| **Client** | Calls only the Facade; knows nothing about the subsystems. |
| **Facade** | Owns references to all subsystems; implements the coarse-grained operations that the client needs; sequences the subsystem calls and pipes data between them. |
| **Subsystems** | Independent classes that each do one focused job; they have no knowledge of the Facade or of each other. |

The key invariant is the **dependency direction**: the Facade depends on the subsystems, never the reverse. Subsystems remain independently testable and replaceable.

---

## UML class diagram (ASCII)

```
  ┌──────────────────────────┐
  │  FacadeDesignPattern     │   <<Client>>
  │  ─────────────────────   │
  │  + main(String[]) : void │
  └──────────┬───────────────┘
             │ uses
             ▼
  ┌────────────────────────────────────────────────┐
  │  QueryFacade                                    │   <<Facade>>
  │  ──────────────────────────────────────────     │
  │  - queryService    : QueryService               │
  │  - redisSetMerger  : RedisSetMerger              │
  │  - versionResolver : VersionResolver             │
  │  ──────────────────────────────────────────     │
  │  + executeAndIntersect(schemaId,                 │
  │      queryA, queryB) : Set<String>               │
  └────┬──────────────┬──────────────────┬───────────┘
       │              │                  │
       ▼              ▼                  ▼
┌────────────┐ ┌───────────────────┐ ┌────────────────┐
│QueryService│ │  RedisSetMerger   │ │VersionResolver │
│ ────────── │ │  ───────────────  │ │ ─────────────  │
│ + execute( │ │  + intersect(     │ │ + resolve(     │
│ databaseType│ │  firstResultIds, │ │   schemaId)    │
│  , query)  │ │  secondResultIds) │ │   : String     │
│ :List<Str> │ │  : Set<String>    │ └────────────────┘
└────────────┘ └───────────────────┘
```

---

## The players

- **`FacadeDesignPattern`** — the client entry point; contains `main()`; it only ever sees the Facade, never the subsystems.
- **`QueryFacade`** — the Facade; owns and wires all three subsystems; exposes a single method `executeAndIntersect`.
- **`QueryService`** — subsystem responsible for executing a named query against a database and returning a list of result IDs.
- **`RedisSetMerger`** — subsystem responsible for computing the set intersection of two result-ID lists (modelling Redis `SINTERSTORE` semantics).
- **`VersionResolver`** — subsystem responsible for resolving the active schema version for a given schema ID.

---

## Code walkthrough — every line explained

---

### `FacadeDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.facade.QueryFacade;

public class FacadeDesignPattern {

	public static void main(String[] args) {
		QueryFacade facade = new QueryFacade();
		System.out.println(facade.executeAndIntersect("schema-1", "q1", "q2"));
	}
}
```

**Line by line:**

- `package com.realusecase.patterns;` — declares that this compilation unit belongs to the `com.realusecase.patterns` package; required so that the JVM can locate the class on the classpath using the conventional directory-to-package mapping.

- *(blank line)* — visual whitespace separating the package declaration from the import block; purely cosmetic.

- `import com.realusecase.patterns.facade.QueryFacade;` — brings the `QueryFacade` class into scope so that it can be referenced by simple name `QueryFacade` rather than the fully-qualified name; without this import the compiler would reject the identifier `QueryFacade` on line 8.

- *(blank line)* — whitespace separating imports from the class declaration.

- `public class FacadeDesignPattern {` — declares a top-level public class named `FacadeDesignPattern`; `public` makes it accessible to the JVM launcher and to any class in any package; the opening brace begins the class body.

- *(blank line)* — whitespace inside the class body for readability.

- `public static void main(String[] args) {` — declares the standard JVM entry-point method; `public` so the launcher can call it from outside the class; `static` so it can be invoked without constructing an instance of `FacadeDesignPattern`; `void` because the JVM ignores any return value; `String[] args` receives command-line arguments (none are used here); the opening brace begins the method body.

- `QueryFacade facade = new QueryFacade();` — instantiates the Facade object and assigns it to the local variable `facade`; this is the only object the client ever creates — it does not create `QueryService`, `RedisSetMerger`, or `VersionResolver` directly, which is the whole point of the Facade pattern; the client is shielded from knowing which subsystems exist.

- `System.out.println(facade.executeAndIntersect("schema-1", "q1", "q2"));` — calls the single Facade method with three strings: `"schema-1"` (the schema identifier to version-resolve), `"q1"` and `"q2"` (the two query names to execute); the returned `Set<String>` is passed directly to `System.out.println`, which calls the set's `toString()` and prints it to standard output; this is the entire client interaction — one line, no knowledge of subsystems.

- `}` — closes the `main` method body.

- `}` — closes the `FacadeDesignPattern` class body.

---

### `QueryFacade.java`

```java
package com.realusecase.patterns.facade;

import java.util.List;
import java.util.Set;

public class QueryFacade {

	private final QueryService queryService = new QueryService();
	private final RedisSetMerger redisSetMerger = new RedisSetMerger();
	private final VersionResolver versionResolver = new VersionResolver();

	public Set<String> executeAndIntersect(String schemaId, String queryA, String queryB) {
		String version = versionResolver.resolve(schemaId);
		System.out.println("resolved version: " + version);
		List<String> resultsA = queryService.execute("mongo", queryA);
		List<String> resultsB = queryService.execute("mongo", queryB);
		return redisSetMerger.intersect(resultsA, resultsB);
	}
}
```

**Line by line:**

- `package com.realusecase.patterns.facade;` — declares that `QueryFacade` lives in the `facade` sub-package; placing all subsystem and Facade classes in a dedicated `facade` sub-package groups the implementation detail away from the client package, reinforcing the encapsulation the pattern provides.

- *(blank line)* — whitespace between package declaration and imports.

- `import java.util.List;` — brings `java.util.List` into scope; needed because `executeAndIntersect` stores intermediate query results in `List<String>` variables `resultsA` and `resultsB`.

- `import java.util.Set;` — brings `java.util.Set` into scope; needed because the method's return type is `Set<String>`, which is the intersection result handed back to the client.

- *(blank line)* — whitespace between imports and class declaration.

- `public class QueryFacade {` — declares the Facade class as `public` so the client class in the parent package can instantiate it; the opening brace begins the class body.

- *(blank line)* — whitespace before field declarations.

- `private final QueryService queryService = new QueryService();` — declares and eagerly initialises the `QueryService` subsystem as a `private final` field; `private` prevents any class outside `QueryFacade` from reaching the subsystem directly (enforcing the Facade's monopoly on access); `final` guarantees the reference cannot be reassigned after construction (making the Facade's state predictable and thread-safe with respect to the field reference); the instance is created inline rather than via a constructor parameter to keep the example self-contained.

- `private final RedisSetMerger redisSetMerger = new RedisSetMerger();` — same pattern as above for the `RedisSetMerger` subsystem; `private final` hides the merger from all callers and prevents accidental reassignment.

- `private final VersionResolver versionResolver = new VersionResolver();` — same pattern for the `VersionResolver` subsystem; all three subsystem fields follow the identical visibility-and-immutability convention, documenting the design intent uniformly.

- *(blank line)* — whitespace between field declarations and method declarations.

- `public Set<String> executeAndIntersect(String schemaId, String queryA, String queryB) {` — declares the single public method the client calls; `public` so the client can invoke it; the return type `Set<String>` gives the caller a deduplicated, intersection-ready collection without exposing which `Set` implementation is used internally; three `String` parameters represent the logical inputs (schema identity and two query names); the opening brace begins the method body.

- `String version = versionResolver.resolve(schemaId);` — delegates the version-resolution concern to `VersionResolver`; stores the result in `version`; calling this first mirrors a real system where the schema version must be known before queries are built or submitted — the version might change the query shape or target collection.

- `System.out.println("resolved version: " + version);` — prints the resolved version to standard output; in a real system this would be a structured log line (e.g., via SLF4J); included here to make the Facade's internal orchestration visible during the demo so the reader can see that `VersionResolver` was actually called.

- `List<String> resultsA = queryService.execute("mongo", queryA);` — calls `QueryService.execute` with the database type `"mongo"` and the first query name `queryA`; the result (a list of matching document IDs) is stored in `resultsA`; passing `"mongo"` as the `databaseType` argument models the real-world case where the query runner is pluggable (Mongo, Postgres, Elasticsearch, etc.) — the Facade knows which database to target; the caller does not.

- `List<String> resultsB = queryService.execute("mongo", queryB);` — same call for the second query name `queryB`; the two calls are sequential because the Facade orchestrates them one after the other before intersecting; in a high-performance variant they could be made concurrently, but keeping them sequential preserves simplicity for the demonstration.

- `return redisSetMerger.intersect(resultsA, resultsB);` — delegates the intersection computation to `RedisSetMerger`, passing both result lists; returns the resulting `Set<String>` directly to the caller; this is the final step of the Facade's orchestration sequence: version-resolve → query A → query B → intersect → return.

- `}` — closes the `executeAndIntersect` method body.

- `}` — closes the `QueryFacade` class body.

---

### `QueryService.java`

```java
package com.realusecase.patterns.facade;

import java.util.Arrays;
import java.util.List;

public class QueryService {

	public List<String> execute(String databaseType, String query) {
		return Arrays.asList(databaseType + "-id-1", databaseType + "-id-2");
	}
}
```

**Line by line:**

- `package com.realusecase.patterns.facade;` — places `QueryService` in the same `facade` sub-package as the Facade; it is a subsystem, not part of the public API, so it lives alongside the other subsystems rather than in the root package.

- *(blank line)* — whitespace.

- `import java.util.Arrays;` — brings `java.util.Arrays` into scope; used on the next line to call `Arrays.asList(...)`, which converts a varargs array into a fixed-size `List`.

- `import java.util.List;` — brings `java.util.List` into scope; needed for the method's return type declaration.

- *(blank line)* — whitespace.

- `public class QueryService {` — declares the class `public` so `QueryFacade` (a different class in the same package) can instantiate it; the opening brace begins the class body.

- *(blank line)* — whitespace before method declaration.

- `public List<String> execute(String databaseType, String query) {` — declares the single method this subsystem exposes; `public` so the Facade can call it; `String databaseType` allows the caller to specify which database backend to target (e.g., `"mongo"`, `"postgres"`) — spelled out in full rather than abbreviated to `dbType` so the parameter's purpose is unambiguous at every call site; `String query` is the query identifier or query string; returns `List<String>` — a list of result IDs.

- `return Arrays.asList(databaseType + "-id-1", databaseType + "-id-2");` — constructs a two-element list of simulated result IDs by concatenating the `databaseType` prefix with hard-coded suffixes `-id-1` and `-id-2`; `Arrays.asList` is used rather than `new ArrayList<>()` because no mutation of the list is needed — the Facade only reads these IDs to pass them to `RedisSetMerger`; in a real implementation this line would be replaced by a JDBC/MongoDB driver call, an HTTP request to a query API, or a Flink job result retrieval.

- `}` — closes the `execute` method body.

- `}` — closes the `QueryService` class body.

---

### `RedisSetMerger.java`

```java
package com.realusecase.patterns.facade;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class RedisSetMerger {

	public Set<String> intersect(List<String> firstResultIds, List<String> secondResultIds) {
		Set<String> result = new LinkedHashSet<>(firstResultIds);
		result.retainAll(secondResultIds);
		return result;
	}
}
```

**Line by line:**

- `package com.realusecase.patterns.facade;` — places `RedisSetMerger` in the `facade` sub-package alongside the other subsystems.

- *(blank line)* — whitespace.

- `import java.util.LinkedHashSet;` — brings `java.util.LinkedHashSet` into scope; this specific `Set` implementation is chosen because it preserves insertion order (unlike `HashSet`), which means the intersection result is returned in the same order that IDs appeared in the `firstResultIds` list — predictable ordering is important for deterministic output and for tests that compare lists.

- `import java.util.List;` — brings `java.util.List` into scope; needed for the method parameters.

- `import java.util.Set;` — brings `java.util.Set` into scope; needed for the method return type and the local variable type.

- *(blank line)* — whitespace.

- `public class RedisSetMerger {` — declares the class; the name `RedisSetMerger` documents the real-world intent (model Redis's `SINTERSTORE` command); being `public` allows the Facade to instantiate it.

- *(blank line)* — whitespace.

- `public Set<String> intersect(List<String> firstResultIds, List<String> secondResultIds) {` — declares the intersection method; takes two `List<String>` arguments (the two query result-ID lists, named to describe their content rather than just their ordinal position) and returns a `Set<String>` (the intersection); accepting `List` rather than `Set` as input makes the method easier to call because `QueryService.execute` returns a `List` — no pre-conversion required by the Facade.

- `Set<String> result = new LinkedHashSet<>(firstResultIds);` — creates a `LinkedHashSet` pre-populated with all elements of `firstResultIds`; using the copy-constructor of `LinkedHashSet` is both concise and efficient (single pass); `LinkedHashSet` is used (rather than `HashSet`) to preserve the insertion order from `firstResultIds`, giving deterministic output ordering; this line is the first half of the intersection algorithm — it establishes the candidate set.

- `result.retainAll(secondResultIds);` — mutates `result` in-place by removing every element that is NOT present in `secondResultIds`; `Collection.retainAll` is the standard Java idiom for set intersection; after this call, `result` contains exactly those IDs that appeared in both `firstResultIds` and `secondResultIds`; modelling `SINTERSTORE`: Redis would have computed this on the server; here the same semantic is reproduced in memory.

- `return result;` — returns the intersection set to the caller (the Facade), which in turn returns it to the client.

- `}` — closes the `intersect` method body.

- `}` — closes the `RedisSetMerger` class body.

---

### `VersionResolver.java`

```java
package com.realusecase.patterns.facade;

public class VersionResolver {

	public String resolve(String schemaId) {
		return schemaId + "-v1";
	}
}
```

**Line by line:**

- `package com.realusecase.patterns.facade;` — places `VersionResolver` in the `facade` sub-package with the other subsystems.

- *(blank line)* — whitespace.

- `public class VersionResolver {` — declares the class; `public` allows the Facade to instantiate it; the opening brace begins the class body.

- *(blank line)* — whitespace.

- `public String resolve(String schemaId) {` — declares the only method this subsystem exposes; takes a `String schemaId` (the logical identifier for a data schema, e.g., an Avro schema name) and returns a `String` version tag; in a real system this would call a schema-registry HTTP endpoint.

- `return schemaId + "-v1";` — appends the hard-coded suffix `"-v1"` to the input `schemaId` to simulate a version lookup; the result (`"schema-1-v1"` when called with `"schema-1"`) represents the active version string that the Facade logs and could (in a fuller implementation) pass into the query builder to select the correct collection or table schema.

- `}` — closes the `resolve` method body.

- `}` — closes the `VersionResolver` class body.

---

## Why these design decisions

**Why the Facade pattern was chosen**

The operation "resolve a schema version, run two queries, intersect the results" requires three completely independent subsystems that have no natural reason to know about each other. Without the Facade, the client would need to import and instantiate all three, know the correct call sequence, convert the `List` output of `QueryService` into the `Set` input expected by `RedisSetMerger`, and understand that version resolution must precede query execution. Any change to the pipeline (adding a caching layer, switching databases, changing the intersection backend from Redis to Postgres) would ripple into every caller. The Facade encapsulates the entire pipeline so that callers need only change when the coarse-grained contract changes.

**Why each class has its role**

- `QueryFacade` owns the orchestration logic and nothing else — it has no business logic of its own; this keeps it thin and easy to test.
- `QueryService` is isolated so that the database layer can be swapped (Mongo → Elasticsearch) without touching the merger or the resolver.
- `RedisSetMerger` is isolated so that the intersection backend can be swapped (in-memory `LinkedHashSet` → actual Redis `SINTERSTORE`) without touching the query or the resolver.
- `VersionResolver` is isolated so that the schema-registry implementation can be swapped (static map → HTTP call → Kafka schema registry) without touching the query or the merger.

**Why fields are `private final` in QueryFacade**

`private` ensures the Facade remains the sole gatekeeper — no external class can call `QueryService.execute` by reaching through the Facade's field. `final` prevents accidental reassignment in a concurrent setting and makes the object's collaboration graph fixed at construction time, which simplifies reasoning and testing.

**Why `LinkedHashSet` is used in RedisSetMerger**

`HashSet` would also produce a correct intersection but its iteration order is undefined. `LinkedHashSet` preserves insertion order from the `firstResultIds` list, making the output deterministic across JVM runs — important for logging, testing, and debugging in a production system.

**Why parameters and locals were renamed away from single letters and bare abbreviations**

The original draft used `List<String> a` / `List<String> b` inside `QueryFacade`, `dbType` inside `QueryService`, and `first` / `second` inside `RedisSetMerger`. None of these describe *what the value is*, only its position or a truncated guess at its meaning. They were renamed to `resultsA`/`resultsB`, `databaseType`, and `firstResultIds`/`secondResultIds` respectively so that a reader can tell from the identifier alone what each value holds, without having to trace back to the call site.

**Trade-offs**

| Benefit | Cost |
|---|---|
| Client completely decoupled from subsystems | Facade can become a "god class" if too many operations are added |
| Subsystems are independently testable and swappable | One more class to maintain; thin Facades add a small layer of indirection |
| Orchestration sequence is documented in one place | If the Facade hard-wires subsystem instantiation (as here), injection frameworks cannot easily swap implementations without subclassing |
| Easy to add cross-cutting concerns (logging, metrics, circuit-breakers) in one place | All callers share the same Facade so a behaviour change affects all of them |

---

## Execution flow (step-by-step trace of what happens when main() runs)

1. The JVM calls `FacadeDesignPattern.main(new String[]{})`.
2. `new QueryFacade()` is executed:
   - `new QueryService()` is constructed and stored in `queryService`.
   - `new RedisSetMerger()` is constructed and stored in `redisSetMerger`.
   - `new VersionResolver()` is constructed and stored in `versionResolver`.
3. `facade.executeAndIntersect("schema-1", "q1", "q2")` is called.
4. Inside `executeAndIntersect`:
   a. `versionResolver.resolve("schema-1")` is called.
      - Returns `"schema-1" + "-v1"` = `"schema-1-v1"`.
      - `version` = `"schema-1-v1"`.
   b. `System.out.println("resolved version: " + "schema-1-v1")` prints `resolved version: schema-1-v1` to standard output.
   c. `queryService.execute("mongo", "q1")` is called.
      - Returns `Arrays.asList("mongo" + "-id-1", "mongo" + "-id-2")` = `["mongo-id-1", "mongo-id-2"]`.
      - `resultsA` = `["mongo-id-1", "mongo-id-2"]`.
   d. `queryService.execute("mongo", "q2")` is called.
      - Returns `Arrays.asList("mongo-id-1", "mongo-id-2")`.
      - `resultsB` = `["mongo-id-1", "mongo-id-2"]`.
   e. `redisSetMerger.intersect(["mongo-id-1","mongo-id-2"], ["mongo-id-1","mongo-id-2"])` is called.
      - `result = new LinkedHashSet<>(["mongo-id-1","mongo-id-2"])` → `{mongo-id-1, mongo-id-2}`.
      - `result.retainAll(["mongo-id-1","mongo-id-2"])` — all elements of `result` are also present in `secondResultIds`, so nothing is removed; `result` remains `{mongo-id-1, mongo-id-2}`.
      - Returns `{mongo-id-1, mongo-id-2}`.
   f. `executeAndIntersect` returns `{mongo-id-1, mongo-id-2}` to `main`.
5. `System.out.println({mongo-id-1, mongo-id-2})` calls `LinkedHashSet.toString()`, which produces `[mongo-id-1, mongo-id-2]`, and prints it to standard output.
6. `main` returns; the JVM exits.

---

## Expected output

This is the real, captured console output from running the built class (`JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile` followed by `java -cp target/classes com.realusecase.patterns.FacadeDesignPattern`):

```
resolved version: schema-1-v1
[mongo-id-1, mongo-id-2]
```

---

## How to run

```bash
# From the project root directory
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean package -pl RealUseCase_Structural/RealUseCase_Facade_Design_Pattern

# Run the compiled class
java -cp RealUseCase_Structural/RealUseCase_Facade_Design_Pattern/target/classes \
     com.realusecase.patterns.FacadeDesignPattern
```

Or if already inside the module directory:

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean package
java -cp target/classes com.realusecase.patterns.FacadeDesignPattern
```

---

## Other real-world problems this pattern can solve

| Domain | Facade hides |
|---|---|
| **E-commerce checkout** | Payment gateway call, inventory reservation, shipping label creation, email notification — the controller calls `CheckoutFacade.placeOrder(cart)` |
| **Spring Security authentication** | Token parsing, user-detail loading, authority checking, session management — one `AuthFacade.authenticate(request)` |
| **Video transcoding pipeline** | Frame extraction, codec selection, thumbnail generation, CDN upload — one `TranscodeJob.process(videoFile)` |
| **Data platform ingestion** | Schema validation, topic routing, Kafka produce, offset commit, dead-letter-queue fallback — one `IngestionFacade.ingest(record)` |
| **Machine learning inference service** | Feature engineering, model version lookup, batch scoring, result serialisation, audit logging — one `InferenceFacade.predict(input)` |
| **Kafka consumer microservice** | Deserialise, validate, enrich from Redis cache, persist to Postgres, emit downstream event — one `EventProcessor.handle(consumerRecord)` |
| **OAuth2 token exchange** | JWKS fetch, token decode, signature verification, scope check, rate-limit check — one `TokenFacade.validate(bearerToken)` |
