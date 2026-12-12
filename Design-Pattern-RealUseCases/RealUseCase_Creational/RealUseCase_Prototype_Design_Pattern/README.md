# Prototype Design Pattern (Creational)

Clone an existing object without coupling the caller to its concrete class, and without paying the full construction cost a second time.

## Intent

Object creation is sometimes expensive or complex — the object may require database reads, network calls, or deep configuration to initialise. The Prototype pattern solves this by letting an already-initialised object copy itself on demand. The caller asks the object for a clone; it never calls `new` directly, and it never needs to know the concrete type of what it is copying. Every clone starts life as an exact, independent replica of the prototype, which the caller can then mutate safely without touching the original.

## How it mirrors production code (RealUseCase)

In a data-platform or ETL context, an `EntitySchema` describes the columns/attributes of a database table or API payload. When a new tenant or a new pipeline variant needs a schema that is 95 % identical to an existing one, constructing it from scratch means re-parsing, re-validating, and re-wiring every attribute. Instead, the platform calls `CloningService.clone(existingSchema)` to get an independent copy, adds the one or two new attributes it needs, and leaves the original schema completely untouched. This is exactly what the `main()` method demonstrates — a copy of `schema-1` is enriched with a `phone` field while the original keeps only `name` and `email`.

## How the pattern works

1. The **Prototype** (the cloneable object) provides a method — here `cloneSchema()` — that knows how to copy itself correctly, including performing a deep copy of any mutable internal state.
2. A **Client** asks a **Cloning Service / Registry** to produce a copy of a prototype. The client never calls `new EntitySchema(...)` when duplicating.
3. The service delegates to the prototype's own copy method, which returns a new, fully independent instance.
4. The caller mutates the clone freely; the original is not affected.

The key invariant: **the clone's mutable fields must be independent from the original's** — hence the `new ArrayList<>(attributes)` inside `cloneSchema()` rather than a simple field assignment.

## UML class diagram (ASCII)

```
 +--------------------------+          uses          +---------------------+
 | PrototypeDesignPattern   |---------------------->| CloningService      |
 |  (main entry point)      |                       |  -INSTANCE          |
 +--------------------------+                       |  +getInstance()     |
            |                                       |  +clone(EntitySchema)|
            |creates                                +----------+----------+
            v                                                  |
 +--------------------------+    cloneSchema()                 |
 |      EntitySchema        |<---------------------------------+
 |  -schemaId: String       |
 |  -attributes: List<Str>  |
 |  +cloneSchema()          |  returns new EntitySchema (deep copy)
 |  +getSchemaId()          |
 |  +getAttributes()        |
 +--------------------------+
```

## The players

- **`EntitySchema`** — the Prototype. Holds the data to be copied and is solely responsible for producing a correctly deep-copied clone of itself via `cloneSchema()`.
- **`CloningService`** — the Prototype Registry / Factory. A singleton that mediates all cloning requests; decouples callers from having to call `cloneSchema()` directly.
- **`PrototypeDesignPattern`** — the Client / entry point. Creates an original schema, obtains a clone through `CloningService`, mutates the clone, and proves the original is untouched.

---

## Code walkthrough — every line explained

### `EntitySchema.java`

```java
package com.realusecase.patterns.prototype;

import java.util.ArrayList;
import java.util.List;

public class EntitySchema {

	private String schemaId;
	private List<String> attributes;

	public EntitySchema(String schemaId, List<String> attributes) {
		this.schemaId = schemaId;
		this.attributes = attributes;
	}

	public EntitySchema cloneSchema() {
		return new EntitySchema(schemaId, new ArrayList<>(attributes));
	}

	public String getSchemaId() {
		return schemaId;
	}

	public List<String> getAttributes() {
		return attributes;
	}
}
```

Line by line:

- `package com.realusecase.patterns.prototype;` — declares that this compilation unit belongs to the `com.realusecase.patterns.prototype` package; required so the Java compiler and class-loader can resolve references to it from other packages.
- *(blank line)* — visual separator between the package declaration and import statements.
- `import java.util.ArrayList;` — brings `ArrayList` into scope so it can be referred to by simple name rather than the fully-qualified `java.util.ArrayList`; needed inside `cloneSchema()` to create the defensive copy.
- `import java.util.List;` — brings the `List` interface into scope; used as the declared type of `attributes` and the parameter/return type of `getAttributes()` to program to an interface rather than a concrete type.
- *(blank line)* — visual separator between imports and class declaration.
- `public class EntitySchema {` — begins the public class declaration; `public` makes it accessible from outside its package (both `CloningService` and the main class need it); the opening brace starts the class body.
- *(blank line)* — visual whitespace inside the class body for readability.
- `private String schemaId;` — declares `schemaId` as a `private` instance field of type `String`; `private` enforces encapsulation so that the field can only be read through the getter, not modified externally after construction.
- `private List<String> attributes;` — declares `attributes` as a `private` instance field that is a list of strings; `private` again enforces encapsulation; declared as `List` (interface) rather than `ArrayList` (implementation) to keep the internal representation flexible.
- *(blank line)* — whitespace separating fields from methods.
- `public EntitySchema(String schemaId, List<String> attributes) {` — the sole constructor, `public` so callers in other packages can instantiate the class; accepts a schema identifier and the list of attribute names; the opening brace starts the constructor body.
- `this.schemaId = schemaId;` — assigns the constructor parameter `schemaId` to the instance field `this.schemaId`; the `this.` qualifier is required because the parameter and field share the same name.
- `this.attributes = attributes;` — assigns the passed-in list reference to the instance field; note this is a **shallow** assignment — the field points to whatever list the caller passed; the deep copy is intentionally deferred to `cloneSchema()`, not the constructor, so the caller retains control over the original list.
- `}` — closes the constructor body.
- *(blank line)* — whitespace between constructor and first method.
- `public EntitySchema cloneSchema() {` — the **Prototype copy method**; `public` so `CloningService` can invoke it; returns a new `EntitySchema` instance; named `cloneSchema()` rather than overriding `Object.clone()` to avoid the checked `CloneNotSupportedException` and the requirement to implement `Cloneable`, making the API cleaner.
- `return new EntitySchema(schemaId, new ArrayList<>(attributes));` — constructs and immediately returns the clone; `schemaId` is a `String`, which is immutable in Java, so it is safe to share the same reference between the original and the clone without risk of mutation; `new ArrayList<>(attributes)` performs the **deep copy of the mutable field** — it creates a brand-new `ArrayList` pre-populated with the same elements as the original, so mutations to the clone's list (like adding `"phone"`) will not affect the original's list. This line is the core of the entire pattern.
- `}` — closes the `cloneSchema()` method body.
- *(blank line)* — whitespace between methods.
- `public String getSchemaId() {` — begins the getter for the `schemaId` field; `public` so external callers can read the ID without breaking encapsulation; the opening brace starts the method body.
- `return schemaId;` — returns the value of the `schemaId` field; `String` is immutable so returning it directly is safe.
- `}` — closes the `getSchemaId()` method body.
- *(blank line)* — whitespace between methods.
- `public List<String> getAttributes() {` — begins the getter for the `attributes` field; returns the `List<String>` interface type rather than `ArrayList` for abstraction; `public` so the main method can inspect and mutate the clone's list.
- `return attributes;` — returns the live internal list reference; the caller that receives it can mutate it (as `main()` does via `.add("phone")`); this is acceptable here because the clone's list is already independent of the original's list thanks to the deep copy in `cloneSchema()`.
- `}` — closes the `getAttributes()` method body.
- `}` — closes the `EntitySchema` class body.

---

### `CloningService.java`

```java
package com.realusecase.patterns.prototype;

public class CloningService {

	private CloningService() {
	}

	private static final class InstanceHolder {
		private static final CloningService INSTANCE = new CloningService();
	}

	public static CloningService getInstance() {
		return InstanceHolder.INSTANCE;
	}

	public EntitySchema clone(EntitySchema source) {
		return source.cloneSchema();
	}
}
```

Line by line:

- `package com.realusecase.patterns.prototype;` — places `CloningService` in the same package as `EntitySchema`; because `EntitySchema.cloneSchema()` is `public`, the same package is not strictly required, but it is a logical grouping — the service and its only operand belong together.
- *(blank line)* — visual separator.
- `public class CloningService {` — begins the public class declaration; `public` is required so the main class in the parent package (`com.realusecase.patterns`) can import and use it; the opening brace starts the class body.
- *(blank line)* — whitespace.
- `private CloningService() {` — a **private constructor** that prevents any outside code from calling `new CloningService()`; this is the first half of the Singleton pattern — if the constructor were public or package-private, callers could create multiple service instances, which would be wasteful since the class holds no state.
- `}` — closes the private constructor body (body is intentionally empty — no initialisation is needed).
- *(blank line)* — whitespace separating the constructor from the nested class.
- `private static final class InstanceHolder {` — declares a **private static nested class** that holds the single instance; `static` means it is a class-level (not instance-level) nested type; `final` prevents subclassing; `private` ensures no code outside `CloningService` can reference it. This is the **Initialization-on-Demand Holder (IODH) idiom** — the JVM guarantees that a class is initialised exactly once and only when first accessed, which gives us lazy, thread-safe singleton initialisation with zero synchronisation overhead.
- `private static final CloningService INSTANCE = new CloningService();` — the **single, immutable instance** of `CloningService`; `private` so only `getInstance()` can return it; `static` because it belongs to the class, not to any object; `final` ensures the reference can never be reassigned after initialisation; `new CloningService()` invokes the private constructor — this is legal because the code is inside the enclosing class.
- `}` — closes the `InstanceHolder` class body.
- *(blank line)* — whitespace.
- `public static CloningService getInstance() {` — the **public factory accessor** for the singleton; `static` so callers invoke it on the class (`CloningService.getInstance()`) without needing an instance; `public` so external packages can access it.
- `return InstanceHolder.INSTANCE;` — accessing `InstanceHolder.INSTANCE` triggers the JVM to load and initialise `InstanceHolder` for the first time (if not already done), which runs the static field initialiser, constructing the single `CloningService` instance; subsequent calls return the same reference instantly.
- `}` — closes the `getInstance()` method body.
- *(blank line)* — whitespace.
- `public EntitySchema clone(EntitySchema source) {` — the **service method** that performs the clone; `public` so external callers can use it; accepts the prototype `source` to be cloned; returns a new `EntitySchema`; named `clone` (rather than `cloneSchema`) to present a domain-agnostic API — the service's vocabulary is "clone this thing", not "clone this schema specifically".
- `return source.cloneSchema();` — delegates the actual copying entirely to the prototype object itself; this is intentional — `EntitySchema` is the only class that knows how to copy its own internals correctly (specifically, which fields need deep copies); the service adds value by acting as a stable, injectable seam between callers and the prototype's copy method, making it easy to add cross-cutting concerns (logging, metrics, validation) later without touching callers.
- `}` — closes the `clone()` method body.
- `}` — closes the `CloningService` class body.

---

### `PrototypeDesignPattern.java`

```java
package com.realusecase.patterns;

import java.util.ArrayList;
import java.util.Arrays;
import com.realusecase.patterns.prototype.CloningService;
import com.realusecase.patterns.prototype.EntitySchema;

public class PrototypeDesignPattern {

	public static void main(String[] args) {
		EntitySchema original = new EntitySchema("schema-1",
				new ArrayList<>(Arrays.asList("name", "email")));
		EntitySchema copy = CloningService.getInstance().clone(original);
		copy.getAttributes().add("phone");
		System.out.println("original attrs: " + original.getAttributes());
		System.out.println("copy attrs: " + copy.getAttributes());
		System.out.println("different instances: " + (original != copy));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — places the entry-point class in the parent package `com.realusecase.patterns`, one level above the `prototype` sub-package; this reflects the convention that the demo/runner lives at the pattern level while the implementation classes live in a named sub-package.
- *(blank line)* — visual separator.
- `import java.util.ArrayList;` — brings `ArrayList` into scope; needed on line 12 to wrap the `Arrays.asList(...)` result in a mutable `ArrayList` before passing it to the constructor.
- `import java.util.Arrays;` — brings `Arrays` into scope; needed on line 12 to use `Arrays.asList(...)` as a convenient way to create a list from a varargs literal.
- `import com.realusecase.patterns.prototype.CloningService;` — brings `CloningService` into scope from the sub-package; without this import the compiler cannot resolve the simple name `CloningService`.
- `import com.realusecase.patterns.prototype.EntitySchema;` — brings `EntitySchema` into scope from the sub-package; required to declare variables of that type.
- *(blank line)* — separator.
- `public class PrototypeDesignPattern {` — begins the public class declaration; class name matches the file name (Java requirement); `public` allows the JVM launcher to find it; opening brace starts the class body.
- *(blank line)* — whitespace.
- `public static void main(String[] args) {` — the standard Java entry-point method; `public` so the JVM can call it; `static` because it is called before any instance is created; `void` because it returns nothing to the JVM; `String[] args` receives command-line arguments (unused here); opening brace starts the method body.
- `EntitySchema original = new EntitySchema("schema-1",` — begins constructing the prototype object, declaring it as type `EntitySchema` and assigning it to the local variable `original`; `"schema-1"` is the schema identifier passed as the first constructor argument; the line is split here purely for readability — the statement continues on the next line.
- `new ArrayList<>(Arrays.asList("name", "email")));` — the second constructor argument; `Arrays.asList("name", "email")` creates a fixed-size backed list; wrapping it in `new ArrayList<>(...)` converts it to a mutable, resizable `ArrayList` — this is necessary because the Prototype pattern will later mutate the clone's copy; passing a fixed-size list would cause `UnsupportedOperationException` on `.add()`; the double closing parenthesis `)` closes `new ArrayList<>(...)` and then closes `new EntitySchema(...)`.
- `EntitySchema copy = CloningService.getInstance().clone(original);` — three calls chained: `CloningService.getInstance()` returns the singleton service instance; `.clone(original)` calls the service's clone method with the prototype, which internally calls `original.cloneSchema()`, producing and returning a new `EntitySchema` with an independent copy of the attributes list; the result is assigned to `copy`; this single line demonstrates the full Prototype pattern in action.
- `copy.getAttributes().add("phone");` — retrieves the clone's mutable attribute list via `getAttributes()` and appends `"phone"` to it; because `cloneSchema()` created a brand-new `ArrayList`, this mutation affects only `copy`'s list, not `original`'s list — this is the key correctness claim the `println` statements will verify.
- `System.out.println("original attrs: " + original.getAttributes());` — calls `original.getAttributes()` (which returns the original `["name", "email"]` list) and concatenates it with the label string; `List.toString()` formats it as `[name, email]`; prints the result to standard output to confirm the original was not modified.
- `System.out.println("copy attrs: " + copy.getAttributes());` — same pattern for the clone; `copy.getAttributes()` returns `["name", "email", "phone"]`; the string concatenation calls `List.toString()`, producing `[name, email, phone]`; this confirms the clone holds the mutation.
- `System.out.println("different instances: " + (original != copy));` — `original != copy` is a **reference equality** check; because `cloneSchema()` called `new EntitySchema(...)`, `copy` is a distinct object on the heap, so `original != copy` evaluates to `true`; the surrounding parentheses ensure the `!=` comparison is evaluated before string concatenation (otherwise the `+` operator would coerce `copy` to a string first); prints `different instances: true` to confirm that cloning created a new object, not an alias.
- `}` — closes the `main()` method body.
- `}` — closes the `PrototypeDesignPattern` class body.

---

## Why these design decisions

**Why the Prototype pattern here?**
An `EntitySchema` in a real data platform is expensive to build from scratch — it may require schema registry lookups, type inference passes, or cross-table relationship wiring. The Prototype pattern avoids repeating that cost by copying an already-validated, already-initialised prototype. It also removes the need for the caller to know which concrete schema class is being copied, keeping the caller decoupled from construction details.

**Why `cloneSchema()` instead of `Object.clone()`?**
Java's `Object.clone()` requires the class to implement the marker interface `Cloneable` and the method to be declared `protected`, then overridden as `public`. It also throws the checked `CloneNotSupportedException`. Using a named `cloneSchema()` method avoids all of this ceremony, produces a more readable API, and allows the method to perform a documented, intentional deep copy without the surprising shallow-copy default of `Object.clone()`.

**Why `new ArrayList<>(attributes)` in `cloneSchema()` rather than assigning `attributes` directly?**
`List<String>` is mutable. If the clone held a reference to the same `ArrayList` as the original, any mutation to either would affect both — completely defeating the purpose of cloning. The copy-constructor `new ArrayList<>(attributes)` creates an independent list with the same elements. `String` elements themselves are immutable, so no further depth of copy is needed.

**Why is `CloningService` a Singleton using the IODH idiom?**
The service holds no mutable state — it is a pure delegation wrapper. There is never a reason for more than one instance. The Initialization-on-Demand Holder idiom provides lazy initialisation (the instance is created only when first needed) and is thread-safe by the JVM class-loading guarantee, without using `synchronized` or `volatile`.

**Why does `CloningService.clone()` exist at all, rather than callers calling `entitySchema.cloneSchema()` directly?**
The service acts as a stable **seam**: if you later need to add logging (`log.info("Cloning schema {}", source.getSchemaId())`), metrics, or access control around every clone operation, you add it in one place — inside `CloningService.clone()` — without touching any caller. It also allows the service to be injected (or mocked in tests) behind an interface in a dependency-injection context.

**Trade-offs:**

| Benefit | Cost |
|---|---|
| Avoids expensive re-construction | Each prototype must implement its own copy logic correctly |
| Clone is independent; original is safe | Deep copy can be non-trivial for deeply nested object graphs |
| Caller is decoupled from `new` | Adds a layer of indirection (CloningService) that may feel over-engineered for simple objects |
| Thread-safe singleton with zero synchronisation overhead | Slightly unusual IODH idiom — less familiar to junior developers than `synchronized getInstance()` |

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. The JVM locates `PrototypeDesignPattern.main()` and begins execution.
2. `new EntitySchema("schema-1", new ArrayList<>(Arrays.asList("name", "email")))` is evaluated:
   - `Arrays.asList("name", "email")` creates a fixed-size list `[name, email]`.
   - `new ArrayList<>([name, email])` wraps it in a mutable `ArrayList`.
   - The `EntitySchema` constructor sets `this.schemaId = "schema-1"` and `this.attributes = <the ArrayList>`.
   - The result is assigned to `original`.
3. `CloningService.getInstance()` is called:
   - The JVM loads and initialises `InstanceHolder` for the first time.
   - `new CloningService()` is executed, constructing the singleton.
   - `InstanceHolder.INSTANCE` is returned.
4. `.clone(original)` is called on the service:
   - Execution enters `CloningService.clone(source)` with `source == original`.
   - `source.cloneSchema()` is called.
   - Inside `cloneSchema()`: `new ArrayList<>(attributes)` creates a brand-new `ArrayList` containing `["name", "email"]` — a completely separate object from `original.attributes`.
   - `new EntitySchema("schema-1", <new ArrayList>)` creates the clone object and returns it.
   - The clone is assigned to `copy`.
5. `copy.getAttributes().add("phone")`:
   - `copy.getAttributes()` returns `copy`'s independent list, currently `["name", "email"]`.
   - `.add("phone")` appends to it; `copy.attributes` is now `["name", "email", "phone"]`.
   - `original.attributes` remains `["name", "email"]` — it was never touched.
6. `System.out.println("original attrs: " + original.getAttributes())`:
   - `original.getAttributes()` returns `["name", "email"]`.
   - `ArrayList.toString()` produces `[name, email]`.
   - Prints: `original attrs: [name, email]`
7. `System.out.println("copy attrs: " + copy.getAttributes())`:
   - `copy.getAttributes()` returns `["name", "email", "phone"]`.
   - `ArrayList.toString()` produces `[name, email, phone]`.
   - Prints: `copy attrs: [name, email, phone]`
8. `System.out.println("different instances: " + (original != copy))`:
   - `original` and `copy` point to two different heap objects.
   - `original != copy` evaluates to `true`.
   - Prints: `different instances: true`
9. `main()` returns; the JVM exits.

---

## Expected output

```
original attrs: [name, email]
copy attrs: [name, email, phone]
different instances: true
```

---

## How to run

```bash
# From the project root (online build)
mvn clean package

# Offline build (if Maven dependencies are vendored locally)
mvn -o clean package

# Run the entry-point class
java -cp target/classes com.realusecase.patterns.PrototypeDesignPattern
```

---

## Other real-world problems this pattern can solve

- **Report template engine** — a master report definition (column layout, formatting rules, data-source bindings) is cloned for each scheduled job; each job tweaks only its date range, leaving the master untouched.
- **Game / simulation entities** — a fully-initialised "soldier" or "vehicle" prototype is cloned to spawn new units cheaply, rather than re-loading assets, re-computing stats, and re-binding AI controllers for every unit.
- **CI/CD pipeline definitions** — a base pipeline (lint → test → build → deploy) is cloned per microservice; each clone adds or removes one or two stages without modifying the base definition.
- **Document generation** — a standard contract template object (with pre-parsed clause objects) is cloned for each new contract; variable fields (counterparty name, amount, date) are filled in on the clone.
- **Thread-local request context** — a pre-built, default `RequestContext` prototype (with timeout, retry policy, default headers already set) is cloned per incoming request; the clone is then enriched with request-specific auth tokens and correlation IDs.
- **Configuration snapshots** — a live `AppConfig` object is cloned before a hot-reload; if the reload fails validation, the system reverts to the pre-clone snapshot without having touched the original.
- **Test fixture factories** — a `User` prototype with all optional fields populated to known defaults is cloned at the start of each test; individual tests mutate only the field they care about, keeping test setup minimal and readable.
