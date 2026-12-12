# Mediator Design Pattern (Behavioral)

A central dispatcher routes incoming operations to the correct handler so that callers and handlers never reference each other directly.

---

## Intent

The Mediator pattern introduces a single coordinator object that encapsulates *how* a set of objects interact, so that those objects do not need to hold direct references to one another. Instead of every sender knowing every receiver, each sender hands its message to the mediator and the mediator decides which receiver should act on it. This reduces a web of N×M direct couplings to N+M spoke-to-hub couplings, making the individual objects easier to develop, test, and replace independently.

Both sides of the collaboration here are abstracted behind interfaces: `IOperationHandler` is the colleague contract, and `IOperationMediator` is the mediator contract that `OperationDispatcher` implements. The client (`MediatorDesignPattern`) depends only on `IOperationMediator`, never on the concrete `OperationDispatcher` class.

---

## How it mirrors production code

In real microservice and platform engineering, an incoming event or command rarely carries enough context for a single service to decide by itself which subsystem should process it. A platform receives heterogeneous `Operation` objects — "create a CONTEXT", "update an ENTITY", "delete a COHORT" — each requiring a completely different code path. Hard-coding a `switch` or `if-else` chain in the receiver means every new artifact type forces changes to that central switch block.

The `OperationDispatcher` modelled here mirrors what production dispatch layers actually do: build a lookup table at startup from self-describing handlers, and route at runtime with zero conditionals in the dispatch method itself. This is a generic pattern, not tied to one specific framework — it shows up as Spring's `HandlerMapping` resolving `@RequestMapping`-annotated controller methods, as Kafka Streams branch processors routing records by key, as AWS Step Functions choice states routing on a payload field, and as hand-rolled command buses in CQRS systems. The plausible production analog for this exact shape is an **event/command dispatcher in a service layer**: an ingestion or API layer receives a typed operation (an artifact type plus an action), and a router — structured exactly like `OperationDispatcher` — looks up the one registered handler responsible for that combination and delegates to it, without the router or any handler needing to know about sibling handlers.

---

## How the pattern works

1. **Mediator interface** (`IOperationMediator`) — declares the single entry point (`dispatch`) that the client is allowed to depend on. This is what lets the client be written against an abstraction instead of a concrete dispatcher class.
2. **Concrete mediator** (`OperationDispatcher`) — implements `IOperationMediator`; owns a registry of handlers built at construction time and performs the actual lookup-and-delegate work.
3. **Colleague interface** (`IOperationHandler`) — declares what information a handler must advertise about itself (which artifact type and which operation it handles) and which method the mediator will call on it.
4. **Concrete colleagues** (`ContextCreateHandler`, `EntityUpdateHandler`) — implement the colleague interface, each covering exactly one `(artifactType, operation)` pair.
5. **Message / request object** (`Operation`) — carries the data that flows through the mediator to the chosen colleague.
6. **Client** (`MediatorDesignPattern`) — constructs the concrete mediator once (injecting the colleagues into it), stores the reference as `IOperationMediator`, and from then on only ever calls `dispatch`.

The key invariant: **the client knows nothing about concrete handlers after wiring and depends only on the `IOperationMediator` abstraction; the concrete handlers know nothing about the dispatcher's concrete type or about each other**.

---

## UML class diagram (ASCII)

```
         «interface»                               «interface»
      IOperationMediator                        IOperationHandler
 +--------------------------+              +-------------------------+
 | +dispatch(op)    : void  |              | artifactType(): String  |
 +-------------^--------------+            | operation()  : String   |
               | implements                | handle(op)   : void     |
               |                           +-------------^-------------+
    +----------+-----------------+                       | implements
    |       OperationDispatcher   |            +----------+------------+
    |     (Concrete Mediator)     |            |                       |
    +------------------------------+   ContextCreateHandler     EntityUpdateHandler
    | -handlers: Map<String,Handler>|  (CONTEXT / CREATE)       (ENTITY / UPDATE)
    | +dispatch(Operation) : void   |
    +---------------+----------------+
                     |  uses
            +--------+--------+
            |    Operation    |  <-- Message / Value Object
            |  artifactType   |
            |  operation      |
            +-----------------+

MediatorDesignPattern (main / Client)
  --> creates OperationDispatcher with both handlers
  --> stores it as IOperationMediator dispatcher
  --> calls dispatcher.dispatch(...)  x3
```

---

## The players

- **`Operation`** — immutable value object carrying the two fields that describe what needs to be done (`artifactType` + `operation`). It is the "message" passed through the mediator.
- **`IOperationHandler`** — the *colleague interface*. Every concrete handler implements this contract, advertising which `(artifactType, operation)` combination it owns and providing a `handle` method the mediator invokes.
- **`IOperationMediator`** — the *mediator interface*. Declares the single `dispatch` operation the client is allowed to call. This is the abstraction that lets the client stay decoupled from `OperationDispatcher`'s concrete type.
- **`OperationDispatcher`** — the *concrete mediator*. Implements `IOperationMediator`. Builds a `String -> IOperationHandler` map at construction time from the self-describing handlers; at dispatch time looks up the correct handler in O(1) and delegates.
- **`ContextCreateHandler`** — concrete colleague for `CONTEXT / CREATE` operations.
- **`EntityUpdateHandler`** — concrete colleague for `ENTITY / UPDATE` operations.
- **`MediatorDesignPattern`** — the *client* / entry point. Assembles the mediator with its colleagues and fires three dispatch calls to demonstrate routing, including one that has no registered handler.

---

## Code walkthrough — every line explained

---

### `Operation.java`

```java
package com.realusecase.patterns.mediator;

public class Operation {

	private final String artifactType;
	private final String operation;

	public Operation(String artifactType, String operation) {
		this.artifactType = artifactType;
		this.operation = operation;
	}

	public String getArtifactType() {
		return artifactType;
	}

	public String getOperation() {
		return operation;
	}
}
```

Line by line:

- `package com.realusecase.patterns.mediator;` — declares that this class belongs to the `com.realusecase.patterns.mediator` package, grouping all mediator-related types together and separating them from concrete implementations in the `concrete` sub-package.
- *(blank line)* — visual whitespace; no executable effect.
- `public class Operation {` — opens the public class `Operation`. It is `public` so that code in any package (including the `concrete` sub-package and the top-level main class) can create and pass `Operation` instances. The opening brace begins the class body.
- *(blank line)* — whitespace.
- `private final String artifactType;` — declares a private, immutable field holding the *type* of the artifact the operation targets (e.g., `"CONTEXT"`, `"ENTITY"`). `private` enforces encapsulation — nothing outside this class reads the raw field directly. `final` enforces that once set in the constructor the value never changes, making `Operation` a safe, immutable value object that can be passed freely without defensive copies.
- `private final String operation;` — declares a private, immutable field holding the *action* to be performed (e.g., `"CREATE"`, `"UPDATE"`, `"DELETE"`). Same reasoning as above — `final` + `private` guarantees immutability; the dispatcher can safely read this value at any point without synchronization concerns.
- *(blank line)* — whitespace.
- `public Operation(String artifactType, String operation) {` — opens the only constructor. It is `public` so clients in any package can instantiate `Operation`. The two parameters mirror the two fields, making instantiation self-documenting at the call site (`new Operation("CONTEXT", "CREATE")`). The opening brace begins the constructor body.
- `this.artifactType = artifactType;` — assigns the constructor parameter `artifactType` to the instance field `this.artifactType`. The `this.` prefix is required because the parameter name shadows the field name; without it the assignment would be a no-op. This is the only place the `final` field is ever written.
- `this.operation = operation;` — same pattern: assigns the constructor parameter `operation` to the field `this.operation`. After this line the object's state is completely and permanently set.
- `}` — closes the constructor body.
- *(blank line)* — whitespace.
- `public String getArtifactType() {` — opens the getter for `artifactType`. It is `public` so the dispatcher and any other caller can read the artifact type when building the routing key. The opening brace begins the method body.
- `return artifactType;` — returns the value of the `artifactType` field to the caller. This is the only way outside code reads this field, enforcing the encapsulation provided by `private`.
- `}` — closes the `getArtifactType` method body.
- *(blank line)* — whitespace.
- `public String getOperation() {` — opens the getter for `operation`. `public` read access without exposing the field directly. The opening brace begins the method body.
- `return operation;` — returns the value of the `operation` field to the caller.
- `}` — closes the `getOperation` method body.
- `}` — closes the `Operation` class body.

---

### `IOperationHandler.java`

```java
package com.realusecase.patterns.mediator;

public interface IOperationHandler {

	String artifactType();

	String operation();

	void handle(Operation operation);
}
```

Line by line:

- `package com.realusecase.patterns.mediator;` — places this interface in the same base package as `Operation`, `IOperationMediator`, and `OperationDispatcher`, signalling that these types form the mediator's public API that callers depend upon.
- *(blank line)* — whitespace.
- `public interface IOperationHandler {` — declares `IOperationHandler` as a public interface — the *colleague contract* in GoF terminology. Using an interface rather than an abstract class keeps implementation inheritance unconstrained; any class (Spring bean, plain POJO, mock) can implement it without consuming its one superclass slot. The opening brace begins the interface body.
- *(blank line)* — whitespace.
- `String artifactType();` — declares an abstract method that returns the artifact type this handler owns. Every implementing class must override this to advertise *what kind of artifact* it processes (e.g., `"CONTEXT"`). This self-description method is what allows the dispatcher to build a lookup table from handlers at construction time rather than hard-coding routing logic inside the dispatcher itself.
- *(blank line)* — whitespace.
- `String operation();` — declares an abstract method that returns the operation name this handler owns (e.g., `"CREATE"`). Together with `artifactType()`, these two methods form the *routing key*. Separating them into two methods rather than one combined string keeps each responsibility atomic and makes it possible to query them independently.
- *(blank line)* — whitespace.
- `void handle(Operation operation);` — declares the method the mediator calls once it has selected the right handler. The parameter is the original `Operation` message object. `void` is used because handlers perform side effects rather than returning a result to the dispatcher. The absence of a body (terminated by `;`) marks this as an abstract interface method declaration.
- `}` — closes the interface body.

---

### `IOperationMediator.java`

```java
package com.realusecase.patterns.mediator;

public interface IOperationMediator {

	void dispatch(Operation operation);
}
```

Line by line:

- `package com.realusecase.patterns.mediator;` — places the mediator contract in the same package as its concrete implementation and the colleague contract, keeping the whole mediator API in one place.
- *(blank line)* — whitespace.
- `public interface IOperationMediator {` — declares the *Mediator interface*. This is the abstraction the client is meant to depend on instead of `OperationDispatcher`. Without this interface, the client would have to name the concrete dispatcher class directly, which is exactly the coupling the Mediator pattern exists to avoid on the mediator side (the colleague side already had this via `IOperationHandler`). The opening brace begins the interface body.
- *(blank line)* — whitespace.
- `void dispatch(Operation operation);` — declares the single operation every mediator implementation must provide: accept an `Operation` message and route it. `void` because dispatching is a side-effectful action, not a value-producing one. Keeping the interface to exactly one method matches what the client actually needs — nothing about the internal routing table, the lookup key format, or the handler collection is part of this contract.
- `}` — closes the interface body.

---

### `OperationDispatcher.java`

```java
package com.realusecase.patterns.mediator;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class OperationDispatcher implements IOperationMediator {

	private final Map<String, IOperationHandler> handlers;

	public OperationDispatcher(List<? extends IOperationHandler> handlerList) {
		this.handlers = handlerList.stream().collect(Collectors
				.toMap(handler -> key(handler.artifactType(), handler.operation()), Function.identity(), (a, b) -> b));
	}

	private static String key(String artifactType, String operation) {
		return artifactType + "#" + operation;
	}

	@Override
	public void dispatch(Operation operation) {
		IOperationHandler handler = handlers.get(key(operation.getArtifactType(), operation.getOperation()));
		if (handler == null) {
			System.out.println("no handler for " + key(operation.getArtifactType(), operation.getOperation()));
			return;
		}
		handler.handle(operation);
	}
}
```

Line by line:

- `package com.realusecase.patterns.mediator;` — places `OperationDispatcher` in the mediator package alongside `Operation`, `IOperationHandler`, and `IOperationMediator`, making inter-type references within this package free of import statements.
- *(blank line)* — whitespace.
- `import java.util.List;` — brings `java.util.List` into scope so the constructor parameter type `List<? extends IOperationHandler>` can be written without a fully qualified name.
- `import java.util.Map;` — brings `java.util.Map` into scope for the `handlers` field declaration. The map is the central data structure of the mediator — it is how routing is performed in O(1) time without branching.
- `import java.util.function.Function;` — brings `java.util.function.Function` into scope for `Function.identity()`, which is used as the value-mapper inside the stream collector. `Function.identity()` returns the element itself unchanged.
- `import java.util.stream.Collectors;` — brings `java.util.stream.Collectors` into scope for `Collectors.toMap(...)`, which transforms the list of handlers into the routing map in a single terminal stream operation.
- *(blank line)* — whitespace.
- `public class OperationDispatcher implements IOperationMediator {` — opens the public class `OperationDispatcher`, the *concrete mediator*. `public` so the client (and any dependency-injection container) can instantiate it. `implements IOperationMediator` is what makes this class substitutable behind the mediator abstraction — the compiler now enforces that `OperationDispatcher` provides a `dispatch(Operation)` method matching the interface. The opening brace begins the class body.
- *(blank line)* — whitespace.
- `private final Map<String, IOperationHandler> handlers;` — declares the routing table as a `final` field. `private` prevents any external code from modifying or reading the map. `final` guarantees the map reference is set exactly once in the constructor and never replaced, making the dispatcher thread-safe for concurrent reads after construction. The value type is `IOperationHandler` (the interface, not a concrete class) — the mediator knows only the abstraction.
- *(blank line)* — whitespace.
- `public OperationDispatcher(List<? extends IOperationHandler> handlerList) {` — opens the constructor. The bounded wildcard `<? extends IOperationHandler>` accepts any list whose elements implement `IOperationHandler`, including typed sublists produced by Spring. The opening brace begins the constructor body.
- `this.handlers = handlerList.stream().collect(Collectors` — begins the stream pipeline that builds the routing map. `handlerList.stream()` converts the list into a sequential stream. `.collect(Collectors` starts the terminal collection step; the statement continues on the next line for readability.
- `.toMap(handler -> key(handler.artifactType(), handler.operation()), Function.identity(), (a, b) -> b));` — completes the `.collect(...)` call. `Collectors.toMap` takes three arguments:
  - *Key mapper* `handler -> key(handler.artifactType(), handler.operation())` — for each handler, computes its routing key string (e.g., `"CONTEXT#CREATE"`) by calling the private `key` helper. This is why the interface requires `artifactType()` and `operation()` — the dispatcher calls them here to self-populate the map without external configuration.
  - *Value mapper* `Function.identity()` — the value stored for each key is the handler object itself.
  - *Merge function* `(a, b) -> b` — if two handlers claim the same key, the last one wins, preventing `IllegalStateException` on duplicate keys.
  - The final `));` closes `toMap(...)` and `collect(...)`.
- `}` — closes the constructor body. After this brace, `this.handlers` is fully populated and sealed by `final`.
- *(blank line)* — whitespace.
- `private static String key(String artifactType, String operation) {` — opens a private helper method that constructs the composite routing key. `private` because key construction is an implementation detail. `static` because it requires no instance state — it is a pure function, safe to call from the constructor while `this` is only partially initialised. The opening brace begins the method body.
- `return artifactType + "#" + operation;` — returns the concatenated key using `"#"` as a delimiter. `"#"` does not appear in typical artifact-type or operation identifiers, preventing key collisions. This single line centralises the key format so constructor and dispatch always produce identical strings.
- `}` — closes the `key` method body.
- *(blank line)* — whitespace.
- `@Override` — instructs the compiler to verify that the following method actually implements `IOperationMediator.dispatch(Operation)`. If the signature ever drifted from the interface, this annotation turns that mistake into a compile error instead of a silently-unrelated overload.
- `public void dispatch(Operation operation) {` — opens the public routing method — the *single entry point* the client calls for every operation. `public` so any caller can invoke it through the `IOperationMediator` reference. `void` because dispatching is a side-effectful action. The opening brace begins the method body.
- `IOperationHandler handler = handlers.get(key(operation.getArtifactType(), operation.getOperation()));` — builds the routing key from the incoming `Operation`'s two fields using the same `key` helper used at registration time, then performs an O(1) map lookup. The result is either the registered handler or `null`. The variable is typed to the interface — the dispatcher never knows which concrete class it is about to call.
- `if (handler == null) {` — opens the null-guard block. If no handler is registered for this key the dispatcher must not silently drop the operation or throw a `NullPointerException`. The opening brace begins the null-branch body.
- `System.out.println("no handler for " + key(operation.getArtifactType(), operation.getOperation()));` — prints a diagnostic message. `key(...)` is called again so the message contains the exact key that was looked up, making it unambiguous for debugging. In production this would be a structured log at WARN/ERROR level or a dead-letter event.
- `return;` — exits the method early after printing the warning. This guard-clause idiom keeps the happy path un-nested and also prevents the `handler.handle(operation)` call from executing on a `null` reference.
- `}` — closes the null-guard `if` block.
- `handler.handle(operation);` — delegates the operation to the chosen handler by calling the `handle` method declared in the `IOperationHandler` interface. The dispatcher does not know which concrete class this is — it only knows the interface contract. This single line is the core of the Mediator pattern: the mediator orchestrates without being coupled to specific behaviours.
- `}` — closes the `dispatch` method body.
- `}` — closes the `OperationDispatcher` class body.

---

### `ContextCreateHandler.java`

```java
package com.realusecase.patterns.mediator.concrete;

import com.realusecase.patterns.mediator.Operation;
import com.realusecase.patterns.mediator.IOperationHandler;

public class ContextCreateHandler implements IOperationHandler {

	@Override
	public String artifactType() {
		return "CONTEXT";
	}

	@Override
	public String operation() {
		return "CREATE";
	}

	@Override
	public void handle(Operation operation) {
		System.out.println("creating context");
	}
}
```

Line by line:

- `package com.realusecase.patterns.mediator.concrete;` — places this class in the `concrete` sub-package, separating the concrete colleagues from the mediator API. New handlers are added only to `concrete` without touching anything in `mediator`.
- *(blank line)* — whitespace.
- `import com.realusecase.patterns.mediator.Operation;` — brings `Operation` into scope. The handler receives an `Operation` instance in its `handle` method, so this import is required to reference the type in the method signature.
- `import com.realusecase.patterns.mediator.IOperationHandler;` — brings the `IOperationHandler` interface into scope so this class can declare `implements IOperationHandler`.
- *(blank line)* — whitespace.
- `public class ContextCreateHandler implements IOperationHandler {` — declares the concrete handler for `CONTEXT/CREATE`. `public` makes it accessible to the client. `implements IOperationHandler` is the compile-time contract that forces all three interface methods to be provided and allows the dispatcher to hold a reference typed to the interface. The opening brace begins the class body.
- *(blank line)* — whitespace.
- `@Override` — instructs the compiler to verify that the following method actually overrides a method from `IOperationHandler`. If the method name is mistyped the code will not compile, preventing silent routing failures.
- `public String artifactType() {` — opens the implementation of `IOperationHandler.artifactType()`. `public` matches the visibility required by the interface. The opening brace begins the method body.
- `return "CONTEXT";` — returns the literal string `"CONTEXT"`. This is the exact token the dispatcher uses as the first part of the routing key. It must match exactly (case-sensitively) what callers put in their `Operation` objects.
- `}` — closes the `artifactType` method body.
- *(blank line)* — whitespace.
- `@Override` — compile-time verification that the following method overrides `IOperationHandler.operation()`.
- `public String operation() {` — opens the implementation of `IOperationHandler.operation()`. Opens the method body.
- `return "CREATE";` — returns the literal string `"CREATE"`. Combined with `"CONTEXT"` this forms the composite key `"CONTEXT#CREATE"` under which the dispatcher registers this handler.
- `}` — closes the `operation` method body.
- *(blank line)* — whitespace.
- `@Override` — compile-time verification that the following method overrides `IOperationHandler.handle(Operation)`.
- `public void handle(Operation operation) {` — opens the business-logic method. `public` matches the interface. `void` because the handler performs a side effect. The `Operation operation` parameter is available if fields are needed; here it is unused because the demo only illustrates routing. The opening brace begins the method body.
- `System.out.println("creating context");` — prints `"creating context"` to standard output, representing the real business work this handler would perform (service call, database write, event publication, etc.).
- `}` — closes the `handle` method body.
- `}` — closes the `ContextCreateHandler` class body.

---

### `EntityUpdateHandler.java`

```java
package com.realusecase.patterns.mediator.concrete;

import com.realusecase.patterns.mediator.Operation;
import com.realusecase.patterns.mediator.IOperationHandler;

public class EntityUpdateHandler implements IOperationHandler {

	@Override
	public String artifactType() {
		return "ENTITY";
	}

	@Override
	public String operation() {
		return "UPDATE";
	}

	@Override
	public void handle(Operation operation) {
		System.out.println("updating entity");
	}
}
```

Line by line:

- `package com.realusecase.patterns.mediator.concrete;` — same sub-package as `ContextCreateHandler`. Placing all concrete handlers in one sub-package makes it trivial to scan all registered handlers and to add new ones without modifying any existing file.
- *(blank line)* — whitespace.
- `import com.realusecase.patterns.mediator.Operation;` — brings `Operation` into scope for the `handle` method parameter type.
- `import com.realusecase.patterns.mediator.IOperationHandler;` — brings the colleague interface into scope so this class can declare `implements IOperationHandler`.
- *(blank line)* — whitespace.
- `public class EntityUpdateHandler implements IOperationHandler {` — declares the concrete handler for `ENTITY/UPDATE`. Structurally identical to `ContextCreateHandler` — same interface, different routing key tokens, different side effect. The opening brace begins the class body.
- *(blank line)* — whitespace.
- `@Override` — compile-time check that the following method overrides `IOperationHandler.artifactType()`.
- `public String artifactType() {` — opens the `artifactType` implementation. Opens the method body.
- `return "ENTITY";` — returns `"ENTITY"`, the artifact type this handler claims. The dispatcher uses this to build the key `"ENTITY#UPDATE"`.
- `}` — closes the `artifactType` method body.
- *(blank line)* — whitespace.
- `@Override` — compile-time check for `IOperationHandler.operation()`.
- `public String operation() {` — opens the `operation` implementation. Opens the method body.
- `return "UPDATE";` — returns `"UPDATE"`, the action this handler claims. With `"ENTITY"` this forms the composite key `"ENTITY#UPDATE"`.
- `}` — closes the `operation` method body.
- *(blank line)* — whitespace.
- `@Override` — compile-time check for `IOperationHandler.handle(Operation)`.
- `public void handle(Operation operation) {` — opens the business-logic method. The `Operation` parameter is available if fields are needed; unused here. Opens the method body.
- `System.out.println("updating entity");` — prints `"updating entity"` to standard output. In production this would perform the entity-update logic.
- `}` — closes the `handle` method body.
- `}` — closes the `EntityUpdateHandler` class body.

---

### `MediatorDesignPattern.java`

```java
package com.realusecase.patterns;

import java.util.Arrays;
import com.realusecase.patterns.mediator.Operation;
import com.realusecase.patterns.mediator.OperationDispatcher;
import com.realusecase.patterns.mediator.IOperationMediator;
import com.realusecase.patterns.mediator.concrete.ContextCreateHandler;
import com.realusecase.patterns.mediator.concrete.EntityUpdateHandler;

public class MediatorDesignPattern {

	public static void main(String[] args) {
		IOperationMediator dispatcher = new OperationDispatcher(
				Arrays.asList(new ContextCreateHandler(), new EntityUpdateHandler()));
		dispatcher.dispatch(new Operation("CONTEXT", "CREATE"));
		dispatcher.dispatch(new Operation("ENTITY", "UPDATE"));
		dispatcher.dispatch(new Operation("COHORT", "DELETE"));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — places the entry-point class in the root `com.realusecase.patterns` package, one level above the `mediator` package. This reflects the role of the class: it is the *client* that assembles and exercises the pattern, not a part of the pattern's own API.
- *(blank line)* — whitespace.
- `import java.util.Arrays;` — brings `java.util.Arrays` into scope so `Arrays.asList(...)` can be used without a fully qualified name. `Arrays.asList` is the idiomatic single-expression way to create a fixed-size `List` from varargs without Guava or other libraries.
- `import com.realusecase.patterns.mediator.Operation;` — brings `Operation` into scope so the client can write `new Operation(...)` without qualification.
- `import com.realusecase.patterns.mediator.OperationDispatcher;` — brings the concrete mediator into scope. This import is required because the client is the only place `OperationDispatcher` is ever constructed with `new`.
- `import com.realusecase.patterns.mediator.IOperationMediator;` — brings the *mediator interface* into scope so the local variable holding the dispatcher can be declared against the abstraction rather than the concrete class.
- `import com.realusecase.patterns.mediator.concrete.ContextCreateHandler;` — brings the `CONTEXT/CREATE` concrete handler into scope. This is one of only two places a concrete handler is referenced by name — every subsequent interaction goes through the `IOperationMediator`, which sees only `IOperationHandler`.
- `import com.realusecase.patterns.mediator.concrete.EntityUpdateHandler;` — brings the `ENTITY/UPDATE` concrete handler into scope for the same reason.
- *(blank line)* — whitespace.
- `public class MediatorDesignPattern {` — declares the demo/driver class. `public` is required for the JVM launcher to locate the `main` method. The opening brace begins the class body.
- *(blank line)* — whitespace.
- `public static void main(String[] args) {` — the JVM entry point. `public` so the JVM can call it without an instance. `static` because no object needs to exist before the program starts. `void` because `main` does not return a value to the JVM. `String[] args` receives command-line arguments (unused here). The opening brace begins the method body.
- `IOperationMediator dispatcher = new OperationDispatcher(` — creates the concrete mediator with `new OperationDispatcher(...)`, but declares the local variable as `IOperationMediator`. From this line onward the client only ever calls methods declared on the interface — this is the line that makes the client's dependency an abstraction rather than a concrete class, mirroring how the canonical Mediator module (`Mediator_Design_Pattern`) types its `controlTower` variable as `IAirTrafficControlTower`, not `AirportControlTower`. The constructor call continues on the next line for readability.
- `Arrays.asList(new ContextCreateHandler(), new EntityUpdateHandler()));` — completes the constructor call. `Arrays.asList(...)` creates a two-element list satisfying the `List<? extends IOperationHandler>` parameter. `new ContextCreateHandler()` and `new EntityUpdateHandler()` are the two concrete colleagues. The `));` closes `Arrays.asList(...)` and `new OperationDispatcher(...)`. After this line, `dispatcher` never names a concrete handler again, and its own declared type never names `OperationDispatcher` again either — all further calls go through the `IOperationMediator` interface.
- `dispatcher.dispatch(new Operation("CONTEXT", "CREATE"));` — fires the first dispatch, calling `dispatch` as declared on `IOperationMediator`. The dispatcher looks up key `"CONTEXT#CREATE"`, finds `ContextCreateHandler`, and calls `handle`, which prints `"creating context"`.
- `dispatcher.dispatch(new Operation("ENTITY", "UPDATE"));` — fires the second dispatch. The key is `"ENTITY#UPDATE"`, mapping to `EntityUpdateHandler`, whose `handle` prints `"updating entity"`.
- `dispatcher.dispatch(new Operation("COHORT", "DELETE"));` — fires the third dispatch using a combination for which no handler was registered. The dispatcher looks up `"COHORT#DELETE"`, gets `null`, and prints `"no handler for COHORT#DELETE"`. This demonstrates graceful degradation for unknown operations.
- `}` — closes the `main` method body.
- `}` — closes the `MediatorDesignPattern` class body.

---

## Why these design decisions

### Why the Mediator pattern

Without a dispatcher, the code sending an `Operation` must contain routing logic like:

```java
if ("CONTEXT".equals(op.getArtifactType()) && "CREATE".equals(op.getOperation())) {
    new ContextCreateHandler().handle(op);
} else if ("ENTITY".equals(op.getArtifactType()) && "UPDATE".equals(op.getOperation())) {
    new EntityUpdateHandler().handle(op);
}
```

Every new `(artifactType, operation)` pair forces a change to that block — two-file edits with coupling risk. With the Mediator pattern, adding a new handler is purely additive: create the class, implement the interface, add it to the dispatcher's list. Nothing else changes. This is the Open/Closed Principle in direct action.

### Why extract `IOperationMediator` as a separate interface from `OperationDispatcher`

A bare concrete `OperationDispatcher` class with no interface above it is a dispatcher, but it is not the *complete* GoF Mediator: colleagues (`IOperationHandler` implementors) were already abstracted, but the mediator side was not, so any caller of the dispatcher was necessarily coupled to a specific class rather than a contract. Extracting `IOperationMediator` and typing the client's local variable against it closes that gap and brings this module to parity with the canonical `Mediator_Design_Pattern` module, where the client depends on `IAirTrafficControlTower`, never on `AirportControlTower` directly. It also means a different mediator implementation (for example, one that dispatches asynchronously onto a queue instead of calling `handle` inline) could be substituted for `OperationDispatcher` without changing `MediatorDesignPattern` at all.

### Why handlers self-describe via `artifactType()` and `operation()`

Self-description keeps the handler and its routing metadata co-located in the same file. When a handler moves, is renamed, or is deleted, the routing entry automatically moves or disappears with it — no orphan config entries, no stale map keys pointing to nonexistent classes.

### Why `List<? extends IOperationHandler>` rather than `List<IOperationHandler>`

A typed sublist (`List<ContextCreateHandler>`) is not assignable to `List<IOperationHandler>` in Java's invariant generic type system. The wildcard makes the constructor accept any such subtype list, which is common when Spring produces typed bean collections.

### Why the merge function `(a, b) -> b`

`Collectors.toMap` with only two arguments throws `IllegalStateException` on duplicate keys. Providing `(a, b) -> b` gives last-writer-wins semantics consistent with how Spring `@Primary` and later-registered beans override earlier ones.

### Why a flat composite String key

A single flat map with a composite key has better performance (one lookup vs two), simpler code, and produces a loggable string. The `"no handler for COHORT#DELETE"` message is self-explanatory precisely because the key appears verbatim.

### Trade-offs

| Aspect | Benefit | Cost |
|---|---|---|
| `IOperationMediator` interface | Client depends on an abstraction, dispatcher implementation is swappable | One extra file/type for a single-method contract |
| Routing table built at startup | O(1) dispatch at runtime, no branches | Handlers added after construction are invisible |
| Handlers self-describe | Co-located routing metadata, no external config | A typo in the string literal silently routes nowhere |
| `private final Map` | Thread-safe after construction (read-only) | Cannot add handlers dynamically at runtime |
| Merge function `(a, b) -> b` | No crash on duplicate registrations | Silently shadows earlier handler for same key |
| `String` key | Simple, loggable, debuggable | Case-sensitive; mismatched casing causes silent miss |

---

## Execution flow (step-by-step trace of what happens when main() runs)

1. `main` begins.
2. `new ContextCreateHandler()` is created — a stateless object with no fields.
3. `new EntityUpdateHandler()` is created — a stateless object with no fields.
4. `Arrays.asList(...)` wraps them in a two-element list.
5. `new OperationDispatcher(list)` is called and assigned to a variable declared as `IOperationMediator`. The constructor streams the list:
   - Element 0 (`ContextCreateHandler`): key = `"CONTEXT#CREATE"` → maps to the handler.
   - Element 1 (`EntityUpdateHandler`): key = `"ENTITY#UPDATE"` → maps to the handler.
   - Final map: `{ "CONTEXT#CREATE" -> ContextCreateHandler, "ENTITY#UPDATE" -> EntityUpdateHandler }`.
   - `this.handlers` assigned and sealed.
6. `dispatcher.dispatch(new Operation("CONTEXT", "CREATE"))` — dispatched through the `IOperationMediator` reference; resolves at runtime to `OperationDispatcher.dispatch`:
   - key = `"CONTEXT#CREATE"` → `handlers.get(...)` returns `ContextCreateHandler`.
   - `handler != null` → skip null branch.
   - `handler.handle(operation)` → **Console: `creating context`**
7. `dispatcher.dispatch(new Operation("ENTITY", "UPDATE"))`:
   - key = `"ENTITY#UPDATE"` → `handlers.get(...)` returns `EntityUpdateHandler`.
   - `handler != null` → skip null branch.
   - `handler.handle(operation)` → **Console: `updating entity`**
8. `dispatcher.dispatch(new Operation("COHORT", "DELETE"))`:
   - key = `"COHORT#DELETE"` → `handlers.get(...)` returns `null`.
   - `handler == null` → enter null branch.
   - **Console: `no handler for COHORT#DELETE`**
   - `return` exits dispatch.
9. `main` returns. JVM exits with code 0.

---

## Expected output

```
creating context
updating entity
no handler for COHORT#DELETE
```

---

## How to run

```bash
# From the module root: RealUseCase_Mediator_Design_Pattern/
# The environment's default JDK breaks Lombok elsewhere in this reactor,
# so build with Java 11 explicitly:

JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean package
java -cp target/classes com.realusecase.patterns.MediatorDesignPattern

# Without the offline flag (downloads dependencies if needed):
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn clean package
java -cp target/classes com.realusecase.patterns.MediatorDesignPattern
```

---

## Other real-world problems this pattern can solve

1. **Command bus in CQRS** — each `Command` carries a type identifier; the command bus dispatches it to the one `CommandHandler` registered for that type. Structurally identical to this project.
2. **Kafka Streams / event routing** — an incoming `CloudEvent` has `type` and `source` fields; a dispatcher routes it to the correct `EventProcessor` without `instanceof` chains.
3. **Spring MVC `DispatcherServlet`** — the servlet is the mediator; `@RequestMapping`-annotated controller methods are self-describing handlers. `(HTTP method, URL path)` is the composite routing key.
4. **AWS Step Functions choice state** — the state machine evaluates a condition on an input JSON payload and routes to one of several next states without the caller knowing the state names.
5. **Plugin/extension systems** — an IDE loads extension JARs at startup; each extension registers itself with the platform's extension registry by declaring which file types it handles. The core platform never imports extension classes.
6. **Workflow engines (Flowable, Camunda)** — a task-service mediator receives `(processDefinitionKey, taskDefinitionKey)` and routes to the correct `JavaDelegate` without the engine knowing the delegate class names at compile time.
7. **Multi-tenant SaaS override routing** — a tenant-aware dispatcher receives `(tenantId, featureCode)` and routes to a default handler or a tenant-specific override, without the calling service knowing which implementation it will get.
