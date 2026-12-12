# Proxy Design Pattern (Structural)

A proxy controls access to a real object by sitting between the caller and the real subject, implementing the same interface so the caller never knows the difference.

---

## Intent

The Proxy pattern places a surrogate object in front of a real object. The surrogate implements the same interface as the real object, so callers interact with it identically. The proxy can add behaviour — caching, access control, logging, lazy initialisation — without the caller or the real object knowing. This separates cross-cutting concerns (like caching) from core business logic.

---

## How it mirrors production code

This example is drawn directly from the Mobius platform construct-data pipeline. A `ConstructService` is queried repeatedly with the same construct ids during a pipeline run. Every call to the real service hits a datastore (database, remote API, or Kafka state store). Wrapping the real service in a `CachingConstructServiceProxy` memoises results so that the datastore is touched only once per unique id within a request lifecycle — the same technique used in production Spring beans annotated with `@Cacheable`.

---

## How the pattern works

Three roles collaborate:

| Role | Also called | Responsibility |
|---|---|---|
| Subject interface | `IConstructService` | Common contract shared by both the real object and every proxy |
| Real Subject | `ConstructServiceImpl` | Performs the actual expensive work (datastore hit) |
| Proxy | `CachingConstructServiceProxy` | Implements the same interface; intercepts calls; adds caching; delegates to the real subject on cache miss |

The caller wires up the proxy once and then calls `fetch()` on it. The proxy is transparent — the caller's code does not change whether a proxy or the real service is behind the interface reference.

---

## UML class diagram (ASCII)

```
          +----------------------+
          |   <<interface>>      |
          |   IConstructService  |
          |----------------------|
          | +fetch(id:String)    |
          |   :String            |
          +----------------------+
                    ^
          (implements)
         /                       \
+--------------------+    +-----------------------------------+
| ConstructServiceImpl|   | CachingConstructServiceProxy      |
|--------------------|    |-----------------------------------|
| +fetch(id:String)  |<---| -delegate: IConstructService      |
|   :String          |    | -cache: Map<String,String>        |
+--------------------+    | +CachingConstructServiceProxy(    |
                          |     delegate:IConstructService)   |
                          | +fetch(id:String):String          |
                          +-----------------------------------+

Legend:
  ^  implements
  <- has-a (composition via constructor injection)
```

---

## The players

- `IConstructService` — the Subject interface; the single method `fetch(String id)` is the contract that the caller, the real service, and all proxies honour.
- `ConstructServiceImpl` — the Real Subject; contains the actual business logic (datastore access); it is pure and unaware that a proxy wraps it.
- `CachingConstructServiceProxy` — the Proxy; implements `IConstructService` so it is a drop-in replacement; holds a private cache and a reference to the real service; on every `fetch` call it checks the cache first and only delegates to the real service on a miss.
- `ProxyDesignPattern` — the Client / Demo Driver; wires the object graph and calls `fetch` twice with the same id to demonstrate caching.

---

## Code walkthrough — every line explained

### `IConstructService.java`

```java
package com.realusecase.patterns.proxy;

public interface IConstructService {

	String fetch(String id);
}
```

Line by line:

- `package com.realusecase.patterns.proxy;` — declares that this compilation unit belongs to the `com.realusecase.patterns.proxy` package; this groups all proxy-related types under a shared namespace and governs package-private visibility.
- _(blank line)_ — whitespace separating the package declaration from the type declaration; purely for readability.
- `public interface IConstructService {` — declares a public interface named `IConstructService`; `public` makes it visible to all other packages; `interface` means it is a pure contract with no implementation; the leading `I` is a Java naming convention signalling "this is an interface"; the `{` opens the interface body.
- _(blank line)_ — whitespace inside the interface body for readability.
- `	String fetch(String id);` — declares the single abstract method `fetch`; it accepts one `String` parameter `id` (the identifier of the construct to look up) and returns a `String` (the fetched construct value); interface methods are implicitly `public abstract`, so no modifier is needed; the semicolon `;` terminates the declaration without a body — interfaces declare shape, not behaviour; this is the only method the caller ever calls, the proxy intercepts, and the real service implements.
- `}` — closes the `IConstructService` interface body.

---

### `ConstructServiceImpl.java`

```java
package com.realusecase.patterns.proxy;

public class ConstructServiceImpl implements IConstructService {

	@Override
	public String fetch(String id) {
		System.out.println("hitting datastore for " + id);
		return "construct-" + id;
	}
}
```

Line by line:

- `package com.realusecase.patterns.proxy;` — declares this class belongs to the `com.realusecase.patterns.proxy` package; placing it in the same package as the interface means they share package-private access scope if needed.
- _(blank line)_ — separates the package declaration from the class declaration for readability.
- `public class ConstructServiceImpl implements IConstructService {` — declares a public concrete class named `ConstructServiceImpl`; `public` makes it usable from outside the package (needed by the proxy and the driver); `implements IConstructService` is a compile-time contract — the compiler will error if `fetch(String)` is not provided; the suffix `Impl` is a Java convention marking this as the default or primary implementation; the `{` opens the class body.
- _(blank line)_ — whitespace separating the class declaration from the method for readability.
- `	@Override` — a compiler annotation placed on the next method; it instructs the compiler to verify that the method directly below genuinely overrides a method declared in a supertype (here `IConstructService.fetch`); if the signature does not match, compilation fails, preventing silent bugs from mistyped method names.
- `	public String fetch(String id) {` — the concrete implementation of the `fetch` method; `public` is required because an overriding method cannot reduce the visibility declared in the interface; `String` is the return type; `String id` is the parameter identifying which construct to fetch; `{` opens the method body.
- `		System.out.println("hitting datastore for " + id);` — prints a diagnostic message to standard output; in a real application this line represents the expensive I/O boundary (a JDBC query, a REST call, a Kafka lookup, etc.); the string concatenation `"hitting datastore for " + id` embeds the id in the message so the output reveals which record triggered the datastore hit; this line's presence or absence in the final output is the observable proof that caching is or is not working.
- `		return "construct-" + id;` — constructs and returns the result; in a real system this would be a deserialized domain object; here the prefix `"construct-"` concatenated with `id` produces a deterministic, unique value per id (e.g., id `"1"` yields `"construct-1"`); `return` ends the method and passes the value back up the call stack.
- `	}` — closes the `fetch` method body.
- `}` — closes the `ConstructServiceImpl` class body.

---

### `CachingConstructServiceProxy.java`

```java
package com.realusecase.patterns.proxy;

import java.util.HashMap;
import java.util.Map;

public class CachingConstructServiceProxy implements IConstructService {

	private final IConstructService delegate;
	private final Map<String, String> cache = new HashMap<>();

	public CachingConstructServiceProxy(IConstructService delegate) {
		this.delegate = delegate;
	}

	@Override
	public String fetch(String id) {
		return cache.computeIfAbsent(id, delegate::fetch);
	}
}
```

Line by line:

- `package com.realusecase.patterns.proxy;` — declares this class belongs to the `com.realusecase.patterns.proxy` package; same package as the interface and the real service, keeping all proxy participants co-located.
- _(blank line)_ — separates the package declaration from import statements.
- `import java.util.HashMap;` — brings `HashMap` into scope by its simple name; `HashMap` is the concrete `Map` implementation used to back the cache; it provides O(1) average-case `get` and `put`, which keeps the cache overhead negligible.
- `import java.util.Map;` — brings the `Map` interface into scope; the cache field is typed to `Map<String, String>` (the interface) rather than `HashMap<String, String>` (the implementation), following the "program to interfaces" principle — if a different map (e.g., `LinkedHashMap` for LRU eviction) were needed later, only the constructor call on line 9 would change.
- _(blank line)_ — separates imports from the class declaration.
- `public class CachingConstructServiceProxy implements IConstructService {` — declares the proxy class; `public` makes it usable from outside the package; `implements IConstructService` is the central structural requirement of the Proxy pattern — the proxy must satisfy the exact same interface as the real subject so that callers are unaware they are talking to a proxy; the name `Caching...Proxy` communicates both the variant (caching) and the role (proxy); the `{` opens the class body.
- _(blank line)_ — whitespace separating the class declaration from field declarations.
- `	private final IConstructService delegate;` — declares the field that holds the reference to the real service (the "delegate" or "real subject"); `private` prevents external code from bypassing the proxy and calling the delegate directly; `final` ensures the field is assigned exactly once (in the constructor) and never re-assigned — this makes the proxy safe to share across threads as far as the delegate reference is concerned; typed to `IConstructService` (not `ConstructServiceImpl`) so the proxy can wrap any implementation, including another proxy, enabling proxy chaining.
- `	private final Map<String, String> cache = new HashMap<>();` — declares and initialises the in-memory cache; `private` encapsulates it inside the proxy; `final` prevents the reference from being re-assigned after construction (the map itself can still be mutated by `put` calls); `Map<String, String>` maps a construct id (`String` key) to its previously fetched result (`String` value); `new HashMap<>()` instantiates the backing map using the diamond operator `<>`, which lets the compiler infer the generic types `<String, String>` from the left-hand side, avoiding redundancy.
- _(blank line)_ — separates field declarations from the constructor.
- `	public CachingConstructServiceProxy(IConstructService delegate) {` — declares the constructor used to inject the real service; `public` allows callers in other packages to instantiate the proxy; the parameter `IConstructService delegate` accepts any `IConstructService` implementation — not just `ConstructServiceImpl` — which keeps the proxy decoupled from a specific real service; `{` opens the constructor body.
- `		this.delegate = delegate;` — assigns the constructor parameter to the instance field; `this.delegate` qualifies the field name to disambiguate it from the parameter, which has the same name `delegate`; this stores the real service for use every time a cache miss occurs.
- `	}` — closes the constructor body.
- _(blank line)_ — separates the constructor from the method.
- `	@Override` — annotation that asks the compiler to verify the next method really overrides `fetch(String)` from `IConstructService`; prevents silent bugs if the interface signature ever changes.
- `	public String fetch(String id) {` — implements the `fetch` method on behalf of the proxy; its signature is identical to `IConstructService.fetch`, which is why callers cannot tell they are going through a proxy; `{` opens the method body.
- `		return cache.computeIfAbsent(id, delegate::fetch);` — the entire caching strategy in a single expression; `cache.computeIfAbsent(id, mappingFunction)` is a `Map` method that: (a) if `id` is already a key in the map, returns the associated value immediately without calling `mappingFunction` — this is a cache hit; (b) if `id` is absent, calls `mappingFunction.apply(id)`, stores the returned value in the map under `id`, and returns it — this is a cache miss; `delegate::fetch` is a method reference shorthand for the lambda `k -> delegate.fetch(k)` — it references the `fetch` method on the `delegate` object, passing `id` as the argument; on a miss the delegate is called once, the result is memoised, and subsequent calls for the same id skip the delegate entirely; `return` sends the result (cached or freshly fetched) back to the caller.
- `	}` — closes the `fetch` method body.
- `}` — closes the `CachingConstructServiceProxy` class body.

---

### `ProxyDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.proxy.CachingConstructServiceProxy;
import com.realusecase.patterns.proxy.ConstructServiceImpl;
import com.realusecase.patterns.proxy.IConstructService;

public class ProxyDesignPattern {

	public static void main(String[] args) {
		IConstructService service = new CachingConstructServiceProxy(new ConstructServiceImpl());
		System.out.println(service.fetch("1"));
		System.out.println(service.fetch("1"));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — declares that this class belongs to the `com.realusecase.patterns` package, one level up from the `proxy` subpackage; this positions it as the application entry-point layer that orchestrates the sub-packages.
- _(blank line)_ — separates the package declaration from import statements.
- `import com.realusecase.patterns.proxy.CachingConstructServiceProxy;` — brings `CachingConstructServiceProxy` into scope by its simple name; needed because it lives in a different package (`...proxy`) and this file must reference it to wire the object graph.
- `import com.realusecase.patterns.proxy.ConstructServiceImpl;` — brings `ConstructServiceImpl` into scope; needed to instantiate the real service that will be wrapped by the proxy.
- `import com.realusecase.patterns.proxy.IConstructService;` — brings `IConstructService` into scope; the local variable holding the service is typed to this interface, which is the essential demonstration that the caller programs to the abstraction.
- _(blank line)_ — separates imports from the class declaration.
- `public class ProxyDesignPattern {` — declares the public driver class; its name serves as both the module label and the entry-point identifier; `{` opens the class body.
- _(blank line)_ — separates the class declaration from the method for readability.
- `	public static void main(String[] args) {` — the standard JVM entry point; `public` satisfies the JVM's requirement that main be accessible; `static` means no instance of `ProxyDesignPattern` is needed to invoke it; `void` signals no return value; `String[] args` captures command-line arguments (none used here); `{` opens the method body.
- `		IConstructService service = new CachingConstructServiceProxy(new ConstructServiceImpl());` — composes the full object graph in one line: `new ConstructServiceImpl()` creates the real service; that instance is passed as the `delegate` argument to `new CachingConstructServiceProxy(...)`, which wraps it; the resulting proxy is stored in `service` whose declared type is `IConstructService` — from this point on the caller only knows it holds an `IConstructService` and has no reference to either the proxy class or the real service class; this is the transparency guarantee that makes the Proxy pattern powerful.
- `		System.out.println(service.fetch("1"));` — makes the first call to `fetch("1")`; the cache inside the proxy is empty so `computeIfAbsent` invokes `delegate.fetch("1")`, which prints `hitting datastore for 1` to stdout and returns `"construct-1"`; the proxy stores `"1" -> "construct-1"` in its cache; `System.out.println` then prints `construct-1` to stdout; two lines of output are produced by this single statement.
- `		System.out.println(service.fetch("1"));` — makes the identical second call to `fetch("1")`; `"1"` is now present in the cache so `computeIfAbsent` returns `"construct-1"` immediately — the delegate is never called; no `hitting datastore for 1` message is printed; `System.out.println` prints `construct-1` to stdout; only one line of output is produced, proving that the cache intercepted the call.
- `	}` — closes the `main` method body.
- `}` — closes the `ProxyDesignPattern` class body.

---

## Why these design decisions

**Why the Proxy pattern at all?**
The real service performs expensive I/O. Callers should not be responsible for deciding whether to cache — that is a cross-cutting concern. By placing caching inside a proxy that implements the same interface, the real service stays pure (single responsibility) and callers stay oblivious. The concern is added without modifying either the caller or the real service (Open/Closed Principle).

**Why type the delegate and the local variable to the interface, not the concrete class?**
Typing to `IConstructService` rather than `ConstructServiceImpl` means the proxy can wrap any future implementation (a remote client, a mock, another proxy) without changing a single line of the proxy or the caller. This is the Dependency Inversion Principle applied directly.

**Why inject the delegate via constructor rather than hard-coding it?**
Constructor injection makes dependencies explicit, enables unit testing (pass a mock `IConstructService`), and prevents the proxy from existing in a partially initialised state. The `final` field enforces this by requiring the reference to be set before any method can run.

**Why `computeIfAbsent` instead of a manual `if (cache.containsKey(id))` block?**
`computeIfAbsent` is atomic at the method-call level (though not thread-safe for `HashMap`) and expresses the intent — "compute if absent" — in a single readable expression. It eliminates the double-lookup problem (one `containsKey` check, one `put`) and removes a conditional branch that would increase cyclomatic complexity. For a thread-safe variant, the same pattern works with `ConcurrentHashMap`.

**Why `final` on both fields?**
`final` on `delegate` guarantees the reference is set once in the constructor and never re-assigned, making the proxy safe to share as a Spring singleton bean. `final` on `cache` does not make the map immutable but it prevents accidental re-assignment (e.g., `cache = new HashMap<>()` in a method), which would silently discard all previously cached entries.

**Trade-offs**

| Benefit | Cost |
|---|---|
| Datastore calls reduced to one per unique id per proxy lifetime | Stale data risk: cache never expires, so updates to the datastore are invisible |
| Real service and caller are completely unchanged | Additional class to maintain |
| Proxy can be composed (proxy of a proxy) for layered concerns | Thread safety requires `ConcurrentHashMap` for multi-threaded use |
| Single responsibility: caching is isolated in one class | Cache grows unboundedly — no eviction policy |

---

## Execution flow (step-by-step trace of what happens when main() runs)

1. JVM calls `ProxyDesignPattern.main(String[])`.
2. `new ConstructServiceImpl()` is instantiated on the heap.
3. `new CachingConstructServiceProxy(constructServiceImpl)` is instantiated; its `delegate` field points to the `ConstructServiceImpl` just created; its `cache` field is an empty `HashMap`.
4. The proxy reference is stored in the local variable `service` of type `IConstructService`.
5. `service.fetch("1")` is dispatched — Java resolves the call to `CachingConstructServiceProxy.fetch("1")` at runtime (dynamic dispatch).
6. Inside `fetch`: `cache.computeIfAbsent("1", delegate::fetch)` is called; the map is empty so `"1"` is absent.
7. `computeIfAbsent` invokes `delegate.fetch("1")`, which resolves to `ConstructServiceImpl.fetch("1")`.
8. `ConstructServiceImpl.fetch` prints `hitting datastore for 1` to stdout.
9. `ConstructServiceImpl.fetch` returns `"construct-1"`.
10. `computeIfAbsent` stores `"1" -> "construct-1"` in the cache map and returns `"construct-1"`.
11. `CachingConstructServiceProxy.fetch` returns `"construct-1"` to `main`.
12. `System.out.println("construct-1")` prints `construct-1` to stdout.
13. `service.fetch("1")` is called a second time — again dispatches to `CachingConstructServiceProxy.fetch("1")`.
14. Inside `fetch`: `cache.computeIfAbsent("1", delegate::fetch)` is called; the map now contains the entry `"1" -> "construct-1"`.
15. `computeIfAbsent` finds the key present; it returns `"construct-1"` immediately — `delegate.fetch` is NOT called; no datastore message is printed.
16. `CachingConstructServiceProxy.fetch` returns `"construct-1"` to `main`.
17. `System.out.println("construct-1")` prints `construct-1` to stdout.
18. `main` returns; the JVM exits.

---

## Expected output

```
hitting datastore for 1
construct-1
construct-1
```

Explanation of what is and is not printed:

- `hitting datastore for 1` appears exactly once — on the first `fetch("1")` call when the cache is empty and the real service is reached.
- `construct-1` appears twice — once from each `System.out.println` in `main`, because both calls return the same value (`"construct-1"`), but only the first call hit the datastore.
- There is no second `hitting datastore for 1` on the second `fetch("1")` call — this is the observable proof that the caching proxy intercepted the second call and served it from the in-memory cache.

---

## How to run

```bash
# From the module root directory
cd /home/gaian/Videos/Design-Pattern-RealUseCase/RealUseCase_Structural/RealUseCase_Proxy_Design_Pattern

# Compile (Java 11 — the default JDK21 on this machine breaks a Lombok-using
# module elsewhere in the reactor, so pin JAVA_HOME explicitly)
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile

# Run the driver class
java -cp target/classes com.realusecase.patterns.ProxyDesignPattern
```

The `-o` (offline) flag works once the parent reactor pom (`../../pom.xml`) has been resolved by a prior build. Drop `-o` if offline dependency resolution fails.

---

## Other real-world problems this pattern can solve

| Problem | Proxy variant |
|---|---|
| Rate-limiting calls to an external API (e.g., limit to N requests/second) | Protection Proxy |
| Lazy loading of a heavyweight object (e.g., a full PDF document) — the real object is only created when the first method is actually called | Virtual Proxy |
| Logging all calls to a service (method name, arguments, latency) without touching the service | Logging / Audit Proxy |
| Spring `@Transactional` — the Spring container wraps your `@Service` bean in a JDK dynamic proxy that opens/commits/rolls back a transaction around each `@Transactional` method | AOP / Transaction Proxy |
| Access control — check the caller's role before forwarding to the real service | Protection Proxy |
| Remote service calls — a local stub that marshals arguments, sends them over the wire, and unmarshals the response (Java RMI stubs, gRPC generated stubs) | Remote Proxy |
| Circuit breaker — the proxy tracks failure counts and short-circuits calls when the downstream is unhealthy (Resilience4j wraps services as proxies internally) | Protection / Smart Proxy |
| Metrics collection — the proxy records call counts and durations and reports them to Prometheus/Micrometer, identical to Spring's `@Timed` AOP proxy | Instrumentation Proxy |
