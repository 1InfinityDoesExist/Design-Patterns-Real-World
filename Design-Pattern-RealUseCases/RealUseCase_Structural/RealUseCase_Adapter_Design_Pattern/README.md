# Adapter Design Pattern (Structural)

A structural design pattern that translates an incompatible interface into one the client expects, enabling collaboration between classes that could not work together otherwise.

---

## Intent

The client owns an abstraction (`IDbSubstrateTarget`) that expresses *what* it needs in declarative terms. A third-party or legacy component (`IDbSubstrateAdaptee`) delivers the same capability in a completely different, engine-native vocabulary. The Adapter sits between them — it implements the interface the client speaks while internally delegating to the interface the third-party component speaks, so neither side needs to change.

---

## How it mirrors production code

In a data-platform query engine, the planning layer must produce an execution plan for creating a data model in any underlying database (MongoDB, Cassandra, Postgres, …). Each database engine exposes its own native DDL commands (`db.createCollection(...)`, `CREATE TABLE`, `CREATE COLUMNFAMILY`, …). Rather than polluting the planner with engine-specific logic, each engine gets an **adaptee** that knows its own commands. A single **adapter** class converts whatever the adaptee produces into the uniform `plan(...)` string the planner records and audits. Adding a new engine means writing one new adaptee — the planner and the adapter contract never change.

---

## How the pattern works

| Role | Who plays it | What it does |
|---|---|---|
| Target | `IDbSubstrateTarget` | The interface the client codes against |
| Adapter | `DeclarativeDbSubstrateAdapter` | Implements Target; internally calls the Adaptee |
| Adaptee interface | `IDbSubstrateAdaptee` | The incompatible interface the legacy/3rd-party component exposes |
| Concrete Adaptee | `MongoSubstrateAdaptee` | Actual MongoDB-specific implementation |
| Value object | `EngineStatement` | Carries a native engine command across the Adaptee boundary |
| Client | `AdapterDesignPattern` (main) | Uses only Target; never touches Adaptee directly |

---

## UML class diagram (ASCII)

```
 Client
 AdapterDesignPattern
        |
        | uses
        v
<<interface>>
IDbSubstrateTarget
+plan(modelId:String): String
        ^
        | implements
        |
DeclarativeDbSubstrateAdapter          <<interface>>
-adaptee: IDbSubstrateAdaptee  ------> IDbSubstrateAdaptee
+DeclarativeDbSubstrateAdapter(        +substrate(): String
     adaptee: IDbSubstrateAdaptee)     +nativeStatements(name:String):
+plan(modelId:String): String               List<EngineStatement>
                                               ^
                                               | implements
                                               |
                                       MongoSubstrateAdaptee
                                       +substrate(): String
                                       +nativeStatements(name:String):
                                            List<EngineStatement>

                                       EngineStatement
                                       -objectName: String
                                       -command: String
                                       +getObjectName(): String
                                       +getCommand(): String
```

---

## The players

- **`IDbSubstrateTarget`** — Target interface; declares the single method `plan(String modelId)` that the client depends on.
- **`IDbSubstrateAdaptee`** — Adaptee interface; declares the engine-native API (`substrate()` + `nativeStatements()`). The client never sees this.
- **`EngineStatement`** — Immutable value object that carries one engine-specific DDL command across the Adaptee boundary. It is the "native vocabulary unit."
- **`MongoSubstrateAdaptee`** — Concrete adaptee for MongoDB; knows how to produce MongoDB DDL commands and identify itself as `"MONGODB"`.
- **`DeclarativeDbSubstrateAdapter`** — The adapter; bridges Target and Adaptee by translating `nativeStatements()` output into a `plan(...)` string.
- **`AdapterDesignPattern`** — Entry point / client; wires the pieces together and calls only the Target interface.

---

## Code walkthrough — every line explained

---

### `EngineStatement.java`

```java
package com.realusecase.patterns.adapter.adaptee;

public class EngineStatement {

    private final String objectName;
    private final String command;

    public EngineStatement(String objectName, String command) {
        this.objectName = objectName;
        this.command = command;
    }

    public String getObjectName() {
        return objectName;
    }

    public String getCommand() {
        return command;
    }
}
```

Line by line:

- `package com.realusecase.patterns.adapter.adaptee;` — Declares this class belongs to the `adaptee` sub-package, keeping adaptee-side classes isolated from the target and adapter sides. This enforces package-level visibility boundaries.
- *(blank line)* — Visual separator between the package declaration and the class body; standard Java style.
- `public class EngineStatement {` — Opens the class. It is `public` so both the adaptee and the adapter can use it. It is a plain class (not an interface) because it carries data, not a contract.
- *(blank line)* — Separates the class opening brace from the field declarations.
- `private final String objectName;` — Declares an immutable field that stores the name of the database object the statement targets (e.g., a collection name). `private` prevents external mutation; `final` makes the object effectively immutable after construction, which is safe to pass across API boundaries.
- `private final String command;` — Declares an immutable field that stores the actual engine-specific DDL command string (e.g., `db.createCollection("customers")`). Same immutability rationale as `objectName`.
- *(blank line)* — Separates field declarations from the constructor.
- `public EngineStatement(String objectName, String command) {` — Opens the only constructor. It is `public` so both `MongoSubstrateAdaptee` and any future adaptee can instantiate it. Accepting both fields up front enforces that no `EngineStatement` can exist in a partially-initialised state.
- `this.objectName = objectName;` — Assigns the constructor parameter `objectName` to the same-named field. `this.` disambiguates the field from the parameter. This is the only place `objectName` is ever written.
- `this.command = command;` — Assigns the constructor parameter `command` to the field. Same disambiguation and write-once rationale.
- `}` — Closes the constructor body.
- *(blank line)* — Separates the constructor from the accessor methods.
- `public String getObjectName() {` — Opens a read-only accessor for `objectName`. It is `public` because callers outside this package (specifically the adapter) may need to identify which object a statement targets. No setter exists by design — immutability is deliberate.
- `return objectName;` — Returns the stored object name. There is no defensive copy because `String` is itself immutable in Java.
- `}` — Closes the `getObjectName` method body.
- *(blank line)* — Separates the two accessors.
- `public String getCommand() {` — Opens a read-only accessor for `command`. The adapter calls this to extract the engine-specific DDL string so it can embed it in the declarative plan.
- `return command;` — Returns the stored command string. Again, no defensive copy is needed because `String` is immutable.
- `}` — Closes the `getCommand` method body.
- `}` — Closes the `EngineStatement` class body.

---

### `IDbSubstrateAdaptee.java`

```java
package com.realusecase.patterns.adapter.adaptee;

import java.util.List;

public interface IDbSubstrateAdaptee {

    String substrate();

    List<EngineStatement> nativeStatements(String name);
}
```

Line by line:

- `package com.realusecase.patterns.adapter.adaptee;` — Declares this interface lives in the `adaptee` sub-package. Placing the adaptee-side contract here means the target side (`IDbSubstrateTarget`) and the adapter can choose their dependencies precisely.
- *(blank line)* — Separator after package declaration.
- `import java.util.List;` — Brings `java.util.List` into scope so the method signature can use `List<EngineStatement>` without the full qualified name. This is required because `List` is not in `java.lang`.
- *(blank line)* — Separator after the import block.
- `public interface IDbSubstrateAdaptee {` — Declares this as an interface (not a class) because it defines the contract that *any* database engine must satisfy. `public` means it is visible to the adapter package. Coding to an interface here means the adapter never needs to change when a new engine is added.
- *(blank line)* — Separates the interface opening from the method signatures.
- `String substrate();` — Declares an abstract method that returns a human-readable identifier for the database engine (e.g., `"MONGODB"`). The adapter uses this to prefix each command in the plan string, making the plan self-describing and engine-attributed.
- *(blank line)* — Separates the two method declarations for readability.
- `List<EngineStatement> nativeStatements(String name);` — Declares an abstract method that, given the name of a data model, returns the ordered list of engine-native DDL statements needed to materialise it. Returning a `List` preserves ordering (DDL often has sequencing constraints). The return type is the adaptee-side `EngineStatement`, not a plain `String`, because the adapter may need to inspect individual fields (e.g., `getCommand()`) rather than a pre-formatted blob.
- `}` — Closes the `IDbSubstrateAdaptee` interface body.

---

### `MongoSubstrateAdaptee.java`

```java
package com.realusecase.patterns.adapter.adaptee;

import java.util.Arrays;
import java.util.List;

public class MongoSubstrateAdaptee implements IDbSubstrateAdaptee {

    @Override
    public String substrate() {
        return "MONGODB";
    }

    @Override
    public List<EngineStatement> nativeStatements(String name) {
        return Arrays.asList(new EngineStatement(name, "db.createCollection(\"" + name + "\")"));
    }
}
```

Line by line:

- `package com.realusecase.patterns.adapter.adaptee;` — Places this class in the `adaptee` sub-package alongside the interface it implements, keeping all MongoDB-specific code in one package.
- *(blank line)* — Separator after the package declaration.
- `import java.util.Arrays;` — Brings `java.util.Arrays` into scope so `Arrays.asList(...)` can be used as a concise way to construct a fixed-size `List` from one or more elements without explicit `new ArrayList`.
- `import java.util.List;` — Brings `java.util.List` into scope to satisfy the return-type declaration in the overridden method.
- *(blank line)* — Separator after the import block.
- `public class MongoSubstrateAdaptee implements IDbSubstrateAdaptee {` — Opens the class and declares it fulfils the `IDbSubstrateAdaptee` contract. `implements IDbSubstrateAdaptee` is the compiler-enforced promise that both `substrate()` and `nativeStatements()` must be provided. `public` lets the client package (`com.realusecase.patterns`) instantiate it in `main()`.
- *(blank line)* — Separates the class signature from the first method.
- `@Override` — Annotation telling the compiler that the following method is intended to override a method from the interface. The compiler will produce an error if no such method exists in the interface, guarding against typos or stale overrides.
- `public String substrate() {` — Opens the implementation of `substrate()`. `public` is required because it overrides a `public` interface method; narrowing visibility is forbidden in Java.
- `return "MONGODB";` — Returns the constant string `"MONGODB"` identifying this adaptee as a MongoDB engine. The adapter will prefix every command with this string in the plan output, making plans readable across heterogeneous engines.
- `}` — Closes the `substrate()` method body.
- *(blank line)* — Separates the two overridden methods.
- `@Override` — Same role as before: guards that `nativeStatements` exactly matches the interface signature.
- `public List<EngineStatement> nativeStatements(String name) {` — Opens the implementation of `nativeStatements()`. The parameter `name` is the data-model identifier passed in from the adapter (which got it from the client).
- `return Arrays.asList(new EngineStatement(name, "db.createCollection(\"" + name + "\")"));` — This single statement does several things:
  - `new EngineStatement(name, ...)` — constructs an `EngineStatement` whose `objectName` is `name` (e.g., `"customers"`) and whose `command` is the MongoDB shell expression for creating a collection.
  - `"db.createCollection(\"" + name + "\")"` — builds the MongoDB-specific DDL string. The escaped `\"` characters embed literal double-quote characters into the string so the output looks like `db.createCollection("customers")`, which is syntactically valid in the MongoDB shell. `name` is interpolated at runtime so the same adaptee works for any collection name.
  - `Arrays.asList(...)` — wraps the single `EngineStatement` in a `List`. The method contract returns `List<EngineStatement>` to support engines that might require multiple statements per model; MongoDB's case here happens to need only one.
- `}` — Closes the `nativeStatements()` method body.
- `}` — Closes the `MongoSubstrateAdaptee` class body.

---

### `IDbSubstrateTarget.java`

```java
package com.realusecase.patterns.adapter;

public interface IDbSubstrateTarget {

    String plan(String modelId);
}
```

Line by line:

- `package com.realusecase.patterns.adapter;` — Places this interface in the `adapter` package, one level above the `adaptee` sub-package. This expresses the layering: the target and the adapter live at the same level; the adaptee is a detail beneath them.
- *(blank line)* — Separator after the package declaration.
- `public interface IDbSubstrateTarget {` — Declares the contract the client depends on. Using an `interface` rather than an abstract class keeps the target purely declarative (no implementation state bleeds in), and allows the adapter to also inherit from some other class if needed.
- *(blank line)* — Separates the interface header from its method signature.
- `String plan(String modelId);` — The single abstract method the client calls. `modelId` identifies the logical data model to plan (e.g., a table or collection name). The return type is `String` because the plan output is a human-readable or log-recordable execution description. Keeping this interface minimal (one method) honours the Interface Segregation Principle and makes adapters cheap to implement.
- `}` — Closes the `IDbSubstrateTarget` interface body.

---

### `DeclarativeDbSubstrateAdapter.java`

```java
package com.realusecase.patterns.adapter;

import java.util.ArrayList;
import java.util.List;
import com.realusecase.patterns.adapter.adaptee.EngineStatement;
import com.realusecase.patterns.adapter.adaptee.IDbSubstrateAdaptee;

public class DeclarativeDbSubstrateAdapter implements IDbSubstrateTarget {

    private final IDbSubstrateAdaptee adaptee;

    public DeclarativeDbSubstrateAdapter(IDbSubstrateAdaptee adaptee) {
        this.adaptee = adaptee;
    }

    @Override
    public String plan(String modelId) {
        List<String> artifacts = new ArrayList<>();
        for (EngineStatement statement : adaptee.nativeStatements(modelId)) {
            artifacts.add(adaptee.substrate() + ":" + statement.getCommand());
        }
        return "plan(" + artifacts + ")";
    }
}
```

Line by line:

- `package com.realusecase.patterns.adapter;` — Places the adapter in the `adapter` package alongside `IDbSubstrateTarget`. The adapter bridges the `adapter` package (target side) and the `adaptee` sub-package (adaptee side).
- *(blank line)* — Separator after the package declaration.
- `import java.util.ArrayList;` — Brings `ArrayList` into scope. The adapter will accumulate translated command strings into an `ArrayList` before formatting the final plan string.
- `import java.util.List;` — Brings `List` into scope for the local variable declaration inside `plan()`.
- `import com.realusecase.patterns.adapter.adaptee.EngineStatement;` — Brings `EngineStatement` from the `adaptee` sub-package into scope. The adapter must iterate over `EngineStatement` objects returned by the adaptee and call `getCommand()` on each. This cross-package import is the only point where the adapter is coupled to the adaptee's value object.
- `import com.realusecase.patterns.adapter.adaptee.IDbSubstrateAdaptee;` — Brings the adaptee interface into scope. The adapter holds a reference to this interface, not to any concrete implementation, which preserves the Open/Closed Principle — the same adapter works for any future engine without modification.
- *(blank line)* — Separator after the import block.
- `public class DeclarativeDbSubstrateAdapter implements IDbSubstrateTarget {` — Declares this class as the Adapter. `implements IDbSubstrateTarget` is the structural promise to the client: this class can be used wherever `IDbSubstrateTarget` is expected. `public` lets the client in `com.realusecase.patterns` instantiate it.
- *(blank line)* — Separates the class header from the field.
- `private final IDbSubstrateAdaptee adaptee;` — Declares an immutable reference to the adaptee. `private` means no caller can bypass the adapter and reach the adaptee directly. `final` prevents the field from being accidentally reassigned after construction. Typing it as `IDbSubstrateAdaptee` (interface) rather than `MongoSubstrateAdaptee` (concrete) is the Object Adapter's key design choice: the adapter is reusable for any engine without subclassing.
- *(blank line)* — Separates the field from the constructor.
- `public DeclarativeDbSubstrateAdapter(IDbSubstrateAdaptee adaptee) {` — Opens the constructor that receives the adaptee via dependency injection. Injection (rather than `new` inside the constructor) means the caller controls which concrete engine is used; this enables unit-testing the adapter with a mock adaptee.
- `this.adaptee = adaptee;` — Assigns the injected adaptee to the field. `this.` disambiguates the field from the parameter. This is the only write to the field.
- `}` — Closes the constructor body.
- *(blank line)* — Separates the constructor from the overridden method.
- `@Override` — Signals to the compiler that the following method implements `plan(String)` from `IDbSubstrateTarget`. Guards against signature drift.
- `public String plan(String modelId) {` — Opens the one method of the Target interface. This is where the translation happens. `modelId` is the name of the data model the client wants a plan for.
- `List<String> artifacts = new ArrayList<>();` — Creates a mutable list to collect the translated (engine-prefixed) command strings. One entry will be added per `EngineStatement` returned by the adaptee, making the code naturally handle engines that emit multiple DDL statements per model. Starting with an empty `ArrayList` (rather than a fixed-size list) handles the variable-length case safely.
- `for (EngineStatement statement : adaptee.nativeStatements(modelId)) {` — Calls `adaptee.nativeStatements(modelId)` to retrieve the ordered list of engine-native statements for the requested model. The enhanced `for` loop iterates over each returned `EngineStatement` in order. This is where the "translation" occurs: the adapter drives the adaptee with the client's model ID.
- `artifacts.add(adaptee.substrate() + ":" + statement.getCommand());` — For each engine statement, constructs a prefixed command string and appends it to `artifacts`. Breaking this down:
  - `adaptee.substrate()` — calls back into the adaptee to get the engine name (e.g., `"MONGODB"`).
  - `":"` — a literal colon delimiter that visually separates the engine name from the command, creating a readable `"ENGINE:command"` notation in the plan.
  - `statement.getCommand()` — retrieves the engine-specific DDL command from the value object (e.g., `db.createCollection("customers")`).
  - The concatenation assembles `"MONGODB:db.createCollection(\"customers\")"` and adds it to the list.
- `}` — Closes the enhanced-for loop body.
- `return "plan(" + artifacts + ")";` — Returns the final plan string. Java's `List.toString()` is invoked implicitly when `artifacts` is concatenated with a `String`; it produces `[element1, element2, ...]`. Wrapping the list representation in `plan(...)` is the declarative label the planning layer uses to identify this string as an execution plan. For the one-element MongoDB case the result is `plan([MONGODB:db.createCollection("customers")])`.
- `}` — Closes the `plan` method body.
- `}` — Closes the `DeclarativeDbSubstrateAdapter` class body.

---

### `AdapterDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.adapter.DeclarativeDbSubstrateAdapter;
import com.realusecase.patterns.adapter.IDbSubstrateTarget;
import com.realusecase.patterns.adapter.adaptee.MongoSubstrateAdaptee;

public class AdapterDesignPattern {

    public static void main(String[] args) {
        IDbSubstrateTarget target = new DeclarativeDbSubstrateAdapter(new MongoSubstrateAdaptee());
        System.out.println(target.plan("customers"));
    }
}
```

Line by line:

- `package com.realusecase.patterns;` — Declares this class in the root `patterns` package. As the entry point, it sits above both the `adapter` and `adaptee` packages, reflecting its role as the top-level client.
- *(blank line)* — Separator after the package declaration.
- `import com.realusecase.patterns.adapter.DeclarativeDbSubstrateAdapter;` — Brings the Adapter class into scope so it can be instantiated. This is the one place in the whole codebase where the concrete adapter class is named explicitly; everywhere else the variable type is the interface.
- `import com.realusecase.patterns.adapter.IDbSubstrateTarget;` — Brings the Target interface into scope so the local variable can be declared with the interface type. This is intentional: the client binds its variable to the interface, not the implementation.
- `import com.realusecase.patterns.adapter.adaptee.MongoSubstrateAdaptee;` — Brings the concrete adaptee into scope so it can be instantiated and injected. In production this would typically be injected by a factory or DI container; here it is done inline for clarity.
- *(blank line)* — Separator after the import block.
- `public class AdapterDesignPattern {` — Opens the driver class. `public` is required so the JVM can load it. There are no fields; the class exists only to contain `main()`.
- *(blank line)* — Separates the class header from the method.
- `public static void main(String[] args) {` — Standard Java entry point. `public` and `static` are required by the JVM launcher. `void` because the JVM ignores any return value from `main`. `String[] args` receives command-line arguments, which this demo does not use.
- `IDbSubstrateTarget target = new DeclarativeDbSubstrateAdapter(new MongoSubstrateAdaptee());` — This single statement wires the entire pattern together:
  - `new MongoSubstrateAdaptee()` — creates the concrete adaptee (MongoDB engine) using its default no-argument constructor.
  - `new DeclarativeDbSubstrateAdapter(...)` — creates the adapter, injecting the just-constructed adaptee into it. From this point the adaptee is wrapped inside the adapter and inaccessible externally.
  - `IDbSubstrateTarget target = ...` — assigns the adapter to a variable typed as the Target interface. The rest of `main()` interacts only through `IDbSubstrateTarget`, demonstrating that the client is completely decoupled from both the adapter implementation and the adaptee.
- `System.out.println(target.plan("customers"));` — Calls `plan("customers")` on the target interface reference. The JVM dispatches polymorphically to `DeclarativeDbSubstrateAdapter.plan("customers")`. The returned `String` is passed directly to `System.out.println`, which prints it followed by a newline.
- `}` — Closes the `main` method body.
- `}` — Closes the `AdapterDesignPattern` class body.

---

## Why these design decisions

**Why the Adapter pattern at all?**
The planning layer must be engine-agnostic. If the planner called MongoDB's API directly, every new engine (Cassandra, Postgres, DynamoDB) would require a branch inside the planner. Instead, each engine gets its own thin adaptee, and the adapter translates uniformly. The planner never changes.

**Why `IDbSubstrateAdaptee` is an interface, not an abstract class**
Different database engines share no implementation — there is no meaningful common logic to extract into a base class. An interface enforces the contract without dictating implementation ancestry, leaving engine classes free to extend whatever they need to.

**Why `EngineStatement` is an immutable value object**
The adaptee produces statements; the adapter consumes them. Passing mutable objects across this boundary would risk subtle bugs if the adapter or any intermediate code mutated state mid-iteration. Immutability makes the handoff safe.

**Why the adapter uses composition (Object Adapter), not inheritance (Class Adapter)**
Composition (`private final IDbSubstrateAdaptee adaptee`) means one adapter instance can work with any adaptee implementation at runtime. A class adapter (that `extends MongoSubstrateAdaptee`) would be permanently bound to MongoDB and could not be tested in isolation. Composition is the Java-idiomatic form.

**Why `IDbSubstrateTarget` has only one method**
Minimal interfaces have minimal coupling. Any class (mock, proxy, caching wrapper) that wants to satisfy the client's expectation only needs to implement a single method, lowering the barrier for future implementations.

**Trade-offs**

| Gain | Cost |
|---|---|
| Client and adaptee are fully decoupled | One extra class (the adapter) per adaptee |
| Adding a new engine requires zero changes to existing code | The adapter must import `EngineStatement`, creating a compile-time dependency on the adaptee package |
| The adapter is unit-testable with a mock adaptee | The two-interface design may feel like over-engineering for a trivial demo |

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. JVM calls `AdapterDesignPattern.main(new String[0])`.
2. `new MongoSubstrateAdaptee()` executes. The JVM allocates an instance; the default constructor runs with no side effects. Call this object **M**.
3. `new DeclarativeDbSubstrateAdapter(M)` executes. The constructor assigns `this.adaptee = M`. Call this object **A**.
4. `target` (type `IDbSubstrateTarget`) is assigned reference **A**.
5. `target.plan("customers")` dispatches polymorphically to `DeclarativeDbSubstrateAdapter.plan("customers")`.
6. Inside `plan("customers")`:
   a. `artifacts = new ArrayList<>()` — empty list created.
   b. `adaptee.nativeStatements("customers")` dispatches to `MongoSubstrateAdaptee.nativeStatements("customers")`.
   c. Inside `nativeStatements("customers")`:
      - `new EngineStatement("customers", "db.createCollection(\"customers\")")` is constructed. The `objectName` field = `"customers"`, the `command` field = `db.createCollection("customers")`.
      - `Arrays.asList(...)` wraps this single statement in a fixed-size list and returns it.
   d. The enhanced-for loop runs once, with `statement` = the `EngineStatement` just created.
   e. `adaptee.substrate()` dispatches to `MongoSubstrateAdaptee.substrate()`, which returns `"MONGODB"`.
   f. `statement.getCommand()` returns `"db.createCollection(\"customers\")"` — that is, the string `db.createCollection("customers")`.
   g. Concatenation: `"MONGODB" + ":" + "db.createCollection(\"customers\")"` = `"MONGODB:db.createCollection(\"customers\")"`.
   h. `artifacts.add(...)` — `artifacts` now contains one element: `MONGODB:db.createCollection("customers")`.
   i. Loop ends (only one statement was in the list).
   j. `"plan(" + artifacts + ")"` — Java calls `artifacts.toString()`, which produces `[MONGODB:db.createCollection("customers")]`. Concatenation yields `"plan([MONGODB:db.createCollection(\"customers\")])"`
   k. This string is returned.
7. `System.out.println(...)` receives the string and writes it to standard output, followed by a newline.

---

## Expected output

```
plan([MONGODB:db.createCollection("customers")])
```

---

## How to run

```bash
# From the module root
mvn -o clean package

java -cp target/classes com.realusecase.patterns.AdapterDesignPattern
```

If the parent reactor is required for the offline build, run from the parent directory first to populate the local repository, then re-run from the module root with `-o`.

---

## Other real-world problems this pattern can solve

| Domain | Incompatible interface | Target interface | What the adapter does |
|---|---|---|---|
| **Payment gateways** | Each gateway SDK (Stripe, Razorpay, PayPal) has its own charge/refund API | `PaymentGateway.charge(amount, currency)` | Translates the unified call into each SDK's specific request format |
| **Logging frameworks** | SLF4J, Log4j, java.util.logging each have different APIs | `Logger.log(level, message)` | SLF4J's bridge jars are classic adapters |
| **Legacy ERP integration** | Old system exposes SOAP/XML endpoints | Modern REST JSON client interface | Adapter serialises/deserialises between formats |
| **Cloud storage providers** | S3, GCS, Azure Blob each have their own SDK | `ObjectStore.put(key, bytes)` | Each provider gets an adapter; the application uses only the common interface |
| **Database migration tools** | Each RDBMS has its own DDL dialect for `ALTER TABLE` | `SchemaMigration.addColumn(table, col, type)` | The adapter emits engine-specific SQL for the abstract migration command |
| **Notification channels** | Email (SMTP), SMS (Twilio), Push (FCM) all have incompatible send APIs | `Notifier.send(recipient, message)` | Each channel adapter translates to its own protocol |
| **Stream processing connectors** | Kafka, RabbitMQ, Kinesis each have their own consumer/producer API | `MessageBus.publish(topic, payload)` | The adapter wraps each client library behind the uniform interface |
