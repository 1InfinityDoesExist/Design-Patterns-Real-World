# Flyweight Design Pattern (Structural)

Share a single instance of an expensive object across many consumers by separating intrinsic (shared) state from extrinsic (caller-supplied) state.

---

## Intent

The Flyweight pattern addresses the cost of creating many fine-grained objects that share identical configuration. Instead of allocating a fresh instance every time a piece of code asks for an object, a factory looks up a pre-existing instance keyed on the configuration and returns the same reference.

This reduces heap pressure and initialization overhead when the object is expensive to construct (e.g., a Jackson `ObjectMapper`, a database connection, a compiled regex). The caller receives a logically distinct request context but shares the same physical instance with every other caller that passed the same key.

The pattern cleanly separates **intrinsic state** (stored inside the flyweight, shared, immutable — here, the configuration profile label) from **extrinsic state** (supplied by the caller at the point of use, never stored on the flyweight — here, the value being serialized on a given call).

---

## How it mirrors production code

Jackson's `ObjectMapper` is one of the most expensive objects to build in a Java service — it scans classpath modules, registers serializers, and builds reflection caches. A common production mistake is calling `new ObjectMapper()` inside a per-request code path, creating thousands of instances per second.

A microservice team notices heap churn and GC pauses correlated with JSON serialization. Profiling shows tens of thousands of `ObjectMapper` instances per minute, each identical except for a configuration label such as `"default"` or `"strict"` (e.g. lenient vs. fail-on-unknown-properties serialization rules). The fix: one factory, one instance per config label, shared forever — while the actual data being serialized on any given call (the extrinsic, per-request payload) is still supplied fresh every time and never baked into the shared instance.

This project models exactly that scenario. `SharedObjectMapper` wraps a configuration string as intrinsic state and exposes a `serialize(Object value)` operation analogous to Jackson's `writeValueAsString(Object value)` — the shared mapper does real work, and the object being serialized is passed in as a parameter on each call rather than stored as a field. `ObjectMapperFlyweightFactory` pools `SharedObjectMapper` instances by the configuration string key. Callers simply declare which configuration they need; the factory guarantees they receive the same object every time, and that object can safely be reused concurrently across unrelated requests because it never remembers any single request's data.

---

## How the pattern works

Three roles collaborate:

- **Flyweight** (`SharedObjectMapper`) — the shared object. Holds only intrinsic (config-time) state (`config`). Must be safe to share across threads once constructed. Its `serialize(Object value)` operation accepts extrinsic state as a method parameter and combines it with the intrinsic state to produce a result, without ever assigning the parameter to a field.
- **FlyweightFactory** (`ObjectMapperFlyweightFactory`) — owns the pool. On every request it checks the pool first; only constructs a new flyweight on a cache miss. Controls the lifecycle of all shared instances.
- **Client** (`FlyweightDesignPattern`) — calls the factory with a key and uses the returned flyweight, supplying the extrinsic data (the value to serialize) at the call site. The client does not know (or care) whether it received a new or recycled instance.

The factory's pool is the central invariant: two calls with the same key return `==` identical references. Two calls with different keys return distinct instances. This makes the pattern detectable and testable through reference equality. The `serialize` calls in the demo prove the second half of the contract: the very same shared instance can be handed two different extrinsic payloads back-to-back and produce two different, correct results — which is only possible because the payload is a parameter, not a field.

---

## UML class diagram (ASCII)

```
  ┌───────────────────────────────────────────────────┐
  │              FlyweightDesignPattern                │  <<Client>>
  ├───────────────────────────────────────────────────┤
  │ + main(args: String[]) : void                      │
  └────────────────────┬────────────────────────────────┘
                        │ calls forConfig(String)
                        ▼
  ┌───────────────────────────────────────────────────────┐
  │            ObjectMapperFlyweightFactory                │  <<FlyweightFactory>>
  ├───────────────────────────────────────────────────────┤
  │ - POOL : Map<String, SharedObjectMapper>  (static)     │
  ├───────────────────────────────────────────────────────┤
  │ - ObjectMapperFlyweightFactory()                       │
  │ + forConfig(config: String) : SharedObjectMapper       │  synchronized
  └─────────────────────────┬───────────────────────────────┘
                             │ creates / returns (cached)
                             ▼
  ┌───────────────────────────────────────────────────┐
  │              SharedObjectMapper                    │  <<Flyweight>>
  ├───────────────────────────────────────────────────┤
  │ - config : String   (intrinsic state)               │
  ├───────────────────────────────────────────────────┤
  │ + SharedObjectMapper(config: String)                │
  │ + getConfig() : String                              │
  │ + serialize(value: Object) : String   ◄── extrinsic │
  │                                          state param │
  └───────────────────────────────────────────────────┘
```

---

## The players

| Class | GoF Role | Responsibility |
|---|---|---|
| `SharedObjectMapper` | Flyweight | Holds the configuration string (intrinsic state) — shared, immutable. Is the same instance every caller with the same config key references. Its `serialize(Object value)` method accepts extrinsic state (the value being serialized) as a parameter at call time and never stores it. |
| `ObjectMapperFlyweightFactory` | FlyweightFactory | Owns and populates the `POOL` map. Guarantees that one config key maps to exactly one `SharedObjectMapper` instance. Prevents external instantiation via a private constructor. |
| `FlyweightDesignPattern` | Client | Exercises the factory with two `"default"` requests and one `"strict"` request, proves the identity guarantees using `==` and `!=`, then calls `serialize` on the shared instances with different extrinsic payloads to prove extrinsic state is never leaked into the shared object. |

---

## Code walkthrough — every line explained

### `SharedObjectMapper.java`

```java
package com.realusecase.patterns.flyweight;

public class SharedObjectMapper {

	private final String config;

	public SharedObjectMapper(String config) {
		this.config = config;
	}

	public String getConfig() {
		return config;
	}

	public String serialize(Object value) {
		return "[" + config + "] " + String.valueOf(value);
	}
}
```

- `package com.realusecase.patterns.flyweight;` — Declares the Java package for this file. It scopes the class inside the `flyweight` sub-package of the project, keeping pattern classes isolated from the entry-point package.
- *(blank line)* — Separates the package declaration from the class body, following standard Java source conventions for readability.
- `public class SharedObjectMapper {` — Declares a public top-level class named `SharedObjectMapper`. `public` is required so the factory (in the same package) and the client (in the parent package) can both reference this type. The class filename matches this name exactly, as Java requires for a public top-level class. The opening brace begins the class body.
- *(blank line)* — Visual separation between the class declaration and its first member.
- `private final String config;` — `private` prevents direct field access from outside the class, enforcing encapsulation. `final` guarantees the field is assigned exactly once (in the constructor) and never mutated afterwards — a critical flyweight requirement because multiple threads share this instance and must not see inconsistent state. The field holds the *intrinsic state* of the flyweight: the configuration label that determined which instance was fetched from the pool. Note that no field here ever holds per-call data — that is what keeps this class safe to share.
- *(blank line)* — Visual separation between the field declaration and the constructor.
- `public SharedObjectMapper(String config) {` — Declares the sole constructor. It is `public` because the factory calls it via a method reference (`SharedObjectMapper::new`) from the same package. The parameter `config` is the string key supplied by the caller — it becomes the intrinsic state. The opening brace begins the constructor body.
- `    this.config = config;` — Assigns the constructor parameter to the instance field. `this.config` unambiguously refers to the field when both the field and the parameter share the name `config`. This is the only write ever made to `config`, which is why `final` is valid.
- `}` — Closes the constructor body.
- *(blank line)* — Visual separation between the constructor and the accessor method.
- `public String getConfig() {` — Declares an accessor (getter) for the `config` field. It is `public` so any caller can inspect which configuration profile this flyweight represents — useful for logging, diagnostics, or assertions. The opening brace begins the method body.
- `    return config;` — Returns the intrinsic state value. Since `config` is final and `String` is immutable in Java, this is inherently thread-safe — no defensive copy is needed.
- `}` — Closes the `getConfig()` method body.
- *(blank line)* — Visual separation between the accessor and the operation method.
- `public String serialize(Object value) {` — Declares the operation method that performs the flyweight's actual work, analogous to Jackson's `ObjectMapper.writeValueAsString(Object)`. `value` is the **extrinsic state**: it is different on every call, supplied by whichever caller currently needs serialization, and it is a method parameter — not a constructor argument, not a field. This is precisely what the Flyweight pattern requires: the varying, caller-specific data must travel through the call stack, not live on the shared heap object. The opening brace begins the method body.
- `    return "[" + config + "] " + String.valueOf(value);` — Combines the flyweight's *intrinsic* state (`config`, read from the field) with the *extrinsic* state (`value`, read from the parameter) to produce the result. `String.valueOf(value)` safely converts any object — including `null` — to its string form. Because `value` is never assigned to a field, it exists only for the duration of this call; two concurrent callers invoking `serialize` on the same shared instance with different `value` arguments never interfere with each other.
- `}` — Closes the `serialize` method body.
- `}` — Closes the `SharedObjectMapper` class body.

---

### `ObjectMapperFlyweightFactory.java`

```java
package com.realusecase.patterns.flyweight;

import java.util.HashMap;
import java.util.Map;

public class ObjectMapperFlyweightFactory {

	private static final Map<String, SharedObjectMapper> POOL = new HashMap<>();

	private ObjectMapperFlyweightFactory() {
	}

	public static synchronized SharedObjectMapper forConfig(String config) {
		return POOL.computeIfAbsent(config, SharedObjectMapper::new);
	}
}
```

- `package com.realusecase.patterns.flyweight;` — Declares the same package as `SharedObjectMapper`, placing both the factory and the flyweight in the same compilation unit scope. This means the factory can call `SharedObjectMapper`'s public constructor without any import.
- *(blank line)* — Separates the package declaration from import statements, per Java style convention.
- `import java.util.HashMap;` — Brings `HashMap` into scope. `HashMap` is the concrete implementation used to back the pool — chosen because average O(1) lookup by string key is the performance property the pattern requires.
- `import java.util.Map;` — Brings the `Map` interface into scope. The field is declared as `Map` (interface type) rather than `HashMap` (concrete type), following the "program to an interface" principle — the implementation could be swapped to `ConcurrentHashMap` or `LinkedHashMap` without changing the field declaration.
- *(blank line)* — Separates imports from the class declaration.
- `public class ObjectMapperFlyweightFactory {` — Declares the factory class as `public` so the client in the parent package can call its static method. The opening brace begins the class body.
- *(blank line)* — Visual whitespace before the first field declaration.
- `private static final Map<String, SharedObjectMapper> POOL = new HashMap<>();` — `private` hides the pool from all external code — no caller can bypass the factory and manipulate the map directly. `static` makes it a class-level (not per-instance) field; because the constructor is private there is no instance, so static is the only sensible choice. `final` means the *reference* to the map is never reassigned (though the map's contents are mutated via `computeIfAbsent`). The all-uppercase name `POOL` follows Java's constant naming convention for `static final` fields. The generic parameter `<String, SharedObjectMapper>` keys flyweights by their configuration string. `new HashMap<>()` uses the diamond operator to infer type arguments, initialising the pool eagerly at class-loading time so it is ready before the first `forConfig` call. This map **is** the sharing/reuse mechanism the Flyweight pattern requires — without it, `forConfig` would just be a disguised `new SharedObjectMapper(config)` call.
- *(blank line)* — Visual separation between the field and the constructor.
- `private ObjectMapperFlyweightFactory() {` — Declares a private no-arg constructor. This is the standard technique for preventing instantiation of a utility/factory class — since all behaviour is accessed via static methods, there is no reason any code should ever hold an instance of this class. Making the constructor private enforces this contract at compile time. The opening brace begins the constructor body.
- `}` — Closes the private constructor body. The body is intentionally empty — the constructor's purpose is prohibition, not initialisation.
- *(blank line)* — Visual separation between the constructor and the factory method.
- `public static synchronized SharedObjectMapper forConfig(String config) {` — `public` makes the method callable from any class. `static` is required because the class has no instances; static methods are the only way to expose behaviour. `synchronized` acquires the intrinsic lock on the `ObjectMapperFlyweightFactory` class object before entering the method body — this prevents two threads from simultaneously detecting a cache miss and each creating their own instance, which would break the shared-instance guarantee. The return type `SharedObjectMapper` advertises exactly what the caller will receive. The name `forConfig` reads naturally at the call site. The parameter `config` is the pool key — it represents the intrinsic identity of the desired flyweight. The opening brace begins the method body.
- `    return POOL.computeIfAbsent(config, SharedObjectMapper::new);` — `POOL.computeIfAbsent(key, mappingFunction)` is a `Map` method (Java 8+). It atomically checks whether `key` already exists in the map. If it does, it returns the existing value **without calling the mapping function** — this is the "cache hit" path that makes flyweight sharing real. If it does not, it calls the mapping function with the key as the argument, stores the result, and returns the newly stored value — the "cache miss" path. The mapping function `SharedObjectMapper::new` is a constructor reference equivalent to `k -> new SharedObjectMapper(k)`. This means the config string is passed directly to the constructor, populating the `config` field. The single-line implementation is chosen because `computeIfAbsent` expresses the "get-or-create" pattern as a single, readable, atomic operation — no explicit `if (POOL.containsKey(…))` branching needed.
- `}` — Closes the `forConfig` method body.
- `}` — Closes the `ObjectMapperFlyweightFactory` class body.

---

### `FlyweightDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.flyweight.ObjectMapperFlyweightFactory;
import com.realusecase.patterns.flyweight.SharedObjectMapper;

public class FlyweightDesignPattern {

	public static void main(String[] args) {
		SharedObjectMapper defaultMapperFirstRequest = ObjectMapperFlyweightFactory.forConfig("default");
		SharedObjectMapper defaultMapperSecondRequest = ObjectMapperFlyweightFactory.forConfig("default");
		SharedObjectMapper strictMapper = ObjectMapperFlyweightFactory.forConfig("strict");

		System.out.println("default shared: " + (defaultMapperFirstRequest == defaultMapperSecondRequest));
		System.out.println("different config new instance: " + (defaultMapperFirstRequest != strictMapper));

		System.out.println(defaultMapperFirstRequest.serialize(101));
		System.out.println(defaultMapperSecondRequest.serialize("second-payload"));
		System.out.println(strictMapper.serialize(101));
	}
}
```

- `package com.realusecase.patterns;` — Declares the package for the entry-point class. It is the parent package of `com.realusecase.patterns.flyweight`, a common project layout: the `main` class lives at the package root; pattern-specific classes live in a named sub-package.
- *(blank line)* — Separates the package declaration from the import block.
- `import com.realusecase.patterns.flyweight.ObjectMapperFlyweightFactory;` — Brings the factory class into scope so it can be referenced by its simple name rather than the fully qualified name. Without this import the compiler would not resolve the name.
- `import com.realusecase.patterns.flyweight.SharedObjectMapper;` — Brings the flyweight class into scope so the return type of `forConfig` can be used in variable declarations.
- *(blank line)* — Separates the import block from the class declaration.
- `public class FlyweightDesignPattern {` — Declares the entry-point class as `public`. The JVM requires the class containing `main` to be public. The filename matches this class name exactly. The opening brace begins the class body.
- *(blank line)* — Visual whitespace before the `main` method.
- `public static void main(String[] args) {` — Declares the standard JVM entry point. `public` allows the JVM launcher to call the method from outside the class. `static` means no instance is needed. `void` indicates no return value. `String[] args` receives command-line arguments (none used here). The opening brace begins the method body.
- `    SharedObjectMapper defaultMapperFirstRequest = ObjectMapperFlyweightFactory.forConfig("default");` — Declares a descriptively-named local variable representing the mapper obtained for the "first" simulated request that needs the `"default"` configuration. The pool is empty so a new `SharedObjectMapper("default")` is constructed, stored under key `"default"`, and returned.
- `    SharedObjectMapper defaultMapperSecondRequest = ObjectMapperFlyweightFactory.forConfig("default");` — Declares a second local variable representing a *different, later* simulated request that also needs `"default"`. Calls `forConfig` again with `"default"`. The pool already contains the key, so `computeIfAbsent` short-circuits and returns the existing instance. `defaultMapperSecondRequest` holds the exact same object reference as `defaultMapperFirstRequest`, even though it represents an unrelated request.
- `    SharedObjectMapper strictMapper = ObjectMapperFlyweightFactory.forConfig("strict");` — Declares a local variable for a request that needs the `"strict"` configuration. No entry for `"strict"` exists; a new `SharedObjectMapper("strict")` is constructed, stored, and returned. `strictMapper` references a different object than `defaultMapperFirstRequest` or `defaultMapperSecondRequest`.
- *(blank line)* — Visual separation between the setup and the identity assertions.
- `    System.out.println("default shared: " + (defaultMapperFirstRequest == defaultMapperSecondRequest));` — `System.out.println` writes a line to standard output. `(defaultMapperFirstRequest == defaultMapperSecondRequest)` uses the reference equality operator — it returns `true` if and only if both variables point to the same heap object. Because both were returned from the same pool entry, the result is `true`. This is the primary proof of the flyweight sharing guarantee: two independent "requests" for the same config end up holding the identical shared instance.
- `    System.out.println("different config new instance: " + (defaultMapperFirstRequest != strictMapper));` — `(defaultMapperFirstRequest != strictMapper)` is the negation of reference equality — returns `true` if the two references point to different objects. They were created for different config keys, so they are distinct heap objects, and the result is `true`. This proves the complementary guarantee: different keys produce different instances.
- *(blank line)* — Visual separation between the identity assertions and the extrinsic-state demonstration.
- `    System.out.println(defaultMapperFirstRequest.serialize(101));` — Calls `serialize` on the shared `"default"` instance, passing the extrinsic value `101` (an `Integer`, auto-boxed) at the call site. The flyweight does not store `101` anywhere; it only reads it for the duration of this call. Prints `[default] 101`.
- `    System.out.println(defaultMapperSecondRequest.serialize("second-payload"));` — Calls `serialize` again on the **same shared instance** (`defaultMapperSecondRequest` is `==` to `defaultMapperFirstRequest`), but this time with a completely different extrinsic value, the string `"second-payload"`. Because the previous call's `101` argument was never stored on the object, this call is unaffected by it and correctly prints `[default] second-payload`. This is the concrete proof that extrinsic state travels through the parameter, not through object state.
- `    System.out.println(strictMapper.serialize(101));` — Calls `serialize` on the distinct `"strict"` instance with the same extrinsic value `101` used earlier. Because the intrinsic `config` differs (`"strict"` vs `"default"`), the output differs even though the extrinsic input is identical: `[strict] 101`. This shows intrinsic and extrinsic state combining independently, exactly as the Flyweight pattern intends.
- `    }` — Closes the `main` method body.
- `}` — Closes the `FlyweightDesignPattern` class body.

---

## Why these design decisions

**Why Flyweight was chosen.** `ObjectMapper` (and objects like it — JAXB contexts, compiled regex patterns, database connections) carry expensive initialisation cost that is identical across all callers sharing the same configuration. Creating per-call instances wastes heap and GC budget. The Flyweight pattern moves the cost from O(calls) to O(distinct configs), which in practice is O(1) or O(small constant).

**Why `serialize` takes `value` as a parameter instead of a field.** This is the crux of Flyweight fidelity. If the value being serialized were stored on `SharedObjectMapper` (e.g. as a field set through a setter before calling a no-arg `serialize()`), the shared instance would no longer be safe to hand out to two callers at once — one caller's data could leak into or be overwritten by another's. Passing `value` as a method parameter keeps it entirely on the call stack, scoped to a single invocation, which is what allows the same instance to be shared across unrelated, concurrent requests.

**Why the pool uses `computeIfAbsent`.** A naive implementation would use `containsKey` + `put`, but that is a two-step race condition under concurrency — two threads could both observe a cache miss and both create instances. `computeIfAbsent` is a single atomic map operation, and the enclosing `synchronized` on the method ensures the JVM-level lock is held across the check-and-insert, making the whole operation thread-safe.

**Why the factory constructor is private.** A utility class with only static members has no meaningful instance state. Allowing instantiation would be misleading. The private constructor is documentation-in-code: "you cannot and should not create an instance of this class."

**Why the flyweight field is `final`.** Shared objects must be immutable or thread-safe. Making `config` final guarantees that after the constructor completes, the field can never change — no locks are needed to safely read it from any thread.

**Trade-offs.**
- The pool grows unboundedly. Every distinct config string occupies an entry forever. In production you would add eviction (e.g., Caffeine cache with TTL or max-size) if the config space is large.
- Method-level `synchronized` can be a bottleneck under extreme read concurrency. Replacing `HashMap` + method lock with `ConcurrentHashMap` (whose `computeIfAbsent` is already thread-safe with fine-grained locking) would scale better.
- No interface abstraction. The flyweight is a concrete class. In a larger system you would introduce an `IObjectMapper` interface so callers depend on the abstraction and the factory could return mocks in tests.

---

## Execution flow (step-by-step trace of what happens when main() runs)

1. JVM loads `FlyweightDesignPattern`. Static initialisation of `ObjectMapperFlyweightFactory` is triggered: `POOL` is created as an empty `HashMap<String, SharedObjectMapper>`.
2. `ObjectMapperFlyweightFactory.forConfig("default")` — thread acquires the class-level lock. `POOL.computeIfAbsent("default", SharedObjectMapper::new)` finds no entry. Invokes `new SharedObjectMapper("default")`. Constructor sets `config = "default"`. New instance stored in `POOL` under key `"default"`. Returned and assigned to `defaultMapperFirstRequest`. Lock released.
3. `ObjectMapperFlyweightFactory.forConfig("default")` again — lock acquired. `computeIfAbsent("default", …)` finds the existing entry. Mapping function is not called. Existing instance returned and assigned to `defaultMapperSecondRequest`. Lock released. `defaultMapperFirstRequest` and `defaultMapperSecondRequest` are now the same heap object.
4. `ObjectMapperFlyweightFactory.forConfig("strict")` — lock acquired. No entry for `"strict"`. Invokes `new SharedObjectMapper("strict")`. New instance stored under `"strict"`. Returned and assigned to `strictMapper`. Lock released. Pool now has two entries.
5. `defaultMapperFirstRequest == defaultMapperSecondRequest` is evaluated — both variables hold the same object reference. Result: `true`. Prints `default shared: true`.
6. `defaultMapperFirstRequest != strictMapper` is evaluated — different heap objects. Result: `true`. Prints `different config new instance: true`.
7. `defaultMapperFirstRequest.serialize(101)` executes on the `"default"` instance. `String.valueOf(101)` yields `"101"`. Method returns `"[default] 101"`. Printed.
8. `defaultMapperSecondRequest.serialize("second-payload")` executes on the *same* `"default"` instance (no state carried over from step 7). Method returns `"[default] second-payload"`. Printed.
9. `strictMapper.serialize(101)` executes on the `"strict"` instance with the same extrinsic value used in step 7, producing a different result because the intrinsic `config` differs: `"[strict] 101"`. Printed.
10. `main()` returns. JVM shuts down. Both flyweight instances become eligible for garbage collection.

---

## Expected output

Actual console output captured from running the compiled class (`java -cp target/classes com.realusecase.patterns.FlyweightDesignPattern`):

```
default shared: true
different config new instance: true
[default] 101
[default] second-payload
[strict] 101
```

The first two lines are `true` because the Flyweight sharing guarantee holds in both directions: same key yields the same instance (`defaultMapperFirstRequest == defaultMapperSecondRequest`), different key yields a different instance (`defaultMapperFirstRequest != strictMapper`). The final three lines prove extrinsic-state correctness: the same shared `"default"` instance produces two different, independently-correct results for two different extrinsic inputs (`101` then `"second-payload"`), and the `"strict"` instance produces a different result than `"default"` for the identical extrinsic input `101` — showing intrinsic and extrinsic state combining correctly without either leaking into the other.

---

## How to run

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile
java -cp target/classes com.realusecase.patterns.FlyweightDesignPattern
```

The Spring Boot 2.7.7 parent targets Java 1.8 bytecode; building with a JDK newer than 11 in a larger multi-module reactor can break Lombok elsewhere, so JDK 11 is used explicitly here. This module itself has no runtime dependencies — no third-party JARs are needed. The `target/classes` classpath is sufficient to run the demo directly.

---

## How it mirrors production code

This module models the well-known production anti-pattern of constructing a fresh, expensive `ObjectMapper`-like object on every request instead of sharing one per configuration profile. `SharedObjectMapper` stands in for a configured Jackson `ObjectMapper` (or any comparably expensive, configuration-driven utility — a JAXB `Marshaller`, a compiled template engine, a validation engine bound to a schema). `ObjectMapperFlyweightFactory` stands in for the application-level registry that a real service would use to hand out exactly one mapper per configuration profile (e.g. `"default"` for lenient REST responses, `"strict"` for schema-validated internal contracts), instead of re-building one per call.

The `serialize(Object value)` method is the part of the model that keeps the analogy honest: a real `ObjectMapper.writeValueAsString(payload)` call takes the request's specific payload as a parameter — it never stores customer or request data as instance state, because the same `ObjectMapper` instance is reused concurrently across unrelated requests. This module reproduces that exact shape: `config` (the profile) is intrinsic, cached, and shared; `value` (the request's data) is extrinsic, supplied fresh on every call, and never retained. Any production code that pools expensive, configuration-scoped utility objects — JSON mappers, compiled regexes, database connection factories keyed by tenant, cached lookup-metadata objects keyed by type — follows this identical shape.

---

## Other real-world problems this pattern can solve

- **Jackson ObjectMapper pool** — One shared mapper per serialization profile ("default", "snake_case", "date-formatted"). Created once; reused for every request; the object being serialized is always passed per-call.
- **JDBC Connection pooling** — Database connections are expensive to open. A pool (HikariCP, c3p0) hands out existing connections and reclaims them — the Flyweight idea applied to stateful resources with a borrow/return lifecycle.
- **Thread-local Locale/DateFormat** — `SimpleDateFormat` is not thread-safe, so a factory keyed on locale + pattern per thread ensures reuse without contention.
- **Compiled regex patterns** — `Pattern.compile(regex)` is expensive. A factory backed by a `Map<String, Pattern>` compiles each expression once and shares the compiled pattern across all callers; the string being matched is always extrinsic, passed to `matcher(input)`.
- **Font/Glyph caches in rendering engines** — The canonical GoF example. Each unique character glyph is instantiated once; the on-screen position of each occurrence is extrinsic, passed to the draw call.
- **Spring bean singleton scope** — Spring's default bean scope is the Flyweight pattern: the IoC container acts as the factory; the application context is the pool; each bean definition maps to exactly one instance.
- **Icon/image asset caches** — UI frameworks cache loaded `BufferedImage` or `Icon` objects by filename. A toolbar with 30 buttons sharing 6 icons loads 6 images, not 30.
- **Interned string constants** — Java's `String.intern()` and compile-time string literal pooling are implementations of the Flyweight pattern built into the JVM itself.
