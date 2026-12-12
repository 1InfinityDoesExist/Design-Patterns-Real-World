# Decorator Design Pattern (Structural)

Wrap an existing object with a new object that implements the same interface, adding behaviour before or after delegating to the wrapped object — without touching the original class.

---

## Intent

The Decorator pattern solves the problem of adding responsibilities to individual objects at runtime without sub-classing every combination of features. Sub-classing explodes exponentially when you need to mix-and-match behaviours (e.g., a cache that is both metrics-tracked and multi-tiered). The Decorator keeps each concern in its own class, all sharing one interface, so they compose freely.

---

## How it mirrors production code

In real production services a single logical cache is almost always a hierarchy of tiers: a small, ultra-fast in-process heap cache (L0) in front of a larger but slower cache (L1, e.g., Redis or Memcached). The business logic above the cache should not know how many tiers exist — it calls `get`/`put` on one `ICache` object. `MultiLevelCache` is exactly that facade: it implements `ICache` itself, holds two `ICache` delegates (l0 and l1), and applies the tier-lookup-and-promotion algorithm transparently. The `CaffeineCache` concretely models the well-known Caffeine in-process cache library, reduced here to its essential contract.

---

## How the pattern works

1. A **Component interface** declares the contract every participant must honour.
2. One or more **Concrete Components** implement that contract with real, standalone logic.
3. A **Decorator** also implements the same interface but holds one or more references to objects of that same interface. Its method implementations delegate to those references, adding cross-cutting logic before or after (or both).
4. Client code only talks to the Component interface; the decoration is invisible.

---

## UML class diagram (ASCII)

```
              +---------------------------+
              |       <<interface>>       |
              |           ICache          |
              |---------------------------|
              | +get(key: String): String |
              | +put(key: String,         |
              |      value: String): void |
              +---------------------------+
              ^                             ^
   implements |                             | implements
              |                             |
  +----------------------+     +------------------------+
  |    CaffeineCache     |     |    MultiLevelCache     |
  |----------------------|     |------------------------|
  | -store:              |     | -l0: ICache            |
  |   Map<String,String> |     | -l1: ICache            |
  | +get(key): String    |     | +MultiLevelCache(      |
  | +put(key, value)     |     |     l0: ICache,        |
  +----------------------+     |     l1: ICache)        |
                               | +get(key): String      |
                               | +put(key, value): void |
                               +------------------------+
              ^
              |
              |  aggregates
              |  (l0, l1)
              +----------------+
```

`MultiLevelCache` both **implements** `ICache` (so callers see a uniform `ICache`) and **aggregates** two `ICache` objects (so it can delegate to them), which is the Decorator structure.

---

## The players

- **`ICache` (interface)** — Component contract. Declares `get` and `put`. Every participant (concrete component and decorator alike) must honour this type.
- **`CaffeineCache` (concrete component)** — A plain in-memory `HashMap`-backed cache. Provides the real storage. Named after the production Caffeine library but kept minimal here.
- **`MultiLevelCache` (concrete decorator)** — Wraps two `ICache` delegates. Adds the L0/L1 tier-lookup-and-promotion algorithm. Is itself an `ICache`, so it can be nested further.
- **`DecoratorDesignPattern` (client / entry point)** — Assembles the object graph and exercises it.

---

## Code walkthrough — every line explained

### `ICache.java`

```java
package com.realusecase.patterns.decorator;

public interface ICache {

	String get(String key);

	void put(String key, String value);
}
```

Line by line:

- `package com.realusecase.patterns.decorator;` — Declares this compilation unit as belonging to the `com.realusecase.patterns.decorator` package; required by Java so the compiler and runtime can locate the type.
- _(blank line)_ — Blank separator; no semantic effect.
- `public interface ICache {` — Declares `ICache` as a `public` interface named `ICache`; `public` means any class in any package can reference this type; `interface` means it defines a contract with no state, only method signatures; `{` opens the interface body.
- _(blank line)_ — Blank separator.
- `String get(String key);` — Declares an abstract method `get` that accepts a `String` key and returns a `String` value (or `null` if the key is absent); all implementors must provide this method; this is the read operation of the cache contract.
- _(blank line)_ — Blank separator.
- `void put(String key, String value);` — Declares an abstract method `put` that accepts a `String` key and a `String` value and returns nothing; all implementors must provide this method; this is the write operation of the cache contract.
- `}` — Closes the `ICache` interface body.

---

### `CaffeineCache.java`

```java
package com.realusecase.patterns.decorator;

import java.util.HashMap;
import java.util.Map;

public class CaffeineCache implements ICache {

	private final Map<String, String> store = new HashMap<>();

	@Override
	public String get(String key) {
		return store.get(key);
	}

	@Override
	public void put(String key, String value) {
		store.put(key, value);
	}
}
```

Line by line:

- `package com.realusecase.patterns.decorator;` — Places `CaffeineCache` in the same package as `ICache`; this is required and allows the class to satisfy the `ICache` interface reference without extra imports within the package.
- _(blank line)_ — Blank separator.
- `import java.util.HashMap;` — Brings `HashMap` into scope; `HashMap` is the concrete `Map` implementation used to store key/value pairs in O(1) average time.
- `import java.util.Map;` — Brings the `Map` interface into scope; declaring the field as `Map` rather than `HashMap` programs to the interface so the storage implementation could be swapped later.
- _(blank line)_ — Blank separator.
- `public class CaffeineCache implements ICache {` — Declares `CaffeineCache` as a concrete public class that fulfils the `ICache` contract; `implements ICache` compels the compiler to verify that both `get` and `put` are provided; `{` opens the class body.
- _(blank line)_ — Blank separator.
- `private final Map<String, String> store = new HashMap<>();` — Declares the backing store as a `Map` from `String` to `String`; `private` hides it from callers (encapsulation); `final` prevents re-assignment of the field reference (the map itself is still mutable); `new HashMap<>()` allocates an empty hash map immediately at field initialisation so no constructor is needed; `<>` is the diamond operator that infers the generic type arguments.
- _(blank line)_ — Blank separator.
- `@Override` — Annotation that tells the compiler this method is intended to override a method declared in a super-type; the compiler will error if no such method exists, preventing silent mistakes.
- `public String get(String key) {` — Implements the `get` method from the `ICache` interface; `public` is required because interface methods are public; `String key` is the lookup key; `{` opens the method body.
- `return store.get(key);` — Delegates to `HashMap.get`; returns the value stored under `key`, or `null` if the key is absent; this is the entire read implementation for a plain in-memory cache.
- `}` — Closes the `get` method body.
- _(blank line)_ — Blank separator.
- `@Override` — Same purpose as above; asserts this method implements `put` from `ICache`.
- `public void put(String key, String value) {` — Implements the `put` method from the `ICache` interface; `void` because storing a value produces no meaningful return; `{` opens the method body.
- `store.put(key, value);` — Delegates to `HashMap.put`; stores the key/value pair, overwriting any previous value for the same key; this is the entire write implementation.
- `}` — Closes the `put` method body.
- `}` — Closes the `CaffeineCache` class body.

---

### `MultiLevelCache.java`

```java
package com.realusecase.patterns.decorator;

public class MultiLevelCache implements ICache {

	private final ICache l0;
	private final ICache l1;

	public MultiLevelCache(ICache l0, ICache l1) {
		this.l0 = l0;
		this.l1 = l1;
	}

	@Override
	public String get(String key) {
		String value = l0.get(key);
		if (value != null) {
			System.out.println("L0 hit: " + key);
			return value;
		}
		value = l1.get(key);
		if (value != null) {
			System.out.println("L1 hit, promoting to L0: " + key);
			l0.put(key, value);
		}
		return value;
	}

	@Override
	public void put(String key, String value) {
		l0.put(key, value);
		l1.put(key, value);
	}
}
```

Line by line:

- `package com.realusecase.patterns.decorator;` — Places `MultiLevelCache` in the same package as `ICache` and `CaffeineCache`; keeps the decorator co-located with the component and concrete components.
- _(blank line)_ — Blank separator.
- `public class MultiLevelCache implements ICache {` — Declares `MultiLevelCache` as a concrete public class that also fulfils the `ICache` contract; because it implements `ICache` it is substitutable everywhere an `ICache` is expected — this is the critical Decorator property (the decorator IS-A Component); `{` opens the class body.
- _(blank line)_ — Blank separator.
- `private final ICache l0;` — Declares the L0 (fastest/nearest) cache tier as an `ICache` reference; `private` ensures tiers cannot be accessed or replaced from outside; `final` guarantees l0 is assigned exactly once (in the constructor) and never re-pointed; typed as the `ICache` interface, not a concrete class, so any cache implementation can serve as L0.
- `private final ICache l1;` — Same semantics as `l0` but for the L1 (slower/larger) tier; keeping both as `ICache` interface references enables arbitrary nesting (a `MultiLevelCache` itself can be passed as l1 to create L0/L1/L2 hierarchies).
- _(blank line)_ — Blank separator.
- `public MultiLevelCache(ICache l0, ICache l1) {` — Constructor; takes the two delegates through constructor injection (Dependency Inversion); the caller decides what concrete caches to provide, keeping `MultiLevelCache` open for extension; `{` opens the constructor body.
- `this.l0 = l0;` — Assigns the parameter `l0` to the instance field `this.l0`; `this.` is necessary because the parameter name shadows the field name; stores the L0 reference for later use.
- `this.l1 = l1;` — Assigns the parameter `l1` to the instance field `this.l1`; same disambiguation need as above; stores the L1 reference.
- `}` — Closes the constructor body.
- _(blank line)_ — Blank separator.
- `@Override` — Asserts this method implements `get` from the `ICache` interface; the compiler will flag if the signature does not match.
- `public String get(String key) {` — The decorated `get` method; it has exactly the same signature as `ICache.get` so callers notice no difference; inside is where the extra behaviour (tier lookup) lives; `{` opens the method body.
- `String value = l0.get(key);` — Asks the fastest tier (L0) first; stores the result in a local variable `value`; a `null` return means the key is not in L0.
- `if (value != null) {` — Checks whether L0 held the key; `!= null` is the idiom for a cache hit because `HashMap.get` returns `null` for absent keys; `{` opens the L0-hit branch.
- `System.out.println("L0 hit: " + key);` — Prints a diagnostic line to standard output identifying which key was found in L0; in production this would be a metrics counter increment; the message format is `"L0 hit: "` concatenated with the key.
- `return value;` — Returns the cached value immediately, bypassing L1 entirely; this is the fast path.
- `}` — Closes the L0-hit `if` block.
- `value = l1.get(key);` — L0 missed; now asks the L1 tier; re-uses the same `value` local variable; again, `null` means L1 also missed.
- `if (value != null) {` — Checks for an L1 hit; `{` opens the L1-hit branch.
- `System.out.println("L1 hit, promoting to L0: " + key);` — Prints a diagnostic line indicating an L1 cache hit and that the value will be promoted; promotion reduces future latency by keeping the hot key in the faster tier.
- `l0.put(key, value);` — Promotes the key/value pair into L0 so the next `get` call for the same key will return from the faster tier (L0 hit); this is the "read-through promotion" strategy.
- `}` — Closes the L1-hit `if` block.
- `return value;` — Returns whatever L1 returned (a value if L1 hit, or `null` if both tiers missed); this is the exit point for L1-hit and full-miss paths.
- `}` — Closes the `get` method body.
- _(blank line)_ — Blank separator.
- `@Override` — Asserts this method implements `put` from the `ICache` interface.
- `public void put(String key, String value) {` — The decorated `put` method; adds the write-through-to-all-tiers behaviour; `{` opens the method body.
- `l0.put(key, value);` — Writes the key/value into L0; ensures the fastest tier is always warm after a write.
- `l1.put(key, value);` — Writes the same key/value into L1; ensures durability at the next tier so an L0 eviction (in a real Caffeine cache) does not result in a cold miss at L1.
- `}` — Closes the `put` method body.
- `}` — Closes the `MultiLevelCache` class body.

---

### `DecoratorDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.decorator.CaffeineCache;
import com.realusecase.patterns.decorator.ICache;
import com.realusecase.patterns.decorator.MultiLevelCache;

public class DecoratorDesignPattern {

	public static void main(String[] args) {
		ICache cache = new MultiLevelCache(new CaffeineCache(), new CaffeineCache());
		cache.put("k1", "v1");
		System.out.println(cache.get("k1"));
		System.out.println(cache.get("k1"));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — Places the entry-point class in the parent package `com.realusecase.patterns`, separate from the `decorator` sub-package; this mirrors real project organisation where the driver/app class sits above the pattern implementation packages.
- _(blank line)_ — Blank separator.
- `import com.realusecase.patterns.decorator.CaffeineCache;` — Brings `CaffeineCache` into scope so it can be instantiated with `new CaffeineCache()`.
- `import com.realusecase.patterns.decorator.ICache;` — Brings the `ICache` interface into scope in this compilation unit; needed because the local variable `cache` is declared as type `ICache`.
- `import com.realusecase.patterns.decorator.MultiLevelCache;` — Brings `MultiLevelCache` into scope so it can be instantiated with `new MultiLevelCache(...)`.
- _(blank line)_ — Blank separator.
- `public class DecoratorDesignPattern {` — Declares the main class; `public` makes it accessible from the JVM launcher; `{` opens the class body.
- _(blank line)_ — Blank separator.
- `public static void main(String[] args) {` — The JVM entry point; `public` is required by the JVM launcher protocol; `static` means no instance of the enclosing class is needed; `void` because the JVM does not use a return value; `String[] args` captures any command-line arguments (unused here); `{` opens the method body.
- `ICache cache = new MultiLevelCache(new CaffeineCache(), new CaffeineCache());` — Assembles the decorated object graph: two separate `CaffeineCache` instances are constructed (one to act as L0, another as L1), then wrapped inside a `MultiLevelCache`; the variable type is the `ICache` interface — not `MultiLevelCache` — demonstrating that client code is fully decoupled from the decorator's concrete class; only `ICache` operations will be called through this reference.
- `cache.put("k1", "v1");` — Writes the key `"k1"` with value `"v1"` through the `ICache` interface; at runtime this dispatches to `MultiLevelCache.put`, which writes to both l0 and l1.
- `System.out.println(cache.get("k1"));` — Reads `"k1"` back through the `ICache` interface; at runtime this dispatches to `MultiLevelCache.get`, which will print a hit message and then return the value, which `println` then prints on a new line.
- `System.out.println(cache.get("k1"));` — Reads `"k1"` a second time to demonstrate that the key is still resident in L0 after the first retrieval (because `put` already placed it in L0); this second call also goes through `MultiLevelCache.get` and will again find an L0 hit.
- `}` — Closes the `main` method body.
- `}` — Closes the `DecoratorDesignPattern` class body.

---

## Why these design decisions

**Why the Decorator pattern was chosen**

Multi-level caching is a cross-cutting behaviour. Without the Decorator, you would either sub-class `CaffeineCache` into a `TwoLevelCaffeineCache` (rigid, tied to one concrete class) or bake the tier logic directly into every client (violates DRY). The Decorator allows the tier logic to live in one place (`MultiLevelCache`) and be composed with any `ICache` implementation at wiring time.

**Why two `ICache` delegates does not break Decorator fidelity**

A textbook Decorator wraps exactly one component. `MultiLevelCache` wraps two (`l0`, `l1`), which is worth justifying explicitly rather than waving away:

- It still satisfies every structural requirement of Decorator: it **implements the same interface** it wraps (`ICache`), it **holds reference(s) to `ICache`** and **delegates** every operation to them, and it **adds behaviour before/after delegating** (tier-ordering in `get`, promotion, and write-through in `put`) rather than replacing the delegate's behaviour outright.
- It is **not Composite**: Composite treats an arbitrary, homogeneous collection of children uniformly — the same operation applied recursively to every child (e.g., "draw every shape in this group"). `MultiLevelCache.get` deliberately treats `l0` and `l1` **asymmetrically and in a fixed order** — try the fast tier first, only consult the slow tier on a miss, and mutate the fast tier as a side effect of a slow-tier hit. That ordered, non-uniform, two-role relationship is cache-tiering behaviour bolted onto delegation, not part-whole aggregation. (`put` alone, which does write to both tiers uniformly, would look Composite-ish in isolation — but `get`'s asymmetric short-circuit-and-promote logic is the behaviour that defines this class, and it is pure decoration.)
- It is **not Chain of Responsibility**: CoR is a linked list of independent handler objects, each holding a `successor` reference and deciding whether to handle a request or pass it along, with no handler aware of how many further links exist. `MultiLevelCache` is a single object that owns both steps of its own two-step lookup internally — there is no open-ended chain of autonomous handlers, just one decorator holding two named collaborators with fixed, known roles.
- It is **not a Facade**: a Facade simplifies a subsystem's interface but is not required to implement that subsystem's own interface, and Facades are not designed to nest. `MultiLevelCache implements ICache` — the exact interface it wraps — and, critically, is **recursively composable** (see below), which a Facade is not.
- Crucially, it keeps the property that most distinguishes Decorator from all three lookalikes above: **stackability**. Because both `l0` and `l1` are typed as the `ICache` interface rather than the concrete `CaffeineCache`, a `MultiLevelCache` can itself be handed in as a delegate to another `MultiLevelCache`, producing an arbitrarily deep tier hierarchy with no change to any class:

  ```java
  ICache l2 = new CaffeineCache();
  ICache l1AndL2 = new MultiLevelCache(new CaffeineCache(), l2);
  ICache threeTierCache = new MultiLevelCache(new CaffeineCache(), l1AndL2);
  ```

  `threeTierCache` is a genuine `ICache` with three tiers (fast to medium to slow), assembled purely by composition, with zero modification to `MultiLevelCache`, `CaffeineCache`, or `ICache`. This recursive, open-ended nesting — wrapping a decorator in another decorator of the same family — is the litmus test GoF uses to distinguish Decorator from fixed-shape structures, and it is exactly what this design supports.

**Why `ICache` is an interface, not an abstract class**

Using an interface for the Component type gives maximum flexibility: any class from any hierarchy can become an `ICache` tier. An abstract class would force a single inheritance chain and would prevent, for example, wrapping a Redis client that already extends a framework base class.

**Why `CaffeineCache` uses `Map` (not `HashMap`) as the field type**

Programming to the interface (`Map`) rather than the concrete class (`HashMap`) means the backing data structure could be changed to `ConcurrentHashMap` (for thread safety) or `LinkedHashMap` (for LRU ordering) without altering the field declaration or the `get`/`put` method bodies.

**Why `MultiLevelCache` fields are `ICache`, not `CaffeineCache`**

Holding delegates as `ICache` (not `CaffeineCache`) means any future cache implementation — Redis wrapper, Memcached wrapper, another `MultiLevelCache` — can be injected as l0 or l1. This is the Open/Closed Principle: the decorator is open for new tier types without modification.

**Why the constructor uses injection rather than `new` internally**

If `MultiLevelCache` constructed its own `CaffeineCache` instances internally, it would be impossible to substitute a different implementation for testing or production. Constructor injection makes the wiring explicit and testable.

**Why `put` writes to both tiers**

Write-through to all tiers ensures consistency: after a write, a read at either tier returns the most recent value. The alternative (write only to L0, lazy populate L1 on eviction) would require eviction callbacks that are outside the scope of the simple `ICache` interface.

**Trade-offs**

| Benefit | Cost |
|---|---|
| Tiers compose freely; `MultiLevelCache` can itself be an l1 | Extra method call per operation (one more virtual dispatch) |
| Client code unchanged when tiers are added/changed | Promotion in `get` writes to l0, meaning reads are not read-only (surprising to callers) |
| Each class has a single responsibility | Both tiers share `CaffeineCache` instances that are not thread-safe; concurrent use requires `ConcurrentHashMap` |

---

## Execution flow (step-by-step trace of `main`)

1. **Object graph construction** — `new CaffeineCache()` creates an empty `HashMap`-backed cache; call it `caffL0`. `new CaffeineCache()` creates a second empty `HashMap`-backed cache; call it `caffL1`. `new MultiLevelCache(caffL0, caffL1)` assigns `caffL0` to field `l0` and `caffL1` to field `l1`. The variable `cache` holds this `MultiLevelCache` reference typed as `ICache`.

2. **`cache.put("k1", "v1")`** — Dispatches to `MultiLevelCache.put("k1", "v1")`.
   - `l0.put("k1", "v1")` — `caffL0.store` is now `{"k1": "v1"}`.
   - `l1.put("k1", "v1")` — `caffL1.store` is now `{"k1": "v1"}`.
   - Method returns; no output yet.

3. **First `cache.get("k1")`** — Dispatches to `MultiLevelCache.get("k1")`.
   - `value = l0.get("k1")` — Returns `"v1"` (L0 hit).
   - `value != null` is `true`.
   - `System.out.println("L0 hit: k1")` — Prints `L0 hit: k1` to stdout.
   - `return value` — Returns `"v1"` to `main`.
   - `System.out.println("v1")` in `main` — Prints `v1` to stdout.

4. **Second `cache.get("k1")`** — Dispatches again to `MultiLevelCache.get("k1")`.
   - `value = l0.get("k1")` — Returns `"v1"` (still in L0).
   - `value != null` is `true`.
   - `System.out.println("L0 hit: k1")` — Prints `L0 hit: k1`.
   - `return value` — Returns `"v1"` to `main`.
   - `System.out.println("v1")` in `main` — Prints `v1`.

5. **`main` returns** — JVM exits normally.

---

## Expected output

```
L0 hit: k1
v1
L0 hit: k1
v1
```

Note: The L1-hit-and-promote branch (`"L1 hit, promoting to L0: "`) is never reached in this run because `put` pre-warms both tiers before any `get` call. To trigger the promotion path you would need to `get` a key that was never `put` but exists only in L1 — which requires a scenario where L0 is empty but L1 is pre-loaded independently.

---

## How to run

```bash
# From the project root directory:
mvn -o clean package

java -cp target/classes com.realusecase.patterns.DecoratorDesignPattern
```

If the parent POM is required for `mvn -o` to resolve, build from the multi-module root:

```bash
cd /home/gaian/Videos/Design-Pattern-RealUseCase/RealUseCase_Structural/RealUseCase_Decorator_Design_Pattern
mvn clean package
java -cp target/classes com.realusecase.patterns.DecoratorDesignPattern
```

---

## Other real-world problems this pattern can solve

1. **Logging / metrics around any service** — Wrap a `PaymentService` with a `MetricsPaymentService` that records call count and latency, then delegate to the real service. No change to the original class.

2. **Retry and circuit-breaking** — Wrap an `HttpClient` with a `RetryHttpClient` that retries failed calls up to N times before delegating. Nest a `CircuitBreakerHttpClient` around that for additional resilience.

3. **Security / authorisation checks** — Wrap a `Repository` with an `AuthorisingRepository` that verifies the caller has permission before delegating `read`/`write` to the inner repository.

4. **Compression and encryption of I/O streams** — Java's own `GZIPOutputStream` wraps an `OutputStream` (itself a `Decorator`) and compresses bytes before writing downstream. `CipherOutputStream` wraps any `OutputStream` to encrypt data — stacking both creates a compressed-encrypted stream.

5. **Request/response transformation in HTTP pipelines** — A `CachingHttpHandler` wraps a `HttpHandler`, returns cached responses for identical requests, and delegates to the inner handler only on misses — directly analogous to the `MultiLevelCache` here.

6. **Validation layers** — Wrap a `UserRepository.save` with a `ValidatingUserRepository` that checks constraints before writing, and a `SanitizingUserRepository` that strips HTML before that — each decorator adds one concern.

7. **Tracing / distributed tracing propagation** — Wrap any service boundary with a `TracingDecorator` that starts a span before the call and finishes it after, injecting trace context into outbound calls — keeps trace instrumentation out of business logic entirely.
