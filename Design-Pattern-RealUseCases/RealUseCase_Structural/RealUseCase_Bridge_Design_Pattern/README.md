# Bridge Design Pattern (Structural)

Decouple a database-query abstraction from the specific database engine it targets so both can vary independently.

---

## Intent

The Bridge pattern separates an abstraction (the "what to do") from its implementation (the "how to do it") by placing them in two separate class hierarchies connected through composition rather than inheritance. Without Bridge, supporting every combination of abstraction variant and implementation variant forces a combinatorial explosion of subclasses (N abstraction variants × M implementation variants = N×M classes). Bridge keeps the two hierarchies independent — each can grow on its own — and links a chosen pair together at runtime through a held reference, not compile-time inheritance.

A structure only qualifies as Bridge if **both** hierarchies are real: an Abstraction hierarchy (a base type plus at least one refined subclass) and an Implementor hierarchy (an interface plus at least one concrete implementer), wired together by composition. A single concrete class that merely holds an interface reference and forwards one call is the **Strategy** pattern, not Bridge — Strategy has only one hierarchy (the interchangeable behaviours); it lacks the second, independently-varying Abstraction hierarchy that defines Bridge. This module previously had exactly that gap (see "Why these design decisions" below) and has been corrected to have a genuine two-hierarchy structure.

---

## How it mirrors production code

In any real data platform (such as Mobius or a multi-tenant analytics service) a single application must talk to several backing stores — relational, document, columnar — using the same caller-facing API, and it must also support more than one *style* of running a query against those stores (run one statement, or batch several statements together and combine their results). Those are two genuinely independent concerns:

1. **Which database engine executes the query** — TiDB, MongoDB, or any future store. This is the *Implementor* hierarchy: `IDBSpecificQueryService` is the seam; `TiDBQueryService` and `MongoQueryService` are pluggable, engine-specific adapters. Adding a new store means adding one new implementor class.
2. **What execution style is used to run the query** — a single query (`SingleQueryExecutor`) or a comma-separated batch of queries executed and combined (`BatchQueryExecutor`). This is the *Abstraction* hierarchy: `AbstractQueryExecutor` is the stable, caller-facing abstract base; each subclass adds a distinct execution strategy on top of *whichever* engine it was given.

Because these two hierarchies are independent, any execution style can be paired with any engine — `SingleQueryExecutor` works against Mongo or TiDB unchanged, and `BatchQueryExecutor` works against Mongo or TiDB unchanged too — without either hierarchy knowing about the other's internals. A caller (e.g., a REST controller or a Flink operator) picks an execution style and an engine independently at the composition root; neither `AbstractQueryExecutor` nor `IDBSpecificQueryService` needs to change when a new member is added to the *other* hierarchy. That is the concrete, in-code proof of Bridge's promise of two axes of variation.

---

## How the pattern works

The pattern defines two parallel hierarchies:

1. **Abstraction hierarchy** — `AbstractQueryExecutor` (abstract base) and its Refined Abstractions `SingleQueryExecutor` / `BatchQueryExecutor`. It holds a reference to the Implementor interface and defines the high-level operation (`execute`) that clients call.
2. **Implementor hierarchy** — `IDBSpecificQueryService` (interface) and its Concrete Implementors `MongoQueryService` / `TiDBQueryService`. It contains the low-level, platform-specific operation (`runQuery`).

At construction time, a concrete implementor is injected into a chosen refined abstraction via the constructor (dependency injection, passed up through `super(...)`). The abstraction delegates the real work to the implementor through the interface — that delegation is the "bridge" — while each refined abstraction additionally contributes its own logic (single-call passthrough vs. batch split/execute/join) on top of that delegation.

---

## UML class diagram (ASCII)

```
                     «interface»
               IDBSpecificQueryService
               +runQuery(query: String): String
                          ▲
             ┌────────────┴────────────┐
             │ implements               │ implements
             │                          │
   MongoQueryService             TiDBQueryService
   +runQuery(query)               +runQuery(query)
             ▲                          ▲
             └────────────┬─────────────┘
                           │ held by (composition)
                           │
              <<abstract>> AbstractQueryExecutor
              #queryService: IDBSpecificQueryService
              #AbstractQueryExecutor(IDBSpecificQueryService)
              +execute(query: String): String   {abstract}
                           ▲
             ┌─────────────┴─────────────┐
             │ extends                    │ extends
             │                            │
   SingleQueryExecutor            BatchQueryExecutor
   +execute(query)                 +execute(query)
   (runs one query)                (splits on ",", runs each,
                                     joins results with "; ")
             ▲                            ▲
             └─────────────┬──────────────┘
                            │ creates & uses
                            │
                  BridgeDesignPattern
                  +main(args: String[])
```

```
Relationship summary:
AbstractQueryExecutor (abstract)  ◆──────────> IDBSpecificQueryService (interface)
      ▲              ▲                        ▲             ▲
SingleQuery     BatchQuery              MongoQuery      TiDBQuery
Executor        Executor                Service         Service

Two independent hierarchies, linked only by composition:
  Abstraction axis:   SingleQueryExecutor | BatchQueryExecutor
  Implementor axis:   MongoQueryService   | TiDBQueryService
Any Abstraction can be paired with any Implementor at construction time.
```

---

## The players

- **`IDBSpecificQueryService`** — the *Implementor* interface; declares the single low-level operation `runQuery` that every database adapter must provide.
- **`MongoQueryService`** — a *Concrete Implementor*; translates a generic query string into a MongoDB-style result.
- **`TiDBQueryService`** — a *Concrete Implementor*; translates a generic query string into a TiDB-style result.
- **`AbstractQueryExecutor`** — the *Abstraction*; an abstract, caller-facing base class that holds an injected `IDBSpecificQueryService` and declares the abstract `execute` operation. Clients program against this type, never against a concrete implementor directly.
- **`SingleQueryExecutor`** — a *Refined Abstraction*; runs exactly one query through the injected implementor and returns its result unchanged.
- **`BatchQueryExecutor`** — a *Refined Abstraction*; treats its input as a comma-separated batch of queries, runs each one through the injected implementor, and joins the individual results into one string.
- **`BridgeDesignPattern`** — the *Client / Driver*; wires implementors into refined abstractions (all four combinations) and exercises the bridge.

---

## Code walkthrough — every line explained

### `IDBSpecificQueryService.java`

```java
package com.realusecase.patterns.bridge;

public interface IDBSpecificQueryService {

	String runQuery(String query);
}
```

Line by line:

- `package com.realusecase.patterns.bridge;` — declares that this compilation unit belongs to the `com.realusecase.patterns.bridge` package; groups the bridge-pattern core types (the Implementor interface and the Abstraction hierarchy) together, separate from the concrete implementations.
- *(blank line)* — whitespace for readability; has no effect on compilation.
- `public interface IDBSpecificQueryService {` — declares a public interface; `public` makes it visible to all packages so both the Abstraction hierarchy (`AbstractQueryExecutor` and its subclasses) and the Concrete Implementors can reference it; `interface` means no instances can be created and any implementor must provide all declared methods; the name signals that this contract is database-specific, i.e., callers of `AbstractQueryExecutor` never see this type directly.
- *(blank line)* — whitespace for readability.
- `String runQuery(String query);` — declares the single contract method; `String` return type carries the query result back to the caller; the parameter `String query` accepts a generic, engine-agnostic query string; no method body (just a semicolon) because an interface method is abstract by default — each concrete implementor is obligated to supply the actual database-specific logic; keeping the API to one method keeps the Implementor contract minimal and easy to add new databases against.
- `}` — closes the `interface IDBSpecificQueryService` block.

---

### `MongoQueryService.java`

```java
package com.realusecase.patterns.bridge.concrete;

import com.realusecase.patterns.bridge.IDBSpecificQueryService;

public class MongoQueryService implements IDBSpecificQueryService {

	@Override
	public String runQuery(String query) {
		return "mongo result of [" + query + "]";
	}
}
```

Line by line:

- `package com.realusecase.patterns.bridge.concrete;` — places this class in the `concrete` sub-package; grouping both Concrete Implementors in their own sub-package keeps the bridge core (`IDBSpecificQueryService`, `AbstractQueryExecutor` and its refined subclasses) visually and structurally separate from the database-specific adapter code.
- *(blank line)* — readability whitespace.
- `import com.realusecase.patterns.bridge.IDBSpecificQueryService;` — brings `IDBSpecificQueryService` into scope so this file can reference it in the `implements` clause and the `@Override` method signature; required because the interface lives in a different package (`bridge`) from this implementor (`bridge.concrete`).
- *(blank line)* — readability whitespace.
- `public class MongoQueryService implements IDBSpecificQueryService {` — declares a public concrete class; `implements IDBSpecificQueryService` is the Implementor side of the bridge contract — this class promises to provide a real body for every method in the interface; naming it after the specific technology (`Mongo`) makes its purpose self-documenting and easy to locate when a MongoDB-specific bug or upgrade is required.
- *(blank line)* — readability whitespace.
- `@Override` — annotation that instructs the compiler to verify that the method below genuinely fulfils an interface method; if the signature is wrong the build fails with a compile error rather than silently creating a new unrelated method; this is best practice whenever implementing interface methods.
- `public String runQuery(String query) {` — the concrete implementation of the interface method; `public` is required (interface method contracts are implicitly public and the implementing method must be at least as visible); the signature matches the interface exactly; inside this method all MongoDB-specific logic would live — in this example it is simulated with a string prefix.
- `return "mongo result of [" + query + "]";` — constructs and returns a result string that includes the literal prefix `"mongo result of ["`, the caller-supplied `query` string, and a closing `"]"` bracket; in a real implementation this line would be replaced by a MongoDB driver call (`MongoCollection.find(...)` etc.); the bracketed format makes the query text visible in the output, useful for tracing.
- `}` — closes the `runQuery` method block.
- `}` — closes the `MongoQueryService` class block.

---

### `TiDBQueryService.java`

```java
package com.realusecase.patterns.bridge.concrete;

import com.realusecase.patterns.bridge.IDBSpecificQueryService;

public class TiDBQueryService implements IDBSpecificQueryService {

	@Override
	public String runQuery(String query) {
		return "tidb result of [" + query + "]";
	}
}
```

Line by line:

- `package com.realusecase.patterns.bridge.concrete;` — places `TiDBQueryService` in the same `concrete` sub-package as `MongoQueryService`; all Concrete Implementors live together, separate from the bridge interface and Abstraction hierarchy.
- *(blank line)* — readability whitespace.
- `import com.realusecase.patterns.bridge.IDBSpecificQueryService;` — brings the interface into scope from its parent package; required for the `implements` declaration and the `@Override` check.
- *(blank line)* — readability whitespace.
- `public class TiDBQueryService implements IDBSpecificQueryService {` — declares the TiDB-specific concrete implementor; `implements IDBSpecificQueryService` binds it into the bridge as a second, independently-deployable backend option; the class name communicates the technology it wraps.
- *(blank line)* — readability whitespace.
- `@Override` — tells the compiler to verify that `runQuery` satisfies the interface contract; prevents accidental signature mismatches from silently creating a non-implementing method.
- `public String runQuery(String query) {` — the TiDB-specific realisation of the interface method; `public` to match interface visibility; accepts the same generic `query` string as the MongoDB counterpart, demonstrating that both implementors share an identical caller-facing contract.
- `return "tidb result of [" + query + "]";` — constructs a result string with the prefix `"tidb result of ["`, the supplied query, and closing `"]"`; in production this is where TiDB JDBC or MySQL-protocol calls would execute the SQL; the different prefix from `MongoQueryService` proves at runtime that the correct implementor was dispatched.
- `}` — closes the `runQuery` method block.
- `}` — closes the `TiDBQueryService` class block.

---

### `AbstractQueryExecutor.java`

```java
package com.realusecase.patterns.bridge;

public abstract class AbstractQueryExecutor {

	protected final IDBSpecificQueryService queryService;

	protected AbstractQueryExecutor(IDBSpecificQueryService queryService) {
		this.queryService = queryService;
	}

	public abstract String execute(String query);
}
```

Line by line:

- `package com.realusecase.patterns.bridge;` — places `AbstractQueryExecutor` in the same `bridge` package as the Implementor interface; this co-location signals that the Abstraction and the Implementor contract are the tightly related core bridge types, distinct from the concrete implementations in the `concrete` sub-package.
- *(blank line)* — readability whitespace.
- `public abstract class AbstractQueryExecutor {` — declares a public **abstract** class; this is the *Abstraction* in Bridge terminology. `public` allows the driver class, subclasses, and any future callers in other packages to reference it. `abstract` is the key change from a plain concrete class: it means `AbstractQueryExecutor` cannot be instantiated directly — a caller must obtain a concrete Refined Abstraction (`SingleQueryExecutor` or `BatchQueryExecutor`). This is what turns the design from Strategy (one concrete class holding an interface) into genuine Bridge (a real Abstraction hierarchy with more than one member).
- *(blank line)* — readability whitespace.
- `protected final IDBSpecificQueryService queryService;` — declares an instance field of type `IDBSpecificQueryService`; `protected` (rather than `private`) lets subclasses reach the field directly to perform their own delegation logic without needing an extra getter, while still hiding it from unrelated packages; `final` ensures the reference is set once at construction and never reassigned, making the object's behaviour predictable and thread-safe for the field itself; the type is the *interface* (not any concrete class), which is the critical Bridge decision: the Abstraction depends only on the contract, so any present or future Implementor is substitutable without touching this class or its subclasses.
- *(blank line)* — readability whitespace.
- `protected AbstractQueryExecutor(IDBSpecificQueryService queryService) {` — declares a `protected` constructor (not `public`, because `AbstractQueryExecutor` is abstract and must never be instantiated on its own — only subclasses may call it via `super(...)`); receiving the implementor as a parameter is *constructor injection*, the standard way to satisfy the Bridge because it forces whoever creates a Refined Abstraction to decide which database engine backs it, making the dependency explicit and testable.
- `this.queryService = queryService;` — assigns the injected implementor to the `final` field; `this.queryService` disambiguates the field from the constructor parameter of the same name.
- `}` — closes the constructor block.
- *(blank line)* — readability whitespace.
- `public abstract String execute(String query);` — declares the abstract operation that every Refined Abstraction must implement; `public` so callers in any package can invoke it through an `AbstractQueryExecutor` reference; `abstract` and the trailing semicolon (no body) mean `AbstractQueryExecutor` itself defines *what* operation exists but not *how* it behaves — each subclass supplies its own execution strategy (single vs. batch) while still routing through the shared `queryService` field. This is the second hierarchy member requirement of Bridge: the Abstraction side must have room for more than one concrete behaviour, and this abstract method is exactly that room.
- `}` — closes the `AbstractQueryExecutor` class block.

---

### `SingleQueryExecutor.java`

```java
package com.realusecase.patterns.bridge;

public class SingleQueryExecutor extends AbstractQueryExecutor {

	public SingleQueryExecutor(IDBSpecificQueryService queryService) {
		super(queryService);
	}

	@Override
	public String execute(String query) {
		return queryService.runQuery(query);
	}
}
```

Line by line:

- `package com.realusecase.patterns.bridge;` — lives alongside `AbstractQueryExecutor` in the core `bridge` package because it is part of the Abstraction hierarchy, not a database-specific adapter.
- *(blank line)* — readability whitespace.
- `public class SingleQueryExecutor extends AbstractQueryExecutor {` — declares a public, concrete class that `extends AbstractQueryExecutor`; this is a *Refined Abstraction* — a concrete member of the Abstraction hierarchy that can actually be instantiated; `extends` establishes it is-a `AbstractQueryExecutor`, so it can be used anywhere an `AbstractQueryExecutor` reference is expected, satisfying polymorphism at the call site.
- *(blank line)* — readability whitespace.
- `public SingleQueryExecutor(IDBSpecificQueryService queryService) {` — a public constructor accepting the Implementor to bridge to; `public` (unlike the abstract base's `protected` constructor) because this class is meant to be instantiated freely by any caller.
- `super(queryService);` — calls `AbstractQueryExecutor`'s protected constructor, which stores the implementor in the inherited `queryService` field; this is the only place the field is populated — `SingleQueryExecutor` does not duplicate storage, it reuses the base class's.
- `}` — closes the constructor block.
- *(blank line)* — readability whitespace.
- `@Override` — verifies at compile time that `execute` genuinely overrides the abstract method declared in `AbstractQueryExecutor`; catches signature typos immediately.
- `public String execute(String query) {` — implements the abstract operation; this is the exact behaviour the module had before the structural fix, preserved unchanged as one specific execution strategy rather than the only one.
- `return queryService.runQuery(query);` — this is the bridge in action: delegates directly to whichever Implementor was injected, passing the query through unmodified and returning its result unmodified; the polymorphism of `queryService` (declared as the interface type) dispatches to `MongoQueryService.runQuery` or `TiDBQueryService.runQuery` at runtime depending on what was constructed — `SingleQueryExecutor` itself never mentions either concrete engine.
- `}` — closes the `execute` method block.
- `}` — closes the `SingleQueryExecutor` class block.

---

### `BatchQueryExecutor.java`

```java
package com.realusecase.patterns.bridge;

import java.util.Arrays;
import java.util.stream.Collectors;

public class BatchQueryExecutor extends AbstractQueryExecutor {

	public BatchQueryExecutor(IDBSpecificQueryService queryService) {
		super(queryService);
	}

	@Override
	public String execute(String query) {
		return Arrays.stream(query.split(","))
				.map(String::trim)
				.map(queryService::runQuery)
				.collect(Collectors.joining("; "));
	}
}
```

Line by line:

- `package com.realusecase.patterns.bridge;` — same core `bridge` package as `AbstractQueryExecutor` and `SingleQueryExecutor`; it is the second Refined Abstraction, not a database adapter.
- *(blank line)* — readability whitespace.
- `import java.util.Arrays;` — brings in the JDK's `Arrays` utility class, needed for `Arrays.stream(...)` to turn the split array of sub-queries into a `Stream<String>`.
- `import java.util.stream.Collectors;` — brings in `Collectors`, needed for `Collectors.joining("; ")`, which combines the individual per-query results back into one string.
- *(blank line)* — readability whitespace.
- `public class BatchQueryExecutor extends AbstractQueryExecutor {` — declares the second concrete Refined Abstraction; `extends AbstractQueryExecutor` makes it, like `SingleQueryExecutor`, substitutable anywhere an `AbstractQueryExecutor` is expected, but with genuinely different runtime behaviour — this is what proves the Abstraction hierarchy is real and not just a single class with a different name.
- *(blank line)* — readability whitespace.
- `public BatchQueryExecutor(IDBSpecificQueryService queryService) {` — public constructor accepting the Implementor to bridge to, exactly like `SingleQueryExecutor`'s constructor; both Refined Abstractions accept the *same* Implementor type, which is what lets either one be paired with either concrete database engine.
- `super(queryService);` — stores the implementor in the inherited `queryService` field via the base class constructor.
- `}` — closes the constructor block.
- *(blank line)* — readability whitespace.
- `@Override` — verifies this method genuinely satisfies `AbstractQueryExecutor`'s abstract `execute` contract.
- `public String execute(String query) {` — implements the batch execution strategy; unlike `SingleQueryExecutor`, this treats the incoming `query` string as a **comma-separated list** of individual queries rather than one atomic query.
- `return Arrays.stream(query.split(","))` — `query.split(",")` splits the input on every comma into a `String[]` of raw sub-query fragments; `Arrays.stream(...)` wraps that array in a `Stream<String>` so the following steps can be expressed declaratively.
- `.map(String::trim)` — for each fragment, calls `.trim()` to strip leading/trailing whitespace (a method reference equivalent to `s -> s.trim()`), so `"select 1, select 2"` yields the clean fragments `"select 1"` and `"select 2"` rather than `"select 1"` and `" select 2"`.
- `.map(queryService::runQuery)` — for each trimmed sub-query, calls `queryService.runQuery(...)` (a method reference equivalent to `q -> queryService.runQuery(q)`); this is the bridge delegation, executed once per sub-query, dispatching to whichever concrete Implementor (`MongoQueryService` or `TiDBQueryService`) was injected — the exact same Implementor contract `SingleQueryExecutor` uses, proving both Refined Abstractions vary independently of the engine.
- `.collect(Collectors.joining("; "))` — combines the stream of individual per-query result strings into one final `String`, inserting `"; "` between consecutive results so the caller can see where one sub-query's result ends and the next begins; this is the genuinely different behaviour that distinguishes `BatchQueryExecutor` from `SingleQueryExecutor` — it is not a formatting wrapper, it changes how many times the Implementor is invoked and how the outputs are combined.
- `}` — closes the `execute` method block.
- `}` — closes the `BatchQueryExecutor` class block.

---

### `BridgeDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.bridge.BatchQueryExecutor;
import com.realusecase.patterns.bridge.SingleQueryExecutor;
import com.realusecase.patterns.bridge.concrete.MongoQueryService;
import com.realusecase.patterns.bridge.concrete.TiDBQueryService;

public class BridgeDesignPattern {

	public static void main(String[] args) {
		System.out.println(new SingleQueryExecutor(new TiDBQueryService()).execute("select 1"));
		System.out.println(new SingleQueryExecutor(new MongoQueryService()).execute("find all"));
		System.out.println(new BatchQueryExecutor(new TiDBQueryService()).execute("select 1,select 2"));
		System.out.println(new BatchQueryExecutor(new MongoQueryService()).execute("find all,find one"));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — places the driver class in the root `patterns` package, one level above the bridge sub-packages; the driver is not part of the pattern itself — it is the client code that wires and exercises it.
- *(blank line)* — readability whitespace.
- `import com.realusecase.patterns.bridge.BatchQueryExecutor;` — brings the `BatchQueryExecutor` Refined Abstraction into scope.
- `import com.realusecase.patterns.bridge.SingleQueryExecutor;` — brings the `SingleQueryExecutor` Refined Abstraction into scope; the driver depends on both concrete Abstraction members but never on the abstract `AbstractQueryExecutor` type directly here, because it needs to construct instances (which requires a concrete class).
- `import com.realusecase.patterns.bridge.concrete.MongoQueryService;` — brings `MongoQueryService` into scope from the renamed `concrete` sub-package; the driver does need to know the concrete Implementor at wiring time (composition root), but that is the only place where concrete Implementor types are named.
- `import com.realusecase.patterns.bridge.concrete.TiDBQueryService;` — brings `TiDBQueryService` into scope for the same reason; in a Spring or CDI application these imports would be replaced by dependency-injection configuration, eliminating concrete-type references from business code entirely.
- *(blank line)* — readability whitespace.
- `public class BridgeDesignPattern {` — declares the public driver class; its only responsibility is to demonstrate the pattern — it is the composition root where a concrete Refined Abstraction is paired with a concrete Implementor; `public` makes it reachable by the JVM launcher.
- *(blank line)* — readability whitespace.
- `public static void main(String[] args) {` — the JVM entry point; `public static` allows the JVM to invoke it without an instance; `void` because the JVM discards any return value; `String[] args` receives any command-line arguments (none used here).
- `System.out.println(new SingleQueryExecutor(new TiDBQueryService()).execute("select 1"));` — (1) constructs a `TiDBQueryService` Concrete Implementor; (2) constructs a `SingleQueryExecutor` Refined Abstraction and injects the TiDB implementor via its constructor, which forwards to `AbstractQueryExecutor`'s protected constructor; (3) `.execute("select 1")` runs the single-query strategy, which internally calls `TiDBQueryService.runQuery("select 1")`; (4) prints the result — this is the *Single × TiDB* combination.
- `System.out.println(new SingleQueryExecutor(new MongoQueryService()).execute("find all"));` — same `SingleQueryExecutor` Refined Abstraction, now paired with the `MongoQueryService` Implementor instead — proving the Abstraction is reusable across engines without modification; this is the *Single × Mongo* combination.
- `System.out.println(new BatchQueryExecutor(new TiDBQueryService()).execute("select 1,select 2"));` — constructs the *other* Refined Abstraction, `BatchQueryExecutor`, paired with `TiDBQueryService`; `.execute("select 1,select 2")` splits the input into `"select 1"` and `"select 2"`, runs each through `TiDBQueryService.runQuery`, and joins the two results with `"; "` — this is the *Batch × TiDB* combination, demonstrating a different Abstraction behaviour against a database engine already exercised above.
- `System.out.println(new BatchQueryExecutor(new MongoQueryService()).execute("find all,find one"));` — the same `BatchQueryExecutor` Refined Abstraction, now paired with `MongoQueryService`; splits `"find all,find one"` into two sub-queries, runs each through `MongoQueryService.runQuery`, and joins the results — this is the *Batch × Mongo* combination. Together, the four calls exercise all 2×2 combinations of the two independent hierarchies (execution style × database engine), the defining proof of Bridge.
- `}` — closes the `main` method block.
- `}` — closes the `BridgeDesignPattern` class block.

---

## Why these design decisions

**Why this module needed a structural fix, not just a rename**

The original `AbstractQueryExecutor` was a single, concrete, non-abstract class: `public class AbstractQueryExecutor { private final IDBSpecificQueryService queryService; ... execute(...) { return queryService.runQuery(query); } }`. It had no subclasses and no abstract method — every caller got the exact same object shape, and the only thing that varied was which `IDBSpecificQueryService` was passed to the constructor. That is precisely the **Strategy** pattern: a Context class holding a single interchangeable Strategy interface. Strategy has *one* hierarchy (the interchangeable `runQuery` implementations); Bridge requires *two* — an independent Abstraction hierarchy on top of the Implementor hierarchy. The fix makes `AbstractQueryExecutor` `abstract` with an `abstract execute(...)` method and adds two concrete subclasses (`SingleQueryExecutor`, `BatchQueryExecutor`) with genuinely different logic, so the Abstraction hierarchy is now real, not just a rename of the same single class.

**Why the Bridge pattern was chosen for this use case**

The domain has two independent dimensions of variation: (a) what execution style to use (run a single query, or batch several and combine results) and (b) which database engine executes each individual query. Without Bridge, supporting N execution styles across M databases would require N × M classes (e.g. `SingleMongoExecutor`, `SingleTiDBExecutor`, `BatchMongoExecutor`, `BatchTiDBExecutor`, ...). Bridge keeps them at N + M concrete classes by separating the two hierarchies and linking them at runtime through composition — here, 2 + 2 = 4 classes cover all 4 combinations, and a fifth combination (e.g. a third database) would only need 1 new class, not 2 more.

**Why `IDBSpecificQueryService` is an interface rather than an abstract class**

An interface imposes zero implementation inheritance on the Concrete Implementors. Each database adapter (`MongoQueryService`, `TiDBQueryService`) can extend its own framework-specific base class (e.g., a Spring `@Repository` or a driver-specific helper) while still satisfying the bridge contract. An abstract class would block that option in Java's single-inheritance model.

**Why `AbstractQueryExecutor` is abstract with a `protected` field and constructor**

Making `AbstractQueryExecutor` `abstract` prevents it from ever being instantiated directly, forcing every caller to go through a real Refined Abstraction — this is what makes the Abstraction hierarchy meaningful rather than decorative. The field is `protected` (not `private`) specifically so `SingleQueryExecutor` and `BatchQueryExecutor` can read `queryService` directly in their own `execute` implementations without an extra accessor method, matching how the sibling GoF Bridge example's `AbstractShape.color` field is `protected` for the same reason. The constructor is `protected` rather than `public` because it should only ever be invoked via `super(...)` from a subclass, never directly.

**Why `AbstractQueryExecutor` holds the interface by composition rather than inheritance**

If a Refined Abstraction extended `TiDBQueryService` or `MongoQueryService` directly it would be locked to one database at compile time. Holding the Implementor by composition means the database engine is chosen at construction time, enabling runtime swapping, unit-test mocking (`new SingleQueryExecutor(mockService)`), and gradual migration from one store to another with no code changes in the Abstraction hierarchy.

**Why `BatchQueryExecutor` is a genuinely different behaviour, not a formatting wrapper**

`BatchQueryExecutor` calls `queryService.runQuery(...)` once *per sub-query* rather than once total, and combines multiple results rather than returning a single pass-through result. This is a real difference in *how many times* and *how* the Implementor is invoked — exactly the kind of variation the Abstraction hierarchy is supposed to hold, independent of which Implementor is plugged in underneath.

**Why the `final` field in `AbstractQueryExecutor`**

`final` communicates intent (the injected service is a fixed collaborator, not a mutable property) and provides safe publication semantics in concurrent code. It prevents accidental reassignment in subclasses or later methods.

**Why `concrete` (not `concret`) sub-package for implementors**

Keeping implementors in a correctly-spelled `concrete` sub-package enforces a physical boundary: code in the parent `bridge` package (the stable Abstraction and Implementor contract) cannot accidentally import something from `bridge.concrete` (the volatile implementations) without an explicit import statement, making the dependency direction visible in the package structure. The earlier `concret` spelling was a typo with no functional effect but real cost to readability and searchability; it has been corrected throughout the module (directory, package declarations, and imports).

**Trade-offs**

| Benefit | Cost |
|---|---|
| Adding a new database requires only one new Implementor class | Slightly more files/packages than a simple if-else |
| Adding a new execution style requires only one new Refined Abstraction class | The wiring point (main / DI config) must know both concrete types |
| Any execution style can be paired with any database engine with zero extra code | Developers unfamiliar with Bridge may find the two-hierarchy indirection surprising |
| Easy to mock the Implementor in unit tests | No benefit if either axis is truly fixed and will never grow |

---

## Execution flow (step-by-step trace of what happens when main() runs)

1. The JVM loads `BridgeDesignPattern` and calls `main(String[] args)`.
2. **Line 1 of `main`** — the JVM evaluates the first `System.out.println` expression, inner-to-outer.
3. `new TiDBQueryService()` — allocates a `TiDBQueryService` instance on the heap; its default (compiler-generated) constructor runs.
4. `new SingleQueryExecutor(thatInstance)` — allocates a `SingleQueryExecutor`; its constructor calls `super(queryService)`, which runs `AbstractQueryExecutor`'s protected constructor and stores the `TiDBQueryService` reference in the inherited `queryService` field.
5. `.execute("select 1")` — dynamic dispatch resolves to `SingleQueryExecutor.execute`; it calls `queryService.runQuery("select 1")`, which dispatches to `TiDBQueryService.runQuery`, evaluating `"tidb result of [" + "select 1" + "]"` and returning `"tidb result of [select 1]"`.
6. `System.out.println(...)` writes `tidb result of [select 1]` to standard output, followed by a newline.
7. **Line 2 of `main`** — `new MongoQueryService()` allocates a Mongo implementor; `new SingleQueryExecutor(thatInstance)` allocates a second, independent `SingleQueryExecutor` wrapping it; `.execute("find all")` calls `MongoQueryService.runQuery("find all")`, returning `"mongo result of [find all]"`; it is printed.
8. **Line 3 of `main`** — `new TiDBQueryService()` allocates a fresh TiDB implementor; `new BatchQueryExecutor(thatInstance)` allocates a `BatchQueryExecutor`, storing the same kind of reference via `super(queryService)`. `.execute("select 1,select 2")` runs: `"select 1,select 2".split(",")` yields `["select 1", "select 2"]`; each element is trimmed (no-op here, already trimmed); each trimmed element is passed to `queryService.runQuery`, producing `"tidb result of [select 1]"` and `"tidb result of [select 2]"`; `Collectors.joining("; ")` combines them into `"tidb result of [select 1]; tidb result of [select 2]"`, which is printed.
9. **Line 4 of `main`** — `new MongoQueryService()` allocates a fresh Mongo implementor; `new BatchQueryExecutor(thatInstance)` wraps it. `.execute("find all,find one")` splits into `["find all", "find one"]`, runs each through `MongoQueryService.runQuery`, producing `"mongo result of [find all]"` and `"mongo result of [find one]"`, joined into `"mongo result of [find all]; mongo result of [find one]"`, which is printed.
10. `main` returns; the JVM exits normally.

---

## Expected output

Actual captured output from running the built module (Java 11):

```
tidb result of [select 1]
mongo result of [find all]
tidb result of [select 1]; tidb result of [select 2]
mongo result of [find all]; mongo result of [find one]
```

---

## How to run

From the module root directory:

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile
/usr/lib/jvm/java-11-openjdk-amd64/bin/java -cp target/classes com.realusecase.patterns.BridgeDesignPattern
```

If running from the parent (multi-module) root:

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile -pl RealUseCase_Structural/RealUseCase_Bridge_Design_Pattern
/usr/lib/jvm/java-11-openjdk-amd64/bin/java -cp RealUseCase_Structural/RealUseCase_Bridge_Design_Pattern/target/classes \
     com.realusecase.patterns.BridgeDesignPattern
```

The environment's default JDK (21) is incompatible with a Lombok-dependent module elsewhere in the reactor; always point `JAVA_HOME` at a Java 11 install as shown above.

---

## Other real-world problems this pattern can solve

- **Notification channels** — an `AlertSender` abstraction backed by `EmailNotifier`, `SlackNotifier`, `PagerDutyNotifier`; adding a new channel never touches the alert logic.
- **Payment gateways** — a `PaymentProcessor` abstraction bridged to `StripeGateway`, `PayPalGateway`, `RazorpayGateway`; checkout code stays stable when the merchant switches providers.
- **Cloud storage** — a `FileStore` abstraction delegating to `S3Adapter`, `GCSAdapter`, `AzureBlobAdapter`; the application layer is portable across cloud vendors.
- **Rendering engines** — a `ReportRenderer` abstraction with `PDFRenderer`, `HTMLRenderer`, `ExcelRenderer`; report-generation logic is decoupled from output format.
- **Logging backends** — a `Logger` abstraction over `ConsoleHandler`, `FileHandler`, `ElasticsearchHandler`; the application logs through the abstraction and the sink is swapped by configuration.
- **Message brokers** — a `MessagePublisher` abstraction bridging `KafkaPublisher`, `RabbitMQPublisher`, `SQSPublisher`; event-driven microservices can migrate between brokers without touching business code.
- **Caching layers** — a `CacheService` abstraction over `RedisCache`, `HazelcastCache`, `CaffeineCache`; eviction and TTL strategy lives in the abstraction while the storage medium is swappable.
