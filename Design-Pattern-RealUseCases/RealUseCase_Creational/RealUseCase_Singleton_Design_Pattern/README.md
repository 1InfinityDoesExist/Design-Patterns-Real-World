# Singleton Design Pattern (Creational)

Guarantee that a class has exactly one instance and provide a global, thread-safe access point to it.

---

## Intent

The Singleton pattern solves the problem of uncontrolled instantiation: certain objects — loggers, configuration holders, connection pools, JSON mappers — are expensive to build, stateful, or must be shared consistently across the whole application. Creating a new instance every time a caller needs one wastes resources, risks inconsistent state, and can break correctness. Singleton ensures the class itself controls creation so that at most one object is ever constructed, and every caller gets the same reference.

---

## How it mirrors production code

`ObjectMapper` from the Jackson library is one of the most common Singleton candidates in Java microservices. Constructing an `ObjectMapper` is expensive: it scans the classpath for modules, registers serializers/deserializers, and builds internal caches. If every REST handler or service method creates its own instance the application wastes CPU and heap on every request. Production codebases therefore keep a single, application-scoped `ObjectMapper` and reuse it everywhere — exactly what this example models. `ObjectMapperSingleton` is a simplified stand-in that demonstrates the structural pattern before you wire the real Jackson class in. The pattern also appears in `datalake-java-common-lib : ObjectMapperSingleton` in production Mobius code.

---

## How the pattern works

The class hides its constructor (`private`) so no external code can call `new`. It creates and owns a single instance internally. A `static` factory method (`getInstance()`) returns that instance. Every caller — regardless of which thread, package, or layer — gets back the identical object reference.

This project uses the **Initialization-on-demand holder** idiom (also called the *Bill Pugh Singleton*):

- A `private static final` nested class (`InstanceHolder`) holds the single instance as its own `static final` field.
- Java's class-loader guarantees that a class is initialized exactly once, and only when it is first accessed.
- Because `InstanceHolder` is only referenced inside `getInstance()`, the instance is created lazily on the first call to that method — with zero explicit synchronization, yet fully thread-safe by the Java Memory Model.

---

## UML class diagram (ASCII)

```
+------------------------------------------+
|         ObjectMapperSingleton            |
|  <<final>>                               |
+------------------------------------------+
|  - ObjectMapperSingleton()               |  private constructor
|                                          |
|  - static final class InstanceHolder     |
|    - INSTANCE : ObjectMapperSingleton    |
|                                          |
|  + getInstance() : ObjectMapperSingleton |  static factory method
|  + serialize(value: Object) : String     |
+------------------------------------------+
                    ^
                    | uses
+------------------------------------------+
|       SingletonDesignPattern             |
|  + main(args: String[]) : void           |
+------------------------------------------+
```

---

## The players

- **`ObjectMapperSingleton`** — The Singleton class. Declares a private constructor, owns a private static holder, and exposes a single static factory method. Models a shared JSON-mapper utility.
- **`InstanceHolder`** — A private static nested class inside `ObjectMapperSingleton`. Its sole purpose is to hold the one `static final` instance field; Java's class-loading semantics make this both lazy and thread-safe.
- **`SingletonDesignPattern`** — The client / driver class. Contains `main()`. Retrieves the Singleton twice and demonstrates that both variables point to the same object, then exercises the singleton's `serialize` method.

---

## Code walkthrough — every line explained

### `ObjectMapperSingleton.java`

```java
package com.realusecase.patterns.singleton;

public final class ObjectMapperSingleton {

	private ObjectMapperSingleton() {
	}

	private static final class InstanceHolder {
		private static final ObjectMapperSingleton INSTANCE = new ObjectMapperSingleton();
	}

	public static ObjectMapperSingleton getInstance() {
		return InstanceHolder.INSTANCE;
	}

	public String serialize(Object value) {
		return String.valueOf(value);
	}
}
```

Line by line:

- `package com.realusecase.patterns.singleton;` — Declares that this class belongs to the `com.realusecase.patterns.singleton` package. Packages in Java organize related classes into a namespace, prevent name collisions, and control visibility via package-private access. Putting the singleton in its own sub-package makes it easy to locate and import independently.

- `public final class ObjectMapperSingleton {` — Declares a `public` top-level class named `ObjectMapperSingleton`. `public` means any class in any package may reference it. `final` prevents subclassing: a subclass could expose a public constructor or introduce multiple instances, breaking the Singleton guarantee. Making the class `final` closes that loophole entirely. The `{` opens the class body.

- `private ObjectMapperSingleton() {` — Declares the constructor as `private`. This is the cornerstone of the Singleton: by hiding the constructor, the class becomes the sole authority over when (and how many times) an instance is created. External code — including subclasses — cannot call `new ObjectMapperSingleton()`. The `{` opens the constructor body.

- `}` — Closes the constructor body. The constructor does nothing; there is no initialization logic needed here because `ObjectMapperSingleton` carries no instance fields in this example. In a production variant wrapping Jackson's `ObjectMapper` this body would configure the mapper (register modules, set serialization features, etc.).

- `private static final class InstanceHolder {` — Declares a `private` nested static class named `InstanceHolder`. `private` means it is invisible outside `ObjectMapperSingleton`. `static` means it does not carry a reference to an enclosing instance — this class exists independently of any `ObjectMapperSingleton` object. `final` prevents further subclassing of the holder. This class exists for one reason only: to exploit Java's class-loading guarantee. The JVM loads and initializes a class exactly once, only when the class is first actively used. Because `InstanceHolder` is only referenced inside `getInstance()`, the instance is not created until the first call to that method. The `{` opens the nested class body.

- `private static final ObjectMapperSingleton INSTANCE = new ObjectMapperSingleton();` — Declares a `private static final` field named `INSTANCE` of type `ObjectMapperSingleton` and initializes it with `new ObjectMapperSingleton()`. `private` — the field is accessible only from inside `ObjectMapperSingleton` (enclosing class members can access private members of their own nested classes in Java). `static` — the field belongs to the class, not to any object; there is exactly one copy. `final` — the reference can never be reassigned after initialization, making the singleton reference immutable. The `= new ObjectMapperSingleton()` calls the private constructor, which is legal here because `InstanceHolder` is a nested class of `ObjectMapperSingleton` and nested classes share access to the outer class's private members. This is the one and only time an `ObjectMapperSingleton` object is ever constructed. The JVM's class-initialization lock ensures this line runs exactly once even under concurrent access by multiple threads, with no explicit `synchronized` block needed.

- `}` — Closes the `InstanceHolder` nested class body.

- `public static ObjectMapperSingleton getInstance() {` — Declares the public static factory method `getInstance()`. `public` — any caller can invoke it. `static` — it is called on the class itself, not on an instance, which is necessary since there may be no instance yet when it is called. The return type is `ObjectMapperSingleton`. This method is the single, global entry point for obtaining the singleton. The `{` opens the method body.

- `return InstanceHolder.INSTANCE;` — Reads the `INSTANCE` field from `InstanceHolder`. This read triggers the class-loading of `InstanceHolder` if it has not happened yet, which in turn runs the static field initializer `new ObjectMapperSingleton()`. On every subsequent call the class is already loaded, so the JVM simply returns the same reference that was set during that first initialization. No locking, no null checks, no double-checked logic — the idiom is correct by construction.

- `}` — Closes the `getInstance()` method body.

- `public String serialize(Object value) {` — Declares an instance method `serialize` that accepts any `Object` argument named `value` and returns a `String`. `public` means any caller may invoke it. This method represents the "useful work" a shared utility object does — analogous to `ObjectMapper.writeValueAsString(object)` from Jackson. The `{` opens the method body.

- `return String.valueOf(value);` — Calls `String.valueOf(value)`, a JDK method that converts any object to its string representation by calling `value.toString()` (or returns the literal `"null"` if `value` is `null`). The result is returned to the caller. In this simplified stand-in, this substitutes for full JSON serialization. It demonstrates that the singleton is not merely a shell — it performs real work through the shared instance.

- `}` — Closes the `serialize` method body.

- `}` — Closes the `ObjectMapperSingleton` class body.

---

### `SingletonDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.singleton.ObjectMapperSingleton;

public class SingletonDesignPattern {

	public static void main(String[] args) {
		ObjectMapperSingleton first = ObjectMapperSingleton.getInstance();
		ObjectMapperSingleton second = ObjectMapperSingleton.getInstance();
		System.out.println("same instance: " + (first == second));
		System.out.println(first.serialize("realusecase"));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — Declares that this class belongs to the `com.realusecase.patterns` package, one level above the `singleton` sub-package. This keeps the driver / demo class in the parent package while the Singleton implementation lives in its own dedicated sub-package, separating concerns.

- `import com.realusecase.patterns.singleton.ObjectMapperSingleton;` — Brings the `ObjectMapperSingleton` class from its sub-package into scope so it can be referred to by its simple name throughout this file. Without this import, the fully qualified name `com.realusecase.patterns.singleton.ObjectMapperSingleton` would have to be written at every usage.

- `public class SingletonDesignPattern {` — Declares a `public` top-level class named `SingletonDesignPattern`. `public` is required for the JVM to resolve the `main` entry point by name when the class is passed on the command line. This class serves purely as the client / driver — it does not participate in the Singleton structure itself. The `{` opens the class body.

- `public static void main(String[] args) {` — Declares the standard Java application entry point. `public` — the JVM launcher must be able to call it. `static` — it is called without constructing a `SingletonDesignPattern` instance. `void` — no return value. `String[] args` — receives command-line arguments (none are used here). The `{` opens the method body.

- `ObjectMapperSingleton first = ObjectMapperSingleton.getInstance();` — Declares a local variable `first` of type `ObjectMapperSingleton` and assigns the result of calling the static factory method `getInstance()`. This is the first call ever to `getInstance()`, so the JVM loads `InstanceHolder`, runs `new ObjectMapperSingleton()`, stores the object in `InstanceHolder.INSTANCE`, and returns it. `first` now holds a reference to the one and only `ObjectMapperSingleton` instance.

- `ObjectMapperSingleton second = ObjectMapperSingleton.getInstance();` — Declares a second local variable `second` and again calls `getInstance()`. Because `InstanceHolder` is already loaded (class loading happens only once per JVM), no new object is constructed. The method simply returns the same `InstanceHolder.INSTANCE` reference. `second` holds the exact same reference as `first`.

- `System.out.println("same instance: " + (first == second));` — Calls `System.out.println` to print a line to standard output. `System.out` is the standard output stream. `println` prints its argument followed by a newline character. The `==` operator compares object references (memory addresses), not logical equality — it is `true` if and only if both variables point to the same object in memory. Because `first` and `second` both received the identical `InstanceHolder.INSTANCE` reference, `first == second` evaluates to `true`. The string concatenation produces `"same instance: true"` and that string is passed to `println`. This line exists specifically to prove — empirically, at runtime — that both variables share the same instance.

- `System.out.println(first.serialize("realusecase"));` — Calls `serialize("realusecase")` on the singleton instance referenced by `first` (calling it through `second` would produce the same result because they are the same object). The string literal `"realusecase"` is passed as the `value` argument. Inside `serialize`, `String.valueOf("realusecase")` returns the string `"realusecase"` unchanged (because the input is already a `String`). That return value is passed directly to `println`, which prints it followed by a newline. This line demonstrates that the singleton is functional — it performs useful work — and that using it through any retrieved reference produces the correct result.

- `}` — Closes the `main` method body.

- `}` — Closes the `SingletonDesignPattern` class body.

---

## Why these design decisions

**Why Singleton at all?**
`ObjectMapper`-style utilities carry internal caches (type mappings, serializer registries) that make construction expensive. Building one per call would add unnecessary latency and heap pressure on every request. A Singleton makes that cost a one-time startup expense and ensures all callers share the same configuration.

**Why `final` on the class?**
Subclasses can declare `public` constructors. A subclass of a Singleton breaks the single-instance guarantee because external code can call `new SubclassOfSingleton()`. Marking the class `final` eliminates that risk entirely.

**Why the Initialization-on-demand holder idiom instead of eager initialization or double-checked locking?**
- *Eager initialization* (`private static final ObjectMapperSingleton INSTANCE = new ObjectMapperSingleton()` directly on the outer class) works but creates the instance at class-load time even if `getInstance()` is never called — it is not lazy.
- *Double-checked locking* with `volatile` is correct in Java 5+ but clutters the code with `synchronized` blocks and a `volatile` field, and is harder to read and reason about.
- The *holder idiom* achieves laziness (instance is not created until first use), thread safety (JVM class-loading guarantee), performance (no lock on the hot path after initialization), and clarity (no synchronization primitives in the application code). It is the idiomatic, preferred approach in modern Java.

**Why a `private static final` nested class for the holder?**
The `private` modifier prevents any code outside `ObjectMapperSingleton` from ever referencing `InstanceHolder` directly, keeping the implementation detail fully encapsulated. `static` means the holder does not hold an implicit reference back to an enclosing instance, which would complicate its lifetime. `final` closes off subclassing of the holder itself.

**Why `public static` for `getInstance()`?**
`static` is required because there is no instance to call the method on before the first retrieval. `public` is required because the entire purpose of the method is to be the global access point for all callers.

**Trade-offs:**
- Reflection can break the Singleton guarantee by calling the private constructor through `setAccessible(true)`. Mitigation: throw an `IllegalStateException` in the constructor if `InstanceHolder.INSTANCE` is already non-null.
- Serialization can break it because deserialization constructs a new object via `ObjectInputStream`. Mitigation: implement `readResolve()` to return `getInstance()`.
- Singletons can make unit testing harder because they introduce global state. Mitigation: inject the singleton through an interface so mocks can replace it in tests.
- If the constructor throws, the holder class is left in a failed-initialization state and all subsequent calls to `getInstance()` will throw `ExceptionInInitializerError`. Design the constructor to be safe and complete.

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. The JVM loads `SingletonDesignPattern` and starts executing `main()`.
2. `ObjectMapperSingleton.getInstance()` is called for the first time (assigning to `first`).
3. Inside `getInstance()`, the JVM must resolve `InstanceHolder.INSTANCE`. This is the first reference to the `InstanceHolder` class, so the JVM acquires the class-initialization lock and begins initializing `InstanceHolder`.
4. The static field initializer for `INSTANCE` runs: `new ObjectMapperSingleton()` is called.
5. The private no-arg constructor of `ObjectMapperSingleton` executes (empty body) and returns a new heap object. This is the one and only `ObjectMapperSingleton` object ever created.
6. The object is stored in `InstanceHolder.INSTANCE`. Class initialization completes; the lock is released.
7. `getInstance()` returns `InstanceHolder.INSTANCE`. The local variable `first` is assigned this reference.
8. `ObjectMapperSingleton.getInstance()` is called a second time (assigning to `second`).
9. `InstanceHolder` is already initialized; the JVM directly reads `InstanceHolder.INSTANCE` without acquiring any lock or running any constructor.
10. `getInstance()` returns the same reference. The local variable `second` is assigned the same reference as `first`.
11. `first == second` is evaluated. Both variables hold the same object reference (same memory address), so the expression is `true`.
12. `"same instance: " + true` produces the string `"same instance: true"`.
13. `System.out.println("same instance: true")` writes `same instance: true` followed by a newline to standard output.
14. `first.serialize("realusecase")` is called. Dispatch goes to `ObjectMapperSingleton.serialize`.
15. Inside `serialize`, `String.valueOf("realusecase")` is called. Because the argument is already a `String`, it is returned unchanged as `"realusecase"`.
16. `System.out.println("realusecase")` writes `realusecase` followed by a newline to standard output.
17. `main()` returns; the JVM exits.

---

## Expected output

```
same instance: true
realusecase
```

---

## How to run

```bash
# From the module root directory
mvn -o clean package

java -cp target/classes com.realusecase.patterns.SingletonDesignPattern
```

If the parent reactor (`RealUseCase_Patterns`) has already been built and artifacts are in your local Maven cache, the `-o` (offline) flag prevents unnecessary network calls. Omit `-o` on first build if dependencies are not yet cached.

---

## Other real-world problems this pattern can solve

- **Application configuration holder** — Load `application.properties` or environment variables once at startup; expose a single `Config` instance to every service class so no component ever reads the file system twice.
- **Database connection pool** — A `DataSource` or `HikariPool` must be initialized once with credentials and pool size, then shared across all repository classes to avoid opening redundant physical connections.
- **Logger factory** — Logging frameworks (Logback, Log4j 2) use Singletons internally so all log events flow through a single pipeline with a consistent appender and level configuration.
- **Thread pool / `ExecutorService`** — Create one shared thread pool at startup; submitting tasks from multiple callers to the same pool avoids uncontrolled thread proliferation and resource exhaustion.
- **Cache manager** — A Guava `Cache` or Caffeine `Cache` instance must be shared so that all callers benefit from the same warm cache rather than each maintaining their own cold copy.
- **Feature flag service** — A single client to a feature-flag backend (LaunchDarkly, Unleash) fetches and caches flag state; multiple instances would open redundant connections and risk returning inconsistent flag values to different parts of the same request.
- **HTTP client** — `OkHttpClient` or Apache `HttpClient` manage internal connection pools; the vendor documentation explicitly recommends creating one instance per application and reusing it everywhere.
- **Metrics registry** — Prometheus `CollectorRegistry` must be a single shared instance so all subsystems register and export metrics through the same scrape endpoint.
