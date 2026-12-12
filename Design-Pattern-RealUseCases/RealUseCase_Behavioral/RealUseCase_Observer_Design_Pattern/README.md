# Observer Design Pattern (Behavioral)

> Defines a one-to-many dependency so that when one object changes state, all its dependents are notified and updated automatically.

---

## Intent

The Observer pattern decouples the object that holds state (the **Subject / Observable**) from the objects that need to react to state changes (the **Observers**). Instead of every interested party polling for changes, the Subject maintains a registry of Observers and pushes notifications to them. This keeps the Subject unaware of what the Observers do, making it easy to add or remove reactions without touching the Subject's logic.

---

## How it mirrors production code

In a real data-platform (like Mobius), when a batch of entity instances is deleted — for example, a user bulk-removes customer records — several downstream subsystems must react immediately:

- The **Cohorts** subsystem must re-evaluate any audience segment that included those entity IDs.
- The **Context** subsystem must invalidate or rebuild any cached context that referenced those IDs.

Without Observer, the deletion service would have to explicitly call the cohorts service and the context service — creating tight coupling. With Observer, the deletion event is the Subject; cohorts and context are independent listeners that register themselves at startup. The deletion service fires one `setEntityIds(...)` call and has no knowledge of who reacts or how.

This mirrors a common Mobius production shape: a core "entity deletion" event source (analogous to a data-lake instance-delete hook) that multiple loosely coupled downstream subsystems — cohort re-evaluation, context cache invalidation, and similarly audit logging or search-index cleanup — subscribe to independently, each without the deletion path ever being modified to know they exist.

---

## How the pattern works

There are three kinds of participants:

| Role | Responsibility |
|---|---|
| **Observable (Subject)** | Keeps a list of observers, lets them register/deregister, and calls `update()` on all of them when state changes. |
| **Observer** | Defines a single callback contract (`update()`) that the Subject will call. |
| **Concrete Observer** | Implements `update()` with the specific reaction logic; holds a back-reference to the Subject so it can pull the changed data. |
| **Concrete Subject** | Implements the Observable interface; adds domain state (`entityIds`) and triggers `notifyObservers()` when that state changes. |
| **Client / Main** | Wires the graph: creates the Subject, instantiates Observers (which self-register), and changes Subject state. |

---

## UML class diagram (ASCII)

```
  <<interface>>                       <<interface>>
  IObservable                          IObserver
  ─────────────────────                ─────────────
  + addObserver(IObserver)             + update()
  + removeObserver(IObserver)               △
  + notifyObservers()                       │
         △                      implements │
         │ implements             ┌─────────┴──────────┐
         │                       │                    │
  ┌──────┴──────────────┐  CohortsObserver     ContextObserver
  │ DeletedInstancesEvent│  ─────────────────   ──────────────
  │ ─────────────────── │  - event: DeletedI…  - event: DeletedI…
  │ - observers: List   │  ─────────────────   ──────────────
  │ - entityIds: List   │  + CohortsObserver() + ContextObserver()
  │ ─────────────────── │  + update()          + update()
  │ + addObserver()     │       │                   │
  │ + removeObserver()  │       └──── holds ref ────┘
  │ + notifyObservers() │             to Subject
  │ + setEntityIds()    │
  │ + getEntityIds()    │
  └─────────────────────┘

                     ObserverDesignPattern
                     ─────────────────────
                     + main(String[])
```

---

## The players

- **`IObserver`** (`observer` package) — The Observer contract; any class that wants to react to Subject state changes implements this interface's single `update()` method.
- **`IObservable`** (`observable` package) — The Subject contract; any class that wants to act as an event source implements this interface's three management methods.
- **`DeletedInstancesEvent`** (`observable` package) — The Concrete Subject; it stores the list of deleted entity IDs and triggers notifications whenever that list is set.
- **`CohortsObserver`** (`observer.concrete` package) — A Concrete Observer; on notification it prints that cohort membership must be re-evaluated for the deleted IDs.
- **`ContextObserver`** (`observer.concrete` package) — A Concrete Observer; on notification it prints that contextual data must be re-evaluated for the deleted IDs.
- **`ObserverDesignPattern`** (root `patterns` package) — The entry point (`main`); assembles the wiring and fires the triggering event.

---

## Code walkthrough — every line explained

### `IObserver.java`

```java
package com.realusecase.patterns.observer;

public interface IObserver {

	void update();
}
```

Line by line:

- `package com.realusecase.patterns.observer;` — Declares that this type belongs to the `com.realusecase.patterns.observer` package, grouping all observer-side abstractions together and separating them from the observable-side abstractions.
- *(blank line)* — Blank line separating the package declaration from the type declaration, following standard Java formatting conventions.
- `public interface IObserver {` — Opens the declaration of the `IObserver` interface with `public` visibility so that any class in any package can implement it; `interface` keyword means no implementation is provided here — only a contract. The `{` opens the interface body.
- *(blank line)* — Blank line inside the interface body for visual separation before the method signature.
- `void update();` — Declares the single method of the Observer contract. `void` means the method produces no return value. `update()` is the callback name the Subject will invoke; it takes no parameters because observers pull state themselves from their back-reference to the Subject, keeping the interface minimal and generic. The `;` ends the abstract method declaration (no body needed in an interface method that is not `default`).
- `}` — Closes the `IObserver` interface body.

---

### `IObservable.java`

```java
package com.realusecase.patterns.observable;

import com.realusecase.patterns.observer.IObserver;

public interface IObservable {

	void addObserver(IObserver observer);

	void removeObserver(IObserver observer);

	void notifyObservers();
}
```

Line by line:

- `package com.realusecase.patterns.observable;` — Declares that this type belongs to the `com.realusecase.patterns.observable` package; the observable-side abstractions live here, distinct from the observer-side package, making the separation of responsibilities clear in the package hierarchy.
- *(blank line)* — Blank separator after the package declaration.
- `import com.realusecase.patterns.observer.IObserver;` — Brings `IObserver` into scope from its package so it can be referenced as a parameter type in the method signatures below; without this import the compiler would not resolve the name `IObserver`.
- *(blank line)* — Blank separator between the import block and the type declaration.
- `public interface IObservable {` — Opens the Subject contract interface with `public` visibility so any class, including those in other packages, can implement it. `interface` keyword signals a pure contract with no implementation. The `{` opens the interface body.
- *(blank line)* — Visual separator before the first method.
- `void addObserver(IObserver observer);` — Declares the registration method; a Subject must allow any `IObserver` to register itself for future notifications. Using the interface type (`IObserver`) rather than a concrete class means any observer implementation can be registered — this is the "program to an interface" principle in action. The `;` ends the abstract method declaration.
- *(blank line)* — Visual separator between method declarations.
- `void removeObserver(IObserver observer);` — Declares the deregistration method; a Subject must allow observers to unsubscribe so they stop receiving notifications. This prevents memory leaks and supports dynamic subscription management at runtime. The `;` ends the declaration.
- *(blank line)* — Visual separator.
- `void notifyObservers();` — Declares the broadcast method; when the Subject's state changes it will iterate its registry and call this, which in turn calls `update()` on each registered observer. Declaring it in the interface means the contract guarantees this behavior even without specifying how. The `;` ends the declaration.
- `}` — Closes the `IObservable` interface body.

---

### `DeletedInstancesEvent.java`

```java
package com.realusecase.patterns.observable;

import java.util.ArrayList;
import java.util.List;
import com.realusecase.patterns.observer.IObserver;

public class DeletedInstancesEvent implements IObservable {

	private final List<IObserver> observers = new ArrayList<>();
	private List<String> entityIds;

	@Override
	public void addObserver(IObserver observer) {
		observers.add(observer);
	}

	@Override
	public void removeObserver(IObserver observer) {
		observers.remove(observer);
	}

	@Override
	public void notifyObservers() {
		for (IObserver observer : observers) {
			observer.update();
		}
	}

	public void setEntityIds(List<String> entityIds) {
		this.entityIds = entityIds;
		notifyObservers();
	}

	public List<String> getEntityIds() {
		return entityIds;
	}
}
```

Line by line:

- `package com.realusecase.patterns.observable;` — Declares this class's package as `com.realusecase.patterns.observable`, placing the Concrete Subject alongside the `IObservable` interface it implements, making it easy to find all Subject-side code in one package.
- *(blank line)* — Blank separator after the package declaration.
- `import java.util.ArrayList;` — Brings `ArrayList` into scope from the standard library; this is the concrete `List` implementation used to store the observer registry, chosen because observer addition and iteration are its most frequent operations and `ArrayList` handles both efficiently.
- `import java.util.List;` — Brings the `List` interface into scope; both the observer registry and the `entityIds` field are typed as `List` rather than `ArrayList`, following the "program to an interface" principle so the implementation can be swapped without changing field declarations.
- `import com.realusecase.patterns.observer.IObserver;` — Brings `IObserver` into scope from the observer package; needed because this class stores a `List<IObserver>` and calls `observer.update()`.
- *(blank line)* — Blank separator before the class declaration.
- `public class DeletedInstancesEvent implements IObservable {` — Opens the Concrete Subject class with `public` visibility so the main class can instantiate it. `implements IObservable` means this class must provide concrete bodies for all three methods declared in `IObservable`, and it can be passed anywhere an `IObservable` reference is expected. The `{` opens the class body.
- *(blank line)* — Visual separator before field declarations.
- `private final List<IObserver> observers = new ArrayList<>();` — Declares and immediately initialises the observer registry. `private` restricts direct access to this field — only methods of this class can modify the list. `final` means the reference `observers` can never be reassigned to a different list object after initialisation (the list's contents can still change); this prevents accidental replacement of the registry. `List<IObserver>` types the variable against the interface so it is polymorphic — the Subject never needs to know which concrete observer types are stored. `new ArrayList<>()` creates the backing storage; the diamond `<>` lets the compiler infer the type argument from the left-hand side. The registry starts empty and grows as observers register.
- `private List<String> entityIds;` — Declares the domain state field that this Subject carries. `private` encapsulates the data; it can only be changed through `setEntityIds`. `List<String>` represents a set of entity identifiers (UUIDs or string keys) that were deleted. It starts as `null` and is set when a deletion event occurs.
- *(blank line)* — Visual separator before method definitions.
- `@Override` — Tells the compiler to verify that the immediately following method signature genuinely overrides a method from `IObservable`; if the signature doesn't match, the compiler emits an error rather than silently creating an unrelated new method. This is a correctness guard.
- `public void addObserver(IObserver observer) {` — Opens the implementation of `IObservable.addObserver`. `public` is required to match the interface contract. `IObserver observer` is the incoming observer reference to register — typed against the interface only, so any current or future `IObserver` implementation can be passed in without this class changing. The `{` opens the method body.
- `observers.add(observer);` — Appends the given observer to the registry list. From this point on, whenever `notifyObservers()` runs, this observer's `update()` will be called.
- `}` — Closes the `addObserver` method body.
- *(blank line)* — Visual separator.
- `@Override` — Same compiler-checked override annotation for the next method.
- `public void removeObserver(IObserver observer) {` — Opens the implementation of `IObservable.removeObserver`. `public` matches the interface. `IObserver observer` is the reference to deregister. The `{` opens the body.
- `observers.remove(observer);` — Removes the first occurrence of the given reference from the registry list using reference equality. After this call, the observer will no longer receive notifications. `ArrayList.remove(Object)` does nothing if the reference is not found, so this is safe to call even with an unregistered observer.
- `}` — Closes `removeObserver`.
- *(blank line)* — Visual separator.
- `@Override` — Compiler-checked override annotation for `notifyObservers`.
- `public void notifyObservers() {` — Opens the broadcast implementation. `public` matches the interface. The `{` opens the body.
- `for (IObserver observer : observers) {` — Enhanced for-loop (for-each) iterating over every entry in the `observers` registry. `IObserver observer` is the loop variable typed against the interface so every registered concrete type is handled uniformly — there is no `instanceof` check and no cast to `CohortsObserver` or `ContextObserver` anywhere in this class. The `{` opens the loop body.
- `observer.update();` — Calls the `update()` callback on each registered observer via dynamic dispatch; the JVM resolves which concrete `update()` to call at runtime based on the actual type behind the `IObserver` reference. This is the core notification mechanism, and it is the only place the Subject interacts with an Observer.
- `}` — Closes the for-each loop body.
- `}` — Closes the `notifyObservers` method body.
- *(blank line)* — Visual separator.
- `public void setEntityIds(List<String> entityIds) {` — Opens the domain state setter — the method that represents "a deletion event has occurred". `public` so the main class (or any service) can call it. `List<String> entityIds` is the list of deleted entity identifier strings. The `{` opens the method body. This method is intentionally not part of `IObservable` because it is domain-specific behavior, not part of the generic observer-management contract.
- `this.entityIds = entityIds;` — Assigns the incoming list to the instance field. The `this.` qualifier disambiguates the instance field from the parameter, which share the same name. State is stored first before notification so that observers reading `getEntityIds()` inside `update()` see the new value.
- `notifyObservers();` — Immediately broadcasts the state change to all registered observers. This is the coupling point: setting state and notifying happen atomically in one public call, ensuring no observer ever misses an update.
- `}` — Closes `setEntityIds`.
- *(blank line)* — Visual separator.
- `public List<String> getEntityIds() {` — Opens the state getter. `public` so registered observers can call it from their `update()` implementations to pull the new data. `List<String>` is the return type. The `{` opens the method body.
- `return entityIds;` — Returns the current value of the `entityIds` field (could be `null` if `setEntityIds` has never been called, but in the normal flow it is always set before observers call this). Observers use this to know which entities were deleted.
- `}` — Closes `getEntityIds`.
- `}` — Closes the `DeletedInstancesEvent` class body.

---

### `CohortsObserver.java`

```java
package com.realusecase.patterns.observer.concrete;

import com.realusecase.patterns.observable.DeletedInstancesEvent;
import com.realusecase.patterns.observer.IObserver;

public class CohortsObserver implements IObserver {

	private final DeletedInstancesEvent event;

	public CohortsObserver(DeletedInstancesEvent event) {
		this.event = event;
		event.addObserver(this);
	}

	@Override
	public void update() {
		System.out.println("cohorts re-evaluated for deleted: " + event.getEntityIds());
	}
}
```

Line by line:

- `package com.realusecase.patterns.observer.concrete;` — Declares this class's package as `com.realusecase.patterns.observer.concrete`; all concrete observer implementations live here, grouped under the observer package hierarchy to make the layering (`observer` → `observer.concrete`) visible.
- *(blank line)* — Blank separator after the package declaration.
- `import com.realusecase.patterns.observable.DeletedInstancesEvent;` — Brings `DeletedInstancesEvent` into scope; needed because this observer holds a typed back-reference to the Concrete Subject so it can call `getEntityIds()` to pull the changed data when notified.
- `import com.realusecase.patterns.observer.IObserver;` — Brings `IObserver` into scope so this class can declare that it implements the Observer contract.
- *(blank line)* — Blank separator before the class declaration.
- `public class CohortsObserver implements IObserver {` — Opens the Concrete Observer for the cohorts subsystem. `public` so it can be instantiated from the main class. `implements IObserver` commits this class to providing a concrete `update()` body, and it is this shared interface — not any special-case type — that the Subject stores and calls. The `{` opens the class body.
- *(blank line)* — Visual separator before the field declaration.
- `private final DeletedInstancesEvent event;` — Declares the back-reference to the Concrete Subject. `private` encapsulates it — nothing outside this class needs to touch it. `final` means the reference is set once in the constructor and never changed, making the observer's binding to its Subject stable for its entire lifetime. Typed as `DeletedInstancesEvent` (not just `IObservable`) because the observer needs to call `getEntityIds()`, a domain method not declared in `IObservable`.
- *(blank line)* — Visual separator.
- `public CohortsObserver(DeletedInstancesEvent event) {` — Opens the constructor. `public` so it can be called from any package. The parameter `event` receives the Subject instance to watch. The `{` opens the constructor body. This constructor doubles as both "store the Subject" and "register with the Subject" in one step.
- `this.event = event;` — Stores the incoming Subject reference in the instance field. `this.event` is the field; `event` is the parameter; the `this.` prefix disambiguates them since they share the same name.
- `event.addObserver(this);` — Self-registers with the Subject by passing `this` (the newly created observer) as the argument to `addObserver`. This ensures that as soon as the object exists, it is enrolled in the notification list — the caller in `main` does not have to remember to call `addObserver` separately, reducing wiring errors.
- `}` — Closes the constructor body.
- *(blank line)* — Visual separator.
- `@Override` — Compiler-verified annotation asserting that the following method correctly overrides `IObserver.update()`.
- `public void update() {` — Opens the concrete reaction logic that runs whenever the Subject fires `notifyObservers()`. `public` matches the interface contract. The `{` opens the method body.
- `System.out.println("cohorts re-evaluated for deleted: " + event.getEntityIds());` — Prints the cohorts-subsystem reaction to standard output. `System.out` is the standard output stream. `println` writes the string followed by a newline. The message `"cohorts re-evaluated for deleted: "` is a human-readable label for the action. `+ event.getEntityIds()` calls `getEntityIds()` on the back-referenced Subject to retrieve the current list of deleted entity IDs, then Java's `+` operator concatenates their `toString()` representation (e.g., `[e1, e2]`) to the label string. This is the "pull" model: the observer asks the Subject for updated data rather than receiving it as a parameter.
- `}` — Closes the `update` method body.
- `}` — Closes the `CohortsObserver` class body.

---

### `ContextObserver.java`

```java
package com.realusecase.patterns.observer.concrete;

import com.realusecase.patterns.observable.DeletedInstancesEvent;
import com.realusecase.patterns.observer.IObserver;

public class ContextObserver implements IObserver {

	private final DeletedInstancesEvent event;

	public ContextObserver(DeletedInstancesEvent event) {
		this.event = event;
		event.addObserver(this);
	}

	@Override
	public void update() {
		System.out.println("context re-evaluated for deleted: " + event.getEntityIds());
	}
}
```

Line by line:

- `package com.realusecase.patterns.observer.concrete;` — Same concrete-observer package as `CohortsObserver`; groups both Concrete Observer implementations together.
- *(blank line)* — Blank separator.
- `import com.realusecase.patterns.observable.DeletedInstancesEvent;` — Brings `DeletedInstancesEvent` into scope for the typed back-reference field and the `getEntityIds()` call.
- `import com.realusecase.patterns.observer.IObserver;` — Brings the Observer contract interface into scope so this class can declare it implements `IObserver`.
- *(blank line)* — Blank separator before the class declaration.
- `public class ContextObserver implements IObserver {` — Opens the Concrete Observer for the context subsystem. Identical structure to `CohortsObserver` but with context-specific behavior in `update()`. The `{` opens the class body.
- *(blank line)* — Visual separator.
- `private final DeletedInstancesEvent event;` — Typed back-reference to the Concrete Subject. `private` and `final` for the same reasons as in `CohortsObserver`: encapsulation and immutability of the binding.
- *(blank line)* — Visual separator.
- `public ContextObserver(DeletedInstancesEvent event) {` — Constructor accepting the Subject. `public` for external instantiation. The `{` opens the constructor body.
- `this.event = event;` — Stores the Subject reference. `this.event` is the field; the unqualified `event` is the parameter.
- `event.addObserver(this);` — Self-registers with the Subject. This is the same self-registration pattern as `CohortsObserver` — constructing the observer automatically enlists it, so the caller only needs to instantiate it.
- `}` — Closes the constructor body.
- *(blank line)* — Visual separator.
- `@Override` — Compiler-verified override annotation.
- `public void update() {` — Opens the reaction method called by the Subject when state changes. `public` matches the interface contract. The `{` opens the method body.
- `System.out.println("context re-evaluated for deleted: " + event.getEntityIds());` — Prints the context-subsystem reaction to standard output. The label `"context re-evaluated for deleted: "` identifies this as the context observer's action. `event.getEntityIds()` retrieves the freshly set entity ID list from the Subject via the back-reference; its `toString()` (e.g. `[e1, e2]`) is appended by the `+` operator and the whole string is written to stdout with a trailing newline.
- `}` — Closes the `update` method body.
- `}` — Closes the `ContextObserver` class body.

---

### `ObserverDesignPattern.java`

```java
package com.realusecase.patterns;

import java.util.Arrays;
import com.realusecase.patterns.observable.DeletedInstancesEvent;
import com.realusecase.patterns.observer.concrete.CohortsObserver;
import com.realusecase.patterns.observer.concrete.ContextObserver;

public class ObserverDesignPattern {

	public static void main(String[] args) {
		DeletedInstancesEvent event = new DeletedInstancesEvent();
		new CohortsObserver(event);
		new ContextObserver(event);
		event.setEntityIds(Arrays.asList("e1", "e2"));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — Declares this class's package as the root `com.realusecase.patterns` package, making it the top-level entry point for the demo that sits above both the `observable` and `observer` sub-packages.
- *(blank line)* — Blank separator.
- `import java.util.Arrays;` — Brings `Arrays` from the standard library into scope; used below to create a fixed-size `List` from varargs via `Arrays.asList(...)`, which is the most concise way to build a small inline list without `new ArrayList` boilerplate.
- `import com.realusecase.patterns.observable.DeletedInstancesEvent;` — Brings the Concrete Subject into scope so it can be instantiated.
- `import com.realusecase.patterns.observer.concrete.CohortsObserver;` — Brings `CohortsObserver` into scope so it can be instantiated.
- `import com.realusecase.patterns.observer.concrete.ContextObserver;` — Brings `ContextObserver` into scope so it can be instantiated.
- *(blank line)* — Blank separator before the class declaration.
- `public class ObserverDesignPattern {` — Opens the entry-point class. `public` is required for the JVM launcher to find and run it. The name reflects the pattern being demonstrated. The `{` opens the class body.
- *(blank line)* — Visual separator.
- `public static void main(String[] args) {` — The JVM entry point. `public` so the JVM can call it. `static` so it runs without needing an instance of `ObserverDesignPattern`. `void` because the JVM discards the return value. `String[] args` receives any command-line arguments (unused here). The `{` opens the method body.
- `DeletedInstancesEvent event = new DeletedInstancesEvent();` — Creates the Concrete Subject. `DeletedInstancesEvent` typed local variable named `event` holds the reference. `new DeletedInstancesEvent()` invokes the default (compiler-generated) constructor, which initialises `observers` to an empty `ArrayList` and leaves `entityIds` as `null`. At this point no observers are registered.
- `new CohortsObserver(event);` — Instantiates a `CohortsObserver`, passing the Subject. The constructor body stores the reference and calls `event.addObserver(this)`, so after this line the Subject's `observers` list contains one entry: the `CohortsObserver`. The local variable is discarded (the reference is kept alive inside the observer's own `event` field and inside the Subject's `observers` list).
- `new ContextObserver(event);` — Instantiates a `ContextObserver` in the same way. Its constructor calls `event.addObserver(this)`, appending itself to the Subject's registry. After this line `observers` contains two entries: `[CohortsObserver, ContextObserver]`.
- `event.setEntityIds(Arrays.asList("e1", "e2"));` — Triggers the domain event. `Arrays.asList("e1", "e2")` builds a fixed-size `List<String>` containing the two deleted entity IDs `"e1"` and `"e2"`. `setEntityIds(...)` stores the list in the Subject's `entityIds` field and then immediately calls `notifyObservers()`. That call iterates `observers` in insertion order and calls `update()` on each: first `CohortsObserver.update()`, then `ContextObserver.update()`.
- `}` — Closes the `main` method body.
- `}` — Closes the `ObserverDesignPattern` class body.

---

## Why these design decisions

**Why the Observer pattern here**
A deletion event affects multiple independent subsystems (cohorts, context — potentially audit, search indices, etc.). Hardcoding calls to each subsystem inside the deletion service creates tight coupling: every new subsystem requires modifying the deletion code. Observer inverts this: new reactions are added by creating a new `IObserver` implementation and registering it, with zero changes to `DeletedInstancesEvent`.

**Why `IObservable` and `IObserver` are separate interfaces**
Keeping them in separate packages (`observable` vs `observer`) and separate files means neither side depends on the other's internals. The Subject only knows about `IObserver`; the Observer only knows about `IObservable` (indirectly via the concrete type for the pull). This minimises recompilation ripple.

**Why `DeletedInstancesEvent` is typed as Concrete Subject in observers**
The observers need to call `getEntityIds()`, a domain method that is not part of the `IObservable` interface (which intentionally contains only subscription management). Typing the back-reference as `DeletedInstancesEvent` gives direct access to the domain getter. The trade-off is that observers are coupled to this specific Subject class; acceptable here because cohort and context observers are specifically designed for deletion events. Note this coupling runs in one direction only — the Subject never has the reciprocal problem, since `notifyObservers()` only ever touches the shared `IObserver` interface.

**Why self-registration in constructors**
Both concrete observers call `event.addObserver(this)` inside their constructors. This is a convenience pattern: the caller only has to `new CohortsObserver(event)` to get a fully wired observer. The downside is that `this` escapes the constructor before the object is fully initialised — safe here because nothing reads the observer's state during registration, but it is a subtle threading concern in concurrent contexts.

**Why `observers` is `private final`**
`private` ensures no external class can bypass `addObserver`/`removeObserver` to mutate the registry directly. `final` prevents accidental reassignment of the list reference, which would silently break all existing registrations.

**Why `setEntityIds` triggers `notifyObservers` atomically**
Calling `notifyObservers()` at the end of `setEntityIds` guarantees that every observer that reads `getEntityIds()` inside `update()` sees the new list. If notification were left to the caller, it would be easy to forget, leading to stale-data bugs.

**Trade-offs**

| Concern | Consequence |
|---|---|
| Observers hold a reference to Subject | Prevents garbage collection of the Subject; deregistration is important in long-lived systems |
| Synchronous notification | `notifyObservers` blocks until all `update()` calls return; a slow observer delays subsequent ones |
| No event type discrimination | All observers receive every notification; adding multiple event types requires separate `IObservable` instances or an event parameter on `update()` |
| Pull model | Observers call `getEntityIds()` themselves; if the Subject mutates state again before an observer pulls, it sees the newer value (not an issue here but a concern in concurrent code) |

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. `new DeletedInstancesEvent()` is called.
   - `observers` field is initialised to an empty `ArrayList`.
   - `entityIds` field is `null`.

2. `new CohortsObserver(event)` is called.
   - `CohortsObserver` constructor runs.
   - `this.event = event` — stores the Subject reference.
   - `event.addObserver(this)` — calls `DeletedInstancesEvent.addObserver(cohortsObserverRef)`.
     - `observers.add(cohortsObserverRef)` — list is now `[CohortsObserver]`.

3. `new ContextObserver(event)` is called.
   - `ContextObserver` constructor runs.
   - `this.event = event` — stores the Subject reference.
   - `event.addObserver(this)` — calls `DeletedInstancesEvent.addObserver(contextObserverRef)`.
     - `observers.add(contextObserverRef)` — list is now `[CohortsObserver, ContextObserver]`.

4. `event.setEntityIds(Arrays.asList("e1", "e2"))` is called.
   - `Arrays.asList("e1", "e2")` constructs the list `["e1", "e2"]`.
   - `this.entityIds = ["e1", "e2"]` — state is stored.
   - `notifyObservers()` is called.
     - Loop iteration 1: `observer` = `CohortsObserver`.
       - `cohortsObserver.update()` is called.
       - `event.getEntityIds()` returns `["e1", "e2"]`.
       - Prints: `cohorts re-evaluated for deleted: [e1, e2]`
     - Loop iteration 2: `observer` = `ContextObserver`.
       - `contextObserver.update()` is called.
       - `event.getEntityIds()` returns `["e1", "e2"]`.
       - Prints: `context re-evaluated for deleted: [e1, e2]`
   - Loop ends, `notifyObservers()` returns.
   - `setEntityIds` returns.

5. `main` returns; program exits.

---

## Expected output

Captured from a real run (`JAVA_HOME=java-11 mvn -o clean compile` followed by `java -cp target/classes com.realusecase.patterns.ObserverDesignPattern`):

```
cohorts re-evaluated for deleted: [e1, e2]
context re-evaluated for deleted: [e1, e2]
```

---

## How to run

```bash
# From this module's own directory (RealUseCase_Observer_Design_Pattern/)
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile

JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp target/classes com.realusecase.patterns.ObserverDesignPattern
```

If the offline Maven repository is set up via the vendor tarball and local `settings.xml` (as per project conventions), add `-s /path/to/settings.xml`:

```bash
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o -s /path/to/settings.xml clean package
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp target/RealUseCase_Observer_Design_Pattern-0.0.1-SNAPSHOT.jar \
     com.realusecase.patterns.ObserverDesignPattern
```

---

## Other real-world problems this pattern can solve

1. **Stock ticker / market feed** — A price feed (Subject) holds the current price; multiple UI widgets (chart, order book, portfolio summary) are Observers that redraw whenever the price updates.

2. **DOM event system** — A browser button (Subject) fires click events; multiple registered handler functions (Observers) react independently (e.g., validate form, log analytics, enable submit button).

3. **Microservice event bus** — A Kafka topic acts as Subject; multiple consumer services (audit, billing, notification) subscribe independently. Observer formalises this decoupling in-process before externalising to a message broker.

4. **Cache invalidation** — A product catalog service (Subject) broadcasts changes; a CDN cache observer, a search-index observer, and a recommendation-engine observer each invalidate or rebuild their caches on receipt.

5. **IoT sensor network** — A temperature sensor (Subject) broadcasts readings; multiple alert observers (threshold breach, trend analyser, data logger) react to each reading without the sensor knowing anything about downstream consumers.

6. **User presence / online status** — A session manager (Subject) fires login/logout events; a "who's online" widget observer, a notification-routing observer, and an audit-log observer each handle the event in their own way.

7. **Model-View-Controller (MVC) frameworks** — The Model is the Subject; multiple Views are Observers. When the Model data changes (e.g., a form field), all bound views update automatically — the core mechanism behind data-binding in frameworks like Angular, React (via state), and JavaFX properties.
