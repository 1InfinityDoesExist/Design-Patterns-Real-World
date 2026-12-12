# State Design Pattern (Behavioral)

A Dead-Letter Queue (DLQ) record whose legal status transitions are decided by polymorphic dispatch to one concrete state object per lifecycle stage — the context never inspects "which status am I in," it simply asks its current state object.

---

## Intent

The State pattern allows an object to alter its behaviour when its internal state changes, as if the object changed its class at runtime.
The pattern externalises each distinct state into its own class implementing a shared interface, and each class supplies its own, genuinely different implementation of the interface's methods.
Applied here, each DLQ lifecycle stage (`PENDING_REVIEW`, `RESOLVED`, `ARCHIVED`, `AUTO_RECOVERED`) is its own class implementing `IDLQState`; the context (`DLQRecord`) holds an `IDLQState`-typed field and delegates every guard check to whichever concrete object it currently references — dynamic dispatch, not a data lookup, decides what happens next.

---

## How it mirrors production code

In a real event-streaming platform a Dead-Letter Queue holds messages that could not be processed.
Operators must decide what to do with each record: re-investigate it (`PENDING_REVIEW`), fix and replay it (`RESOLVED`), let a self-healing pipeline recover it (`AUTO_RECOVERED`), or give up and file it away (`ARCHIVED`).
Moving a record from `ARCHIVED` back to `PENDING_REVIEW` makes no operational sense — it would re-open a closed case with no audit trail.
Rather than scattering `if (currentStatus == X && nextStatus == Y)` guards across service classes, every lifecycle stage is modeled as its own class that knows, in its own code, exactly which stages it may legally advance to; one call to `canTransitionTo` is all the context needs, and the JVM's vtable dispatch picks the right logic automatically.

---

## How the pattern works

Three roles collaborate:

| Role | Who plays it |
|---|---|
| **State** | `IDLQState` interface, implemented by four classes in `state/concrete/` — one per DLQ lifecycle stage, each owning its own transition rules |
| **Context** | `DLQRecord` — holds a reference to the current state object and delegates transition validation to it |
| **Client** | `StateDesignPattern.main()` — drives the context through a sequence of state changes |

The context never inspects which stage it is in with an `if`/`switch`; it calls `state.canTransitionTo(nextState)`.
Whichever concrete class `state` currently references at runtime is the one whose `canTransitionTo` body actually executes — that is the polymorphic dispatch that makes this genuine GoF State, as opposed to a single type reading per-instance data.

---

## UML class diagram (ASCII)

```
+------------------------+        uses        +---------------------------+
|  StateDesignPattern    |------------------> |        DLQRecord          |
|  (Client / main)       |                    +---------------------------+
+------------------------+                    | - id    : String          |
                                               | - state : IDLQState       |
                                               +---------------------------+
                                               | + getId()                 |
                                               | + getState()              |
                                               | + transitionTo(nextState) |
                                               +---------------------------+
                                                            |
                                                      delegates to
                                                            |
                                                            v
                                               +---------------------------+
                                               |     <<interface>>        |
                                               |        IDLQState         |
                                               +---------------------------+
                                               | + getDescription()       |
                                               | + isTerminal()           |
                                               | + canTransitionTo(next)  |
                                               +---------------------------+
                                                            ^
                                            implements      |      implements
                          +--------------------+------------+------------+--------------------+
                          |                    |                         |                     |
              +----------------------+ +-----------------+  +--------------------+ +------------------------+
              | PendingReviewState   | | ResolvedState   |  | ArchivedState      | | AutoRecoveredState      |
              +----------------------+ +-----------------+  +--------------------+ +------------------------+
              | isTerminal(): false  | | isTerminal():   |  | isTerminal(): true | | isTerminal(): true      |
              | canTransitionTo:     | |   true           |  | canTransitionTo:   | | canTransitionTo:        |
              |  Pending/Resolved/   | | canTransitionTo:|  |  Archived only     | |  AutoRecovered only     |
              |  Archived/AutoRecov. | |  Resolved only  |  |  (self only)       | |  (self only)             |
              |  (own instanceof     | |  (self only)     |  |                    | |                          |
              |   chain)             | |                   |  |                    | |                          |
              +----------------------+ +-----------------+  +--------------------+ +------------------------+
```

---

## The players

- **`IDLQState` (interface — State)** — the shared contract every lifecycle stage implements: `getDescription()`, `isTerminal()`, `canTransitionTo(IDLQState)`. It declares *what* every state must answer, never *how*.
- **`PendingReviewState` / `ResolvedState` / `ArchivedState` / `AutoRecoveredState` (concrete States, package `state/concrete`)** — one class per DLQ lifecycle stage. Each overrides `canTransitionTo` with its own, independently written body — `PendingReviewState` checks an `instanceof` chain against all four legal successors, while the three terminal states each check `instanceof` against only their own type. No shared method body, no shared data structure — this is what makes the dispatch genuinely polymorphic rather than a data lookup.
- **`DLQRecord` (Context)** — the domain object that carries a current `IDLQState` reference; it never asks "which stage am I in" — it calls `state.canTransitionTo(nextState)` and either advances or throws, trusting the currently-held object to know its own rules.
- **`StateDesignPattern` (Client / Driver)** — the `main` class that wires a `DLQRecord`, triggers a valid transition, attempts an invalid one, demonstrates a self-transition, and queries `isTerminal()` on two state objects.

---

## Code walkthrough — every line explained

### `IDLQState.java` (the State interface)

```java
package com.realusecase.patterns.state;

public interface IDLQState {

	String getDescription();

	boolean isTerminal();

	boolean canTransitionTo(IDLQState nextState);

}
```

Line by line:

- `package com.realusecase.patterns.state;` — places the interface in the `state` package, alongside the context (`DLQRecord`) and above the `state.concrete` sub-package that holds the implementations.
- *(blank line)* — visual separation.
- `public interface IDLQState {` — opens the interface declaration; `public` so both the context and the client can reference it; `interface` (rather than an abstract class) is chosen because there is no shared field or shared method body to inherit — every method is genuinely different per implementer, so there is nothing to factor upward.
- *(blank line)* — visual separation.
- `String getDescription();` — declares the accessor every state must provide for its human-readable label; no implementation here, each concrete class supplies its own literal.
- *(blank line)* — visual separation.
- `boolean isTerminal();` — declares the predicate that answers "does this stage have any legal successor other than itself"; each concrete class answers this with a hard-coded `true`/`false` literal rather than computing it from data.
- *(blank line)* — visual separation.
- `boolean canTransitionTo(IDLQState nextState);` — declares the core State-pattern guard method; the parameter is typed `IDLQState`, not any concrete class, so the interface stays decoupled from its implementers; `DLQRecord.transitionTo` calls this method on whichever object it currently holds, and the JVM dispatches to the matching override.
- *(blank line)* — visual separation.
- `}` — closes the interface body.

---

### `state/concrete/PendingReviewState.java`

```java
package com.realusecase.patterns.state.concrete;

import com.realusecase.patterns.state.IDLQState;

public class PendingReviewState implements IDLQState {

	@Override
	public String getDescription() {
		return "Waiting for manual review";
	}

	@Override
	public boolean isTerminal() {
		return false;
	}

	@Override
	public boolean canTransitionTo(IDLQState nextState) {
		return nextState instanceof PendingReviewState
				|| nextState instanceof ResolvedState
				|| nextState instanceof ArchivedState
				|| nextState instanceof AutoRecoveredState;
	}

	@Override
	public String toString() {
		return "PENDING_REVIEW";
	}
}
```

Line by line:

- `package com.realusecase.patterns.state.concrete;` — places every concrete state one level under `state`, in its own sub-package, exactly mirroring the sibling `Behavioral/State_Design_Pattern`'s `states/concrete` layout; this keeps the interface and its implementers visually and physically separated.
- *(blank line)* — visual separation.
- `import com.realusecase.patterns.state.IDLQState;` — brings the interface into scope from the parent package so it can be implemented and referenced by simple name.
- *(blank line)* — visual separation.
- `public class PendingReviewState implements IDLQState {` — opens the class; `public` so `DLQRecord` and the client can construct it; `implements IDLQState` is the polymorphism hook — this class must supply real bodies for all three interface methods.
- *(blank line)* — visual separation.
- `@Override` — documents intent to the compiler and reader: the following method satisfies an interface method, catching typos (a misspelled method name would fail to compile).
- `public String getDescription() {` — opens the accessor.
- `return "Waiting for manual review";` — returns this stage's literal description; unlike the old enum, this is not read from a constructor-assigned field — it is a direct return statement, one per class.
- `}` — closes `getDescription`.
- *(blank line)* — visual separation.
- `@Override` — see above.
- `public boolean isTerminal() {` — opens the predicate.
- `return false;` — `PENDING_REVIEW` is the only non-terminal stage; a hard-coded literal, not a computed emptiness check on a collection.
- `}` — closes `isTerminal`.
- *(blank line)* — visual separation.
- `@Override` — see above.
- `public boolean canTransitionTo(IDLQState nextState) {` — opens the guard method; this is where the real behavioural difference between classes lives.
- `return nextState instanceof PendingReviewState` — starts a boolean expression; `instanceof` inspects the *runtime class* of the object passed in, which is how this class recognises a self-transition without an equality operator.
- `|| nextState instanceof ResolvedState` — allows advancing to `ResolvedState`; note this class must know about its sibling classes by name — that coupling is the price of true polymorphic behaviour (each state's legal-successor list is written as code, not read from shared data).
- `|| nextState instanceof ArchivedState` — allows advancing to `ArchivedState`.
- `|| nextState instanceof AutoRecoveredState;` — allows advancing to `AutoRecoveredState`; the four-way `instanceof` chain is the exact behavioural equivalent of the old `Set<String> allowedNext` lookup, but expressed as code inside this one class rather than as shared data read by a shared method.
- `}` — closes `canTransitionTo`.
- *(blank line)* — visual separation.
- `@Override` — `toString()` overrides `Object.toString()`, not an `IDLQState` interface method, but is annotated the same way for consistency and to catch signature mistakes.
- `public String toString() {` — opens the override.
- `return "PENDING_REVIEW";` — returns the display name used wherever an `IDLQState` is concatenated into a string (`println`, exception messages); this is what makes `record.getState()` print `PENDING_REVIEW` instead of a default `Object.toString()` like `PendingReviewState@1b6d3586`.
- `}` — closes `toString`.
- `}` — closes the class body.

---

### `state/concrete/ResolvedState.java`

```java
package com.realusecase.patterns.state.concrete;

import com.realusecase.patterns.state.IDLQState;

public class ResolvedState implements IDLQState {

	@Override
	public String getDescription() {
		return "Successfully resolved";
	}

	@Override
	public boolean isTerminal() {
		return true;
	}

	@Override
	public boolean canTransitionTo(IDLQState nextState) {
		return nextState instanceof ResolvedState;
	}

	@Override
	public String toString() {
		return "RESOLVED";
	}
}
```

Line by line (only what differs from `PendingReviewState` in behaviour is called out; the mechanical role of `package`, `import`, class-opening, and `@Override` lines is identical to above):

- `getDescription()` returns `"Successfully resolved"` — this stage's own literal.
- `isTerminal()` returns `true` — `RESOLVED` is a terminal stage: once a DLQ record is marked resolved, its lifecycle is over.
- `canTransitionTo(IDLQState nextState)` returns `nextState instanceof ResolvedState` — a *single-term* check, not a chain; this class recognises exactly one legal successor: itself. This is the self-transition-only rule, written as this class's own code rather than as an empty-set-plus-equality check shared with other terminal states.
- `toString()` returns `"RESOLVED"` — the display name for this stage.

---

### `state/concrete/ArchivedState.java`

```java
package com.realusecase.patterns.state.concrete;

import com.realusecase.patterns.state.IDLQState;

public class ArchivedState implements IDLQState {

	@Override
	public String getDescription() {
		return "Archived without resolution";
	}

	@Override
	public boolean isTerminal() {
		return true;
	}

	@Override
	public boolean canTransitionTo(IDLQState nextState) {
		return nextState instanceof ArchivedState;
	}

	@Override
	public String toString() {
		return "ARCHIVED";
	}
}
```

Structurally identical to `ResolvedState` — implements the same interface, same terminal shape — but every method body is this class's own, independently written code:

- `getDescription()` returns `"Archived without resolution"`.
- `isTerminal()` returns `true` — an archived record has no further legal move except staying archived.
- `canTransitionTo(IDLQState nextState)` returns `nextState instanceof ArchivedState` — only a self-transition is legal; this is why, later, `record.transitionTo(new PendingReviewState())` from an `ArchivedState` fails and `record.transitionTo(new ArchivedState())` succeeds.
- `toString()` returns `"ARCHIVED"`.

---

### `state/concrete/AutoRecoveredState.java`

```java
package com.realusecase.patterns.state.concrete;

import com.realusecase.patterns.state.IDLQState;

public class AutoRecoveredState implements IDLQState {

	@Override
	public String getDescription() {
		return "Automatically recovered";
	}

	@Override
	public boolean isTerminal() {
		return true;
	}

	@Override
	public boolean canTransitionTo(IDLQState nextState) {
		return nextState instanceof AutoRecoveredState;
	}

	@Override
	public String toString() {
		return "AUTO_RECOVERED";
	}
}
```

Same shape again, same independence of code:

- `getDescription()` returns `"Automatically recovered"`.
- `isTerminal()` returns `true` — once a self-healing pipeline has recovered the record, the case is closed.
- `canTransitionTo(IDLQState nextState)` returns `nextState instanceof AutoRecoveredState` — self-transition only.
- `toString()` returns `"AUTO_RECOVERED"`.

---

### `DLQRecord.java` (the Context)

```java
package com.realusecase.patterns.state;

import com.realusecase.patterns.state.concrete.PendingReviewState;

public class DLQRecord {

	private final String id;
	private IDLQState state = new PendingReviewState();

	public DLQRecord(String id) {
		this.id = id;
	}

	public String getId() {
		return id;
	}

	public IDLQState getState() {
		return state;
	}

	public void transitionTo(IDLQState nextState) {
		if (!state.canTransitionTo(nextState)) {
			throw new IllegalStateException(
					"Illegal DLQ status transition: " + state + " -> " + nextState);
		}
		state = nextState;
	}
}
```

Line by line:

- `package com.realusecase.patterns.state;` — same package as the `IDLQState` interface, so `DLQRecord` can reference it without an import.
- *(blank line)* — visual separation.
- `import com.realusecase.patterns.state.concrete.PendingReviewState;` — the one concrete state the context needs to know about directly: the initial state every new record starts in; this is the only import needed because every other state arrives as a parameter typed `IDLQState`.
- *(blank line)* — visual separation.
- `public class DLQRecord {` — opens the class; this is the **Context** in the State pattern — it holds the current state and forwards behaviour to it.
- *(blank line)* — visual separation before fields.
- `private final String id;` — an immutable identifier for the record; unchanged from the previous design.
- `private IDLQState state = new PendingReviewState();` — the field is now typed `IDLQState` (the interface), not a concrete class — this is what allows the field to hold *any* implementer and lets `canTransitionTo` dispatch polymorphically; it is initialised to a freshly constructed `PendingReviewState` object, so every new DLQ record starts its lifecycle awaiting manual review, same as before.
- *(blank line)* — visual separation.
- `public DLQRecord(String id) {` — opens the constructor; unchanged in shape from the previous design.
- `this.id = id;` — assigns the parameter to the final field.
- `}` — closes the constructor.
- *(blank line)* — visual separation.
- `public String getId() {` — opens the id accessor.
- `return id;` — returns the identifier.
- `}` — closes `getId`.
- *(blank line)* — visual separation.
- `public IDLQState getState() {` — opens the accessor for the current state object; renamed from `getStatus()` to `getState()` to match the new field name and the State-pattern vocabulary (the field now holds a *state object*, not a *status value*).
- `return state;` — returns the currently referenced `IDLQState` implementer; callers receive an interface reference — they can call `getDescription()`, `isTerminal()`, or print it (which invokes the concrete class's `toString()`), but they cannot see which concrete class it is without an `instanceof` check.
- `}` — closes `getState`.
- *(blank line)* — visual separation.
- `public void transitionTo(IDLQState nextState) {` — opens the sole method through which callers advance the state; the parameter is `IDLQState`, so any concrete state object — including a brand-new one the client just constructed — can be passed in.
- `if (!state.canTransitionTo(nextState)) {` — this is the polymorphic delegation at the heart of the pattern: `state` is an `IDLQState`-typed field, but at runtime it references one specific concrete object (a `PendingReviewState`, an `ArchivedState`, etc.); the JVM looks up that object's *actual* class and calls *its* `canTransitionTo` override — a `DLQRecord` in `ArchivedState` and a `DLQRecord` in `PendingReviewState` execute genuinely different machine code on this exact same line.
- `throw new IllegalStateException(` — throws an unchecked exception, unchanged rationale from the previous design: illegal transitions are programming or upstream data errors, not expected recoverable conditions.
- `"Illegal DLQ status transition: " + state + " -> " + nextState);` — builds the diagnostic message; `state` and `nextState` are concatenated via their `toString()` overrides, so the message reads `ARCHIVED -> PENDING_REVIEW` exactly as before, even though `state` is now an object reference, not an enum constant.
- `}` — closes the `if`-block.
- `state = nextState;` — advances the state by reassigning the field to reference the new object; this is the only line that mutates `state`; after this line, every future `canTransitionTo` call dispatches to the newly assigned object's own override — this is literally the object "changing its class" from the outside observer's point of view, which is the textbook description of the State pattern's effect.
- `}` — closes `transitionTo`.
- `}` — closes the class body.

---

### `StateDesignPattern.java` (the Client)

```java
package com.realusecase.patterns;

import com.realusecase.patterns.state.DLQRecord;
import com.realusecase.patterns.state.concrete.ArchivedState;
import com.realusecase.patterns.state.concrete.PendingReviewState;

public class StateDesignPattern {

	public static void main(String[] args) {
		DLQRecord record = new DLQRecord("dlq-1");
		System.out.println(record.getId() + " status: " + record.getState());

		record.transitionTo(new ArchivedState());
		System.out.println("after archive: " + record.getState());

		try {
			record.transitionTo(new PendingReviewState());
		} catch (IllegalStateException e) {
			System.out.println("rejected: " + e.getMessage());
		}

		record.transitionTo(new ArchivedState());
		System.out.println("self transition ok: " + record.getState());
		System.out.println("PENDING_REVIEW terminal: " + new PendingReviewState().isTerminal()
				+ ", ARCHIVED terminal: " + new ArchivedState().isTerminal());
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — declares the driver class in the parent package, separated from the state types.
- *(blank line)* — visual separation.
- `import com.realusecase.patterns.state.DLQRecord;` — brings the context class into scope.
- `import com.realusecase.patterns.state.concrete.ArchivedState;` — brings the concrete `ArchivedState` class into scope; the client now imports concrete state classes directly, because with no enum left, constructing a target state means calling `new` on one of these classes.
- `import com.realusecase.patterns.state.concrete.PendingReviewState;` — brings the concrete `PendingReviewState` class into scope for the same reason.
- *(blank line)* — visual separation.
- `public class StateDesignPattern {` — opens the driver class; `public` is required for the JVM to locate the entry point.
- *(blank line)* — visual separation.
- `public static void main(String[] args) {` — the JVM entry point.
- `DLQRecord record = new DLQRecord("dlq-1");` — creates a single DLQ record with id `"dlq-1"`; after construction, `record.state` references a freshly constructed `PendingReviewState`.
- `System.out.println(record.getId() + " status: " + record.getState());` — prints the initial state; string concatenation invokes `PendingReviewState.toString()`, which returns `"PENDING_REVIEW"`.
- *(blank line)* — visual separation.
- `record.transitionTo(new ArchivedState());` — constructs a brand-new `ArchivedState` object and attempts to transition to it; inside `transitionTo`, `state` (a `PendingReviewState`) has its `canTransitionTo` called with this new `ArchivedState` as the argument; `PendingReviewState`'s `instanceof` chain includes `ArchivedState`, so it returns `true`, and `state` is reassigned to reference the new `ArchivedState` object.
- `System.out.println("after archive: " + record.getState());` — confirms the transition succeeded by printing the new state's `toString()`, `"ARCHIVED"`.
- *(blank line)* — visual separation.
- `try {` — opens a try-block to catch the expected rejection on an illegal transition.
- `record.transitionTo(new PendingReviewState());` — constructs a new `PendingReviewState` object and attempts to move to it; `state` is currently the `ArchivedState` from the previous step, so `ArchivedState.canTransitionTo` executes — its single-term check `nextState instanceof ArchivedState` evaluates `false` because the argument is a `PendingReviewState`; `transitionTo` throws `IllegalStateException`.
- `} catch (IllegalStateException e) {` — catches the specific unchecked exception `transitionTo` throws on illegal moves.
- `System.out.println("rejected: " + e.getMessage());` — prints the rejection message built inside `transitionTo`, which reads `Illegal DLQ status transition: ARCHIVED -> PENDING_REVIEW` because both operands print via their own `toString()` overrides.
- `}` — closes the try-catch block.
- *(blank line)* — visual separation.
- `record.transitionTo(new ArchivedState());` — attempts a self-transition; `state` is still the `ArchivedState` from two steps ago; a brand-new `ArchivedState` object is passed as the argument; `ArchivedState.canTransitionTo` evaluates `nextState instanceof ArchivedState` — `true`, because the check is by *type*, not by object identity, so a *different* `ArchivedState` instance still satisfies it; `state` is reassigned to this new object.
- `System.out.println("self transition ok: " + record.getState());` — confirms the self-transition was accepted; prints `"ARCHIVED"`.
- `System.out.println("PENDING_REVIEW terminal: " + new PendingReviewState().isTerminal()` — starts a two-part print; constructs a throwaway `PendingReviewState` purely to query `isTerminal()`, which returns the hard-coded `false` from that class's own override — no dependency on `record`'s current state at all.
- `+ ", ARCHIVED terminal: " + new ArchivedState().isTerminal());` — continues the string; constructs a throwaway `ArchivedState` and queries `isTerminal()`, returning the hard-coded `true` from that class's override; the closing `)` closes `println`, and `;` ends the statement.
- `}` — closes the `main` method body.
- `}` — closes the `StateDesignPattern` class body.

---

## Why these design decisions

**Why the State pattern at all?**
A naive implementation would place a `switch` or a long `if-else` chain inside `DLQRecord.transitionTo`, enumerating every legal pair.
Adding a new status would require editing that switch in at least two places.
The State pattern inverts this: each stage is its own authority on where it can go, so adding a new stage means adding one new class implementing `IDLQState` — no existing state class changes.

**Why was this rewritten from an enum to a class-per-state design?**
The previous version (`DLQStatus`, a single enum) *looked* like the State pattern because each constant carried different data (`allowedNext`), but every constant executed the exact same method bodies — `canTransitionTo` and `terminal()` were single pieces of code, shared by all four constants, that branched only by reading a per-constant `Set<String>` field. That is data-driven variation, not polymorphic dispatch: there was exactly one `canTransitionTo(DLQStatus)` method body in the whole program. Genuine GoF State requires each state to be its own class/object implementing a common interface, with the context delegating to whichever object it currently holds and each object running *different code*, not different data through the same code. This rewrite gives every DLQ lifecycle stage its own class (`PendingReviewState`, `ResolvedState`, `ArchivedState`, `AutoRecoveredState`) implementing `IDLQState`, each with an independently written `canTransitionTo` body — a four-way `instanceof` chain in `PendingReviewState`, a single-term self-check in each of the three terminal classes. `DLQRecord.transitionTo` now calls `state.canTransitionTo(nextState)` where `state` is declared as the `IDLQState` interface type — the JVM's virtual dispatch decides, at runtime, whose code actually runs. This is structurally identical to this repository's canonical GoF cousin, `Behavioral/State_Design_Pattern`, which models a traffic light with `ITrafficLightState` + `RedLightState`/`GreenLightState`/`YellowLightState`.

**Why an interface (`IDLQState`) rather than an abstract class?**
There is no shared field and no shared method body to hoist into a common superclass — every method genuinely differs per state. An interface expresses exactly that: a contract with zero shared implementation, forcing every concrete class to supply its own logic. (Contrast this with the sibling `Factory_Design__Pattern`, where the abstract creator *does* share a real algorithm across subclasses (`render()`) — that shared code is why that module uses an abstract class instead of an interface.)

**Why does each concrete state construct its `instanceof` checks against sibling classes by name, instead of some shared lookup?**
That direct, per-class coupling to named sibling classes is intentional and is exactly what distinguishes this from the old data-driven design: each state's rules are its own code, not a shared algorithm parameterized by data. The cost is that the four classes must be compiled together and each transition rule is visible only by reading that one class — which is an acceptable, explicit trade-off for a small, fixed set of lifecycle stages.

**Why does `canTransitionTo` use `instanceof` rather than object-identity (`==`) or a `name()`-style comparison?**
There is no longer a `name()` method (no enum), and `==` would only work if the exact same object instance were compared, which the design does not guarantee (the client constructs fresh state objects for each transition, e.g. `new ArchivedState()`). `instanceof` checks the runtime *type* of the argument, which is exactly "is the target the same kind of state as this one," independent of object identity — this is what makes `record.transitionTo(new ArchivedState())` succeed as a self-transition even though it is a *different* `ArchivedState` object each time.

**Why does `toString()` matter here?**
`DLQRecord.transitionTo`'s exception message and every `println` in the client concatenate `IDLQState` references directly into strings. Without an overridden `toString()`, every concrete class would fall back to `Object.toString()` (e.g. `PendingReviewState@1b6d3586`), which would break both the human-readable output and the exact wording of exception messages that downstream code or logs might match on. Each concrete class overrides `toString()` to return its own status name, replicating what `Enum.toString()` used to give for free.

**Why `IllegalStateException` rather than a checked exception?**
Unchanged rationale from the previous design: illegal state transitions are programming errors or upstream data errors, not expected recoverable conditions, so an unchecked exception is idiomatic.

**Trade-offs:**
- The class-per-state design has more files (one interface + four classes instead of one enum) and requires each state class to explicitly `import` its siblings for the `instanceof` checks — more boilerplate than a single enum with per-constant data.
- Losing the enum also loses `values()`, `ordinal()`, `EnumMap`/`EnumSet` support, and switch-on-enum syntax; none of those were used here, but a caller who wanted to iterate "all possible states" would need to maintain that list separately (e.g. a small registry class), whereas `DLQStatus.values()` gave it for free.
- In exchange, every state's behaviour is now independently testable, independently extensible (a new stage with a side effect on entry, for example, just overrides more of the interface or adds new methods to it), and dispatch is genuinely polymorphic — the property this module exists to demonstrate.

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. `new DLQRecord("dlq-1")` constructs a record; `id = "dlq-1"`, `state` references a new `PendingReviewState` object.
2. `println` prints the id and initial state: `record.getState()` returns that `PendingReviewState`, whose `toString()` returns `"PENDING_REVIEW"` → `dlq-1 status: PENDING_REVIEW`.
3. `transitionTo(new ArchivedState())` — inside: `state.canTransitionTo(nextState)` dispatches to `PendingReviewState.canTransitionTo`; its `instanceof` chain includes `ArchivedState` → returns `true`. Guard passes. `state` is reassigned to reference the new `ArchivedState` object.
4. `println` prints: `after archive: ARCHIVED` (via `ArchivedState.toString()`).
5. `transitionTo(new PendingReviewState())` — inside: `state.canTransitionTo(nextState)` now dispatches to `ArchivedState.canTransitionTo`; its single-term check `nextState instanceof ArchivedState` evaluates `false` (the argument is a `PendingReviewState`). Guard fails. `IllegalStateException` thrown with message `"Illegal DLQ status transition: ARCHIVED -> PENDING_REVIEW"` (both operands stringified via their own `toString()`).
6. `catch` block prints: `rejected: Illegal DLQ status transition: ARCHIVED -> PENDING_REVIEW`.
7. `transitionTo(new ArchivedState())` — inside: `state` is still the `ArchivedState` from step 3; dispatches to `ArchivedState.canTransitionTo`; the new argument is also an `ArchivedState` instance, so `nextState instanceof ArchivedState` → `true`. Guard passes. `state` is reassigned to this new `ArchivedState` object (a different object, same type).
8. `println` prints: `self transition ok: ARCHIVED`.
9. `new PendingReviewState().isTerminal()` — constructs a fresh, unrelated `PendingReviewState` and calls its override directly; returns the hard-coded `false`.
10. `new ArchivedState().isTerminal()` — constructs a fresh, unrelated `ArchivedState` and calls its override directly; returns the hard-coded `true`.
11. `println` prints: `PENDING_REVIEW terminal: false, ARCHIVED terminal: true`.

---

## Expected output

Captured from a real run (`JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile` followed by running `com.realusecase.patterns.StateDesignPattern`):

```
dlq-1 status: PENDING_REVIEW
after archive: ARCHIVED
rejected: Illegal DLQ status transition: ARCHIVED -> PENDING_REVIEW
self transition ok: ARCHIVED
PENDING_REVIEW terminal: false, ARCHIVED terminal: true
```

This is byte-for-byte identical to the output of the previous enum-based implementation — the rewrite changes *how* the behaviour is achieved (polymorphic dispatch instead of a shared method reading per-constant data), not *what* the behaviour is.

---

## How to run

```bash
# from the module root
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean package -f pom.xml

JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp target/classes com.realusecase.patterns.StateDesignPattern
```

If the parent reactor POM is needed for the offline build:

```bash
# from the repo root (parent pom.xml)
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean package -pl RealUseCase_Behavioral/RealUseCase_State_Design_Pattern

JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp RealUseCase_Behavioral/RealUseCase_State_Design_Pattern/target/classes \
     com.realusecase.patterns.StateDesignPattern
```

---

## Other real-world problems this pattern can solve

| Domain | States | Illegal transition example |
|---|---|---|
| **Order lifecycle** | `CREATED -> PAID -> SHIPPED -> DELIVERED -> REFUNDED` | `DELIVERED -> CREATED` |
| **CI/CD pipeline job** | `QUEUED -> RUNNING -> SUCCESS / FAILED -> RETRYING` | `SUCCESS -> RUNNING` |
| **Ticket / issue tracker** | `OPEN -> IN_PROGRESS -> IN_REVIEW -> CLOSED -> REOPENED` | `CLOSED -> IN_REVIEW` |
| **Payment transaction** | `INITIATED -> AUTHORISED -> CAPTURED -> REFUNDED / VOIDED` | `REFUNDED -> CAPTURED` |
| **Document approval** | `DRAFT -> SUBMITTED -> APPROVED / REJECTED -> PUBLISHED` | `PUBLISHED -> DRAFT` |
| **User account** | `ACTIVE -> SUSPENDED -> BANNED` | `BANNED -> ACTIVE` |
| **Network connection** | `CONNECTING -> CONNECTED -> DISCONNECTING -> DISCONNECTED` | `DISCONNECTED -> DISCONNECTING` |

In every case the pattern delivers the same benefit: each state is its own class owning its own outgoing edges via real code, no central switch statement exists, and adding a new state never requires touching existing state classes — only adding one new class and, where relevant, one new `instanceof` branch in the states that should legally reach it.
