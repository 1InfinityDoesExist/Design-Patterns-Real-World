# Strategy Design Pattern (Behavioral)

Swap algorithms — or query-clause builders — at runtime by storing each one as a first-class object behind a common interface, held by a real Context that delegates to it.

---

## Intent

The Strategy pattern defines a family of algorithms, encapsulates each one as its own class, and makes them interchangeable. A **Context** object holds a reference to whichever strategy is currently assigned and delegates the varying work to it through the strategy's interface. The context never knows which concrete strategy it holds — it only knows the interface — so the algorithm can be swapped at runtime (via a setter or a new constructor call) without changing the context's code, and new algorithms can be added by writing a new class, not by editing existing ones.

This module models a **query-criteria builder** — the kind of component that sits inside an ORM, a rule engine, or a search API. Given a field name, a comparison "verb" (equals, greater-than, less-than, membership), and a value, it must produce a clause string (`age = 18`, `age > 18`, …). The comparison logic is exactly the part of the system that Strategy is designed to isolate: each comparison is captured as its own class implementing a shared interface, and a `CriteriaFilterContext` holds and swaps between them.

---

## How it mirrors production code

Spring Data MongoDB's real `Criteria` API (`where("age").is(18)`, `.gt(18)`, `.lt(18)`, `.in(list)`) is the direct inspiration for the `Criteria` class in this module — the method names `is`/`gt`/`lt`/`in` deliberately match that convention. In a production query-builder, the *choice* of comparison to apply — equals, greater-than, less-than, membership — is exactly the kind of decision that benefits from Strategy: a search API, an ORM's `Specification` layer, or an Elasticsearch `QueryBuilder` dispatcher all need to turn an incoming operator (from a URL query parameter, a JSON filter payload, or a rule-engine condition) into the correct clause-building behavior, selected and possibly re-selected as different parts of a filter chain are evaluated. Modeling that selection as an `IComparisonStrategy` reference held by a `CriteriaFilterContext` — rather than a giant `switch` — means adding a new comparison (`NOT_EQUAL`, `BETWEEN`, `LIKE`) is a matter of writing one new class; nothing that already works has to be touched or re-tested.

---

## How the pattern works

| Role | Responsibility |
|---|---|
| **Strategy interface** | `IComparisonStrategy` — declares the one operation every concrete comparison must provide: `apply(Criteria, Object)`. |
| **Concrete strategies** | `EqualToComparisonStrategy`, `GreaterThanComparisonStrategy`, `LessThanComparisonStrategy`, `InComparisonStrategy` — one named class per comparison operator, each delegating to the matching `Criteria` builder method. |
| **Context** | `CriteriaFilterContext` — holds an `IComparisonStrategy` field, accepts one through its constructor, exposes a setter to swap it at runtime, and delegates `filter(...)` calls to whichever strategy it currently holds. |
| **Data carrier** | `Criteria` — holds the field name and the clause string being built; exposes fluent builder methods that the strategies call. |

---

## UML class diagram (ASCII)

```
              <<interface>> IComparisonStrategy
              +--------------------------------+
              | +apply(criteria, value)        |
              |   : Criteria                   |
              +----------------^----------------+
                                | implements
      +--------------+----------+----------+--------------+
      |              |                     |               |
+-----+--------+ +---+-------------+ +-----+-----------+ +-+----------------+
|EqualTo       | |GreaterThan      | |LessThan          | |In                |
|ComparisonStr.| |ComparisonStr.   | |ComparisonStrategy| |ComparisonStrategy|
+--------------+ +-----------------+ +------------------+ +------------------+
 apply()          apply()             apply()               apply()
 → criteria.is()   → criteria.gt()     → criteria.lt()        → criteria.in()

                                ^
                                | holds (1) — swappable at runtime
                                |
              +-----------------------------------+
              |        CriteriaFilterContext       |
              |-------------------------------------|
              | -comparisonStrategy: IComparisonStr.|
              |-------------------------------------|
              | +CriteriaFilterContext(strategy)    |
              | +setComparisonStrategy(strategy)    |
              | +filter(criteria, value): Criteria  |
              +-----------------------------------+
                                |  delegates to comparisonStrategy.apply(...)
                                v
                     +-------------------+
                     |     Criteria      |
                     |-------------------|
                     | -field : String   |
                     | -clause: String   |
                     |-------------------|
                     | +is(value)        |
                     | +gt(value)        |
                     | +lt(value)        |
                     | +in(value)        |
                     | +toString()       |
                     +-------------------+

           StrategyDesignPattern (main entry point / client)
           constructs a CriteriaFilterContext, calls filter(...),
           then swaps the strategy with setComparisonStrategy(...)
```

---

## The players

- **`IComparisonStrategy`** — The Strategy interface. Declares `apply(Criteria criteria, Object value) : Criteria`, the single operation every comparison must implement. This is the abstraction the context depends on; it never depends on a concrete strategy class.
- **`EqualToComparisonStrategy` / `GreaterThanComparisonStrategy` / `LessThanComparisonStrategy` / `InComparisonStrategy`** — Four named concrete strategy classes living in `strategy/concrete`, one per comparison operator. Each is a small, independently-instantiable object whose entire job is to call the matching `Criteria` builder method.
- **`CriteriaFilterContext`** — The Context. It is the object that genuinely *holds* an `IComparisonStrategy` reference in a field, receives one via its constructor, exposes `setComparisonStrategy(...)` to reassign that reference at runtime, and delegates all real work (`filter(...)`) to whatever strategy it is currently holding. This is the piece the previous design was missing entirely.
- **`Criteria`** — Unchanged from the previous design. The mutable data object passed to every strategy. It holds the field name and accumulates the rendered clause string through fluent builder methods (`is`, `gt`, `lt`, `in`) that mirror Spring Data MongoDB's real `Criteria` API. The strategies call those methods rather than producing strings themselves.
- **`StrategyDesignPattern`** — The entry point (`main`). It demonstrates the pattern by constructing a `CriteriaFilterContext` with one strategy, calling `filter(...)`, then reassigning the context's strategy at runtime with `setComparisonStrategy(...)` and calling `filter(...)` again — proving the same context object produces different behavior depending on which strategy it currently holds.

---

## Code walkthrough — every line explained

### `IComparisonStrategy.java`

```java
package com.realusecase.patterns.strategy;

public interface IComparisonStrategy {

	Criteria apply(Criteria criteria, Object value);

}
```

- `package com.realusecase.patterns.strategy;` — Declares that this type belongs to the `com.realusecase.patterns.strategy` package, the same package that holds `Criteria` and `CriteriaFilterContext` — the three types that together form the reusable pattern machinery, as opposed to the concrete strategies (which live one level deeper, in `strategy.concrete`) and the client (which lives one level up, in `patterns`).
- *(blank line)* — Separator between the package declaration and the type declaration, per Java convention.
- `public interface IComparisonStrategy {` — Declares a `public` interface named `IComparisonStrategy`. This **is the Strategy interface** of the pattern: it names the one behavior every comparison operator must supply, and it is the only type `CriteriaFilterContext` is coupled to. Using an interface (not an abstract class) is deliberate — there is no shared state or shared implementation between comparisons, only a shared contract, so an interface is the minimal, correct abstraction.
- `Criteria apply(Criteria criteria, Object value);` — Declares the single abstract method every concrete strategy must implement. It takes the `Criteria` object to mutate and the `value` to compare against, and returns a `Criteria` (the same, mutated instance) so that callers can chain or immediately print the result. There is no `public`/`abstract` modifier because interface methods are implicitly `public abstract` — writing them out would be redundant.
- `}` — Closes the interface body.

---

### `strategy/concrete/EqualToComparisonStrategy.java`

```java
package com.realusecase.patterns.strategy.concrete;

import com.realusecase.patterns.strategy.IComparisonStrategy;
import com.realusecase.patterns.strategy.Criteria;

public class EqualToComparisonStrategy implements IComparisonStrategy {

	@Override
	public Criteria apply(Criteria criteria, Object value) {
		return criteria.is(value);
	}
}
```

- `package com.realusecase.patterns.strategy.concrete;` — Places all four concrete strategies in their own sub-package, one level under `strategy`. Separating "the contract and its data carrier" (`strategy`) from "the interchangeable implementations of that contract" (`strategy.concrete`) is a common Java convention (mirrored by the GoF sibling module's `strategy.concreteStrategy` package) that keeps the abstraction and its implementations easy to tell apart at a glance.
- `import com.realusecase.patterns.strategy.IComparisonStrategy;` — Brings the Strategy interface into scope from the parent package so this class can `implements` it.
- `import com.realusecase.patterns.strategy.Criteria;` — Brings `Criteria` into scope so it can appear as a parameter and return type.
- *(blank line)* — Separator.
- `public class EqualToComparisonStrategy implements IComparisonStrategy {` — Declares a `public` concrete class that `implements IComparisonStrategy`. This **is one concrete Strategy** — a named, independently instantiable object representing the "equals" comparison. Unlike the old design's anonymous lambda, this class has its own identity: it can be referenced by type, checked with `instanceof`, subclassed, unit-tested in isolation, or serialized as configuration (e.g., `"EQUAL" -> EqualToComparisonStrategy.class`) without ever touching `CriteriaFilterContext`.
- `@Override` — Signals that the following method implements a method declared in the interface. The compiler verifies the signature matches exactly, catching typos immediately.
- `public Criteria apply(Criteria criteria, Object value) {` — Implements the interface method. `public` is required because interface methods cannot be implemented with weaker visibility.
- `return criteria.is(value);` — The entire algorithm: delegate straight to `Criteria.is(value)`, which sets the clause to `"<field> = <value>"` and returns the same, now-mutated `Criteria` instance. This one line is functionally identical to the old design's `(criteria, value) -> criteria.is(value)` lambda — the difference is that it now lives inside a real class with a name, not an anonymous function stored as a map value.
- `}` — Closes the `apply` method body.
- `}` — Closes the class body.

`GreaterThanComparisonStrategy`, `LessThanComparisonStrategy`, and `InComparisonStrategy` are byte-for-byte the same shape — only the class name and the single delegated call differ:

```java
public class GreaterThanComparisonStrategy implements IComparisonStrategy {
	@Override
	public Criteria apply(Criteria criteria, Object value) {
		return criteria.gt(value);
	}
}
```

```java
public class LessThanComparisonStrategy implements IComparisonStrategy {
	@Override
	public Criteria apply(Criteria criteria, Object value) {
		return criteria.lt(value);
	}
}
```

```java
public class InComparisonStrategy implements IComparisonStrategy {
	@Override
	public Criteria apply(Criteria criteria, Object value) {
		return criteria.in(value);
	}
}
```

- `GreaterThanComparisonStrategy.apply` delegates to `criteria.gt(value)`, producing a clause like `"age > 18"`.
- `LessThanComparisonStrategy.apply` delegates to `criteria.lt(value)`, producing a clause like `"age < 18"`.
- `InComparisonStrategy.apply` delegates to `criteria.in(value)`, producing a clause like `"age in [18, 21]"`.
- All four classes exist as real, complete, independently-usable strategies even though the demo in `StrategyDesignPattern.main` only exercises two of them (`EqualToComparisonStrategy` and `GreaterThanComparisonStrategy`) — exactly as `Criteria` already exposed all four builder methods (`is`, `gt`, `lt`, `in`) before this rewrite, and exactly as a production filter engine would register handlers for every operator it supports even if a given request only uses one or two of them.

---

### `CriteriaFilterContext.java`

```java
package com.realusecase.patterns.strategy;

public class CriteriaFilterContext {

	private IComparisonStrategy comparisonStrategy;

	public CriteriaFilterContext(IComparisonStrategy comparisonStrategy) {
		this.comparisonStrategy = comparisonStrategy;
	}

	public void setComparisonStrategy(IComparisonStrategy comparisonStrategy) {
		this.comparisonStrategy = comparisonStrategy;
	}

	public Criteria filter(Criteria criteria, Object value) {
		return comparisonStrategy.apply(criteria, value);
	}
}
```

- `package com.realusecase.patterns.strategy;` — Places the Context in the same package as `IComparisonStrategy` and `Criteria` — the three types that together form the reusable pattern machinery.
- *(blank line)* — Separator.
- `public class CriteriaFilterContext {` — Declares the **Context** class. This is the piece that was completely absent from the previous design: a real object that owns a reference to an `IComparisonStrategy` and can have that reference swapped out from under it at runtime. It is named `CriteriaFilterContext` (not just `Context`) to keep the domain framing explicit — this context filters criteria — and it structurally mirrors the GoF sibling module's `Calculator` class field-for-field and method-for-method.
- *(blank line)* — Separator before the field.
- `private IComparisonStrategy comparisonStrategy;` — Declares the **one field that makes this a genuine Strategy-pattern Context**: a `private` reference typed as the *interface*, not any concrete class. Because the field's declared type is `IComparisonStrategy`, the context can hold *any* of the four concrete strategies (or any future one) without ever being recompiled or even knowing they exist. This is the structural feature the old `OperatorHandlers` static utility class entirely lacked — it had no instance, and therefore no instance field, to hold a swappable reference in.
- *(blank line)* — Separator.
- `public CriteriaFilterContext(IComparisonStrategy comparisonStrategy) {` — Declares a constructor that takes an initial strategy. This lets a caller wire up the context with a starting behavior at construction time — e.g., `new CriteriaFilterContext(new EqualToComparisonStrategy())`.
- `this.comparisonStrategy = comparisonStrategy;` — Stores the constructor argument into the instance field. `this.` disambiguates the field from the parameter of the same name.
- `}` — Closes the constructor body.
- *(blank line)* — Separator.
- `public void setComparisonStrategy(IComparisonStrategy comparisonStrategy) {` — Declares the setter that lets a caller **reassign the strategy on an already-constructed context**. This is the method that makes "runtime swapping" concrete and observable: calling it changes what the *next* call to `filter(...)` does, without creating a new context and without touching `Criteria`.
- `this.comparisonStrategy = comparisonStrategy;` — Overwrites the field with the new reference. The old strategy object is simply dropped (eligible for garbage collection if nothing else references it); the context now delegates to the new one.
- `}` — Closes the setter body.
- *(blank line)* — Separator.
- `public Criteria filter(Criteria criteria, Object value) {` — Declares the Context's one piece of real behavior — the method a client actually calls to get work done. Its name, `filter`, matches the domain framing (building a filter/criteria clause) rather than a generic name like `execute`, keeping the class self-documenting.
- `return comparisonStrategy.apply(criteria, value);` — **This is the delegation that makes Strategy a real pattern rather than a lookup table.** The context calls `apply` on whatever object `comparisonStrategy` currently references. Because `comparisonStrategy` is declared as the interface type, this call is resolved via dynamic dispatch at runtime: the JVM looks at the *actual* object currently assigned to the field — `EqualToComparisonStrategy`, `GreaterThanComparisonStrategy`, or any other implementer — and invokes that class's `apply` override. The context's source code never changes, yet its behavior changes completely depending on what was last passed to the constructor or `setComparisonStrategy`.
- `}` — Closes the `filter` method body.
- `}` — Closes the `CriteriaFilterContext` class body.

---

### `StrategyDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.strategy.Criteria;
import com.realusecase.patterns.strategy.CriteriaFilterContext;
import com.realusecase.patterns.strategy.concrete.EqualToComparisonStrategy;
import com.realusecase.patterns.strategy.concrete.GreaterThanComparisonStrategy;

public class StrategyDesignPattern {

	public static void main(String[] args) {
		CriteriaFilterContext context = new CriteriaFilterContext(new EqualToComparisonStrategy());
		System.out.println(context.filter(new Criteria("age"), 18));

		context.setComparisonStrategy(new GreaterThanComparisonStrategy());
		System.out.println(context.filter(new Criteria("age"), 18));
	}
}
```

- `package com.realusecase.patterns;` — Places the entry-point class in the parent package, one level above `strategy`, keeping the demo driver separate from the pattern implementation.
- *(blank line)* — Separator.
- `import com.realusecase.patterns.strategy.Criteria;` — Brings `Criteria` into scope so `new Criteria("age")` compiles.
- `import com.realusecase.patterns.strategy.CriteriaFilterContext;` — Brings the Context class into scope.
- `import com.realusecase.patterns.strategy.concrete.EqualToComparisonStrategy;` — Brings the first concrete strategy the client uses into scope. Note the deeper package path (`strategy.concrete`) compared to the old design's flat `strategy` package — the client now explicitly imports named strategy *classes*, not an enum constant.
- `import com.realusecase.patterns.strategy.concrete.GreaterThanComparisonStrategy;` — Brings the second concrete strategy into scope.
- *(blank line)* — Separator.
- `public class StrategyDesignPattern {` — Declares the public top-level class; Java requires the file name to match, so this lives in `StrategyDesignPattern.java`. This class is purely the client/driver — it does not participate in the Strategy structure itself.
- *(blank line)* — Separator.
- `public static void main(String[] args) {` — The JVM entry point: `public` so the launcher can call it, `static` so no instance is needed, `void` because nothing is returned, `String[] args` for unused command-line arguments.
- `CriteriaFilterContext context = new CriteriaFilterContext(new EqualToComparisonStrategy());` — Constructs a **new** `EqualToComparisonStrategy` object (the concrete strategy) and immediately passes it into a **new** `CriteriaFilterContext`. After this line, `context.comparisonStrategy` (internally) references that `EqualToComparisonStrategy` instance. This is the client choosing which algorithm the context starts with — mirroring exactly how the GoF sibling's `main` constructs `new Calculator(new AdditionOperationStrategy())`.
- `System.out.println(context.filter(new Criteria("age"), 18));` — Constructs a fresh `Criteria("age")` (field = `"age"`, clause = `"age"`), then calls `context.filter(criteria, 18)`. Inside `filter`, `comparisonStrategy.apply(criteria, 18)` dispatches to `EqualToComparisonStrategy.apply`, which calls `criteria.is(18)`, setting the clause to `"age = 18"` and returning the same `Criteria` object. `println` calls `Criteria.toString()`, printing `age = 18`.
- *(blank line)* — Separator between the two demonstration blocks.
- `context.setComparisonStrategy(new GreaterThanComparisonStrategy());` — **This is the line that proves the pattern is genuinely dynamic.** The *same* `context` object — not a new one — has its internal `comparisonStrategy` field reassigned to a freshly constructed `GreaterThanComparisonStrategy`. No other state on `context` changes.
- `System.out.println(context.filter(new Criteria("age"), 18));` — A fresh `Criteria("age")` is constructed again, and `context.filter(...)` is called again on the *same* context object as before. This time, `comparisonStrategy.apply(criteria, 18)` dispatches to `GreaterThanComparisonStrategy.apply`, which calls `criteria.gt(18)`, setting the clause to `"age > 18"`. `println` prints `age > 18`. The fact that calling the exact same method (`context.filter(...)`) on the exact same object now produces different behavior — solely because of the intervening `setComparisonStrategy` call — is the observable proof that this is genuine Strategy, not a disguised static dispatch table.
- `}` — Closes the `main` method body.
- `}` — Closes the `StrategyDesignPattern` class body.

---

## Why these design decisions

### Why was this rewritten at all? What was wrong with the enum + `EnumMap`-of-lambdas design?

The previous design (`ComparisonOperator` enum + `OperatorHandlers` static utility holding an `EnumMap<ComparisonOperator, BiFunction<...>>`) produced the right *output*, but it was not structurally the Strategy pattern — it was a **static dispatch table / registry**, closer in shape to a keyed Factory than to GoF Strategy. The tell is this: nowhere in that design did any object **hold a reference to a strategy as a field and delegate to it through dynamic dispatch**. Instead, the client passed an enum key and a value into a static method (`OperatorHandlers.apply(operator, criteria, value)`), which did a map lookup and invoked whatever `BiFunction` it found. There was no Context — no object whose *identity* carried "which algorithm am I currently configured with," and therefore nothing that could have its behavior swapped out from under it at runtime the way `Calculator.setOperationStrategy(...)` or this module's `CriteriaFilterContext.setComparisonStrategy(...)` can. The "strategies" themselves were anonymous lambdas with no independent identity — they could not be referenced by type, subclassed, unit-tested by name, or handed around as first-class objects distinct from their registration in the map.

This rewrite introduces `IComparisonStrategy` (a real interface) with four named implementing classes, and `CriteriaFilterContext` (a real Context) that stores an `IComparisonStrategy` reference in an instance field, accepts one via constructor, and exposes a setter to reassign it. This is now structurally identical — field for field, method for method — to the canonical GoF form and to this repository's own GO4 sibling module's `Calculator` (which holds an `IOperationStrategy` field with a `setOperationStrategy()` setter, delegating to `AdditionOperationStrategy`, `SubtractionOperationStrategy`, `MultiplicationOperationStrategy`, and `DivisionOperationStrategy`). The comparison-operator domain framing is preserved exactly — this is still a query/filter-criteria builder — only the *mechanism* selecting the comparison behavior changed, from a static map lookup to a genuine object holding a swappable polymorphic reference.

### Why an interface (`IComparisonStrategy`) instead of the JDK's `BiFunction`?

The old design used `BiFunction<Criteria, Object, Criteria>` specifically because there was no Context to depend on a custom type — a bag of lambdas in a map doesn't need a named contract, it just needs a callable shape. Once a real Context exists, it needs something to declare its field's type as, and that type should be domain-meaningful: `IComparisonStrategy` documents intent (`context.filter` obviously delegates to *a comparison strategy*) in a way `BiFunction<Criteria, Object, Criteria>` cannot. A custom interface also gives every concrete strategy an actual runtime type, which is what enables `instanceof` checks, meaningful stack traces, named unit tests (`EqualToComparisonStrategyTest`), and future extension (a strategy could grow additional methods, like `supports(operator)`, without changing its functional shape).

### Why four separate classes instead of one class with a `switch`, or lambdas assigned to fields?

Four small classes is the direct GoF form: each concrete strategy is independently instantiable, independently testable, and independently extensible (a `BetweenComparisonStrategy` added later is a new file, not an edit to an existing one — Open/Closed by construction). Lambdas stored in `CriteriaFilterContext`'s constructor calls would still work at the call site, but they would forfeit the same things the old lambdas-in-a-map forfeited: no class name to reference, subclass, or log; and — more importantly for this rewrite's goal — using named classes is what makes the parallel to the GO4 sibling's `AdditionOperationStrategy`-style concrete classes exact, rather than approximate.

### Why does `CriteriaFilterContext` take a strategy in its constructor *and* expose a setter, instead of just one or the other?

Both exist because both are genuine, independent needs of a Context in this pattern: the constructor lets a caller fully construct a ready-to-use context in one expression (no context ever exists in an invalid, strategy-less state); the setter is what makes runtime swapping possible on an object that already exists and may have already been used. Together they mirror the GoF sibling's `Calculator(IOperationStrategy)` constructor plus `setOperationStrategy(IOperationStrategy)` setter exactly. A context with only a constructor (no setter) would be immutable with respect to its strategy, which would make it impossible to demonstrate — or use — the "swap the algorithm without touching the client's other state" benefit that is Strategy's whole point.

### Why does `Criteria` stay exactly as it was?

`Criteria` was never the problem — it is a fine, small, fluent builder/data object that a strategy mutates, and it was correctly noted in the original module design as not part of the fidelity issue. Its method names `is`/`gt`/`lt`/`in` are intentionally *not* renamed to something more verbose like `equalTo`/`greaterThan` — they deliberately mirror Spring Data MongoDB's actual `Criteria` API (`where("field").is(value)`, `.gt(value)`, `.lt(value)`, `.in(values)`), which is the real-world API this module is modeling. Changing them would break that intentional parallel for no benefit.

### Trade-offs

| Pro | Con |
|---|---|
| Genuine GoF structure: a real Context field holds and swaps a polymorphic reference | More files than the single-file registry (five small files instead of one) |
| Each strategy is an independently testable, independently named class | Slightly more ceremony to add a trivial one-line comparison than adding one `put(...)` call was |
| Adding a new comparison (`NOT_EQUAL`, `BETWEEN`, `LIKE`) requires zero edits to existing files — just a new class | No compiler-enforced guarantee that "every comparison has a strategy," unlike the old `EnumMap` which was at least keyed on an exhaustive enum (mitigated in production by a registry/factory layered on top if dynamic operator lookup by name is still needed) |
| Runtime swapping is explicit and observable (`setComparisonStrategy`) rather than implicit in a lookup key passed per call | Client code must know which concrete class to `new` up, rather than passing a lightweight enum value (again, a thin factory/registry can sit in front of this Context if operator-by-name selection is still needed — that registry would now build genuine Strategy objects rather than being mistaken for the pattern itself) |

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. The JVM loads `StrategyDesignPattern` and finds `main`.
2. **Line 1**: `new EqualToComparisonStrategy()` constructs a concrete strategy object. `new CriteriaFilterContext(...)` constructs a Context, running its constructor, which sets `this.comparisonStrategy` to that `EqualToComparisonStrategy` instance. The result is assigned to the local variable `context`.
3. **Line 2**: `new Criteria("age")` constructs a criteria object — `field = "age"`, `clause = "age"`.
4. `context.filter(criteria, 18)` is called. Inside `filter`, `comparisonStrategy.apply(criteria, 18)` executes. Dynamic dispatch resolves `comparisonStrategy`'s runtime type to `EqualToComparisonStrategy`, so `EqualToComparisonStrategy.apply` runs.
5. Inside `apply`, `criteria.is(18)` executes: `this.clause = "age" + " = " + 18` → `"age = 18"`; `is` returns `this` (the same `Criteria` instance).
6. `apply` returns that `Criteria`. `filter` returns it unchanged.
7. `System.out.println(...)` calls `Criteria.toString()`, which returns `"age = 18"`. The JVM prints `age = 18` followed by a newline.
8. **Line 3**: `context.setComparisonStrategy(new GreaterThanComparisonStrategy())` constructs a new concrete strategy and reassigns `context`'s internal `comparisonStrategy` field to it. The `context` object itself is not replaced — only its field's value changes.
9. **Line 4**: a fresh `new Criteria("age")` is constructed — `field = "age"`, `clause = "age"`.
10. `context.filter(criteria, 18)` is called again, on the same `context` object. This time `comparisonStrategy`'s runtime type is `GreaterThanComparisonStrategy`, so `GreaterThanComparisonStrategy.apply` runs.
11. Inside `apply`, `criteria.gt(18)` executes: `this.clause = "age" + " > " + 18` → `"age > 18"`; `gt` returns `this`.
12. `apply` returns that `Criteria`. `filter` returns it unchanged.
13. `System.out.println(...)` calls `toString()`, returning `"age > 18"`. The JVM prints `age > 18` followed by a newline.
14. `main` returns; the JVM exits.

---

## Expected output

Captured verbatim from a real run (`mvn -o clean compile` then running `StrategyDesignPattern`):

```
age = 18
age > 18
```

This is byte-for-byte identical to the previous (non-genuine-Strategy) design's output — the rewrite changes *how* the comparison is selected and dispatched, not *what* gets printed.

---

## How to run

```bash
# From the module root directory
cd /home/gaian/Videos/Design-Pattern-RealUseCase/RealUseCase_Behavioral/RealUseCase_Strategy_Design_Pattern

# Build (offline, once the parent reactor and dependencies are cached)
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile

# Run (classes land in target/classes)
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp target/classes com.realusecase.patterns.StrategyDesignPattern
```

Drop `-o` on a first build if the parent reactor and dependencies are not yet in your local Maven cache.

---

## How it mirrors production code

This module is a scaled-down stand-in for the comparison-dispatch layer inside a real query/filter-criteria builder:

- **Spring Data MongoDB's `Criteria`** — `Criteria.where("age").is(18)`, `.gt(18)`, `.lt(18)`, `.in(list)` is the literal API this module's `Criteria` class mirrors. In a generic filter endpoint (e.g., a REST API accepting `{ "field": "age", "op": "GT", "value": 18 }`), something has to turn the incoming `"GT"` into a call to `.gt(...)` — that "something" is exactly the role `CriteriaFilterContext` plus a concrete `IComparisonStrategy` play here.
- **JPA / Hibernate `Specification<T>`** — Spring Data JPA's `Specification` composes `Predicate`-building lambdas selected per query condition; a `CriteriaFilterContext`-style wrapper around named strategy classes is a more explicit, more testable version of the same idea when the set of supported operators is fixed and needs to be independently unit-tested per operator.
- **Elasticsearch `QueryBuilder` dispatch** — building a `TermQueryBuilder`, `RangeQueryBuilder`, or `MatchQueryBuilder` from a generic filter DSL requires exactly this kind of "pick the right builder behavior for this operator" decision, commonly implemented as one strategy class per query type behind a shared builder interface.
- **Rule engines / dynamic filter chains** — a business-rules engine that evaluates conditions like `age > 18 AND status = "active"` typically resolves each condition's operator to a strategy object once, then re-evaluates that same strategy against many records; a Context that can hold and swap a strategy (rather than re-resolving from a map on every single evaluation) is closer to how such engines are actually built for performance — the operator is resolved once per condition node, not once per record.

The core lesson this rewrite demonstrates: a dispatch table that maps keys to functions is a useful and legitimate pattern in its own right (closer to Factory/Registry), but it is a *different* pattern from Strategy. Strategy specifically requires an object — the Context — whose behavior is determined by a polymorphic reference it holds and can have reassigned. `CriteriaFilterContext` is that object.
