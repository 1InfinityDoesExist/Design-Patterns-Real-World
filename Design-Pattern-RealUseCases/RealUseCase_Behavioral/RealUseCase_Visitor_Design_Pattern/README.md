# Visitor Design Pattern (Behavioral)

Translate a single, backend-agnostic filter model into multiple query dialects — a SQL `WHERE` clause or a MongoDB query document — using genuine **double dispatch**, without ever adding rendering methods to the data classes.

---

## Intent

The Visitor pattern separates an *algorithm* from the *object structure* it operates on. Instead of embedding every possible operation into the data classes themselves, you define separate "visitor" classes that know how to process each element type. New operations (new query languages, new serialisation formats) can then be added as brand-new visitor classes without touching the existing data model at all — the data model stays frozen while the set of operations grows.

The mechanism that makes this work is **double dispatch**. In a plain method call like `visitor.doSomething(element)` the runtime picks the method body using only the runtime type of `visitor` (single dispatch). Visitor needs the *pair* `(element type, visitor type)` to select the behaviour. It achieves this in two hops:

1. **First dispatch** — the client calls `element.accept(visitor)`. The JVM picks the `accept` implementation based on the runtime type of the *element* (`Filter` vs `Condition`).
2. **Second dispatch** — inside `accept`, the element calls back `visitor.visit(this)`. Because `this` has a statically known type at that call site (`Filter` inside `Filter.accept`, `Condition` inside `Condition.accept`), the compiler binds it to the correct `visit` **overload**, and the JVM picks the visitor subclass's body.

Two dispatches, one per hierarchy, resolve the full behaviour — hence "double dispatch".

---

## How it mirrors production code

In any real data platform you maintain one canonical in-memory filter model (for example the JSON body of a REST search request) and must emit that same filter in multiple backend dialects: SQL for relational stores, a BSON/JSON document for MongoDB, Elasticsearch DSL, Lucene query strings, DynamoDB filter expressions, and so on.

Without Visitor, every `Condition` and `Filter` class would grow a `toSql()`, `toMongo()`, `toElastic()` method, and adding a new backend would mean editing *every* data class — an Open/Closed Principle violation and a merge-conflict magnet in a shared library. With Visitor, each backend is one isolated class that *reads* from the data model but never *writes* to it. This is exactly the shape of data-access-layer code in Mobius services that must support multiple storage backends from a single filter abstraction: one filter tree in, many storage-specific query representations out.

---

## How the pattern works

There are two independent hierarchies bridged by the `accept`/`visit` handshake.

**Element hierarchy** (the data model — what is being visited):

- `IFilterElement` — the element contract; declares `accept(IFilterVisitor)`.
- `Condition` — one atomic predicate (a field name, a comparison operator, a value). A concrete element.
- `Filter` — a compound predicate: a list of `Condition` objects combined with a logical operator (`AND` / `OR`). A concrete element.

**Visitor hierarchy** (the algorithms — what visits the data):

- `IFilterVisitor<T>` — the visitor contract; declares one overloaded `visit(...)` per concrete element type (`visit(Filter)`, `visit(Condition)`).
- `AbstractFilterVisitor<T>` — generic base that owns the traversal loop and the `visit`-to-hook wiring, leaving two rendering hooks abstract.
- `SqlWhereVisitor` — produces a `String` in SQL `WHERE` syntax.
- `MongoFilterVisitor` — produces a `Map<String, Object>` in MongoDB query-document syntax.

The client never calls `visitor.visit(filter)` directly. It calls `filter.accept(visitor)`; the element then calls back into the correctly-typed `visit` overload. That callback is the double dispatch.

---

## UML class diagram (ASCII)

```
   <<interface>> IFilterElement                 <<interface>> IFilterVisitor<T>
   +---------------------------+                +------------------------------+
   | + <T> accept(             |  - - calls - > | + visit(Filter)    : T       |
   |       IFilterVisitor<T>):T|     back       | + visit(Condition) : T       |
   +-------------^-------------+                +---------------^--------------+
                 | implements                                   | implements
      +----------+----------+                                   |
      |                     |                     <<abstract>> AbstractFilterVisitor<T>
+-----+------+     +--------+---------+           +------------------------------------+
|   Filter   |1..* |    Condition     |           | + visit(Filter)    : T   «final»   |
|------------|<>---|------------------|           | + visit(Condition) : T   «final»   |
| - logicalOperator| - field  : String|          | # visitCondition(Condition):T «abs»|
| - conditions     | - operator:String|          | # combine(String,List<T>):T   «abs»|
| + getLogical...()| - value  : String|          +------------------^-----------------+
| + getConditions()| + getField()     |                             | extends
| + accept(v)      | + getOperator()  |               +-------------+-------------+
+------------------+ + getValue()     |               |                           |
                   | + accept(v)      |        +------+--------+     +------------+---------+
                   +------------------+        | SqlWhereVisitor|     | MongoFilterVisitor  |
                                               |  <String>      |     | <Map<String,Object>>|
                                               |----------------|     |---------------------|
                                               | visitCondition |     | visitCondition      |
                                               | combine        |     | combine             |
                                               +----------------+     +---------------------+
```

---

## The players

- **`IFilterElement`** — The element interface. Its single method `accept(IFilterVisitor<T>)` is the entry point that starts double dispatch. Every visitable data type implements it.
- **`Condition`** — The smallest concrete element; holds exactly one triple (field, operator, value). A pure immutable data holder whose only behaviour is `accept`.
- **`Filter`** — The composite concrete element; aggregates one or more `Condition` objects under a logical operator. Also an immutable data holder whose only behaviour is `accept`.
- **`IFilterVisitor<T>`** — The visitor interface. Declares one `visit` overload per concrete element type. `T` is the output type each visitor produces.
- **`AbstractFilterVisitor<T>`** — The abstract visitor base. Implements both `visit` overloads as `final` (fixing traversal and the hook wiring) and leaves the per-element rendering as two abstract hooks (`visitCondition`, `combine`).
- **`SqlWhereVisitor`** — Concrete visitor that renders everything as a SQL `WHERE` fragment (a `String`).
- **`MongoFilterVisitor`** — Concrete visitor that renders everything as a MongoDB query document (a `Map<String, Object>`).
- **`VisitorDesignPattern`** — The client / driver (`main`). Builds a shared `Filter`, then invokes both visitors through `filter.accept(...)` and prints the results.

---

## Code walkthrough — every line explained

### `IFilterElement.java` — the element contract

```java
package com.realusecase.patterns.visitor;

public interface IFilterElement {

	<T> T accept(IFilterVisitor<T> visitor);
}
```

Line by line:

- `package com.realusecase.patterns.visitor;` — Declares that this interface belongs to the `com.realusecase.patterns.visitor` package, keeping the whole pattern (elements and visitors) co-located in one namespace.
- `public interface IFilterElement {` — Opens a `public` interface. An interface (not an abstract class) is used because the *only* shared obligation of every element is "you can be visited" — there is no shared state or implementation to inherit. `public` so the visitor base and the client can reference it.
- `<T> T accept(IFilterVisitor<T> visitor);` — Declares the generic method that begins double dispatch. The method is generic in `T` (written `<T>` before the return type) so a single `accept` signature works for *any* visitor output type: a `SqlWhereVisitor` (`T = String`) and a `MongoFilterVisitor` (`T = Map<String,Object>`) both satisfy it. It takes an `IFilterVisitor<T>` and returns `T`, so `filter.accept(sqlVisitor)` is statically known to return a `String` with no cast at the call site. Implementations will do exactly one thing: `return visitor.visit(this);` — the callback that performs the second dispatch.
- `}` — Closes the interface.

### `IFilterVisitor.java` — the visitor contract

```java
package com.realusecase.patterns.visitor;

public interface IFilterVisitor<T> {

	T visit(Filter filter);

	T visit(Condition condition);
}
```

Line by line:

- `package com.realusecase.patterns.visitor;` — Same package as the elements it visits.
- `public interface IFilterVisitor<T> {` — Opens the visitor interface, generic in `T`, the output type every `visit` method returns. `T` is declared once on the interface so that a concrete visitor picks its output type exactly once (`implements IFilterVisitor<String>`).
- `T visit(Filter filter);` — The `visit` **overload** for the `Filter` element type. Having one overload per concrete element type is the defining feature of a Visitor interface — it is what lets the second dispatch resolve to the right method purely by the static type of the argument.
- `T visit(Condition condition);` — The `visit` overload for the `Condition` element type. `visit(Filter)` and `visit(Condition)` are two distinct methods (overloading by parameter type); the compiler selects between them at each `visit(this)` call site based on the compile-time type of `this`.
- `}` — Closes the interface.

### `Condition.java` — a concrete element

```java
package com.realusecase.patterns.visitor;

public class Condition implements IFilterElement {

	private final String field;
	private final String operator;
	private final String value;

	public Condition(String field, String operator, String value) {
		this.field = field;
		this.operator = operator;
		this.value = value;
	}

	public String getField() {
		return field;
	}

	public String getOperator() {
		return operator;
	}

	public String getValue() {
		return value;
	}

	@Override
	public <T> T accept(IFilterVisitor<T> visitor) {
		return visitor.visit(this);
	}
}
```

Line by line:

- `package com.realusecase.patterns.visitor;` — Places the class in the visitor package with the rest of the pattern.
- `public class Condition implements IFilterElement {` — Opens the `Condition` class and declares that it `implements IFilterElement`, making it one of the two concrete element types the visitors can dispatch on. `public` because the client and the visitors construct and read it.
- `private final String field;` — Stores the column / document key (e.g. `"age"`). `private` enforces encapsulation (callers use the getter); `final` makes it immutable after construction so a filter can be shared safely across many visitors, including concurrently.
- `private final String operator;` — Stores the comparison operator token (e.g. `">"`, `"="`). `final` for the same immutability guarantee.
- `private final String value;` — Stores the comparison value (e.g. `"18"`, `"IN"`). Everything is `String` because `Condition` is the neutral representation — interpreting types is the *visitor's* job, not the element's.
- `public Condition(String field, String operator, String value) {` — Opens the all-args constructor; the three parameters map directly to the three fields. `public` allows construction from the client.
- `this.field = field;` — Assigns the parameter to the instance field; `this.` disambiguates the field from the same-named parameter.
- `this.operator = operator;` — Same assignment for the operator.
- `this.value = value;` — Same assignment for the value.
- `}` — Closes the constructor.
- `public String getField() {` / `return field;` / `}` — Accessor returning the stored field name; visitors read this to build query fragments.
- `public String getOperator() {` / `return operator;` / `}` — Accessor returning the comparison operator; used by the SQL visitor.
- `public String getValue() {` / `return value;` / `}` — Accessor returning the stored value.
- `@Override` — Marks the following method as implementing an interface method; the compiler errors if the signature does not actually match `IFilterElement.accept`, guarding against typos.
- `public <T> T accept(IFilterVisitor<T> visitor) {` — Implements the element contract. It is generic in `T` to match the interface exactly.
- `return visitor.visit(this);` — **The second dispatch.** `this` is statically typed as `Condition` at this call site, so the compiler binds the call to the `visit(Condition)` overload of `IFilterVisitor`; the JVM then runs that overload's body in whichever concrete visitor was passed. This is the line that makes the pattern genuine Visitor rather than a disguised template method.
- `}` — Closes `accept`.
- `}` — Closes the `Condition` class.

### `Filter.java` — the composite element

```java
package com.realusecase.patterns.visitor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Filter implements IFilterElement {

	private final String logicalOperator;
	private final List<Condition> conditions;

	public Filter(String logicalOperator, Condition... conditions) {
		this.logicalOperator = logicalOperator;
		this.conditions = new ArrayList<>(Arrays.asList(conditions));
	}

	public String getLogicalOperator() {
		return logicalOperator;
	}

	public List<Condition> getConditions() {
		return conditions;
	}

	@Override
	public <T> T accept(IFilterVisitor<T> visitor) {
		return visitor.visit(this);
	}
}
```

Line by line:

- `package com.realusecase.patterns.visitor;` — Visitor package.
- `import java.util.ArrayList;` — Brings `ArrayList` into scope for creating a mutable list from the vararg array.
- `import java.util.Arrays;` — Brings `Arrays` into scope; `Arrays.asList()` converts the vararg array into a `List`.
- `import java.util.List;` — Brings the `List` interface into scope for the field and return types.
- `public class Filter implements IFilterElement {` — Opens the `Filter` class and declares it `implements IFilterElement`, making it the second concrete element type. `public` for client and visitor access.
- `private final String logicalOperator;` — Stores `"AND"` or `"OR"` (or any future operator). `final` + `private` for immutability and encapsulation.
- `private final List<Condition> conditions;` — Holds the ordered list of `Condition` objects. `List` (not array) is chosen so the visitor can iterate cleanly with a for-each.
- `public Filter(String logicalOperator, Condition... conditions) {` — Opens the constructor. The vararg `Condition...` makes call sites readable: the client passes conditions one by one without building an array by hand.
- `this.logicalOperator = logicalOperator;` — Stores the logical operator string.
- `this.conditions = new ArrayList<>(Arrays.asList(conditions));` — `Arrays.asList(conditions)` wraps the vararg array as a fixed-size `List`; wrapping that in `new ArrayList<>(...)` copies it into a proper resizable, defensively-owned list rather than one backed by the caller's array.
- `}` — Closes the constructor.
- `public String getLogicalOperator() {` / `return logicalOperator;` / `}` — Accessor the visitor calls to know how to join the translated parts.
- `public List<Condition> getConditions() {` / `return conditions;` / `}` — Accessor the visitor iterates to reach each child condition.
- `@Override` — Marks the `accept` implementation; compiler-checked against `IFilterElement`.
- `public <T> T accept(IFilterVisitor<T> visitor) {` — Implements the element contract for the composite element.
- `return visitor.visit(this);` — **The second dispatch for a `Filter`.** Here `this` is statically typed `Filter`, so the compiler binds to the `visit(Filter)` overload; the JVM runs the traversal in `AbstractFilterVisitor.visit(Filter)`. This is why `filter.accept(sqlVisitor)` ultimately runs the whole tree.
- `}` — Closes `accept`.
- `}` — Closes the `Filter` class.

### `AbstractFilterVisitor.java` — the visitor base (traversal + hook wiring)

```java
package com.realusecase.patterns.visitor;

import java.util.ArrayList;
import java.util.List;

public abstract class AbstractFilterVisitor<T> implements IFilterVisitor<T> {

	@Override
	public final T visit(Filter filter) {
		List<T> parts = new ArrayList<>();
		for (Condition condition : filter.getConditions()) {
			parts.add(condition.accept(this));
		}
		return combine(filter.getLogicalOperator(), parts);
	}

	@Override
	public final T visit(Condition condition) {
		return visitCondition(condition);
	}

	protected abstract T visitCondition(Condition condition);

	protected abstract T combine(String logicalOperator, List<T> parts);
}
```

Line by line:

- `package com.realusecase.patterns.visitor;` — Visitor package.
- `import java.util.ArrayList;` — For the `parts` collection built inside `visit(Filter)`.
- `import java.util.List;` — For the `parts` type and the `combine` parameter type.
- `public abstract class AbstractFilterVisitor<T> implements IFilterVisitor<T> {` — Opens the abstract base. `abstract` prevents direct instantiation (only `SqlWhereVisitor` / `MongoFilterVisitor` are usable). `implements IFilterVisitor<T>` means this class *is* a visitor and must supply both `visit` overloads. `T` is the output type each concrete subclass binds.
- `@Override` — This `visit(Filter)` implements `IFilterVisitor.visit(Filter)`.
- `public final T visit(Filter filter) {` — The `Filter` overload. `final` locks the traversal algorithm so subclasses cannot change *how* a filter is walked — only *what* each piece renders to (this is the Template Method discipline layered on top of Visitor). It is reached by the second dispatch from `Filter.accept`.
- `List<T> parts = new ArrayList<>();` — Allocates a list to collect the rendered form of each child `Condition`. Its element type `T` matches the concrete visitor's output type.
- `for (Condition condition : filter.getConditions()) {` — Iterates the filter's children. The *visitor* drives traversal here (it knows a `Filter` contains `Condition`s), which is the standard composite-Visitor arrangement.
- `parts.add(condition.accept(this));` — **The nested double dispatch.** Rather than calling `visitCondition(condition)` directly, it calls `condition.accept(this)`. That re-enters the element hierarchy: `Condition.accept` calls back `this.visit(this-condition)`, resolving to the `visit(Condition)` overload below. The returned `T` is appended to `parts`. Routing through `accept` (not a direct hook call) is precisely what upgrades this from single dispatch to genuine double dispatch — every element is reached only via its own `accept`.
- `}` — Closes the for loop.
- `return combine(filter.getLogicalOperator(), parts);` — After all children are rendered, folds them into the final result using the filter's logical operator via the `combine` hook, and returns it.
- `}` — Closes `visit(Filter)`.
- `@Override` — This `visit(Condition)` implements `IFilterVisitor.visit(Condition)`.
- `public final T visit(Condition condition) {` — The `Condition` overload, reached by the second dispatch from `Condition.accept`. `final` so subclasses cannot change the wiring.
- `return visitCondition(condition);` — Delegates to the abstract hook. This keeps the subclass-facing API tiny and stable: concrete visitors implement `visitCondition` / `combine` and never think about `accept` or the overload resolution at all.
- `}` — Closes `visit(Condition)`.
- `protected abstract T visitCondition(Condition condition);` — The per-condition rendering hook each subclass must implement. `protected` — visible to subclasses but not called directly by external clients (they go through `accept`). `abstract` mandates an implementation.
- `protected abstract T combine(String logicalOperator, List<T> parts);` — The hook that folds the rendered parts under the logical operator. Together with `visitCondition`, these two methods are the *entire* surface a new backend dialect must implement.
- `}` — Closes the class.

### `SqlWhereVisitor.java` — concrete visitor producing a SQL string

```java
package com.realusecase.patterns.visitor;

import java.util.List;
import java.util.stream.Collectors;

public class SqlWhereVisitor extends AbstractFilterVisitor<String> {

	@Override
	protected String visitCondition(Condition condition) {
		return condition.getField() + " " + condition.getOperator() + " '" + condition.getValue() + "'";
	}

	@Override
	protected String combine(String logicalOperator, List<String> parts) {
		return "(" + parts.stream().collect(Collectors.joining(" " + logicalOperator + " ")) + ")";
	}
}
```

Line by line:

- `package com.realusecase.patterns.visitor;` — Visitor package.
- `import java.util.List;` — For the `combine` parameter type.
- `import java.util.stream.Collectors;` — For `Collectors.joining()`, used to concatenate the rendered condition strings.
- `public class SqlWhereVisitor extends AbstractFilterVisitor<String> {` — Binds the generic type parameter `T` to `String`, so both hooks operate on `String` and `filter.accept(this)` returns a `String`. This is the concrete SQL visitor.
- `@Override` — Overrides the abstract `visitCondition`; compiler-checked signature.
- `protected String visitCondition(Condition condition) {` — Implements per-condition SQL rendering. `protected` matches the hook's declared visibility.
- `return condition.getField() + " " + condition.getOperator() + " '" + condition.getValue() + "'";` — Builds one SQL predicate: field name, a space, operator token, a space, then the value wrapped in single quotes (SQL string-literal convention). For the first condition this yields `age > '18'`.
- `}` — Closes `visitCondition`.
- `@Override` — Overrides the abstract `combine`.
- `protected String combine(String logicalOperator, List<String> parts) {` — Folds the list of predicate strings into one SQL fragment.
- `return "(" + parts.stream().collect(Collectors.joining(" " + logicalOperator + " ")) + ")";` — Streams the parts and joins them with the operator surrounded by spaces (e.g. `" AND "`), then wraps the whole thing in parentheses so the fragment has correct precedence when embedded in a larger query. Result: `(age > '18' AND country = 'IN')`.
- `}` — Closes `combine`.
- `}` — Closes the class.

### `MongoFilterVisitor.java` — concrete visitor producing a Mongo query document

```java
package com.realusecase.patterns.visitor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MongoFilterVisitor extends AbstractFilterVisitor<Map<String, Object>> {

	@Override
	protected Map<String, Object> visitCondition(Condition condition) {
		Map<String, Object> node = new LinkedHashMap<>();
		node.put(condition.getField(), condition.getValue());
		return node;
	}

	@Override
	protected Map<String, Object> combine(String logicalOperator, List<Map<String, Object>> parts) {
		Map<String, Object> node = new LinkedHashMap<>();
		node.put("$" + logicalOperator.toLowerCase(), parts);
		return node;
	}
}
```

Line by line:

- `package com.realusecase.patterns.visitor;` — Visitor package.
- `import java.util.LinkedHashMap;` — Used instead of `HashMap` to preserve insertion order, so the emitted document is deterministic when serialised to BSON/JSON.
- `import java.util.List;` — For the `combine` parameter type.
- `import java.util.Map;` — The interface used as the field, parameter, and return type throughout.
- `public class MongoFilterVisitor extends AbstractFilterVisitor<Map<String, Object>> {` — Binds `T` to `Map<String, Object>`, so every hook produces a map and `filter.accept(this)` returns a map. The `Object` value type holds both leaf `String` values and the nested `List<Map<...>>` operand list.
- `@Override` — Overrides `visitCondition`.
- `protected Map<String, Object> visitCondition(Condition condition) {` — Implements per-condition rendering for MongoDB, returning one document node per condition.
- `Map<String, Object> node = new LinkedHashMap<>();` — Creates an empty ordered map for a single condition node.
- `node.put(condition.getField(), condition.getValue());` — Puts one key-value pair (field → value), producing a simple equality match such as `{age=18}`. (This example models equality only; supporting range operators like `$gt` would put a nested map here.)
- `return node;` — Returns the single-entry map to the traversal loop.
- `}` — Closes `visitCondition`.
- `@Override` — Overrides `combine`.
- `protected Map<String, Object> combine(String logicalOperator, List<Map<String, Object>> parts) {` — Assembles the final query document from the per-condition nodes.
- `Map<String, Object> node = new LinkedHashMap<>();` — Creates the top-level result map.
- `node.put("$" + logicalOperator.toLowerCase(), parts);` — MongoDB logical operators are `$`-prefixed and lower-cased, so `"AND"` becomes `"$and"`; the whole `parts` list becomes the value, giving `{$and=[{age=18}, {country=IN}]}`.
- `return node;` — Returns the assembled query document.
- `}` — Closes `combine`.
- `}` — Closes the class.

### `VisitorDesignPattern.java` — the client / driver

```java
package com.realusecase.patterns;

import com.realusecase.patterns.visitor.Condition;
import com.realusecase.patterns.visitor.Filter;
import com.realusecase.patterns.visitor.MongoFilterVisitor;
import com.realusecase.patterns.visitor.SqlWhereVisitor;

public class VisitorDesignPattern {

	public static void main(String[] args) {
		Filter filter = new Filter("AND", new Condition("age", ">", "18"),
				new Condition("country", "=", "IN"));
		System.out.println("SQL:   " + filter.accept(new SqlWhereVisitor()));
		System.out.println("Mongo: " + filter.accept(new MongoFilterVisitor()));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — Declares the top-level package; the driver sits one level above the `visitor` sub-package that holds the pattern's machinery.
- `import com.realusecase.patterns.visitor.Condition;` — Brings `Condition` into scope so it can be constructed by simple name.
- `import com.realusecase.patterns.visitor.Filter;` — Brings `Filter` into scope.
- `import com.realusecase.patterns.visitor.MongoFilterVisitor;` — Brings the Mongo visitor into scope.
- `import com.realusecase.patterns.visitor.SqlWhereVisitor;` — Brings the SQL visitor into scope.
- `public class VisitorDesignPattern {` — Opens the driver class; `public` so the JVM can locate `main`.
- `public static void main(String[] args) {` — The standard entry point. `public static` are JVM requirements; `void` returns nothing; `String[] args` receives command-line arguments (unused).
- `Filter filter = new Filter("AND", new Condition("age", ">", "18"),` — Builds the shared filter with operator `"AND"` and the first condition (`age > 18`). Split across two lines for readability.
- `new Condition("country", "=", "IN"));` — The second vararg condition (`country = IN`); the `)` closes the `Filter` constructor call.
- `System.out.println("SQL:   " + filter.accept(new SqlWhereVisitor()));` — **The client-facing double dispatch.** It calls `filter.accept(...)` (not `visitor.visit(filter)`), so the element starts the handshake: `Filter.accept` → `SqlWhereVisitor.visit(Filter)` → per-condition `condition.accept(this)` → `visit(Condition)` → `visitCondition`. The returned SQL `String` is concatenated with the `"SQL:   "` label and printed.
- `System.out.println("Mongo: " + filter.accept(new MongoFilterVisitor()));` — Same handshake with the Mongo visitor; `filter.accept(...)` returns a `Map<String, Object>` whose `LinkedHashMap.toString()` renders as `{$and=[{age=18}, {country=IN}]}`, printed after the `"Mongo: "` label.
- `}` — Closes `main`.
- `}` — Closes the class.

---

## Why these design decisions

**Why the Visitor pattern at all?**
`Filter` and `Condition` are pure data holders. *How to render them* is intentionally not their responsibility, because each backend (SQL, MongoDB, Elasticsearch, Parquet predicates, ...) needs completely different rendering logic. If that logic lived inside the data classes, every new backend would add a method to every data class — an Open/Closed violation. Visitor localises each backend in one class and keeps the data model frozen.

**Why the split into `IFilterElement` + `IFilterVisitor` interfaces plus an `AbstractFilterVisitor` base?**
The two interfaces are the *contracts* that make double dispatch possible: `IFilterElement.accept` starts it, `IFilterVisitor`'s overloads finish it. The abstract base is a *convenience layer* on top: it implements both `visit` overloads once (fixing traversal and wiring the `visit(Condition)` overload to a `visitCondition` hook) so that each concrete visitor only writes the two lines that actually differ. This is the Template Method pattern composed with Visitor — the `final` `visit` methods fix the skeleton, the abstract hooks vary the steps.

**Why is `T` a generic type parameter?**
Without generics both hooks would return `Object`, forcing casts at every call site. With `T`, `SqlWhereVisitor`'s contract is `Filter → String` and `MongoFilterVisitor`'s is `Filter → Map<String,Object>`, both checked at compile time. `accept` is generic in `T` too, so `filter.accept(sqlVisitor)` is statically a `String`.

**Why `LinkedHashMap` instead of `HashMap`?**
MongoDB documents have meaningful key order (the `$and` operator key precedes its operands). `LinkedHashMap` preserves insertion order, so the output is deterministic across JVM runs and safe to serialise directly to BSON.

**Why are `Condition` and `Filter` immutable (all fields `final`)?**
One filter is handed to multiple visitors. Immutability makes it safe to share a single `Filter` across any number of visitor invocations, including concurrent ones, with no risk of a visitor mutating shared state.

### What was wrong with the original code in this module (and why the fix mattered)

The original version of this module was **not genuine Visitor despite its class names** — a common and instructive mistake. Its shape was:

```java
// ORIGINAL (not real Visitor):
public abstract class AbstractFilterVisitor<T> {
	public final T visit(Filter filter) {
		List<T> parts = new ArrayList<>();
		for (Condition condition : filter.getConditions())
			parts.add(visitCondition(condition));   // direct hook call — single dispatch on `this`
		return combine(filter.getLogicalOperator(), parts);
	}
	protected abstract T visitCondition(Condition condition);
	protected abstract T combine(String logicalOperator, List<T> parts);
}
// client: new SqlWhereVisitor().visit(filter);      // visitor invoked directly on the element
```

Why this failed the Visitor fidelity checklist:

- **No `accept` method anywhere.** `Filter` and `Condition` were plain getters-only data holders. The element hierarchy never participated in method selection.
- **No double dispatch.** The client called `visitor.visit(filter)` directly, and `visit(Filter)` called its own `visitCondition(condition)` hook by ordinary single-dispatch polymorphism on `this` (the visitor). Only *one* runtime type — the visitor's — ever chose a method body. The element's type never entered dispatch.
- **It was really a Template Method wearing Visitor's name.** A `final` skeleton method (`visit`) calling two abstract hook steps (`visitCondition`, `combine`) is textbook Template Method. Nothing about it was Visitor except the class names.

The fix restores genuine double dispatch with a minimal footprint and byte-identical output:

1. Added `IFilterElement` with `accept(IFilterVisitor)` and made both `Filter` and `Condition` implement it — now every element type has an `accept` that calls back `visitor.visit(this)`.
2. Added `IFilterVisitor<T>` with one `visit` overload per concrete element type (`visit(Filter)`, `visit(Condition)`) — the real Visitor interface.
3. Made `AbstractFilterVisitor<T> implements IFilterVisitor<T>`, kept `visit(Filter)` `final` but changed its loop from `visitCondition(condition)` to `condition.accept(this)`, and added `final visit(Condition)` delegating to the existing `visitCondition` hook. The concrete visitors (`SqlWhereVisitor`, `MongoFilterVisitor`) needed **no changes** to their bodies.
4. Changed the client from `new SqlWhereVisitor().visit(filter)` to `filter.accept(new SqlWhereVisitor())` — the visible proof that dispatch now starts from the element.

The `Filter → Conditions` shape (two levels, no recursive AND/OR tree) is deliberately preserved; the fix is structural, not a feature change.

**Trade-offs (inherent to Visitor):**
- Adding a *new element type* (e.g. a `NestedFilter`) requires adding a `visit` overload to `IFilterVisitor` and implementing it in every visitor — the classic Visitor cost. (In exchange, adding a new *visitor* is free.)
- The Mongo visitor models equality only; it drops the `operator`. A production version would branch on the operator to emit `{field: {$gt: value}}`.

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. **`main` starts.** The JVM invokes `VisitorDesignPattern.main(String[])`.
2. **Filter construction.**
   - `new Condition("age", ">", "18")` → element `c1`: `field="age"`, `operator=">"`, `value="18"`.
   - `new Condition("country", "=", "IN")` → element `c2`: `field="country"`, `operator="="`, `value="IN"`.
   - `new Filter("AND", c1, c2)` → `Arrays.asList(c1, c2)` then `new ArrayList<>(...)`; `filter` holds `logicalOperator="AND"`, `conditions=[c1, c2]`.
3. **SQL visitor runs — `filter.accept(new SqlWhereVisitor())`.**
   - `new SqlWhereVisitor()` allocates the visitor (no state).
   - **First dispatch:** `filter.accept(v)` runs `Filter.accept`, which executes `return v.visit(this)`. Because `this` is statically `Filter`, this binds to `AbstractFilterVisitor.visit(Filter)`.
   - `parts = new ArrayList<>()`.
   - Iteration 1: `c1.accept(v)` → `Condition.accept` runs `v.visit(this)`; `this` is statically `Condition`, so this binds to `visit(Condition)` → `visitCondition(c1)` → `"age" + " " + ">" + " '" + "18" + "'"` → `"age > '18'"`, appended to `parts`. *(This is the nested second dispatch.)*
   - Iteration 2: `c2.accept(v)` → ... → `visitCondition(c2)` → `"country = 'IN'"`, appended.
   - `combine("AND", ["age > '18'", "country = 'IN'"])` → `joining(" AND ")` → `"age > '18' AND country = 'IN'"` → wrapped → `"(age > '18' AND country = 'IN')"`.
   - `System.out.println("SQL:   " + ...)` prints `SQL:   (age > '18' AND country = 'IN')`.
4. **Mongo visitor runs — `filter.accept(new MongoFilterVisitor())`.**
   - **First dispatch:** `Filter.accept` → `visit(Filter)`.
   - Iteration 1: `c1.accept(v)` → `visit(Condition)` → `visitCondition(c1)` → `{age=18}`, appended.
   - Iteration 2: `c2.accept(v)` → `visit(Condition)` → `visitCondition(c2)` → `{country=IN}`, appended.
   - `combine("AND", [{age=18}, {country=IN}])` → `"$" + "and"` → `node.put("$and", [...])` → `{$and=[{age=18}, {country=IN}]}`.
   - `System.out.println("Mongo: " + ...)` prints `Mongo: {$and=[{age=18}, {country=IN}]}`.
5. **`main` returns.** The JVM exits.

The two dispatch hops are visible in every iteration: `accept` selects on the element type (`Filter`, then each `Condition`), and the `visit(this)` callback selects the overload — together they resolve the `(element, visitor)` pair. That is genuine double dispatch, not a single `if/instanceof` chain and not a direct hook call.

---

## Expected output

```
SQL:   (age > '18' AND country = 'IN')
Mongo: {$and=[{age=18}, {country=IN}]}
```

This is byte-identical to what the original (pre-fix) code produced — the fix changed the dispatch mechanics, not the rendered result.

---

## How to run

```bash
# From the module root directory
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile

JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp target/classes \
  com.realusecase.patterns.VisitorDesignPattern
```

The `-o` (offline) flag works once the parent reactor (`RealUseCase_Patterns`) and dependencies are already in your local Maven cache; drop it on a first build if offline resolution fails.

---

## Other real-world problems this pattern can solve

1. **Query DSL compilation** — One AST node tree (AND/OR/NOT/field predicates) visited by an Elasticsearch visitor, a Lucene query-string visitor, a BigQuery Standard-SQL visitor, and a DynamoDB filter-expression visitor, without the AST nodes knowing any target exists.
2. **Report generation from a domain model** — An `Invoice`/`LineItem` graph rendered to PDF, HTML, and CSV by three independent visitors.
3. **Compiler passes** — AST nodes accept visitors for type checking, constant folding, dead-code elimination, and code generation — each pass an isolated visitor.
4. **Static analysis and linting** — A fixed code model; each lint rule is a visitor that traverses the tree and collects violations without mutating it.
5. **Serialisation to multiple formats** — One configuration object graph serialised to JSON, YAML, TOML, and XML by four distinct visitors, keeping the domain model free of serialisation concerns.
6. **Pricing / discount engines** — A `ShoppingCart` of `PhysicalItem`, `DigitalItem`, and `SubscriptionItem` visited by a standard pricing visitor, a discount visitor, and a tax-calculation visitor, composably.
