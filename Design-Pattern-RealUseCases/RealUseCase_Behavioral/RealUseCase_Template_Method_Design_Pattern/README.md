# Template Method Design Pattern (Behavioral)

Define the fixed skeleton of an algorithm once in an abstract base class, and let subclasses fill in (or override) only the individual steps that vary — without ever changing the algorithm's overall structure or step order.

---

## Intent

The Template Method pattern addresses the need to share an invariant algorithmic skeleton across multiple classes while allowing each class to vary a few specific steps of that algorithm. The abstract base class hard-codes the parts of the algorithm that must never change and calls out to *hook* (or abstract) methods for the parts that legitimately differ per subclass. Subclasses supply concrete behaviour for those variant steps without being able to touch the scaffolding that orders them. The result: the "what happens, and in what order" is written once and protected; only the "how each step behaves" is left open.

---

## How it mirrors production code

This module models a slice of a **data-lake ingestion pipeline** of the kind found in Mobius data-platform services. Raw payloads arrive as untyped rows (`List<Map<String, Object>>`) from many upstream sources, each source cased its column headers differently (`Name`, `EMAIL`, `First Name`, ...). Before any row can be routed to a downstream sink, one step is a **platform-wide invariant**: every field name must be normalised to a canonical lower case, because downstream SQL, schema matching, and lookups all assume lower-case column names and would break on mixed casing.

What differs is **per-sink post-processing**. A row destined for **BigQuery** has to satisfy BigQuery's column-naming rules — names must be lower case and may contain only letters, digits, and underscores, so spaces and punctuation have to be replaced. A row destined for a generic **context store** has no such restriction and is written as-is after normalisation.

The Template Method captures this exactly: `processPayload()` is the template that *guarantees* normalisation runs for every processor, and `transform()` is the hook where each sink bolts on its own sink-specific shaping. The same normalised payload shape is reused across every processor; only the identity and the sink-specific step vary. This mirrors how a single ingestion contract is reused across multiple processors in production, each processor differing only in its sink behaviour.

---

## How the pattern works

The pattern has four moving parts:

1. **Template method** — a `final` method on the abstract class (`processPayload()`) that runs the fixed steps in a fixed order. Callers only ever talk to this method. `final` makes the order un-overridable.
2. **Fixed step** — the key-normalisation loop, inlined directly inside the template. It is the invariant every processor must run, so it lives in the template itself, not in an overridable method.
3. **Hook operation** — a method the subclass *may* override (`transform()`). The abstract class ships a default (identity / no-op) implementation, so a subclass that needs no extra shaping simply inherits it and works correctly with zero extra code.
4. **Abstract primitive operation** — a method the subclass *must* implement (`resourceType()`). It carries per-processor identity/metadata. It is not part of the `processPayload()` algorithm — the client queries it separately — but the pattern uses `abstract` to force every processor to declare its identity at compile time.

---

## UML class diagram (ASCII)

```
+-----------------------------------------------------+
|                 <<abstract>>                        |
|             AbstractPayloadProcessor                |
|-----------------------------------------------------|
|  + processPayload(data) : List   <<final template>> |  <-- fixed skeleton (lowercase keys, then hook)
|  # transform(data) : List        <<hook, default>>  |  <-- optional override, default = identity
|  + resourceType() : String       <<abstract>>       |  <-- mandatory override (identity metadata)
+-----------------------------------------------------+
                          ^
              ____________|____________
             |                         |
+---------------------------+  +---------------------------+
|  BigQueryPayloadProcessor |  |  ContextPayloadProcessor  |
|---------------------------|  |---------------------------|
|  resourceType() =         |  |  resourceType() =         |
|      "BIGQUERY"           |  |      "CONTEXT"            |
|  transform() OVERRIDDEN:  |  |  transform() inherited    |
|   replace non [a-z0-9_]   |  |   (identity / no-op)      |
|   in keys with '_'        |  |                           |
+---------------------------+  +---------------------------+
```

---

## The players

- **`AbstractPayloadProcessor`** — the abstract base class that owns the template method `processPayload()`. It hard-codes the key-normalisation step (lower-casing every field name of every row) and then delegates to the `transform()` hook. It provides a default no-op `transform()` and declares an abstract `resourceType()` that every processor must implement.
- **`BigQueryPayloadProcessor`** — a concrete processor for BigQuery sinks. It declares its identity via `resourceType()` → `"BIGQUERY"` **and overrides `transform()`** to sanitise each already-lower-cased field name into a BigQuery-safe column name (any character that is not a lower-case letter, digit, or underscore becomes `_`).
- **`ContextPayloadProcessor`** — a concrete processor for a generic context/store sink. It declares its identity via `resourceType()` → `"CONTEXT"` and **inherits the default identity `transform()`**, so its rows are written exactly as normalised.
- **`TemplateMethodDesignPattern`** — the driver/client containing `main()`. It builds one payload row, constructs both processors typed as the abstract base, feeds them the same payload, and prints each processor's identity next to its processed output — demonstrating that one shared template produces two different sink-appropriate results.

---

## Code walkthrough — every line explained

### `AbstractPayloadProcessor.java`

```java
package com.realusecase.patterns.template;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractPayloadProcessor {

	public final List<Map<String, Object>> processPayload(List<Map<String, Object>> data) {
		List<Map<String, Object>> lowered = new ArrayList<>();
		for (Map<String, Object> row : data) {
			Map<String, Object> out = new LinkedHashMap<>();
			for (Map.Entry<String, Object> entry : row.entrySet()) {
				out.put(entry.getKey().toLowerCase(), entry.getValue());
			}
			lowered.add(out);
		}
		return transform(lowered);
	}

	protected List<Map<String, Object>> transform(List<Map<String, Object>> data) {
		return data;
	}

	public abstract String resourceType();
}
```

Line by line:

- `package com.realusecase.patterns.template;` — declares that this class belongs to the `com.realusecase.patterns.template` package. This establishes the namespace for the abstract contract; the concrete processors live one level deeper in the `.template.concrete` sub-package and import this class from here.
- `import java.util.ArrayList;` — brings `ArrayList` into scope; used to build the mutable list that accumulates the normalised rows.
- `import java.util.LinkedHashMap;` — brings `LinkedHashMap` into scope; used for each per-row output map so that field insertion order is preserved (important for deterministic, readable output and for any downstream consumer that relies on column order).
- `import java.util.List;` — brings the `List` interface into scope; used as the parameter and return type of `processPayload` and `transform`, so the code programs to an interface rather than a concrete collection type.
- `import java.util.Map;` — brings the `Map` interface into scope; every row is a `Map<String, Object>` (column name → value), which keeps the processor schema-agnostic — it does not need a fixed set of fields.
- `public abstract class AbstractPayloadProcessor {` — declares a `public abstract` class. `abstract` forbids direct instantiation (`new AbstractPayloadProcessor()` would not compile) and signals that this is an incomplete blueprint requiring a subclass. This is the "AbstractClass" role of the Template Method pattern.
- `public final List<Map<String, Object>> processPayload(List<Map<String, Object>> data) {` — declares the **template method**. `public` lets the client (`main`) call it from another package. `final` is the critical modifier: it forbids any subclass from overriding this method, so the step order (normalise, then hook) can never be altered or bypassed by a subclass. The signature takes and returns `List<Map<String, Object>>` — a list of rows, each a column-name→value map — the canonical shape for schemaless tabular payloads.
- `List<Map<String, Object>> lowered = new ArrayList<>();` — creates a fresh, empty result list that will hold the key-normalised rows. A new list is built rather than mutating `data` in place, so the caller's original payload is never modified (defensive copy) — this is why the same `data` can safely be passed to two processors in a row.
- `for (Map<String, Object> row : data) {` — iterates over every row in the input payload; each `row` is one record.
- `Map<String, Object> out = new LinkedHashMap<>();` — creates a fresh output map for the current row. `LinkedHashMap` (not `HashMap`) is chosen so the normalised fields keep the same order they were inserted, making `toString()` output stable and predictable.
- `for (Map.Entry<String, Object> entry : row.entrySet()) {` — iterates over every key-value pair of the current row; `entrySet()` exposes the entries directly without copying the values.
- `out.put(entry.getKey().toLowerCase(), entry.getValue());` — the **fixed normalisation step**: the original field name (e.g. `"First Name"`, `"EMAIL"`) is lower-cased and re-inserted with its original value unchanged. This is the platform-wide invariant every processor must run before its data reaches a sink.
- `lowered.add(out);` — appends the fully normalised row to the result list.
- `return transform(lowered);` — the final step of the template: it hands the normalised data to the `transform()` hook and returns whatever the hook produces. Because this call is the last thing the (un-overridable) template does, normalisation is *guaranteed* to run before any subclass-specific shaping. This is the polymorphic dispatch point — at runtime it calls the subclass's `transform()` if one is overridden, otherwise the default below.
- `protected List<Map<String, Object>> transform(List<Map<String, Object>> data) {` — declares the **hook method**. `protected` makes it visible to subclasses (and the same package) but not to arbitrary external callers, keeping the step an internal extension point rather than public API. It is deliberately *not* `abstract`, so subclasses are not forced to implement it.
- `return data;` — the default hook implementation: identity / no-op. It returns the normalised data unchanged. A subclass that needs no extra shaping (like `ContextPayloadProcessor`) inherits this and works with zero extra code; a subclass that does need shaping overrides it.
- `public abstract String resourceType();` — declares an **abstract primitive operation** carrying per-processor identity. `abstract` gives it no body, so the compiler forces every concrete subclass to implement it — a processor with no declared identity will not compile. Note this method is *not* called anywhere inside `processPayload()`; it is metadata the client queries separately (for logging/routing labels), which is why it is not part of the fixed algorithm.
- `}` — closes the `AbstractPayloadProcessor` class body.

---

### `BigQueryPayloadProcessor.java`

```java
package com.realusecase.patterns.template.concrete;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.realusecase.patterns.template.AbstractPayloadProcessor;

public class BigQueryPayloadProcessor extends AbstractPayloadProcessor {

	@Override
	public String resourceType() {
		return "BIGQUERY";
	}

	@Override
	protected List<Map<String, Object>> transform(List<Map<String, Object>> data) {
		List<Map<String, Object>> sanitized = new ArrayList<>();
		for (Map<String, Object> row : data) {
			Map<String, Object> out = new LinkedHashMap<>();
			for (Map.Entry<String, Object> entry : row.entrySet()) {
				out.put(entry.getKey().replaceAll("[^a-z0-9_]", "_"), entry.getValue());
			}
			sanitized.add(out);
		}
		return sanitized;
	}
}
```

Line by line:

- `package com.realusecase.patterns.template.concrete;` — declares this class's package as `com.realusecase.patterns.template.concrete`. Placing concrete implementations in a `concrete` sub-package of the abstract contract is a common convention that signals "these are implementations, not the contract".
- `import java.util.ArrayList;` — brings `ArrayList` into scope; used to build the sanitised result list inside the overridden `transform()`.
- `import java.util.LinkedHashMap;` — brings `LinkedHashMap` into scope; used for each sanitised row so column order is preserved, exactly as in the base class.
- `import java.util.List;` — brings `List` into scope; the override's parameter and return types must match the base method's `List<Map<String, Object>>` signature.
- `import java.util.Map;` — brings `Map` into scope; each row is again a column-name→value map.
- `import com.realusecase.patterns.template.AbstractPayloadProcessor;` — brings the abstract base class into scope so it can be named in the `extends` clause; required because this class lives in a different package.
- `public class BigQueryPayloadProcessor extends AbstractPayloadProcessor {` — declares the concrete class and establishes inheritance. `extends AbstractPayloadProcessor` means it inherits the `final` template `processPayload()`, supplies the mandatory `resourceType()`, and — unlike the context processor — overrides the `transform()` hook.
- `@Override` (above `resourceType`) — asks the compiler to verify this method really overrides a base-class method; a signature typo would fail the build instead of silently defining a new unrelated method.
- `public String resourceType() {` — the concrete implementation of the abstract identity method. `public` matches the base declaration's visibility (an override cannot narrow access).
- `return "BIGQUERY";` — returns the identity token for this processor; `main()` prints it as the label before the processed payload.
- `@Override` (above `transform`) — again asks the compiler to confirm this overrides the base hook `transform(List<Map<String, Object>>)`; if the parameter or return type drifted, the build would fail rather than create a method the template never calls.
- `protected List<Map<String, Object>> transform(List<Map<String, Object>> data) {` — overrides the hook. `protected` keeps the same visibility as the base declaration. At this point `data` has *already* been lower-cased by the template, so this method only needs to fix the remaining BigQuery constraint: illegal characters in column names.
- `List<Map<String, Object>> sanitized = new ArrayList<>();` — creates a fresh list for the sanitised rows, again avoiding mutation of the incoming (already-normalised) list.
- `for (Map<String, Object> row : data) {` — iterates over each normalised row.
- `Map<String, Object> out = new LinkedHashMap<>();` — creates a fresh order-preserving output map for the current row.
- `for (Map.Entry<String, Object> entry : row.entrySet()) {` — iterates over each field of the row.
- `out.put(entry.getKey().replaceAll("[^a-z0-9_]", "_"), entry.getValue());` — the **BigQuery-specific step**: `replaceAll("[^a-z0-9_]", "_")` replaces every character that is *not* a lower-case letter, digit, or underscore with an underscore, and re-inserts the value unchanged. Because the template already lower-cased the key, this leaves valid characters untouched and only rewrites spaces/punctuation — e.g. `"first name"` becomes `"first_name"`, a legal BigQuery column name, while `"email"` is already valid and passes through.
- `sanitized.add(out);` — appends the sanitised row to the result list.
- `return sanitized;` — returns the BigQuery-safe rows; this becomes the return value of `processPayload()` for a `BigQueryPayloadProcessor`.
- `}` — closes the `BigQueryPayloadProcessor` class body.

---

### `ContextPayloadProcessor.java`

```java
package com.realusecase.patterns.template.concrete;

import com.realusecase.patterns.template.AbstractPayloadProcessor;

public class ContextPayloadProcessor extends AbstractPayloadProcessor {

	@Override
	public String resourceType() {
		return "CONTEXT";
	}
}
```

Line by line:

- `package com.realusecase.patterns.template.concrete;` — declares the same `concrete` sub-package used by `BigQueryPayloadProcessor`; both concrete processors live together, separate from the abstract contract.
- `import com.realusecase.patterns.template.AbstractPayloadProcessor;` — brings the abstract base class into scope so it can be named in the `extends` clause; required because this class is in a different package.
- `public class ContextPayloadProcessor extends AbstractPayloadProcessor {` — declares the concrete processor for the generic context/store sink. It inherits the `final` template and, crucially, does **not** override `transform()` — so it uses the base class's default identity hook.
- `@Override` — compiler-checked override marker for the abstract identity method; same correctness guard as in the BigQuery processor.
- `public String resourceType() {` — concrete implementation of the mandatory identity method, with matching `public` visibility.
- `return "CONTEXT";` — returns this processor's identity token, printed as the label by `main()`.
- `}` — closes the `ContextPayloadProcessor` class body. Because there is no `transform()` here, `processPayload()` for a context processor runs normalisation and then the inherited no-op hook, emitting the normalised rows unchanged — demonstrating the "inherit the default step" half of the pattern.

---

### `TemplateMethodDesignPattern.java`

```java
package com.realusecase.patterns;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.realusecase.patterns.template.AbstractPayloadProcessor;
import com.realusecase.patterns.template.concrete.BigQueryPayloadProcessor;
import com.realusecase.patterns.template.concrete.ContextPayloadProcessor;

public class TemplateMethodDesignPattern {

	public static void main(String[] args) {
		List<Map<String, Object>> data = new ArrayList<>();
		Map<String, Object> row = new LinkedHashMap<>();
		row.put("First Name", "avinash");
		row.put("EMAIL", "a@b.com");
		data.add(row);

		AbstractPayloadProcessor context = new ContextPayloadProcessor();
		AbstractPayloadProcessor bigquery = new BigQueryPayloadProcessor();
		System.out.println(context.resourceType() + " -> " + context.processPayload(data));
		System.out.println(bigquery.resourceType() + " -> " + bigquery.processPayload(data));
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — declares the driver in the root package, one level above the `template` and `template.concrete` sub-packages. Keeping the demo/entry class at the package root, separate from the pattern classes, mirrors how a Spring application's main class sits at the top-level package.
- `import java.util.ArrayList;` — brings `ArrayList` into scope to build the mutable list that holds the test rows.
- `import java.util.LinkedHashMap;` — brings `LinkedHashMap` into scope to build the test row with predictable key order, so the printed output is stable.
- `import java.util.List;` — brings `List` into scope; used as the declared type of `data`, programming to the interface.
- `import java.util.Map;` — brings `Map` into scope; used as the declared type of `row`.
- `import com.realusecase.patterns.template.AbstractPayloadProcessor;` — brings the abstract type into scope so the processor variables can be declared by the abstraction rather than by concrete type.
- `import com.realusecase.patterns.template.concrete.BigQueryPayloadProcessor;` — brings the BigQuery concrete class into scope for instantiation.
- `import com.realusecase.patterns.template.concrete.ContextPayloadProcessor;` — brings the Context concrete class into scope for instantiation.
- `public class TemplateMethodDesignPattern {` — declares the public driver class; it holds `main()` and plays the "client" role in the pattern.
- `public static void main(String[] args) {` — the JVM entry point. `static` so no instance is needed; `void` because results are communicated via `System.out`; `String[] args` receives command-line arguments (unused here).
- `List<Map<String, Object>> data = new ArrayList<>();` — creates the test dataset: a list that will hold the payload rows. Declared as `List` for flexibility; `ArrayList` chosen for O(1) amortised appends.
- `Map<String, Object> row = new LinkedHashMap<>();` — creates one test row as an order-preserving map, so `"First Name"` always precedes `"EMAIL"` in the output.
- `row.put("First Name", "avinash");` — inserts the first field with the mixed-case, space-containing key `"First Name"` and value `"avinash"`. The space and mixed case are deliberate: they exercise *both* the lower-casing step *and* the BigQuery character-sanitisation step, so the two processors visibly differ.
- `row.put("EMAIL", "a@b.com");` — inserts the second field with the all-upper-case key `"EMAIL"` and value `"a@b.com"`. After lower-casing this becomes `"email"`, which is already BigQuery-legal, so it demonstrates a field that passes both processors identically.
- `data.add(row);` — adds the constructed row to the dataset; `data` is now `[{First Name=avinash, EMAIL=a@b.com}]`.
- `AbstractPayloadProcessor context = new ContextPayloadProcessor();` — instantiates the context processor but stores it in a variable of the *abstract* type. This is the essence of polymorphism: the client depends on the abstraction; only the construction site names the concrete class.
- `AbstractPayloadProcessor bigquery = new BigQueryPayloadProcessor();` — same for the BigQuery processor. Both variables are the abstract type, so identical client code drives any processor in the hierarchy.
- `System.out.println(context.resourceType() + " -> " + context.processPayload(data));` — calls `resourceType()` on the context processor (`"CONTEXT"`), then `processPayload(data)` (runs the template: lower-case keys, then the inherited identity hook), concatenates them with `" -> "`, and prints. Because the context processor keeps the default hook, the space in `"first name"` survives.
- `System.out.println(bigquery.resourceType() + " -> " + bigquery.processPayload(data));` — the identical client call on the BigQuery processor. `resourceType()` returns `"BIGQUERY"`; `processPayload(data)` runs the *same* template but dispatches to the *overridden* `transform()`, which rewrites `"first name"` to `"first_name"`. Note `data` is passed unmodified again — the template's defensive copy means the first call did not mutate it.
- `}` — closes `main`.
- `}` — closes the `TemplateMethodDesignPattern` class body.

---

## Why these design decisions

**Why the Template Method pattern was chosen**
Field-name normalisation is a platform-wide invariant: every sink must run it or downstream SQL/schema logic breaks. Only the post-normalisation shaping differs per sink. Template Method encodes this exactly — the invariant lives once inside `processPayload()`, and the variant is a single clearly-labelled extension point (`transform()`). The alternative — copying the normalisation loop into every processor — would scatter the invariant and let the copies drift apart over time.

**Why `processPayload()` is `final`**
`final` prevents a subclass from overriding the template and accidentally (or deliberately) skipping normalisation or reordering the steps. Without it, a processor could bypass the lower-casing and silently emit mixed-case columns downstream. `final` turns "always normalise first" from a convention into a compiler-enforced guarantee.

**Why the normalisation step is inlined, not its own overridable method**
The lower-casing is invariant — no sink is ever allowed to change it. Extracting it into an overridable method would invite exactly the divergence the pattern exists to prevent. Keeping it inline inside the `final` template makes it structurally impossible to override.

**Why `transform()` is a hook (non-abstract, with a default) rather than abstract**
Not every sink needs post-normalisation shaping. The context store does not. If `transform()` were abstract, `ContextPayloadProcessor` would be forced to write a pointless `return data;` body. The default no-op hook keeps such subclasses lean — they override *only* when they have something real to add, which is exactly what `BigQueryPayloadProcessor` does.

**Why `BigQueryPayloadProcessor` overrides `transform()` but `ContextPayloadProcessor` does not**
This is what makes the demo actually demonstrate the pattern. The two processors now differ in a *real, sink-appropriate* way: BigQuery has genuine column-naming rules (lower case, only `[a-z0-9_]`), so it sanitises further; the context store has no such rule, so it inherits the identity hook. Same template, two different outcomes, driven entirely by which step each subclass chose to override.

**Why `resourceType()` is abstract even though the template never calls it**
Every processor must carry an identity used for logging and routing in real systems, and there is no sensible generic default. Making it abstract forces each concrete class to declare its identity explicitly, turning a runtime omission into a compile-time error. It is deliberately outside the `processPayload()` algorithm because identity is metadata the client reads, not a step of the transformation.

**Why the processors are typed as `AbstractPayloadProcessor` in `main()`**
It shows the client never needs to know the concrete class. In a Spring service these would be injected by the abstract type and a dispatcher would call `processPayload()` without caring which sink is behind it. Declaring the variables by the abstraction mirrors that dependency-inversion style.

**Why `LinkedHashMap` everywhere**
`LinkedHashMap` preserves insertion order, making `toString()` output deterministic and the expected output stable. `HashMap` would produce arbitrary key ordering, making the example harder to reason about and its output non-reproducible.

**Why `processPayload()` builds new lists instead of mutating its input**
The template copies into a fresh `lowered` list (and BigQuery's `transform()` copies into a fresh `sanitized` list) rather than editing the caller's `data`. That is why the same `data` object can be handed to both processors in sequence and still yield correct results — the first call leaves it untouched for the second.

**Trade-offs**
- The `final` template is intentionally restrictive: a subclass that genuinely needs to change the *outer* structure cannot. If that ever became a real requirement, Strategy or Decorator would be the better fit.
- The pattern adds one level of indirection (callers always go through `processPayload()`), a negligible cost for the guarantee it buys.
- Adding a new sink (say a Kafka processor that prunes fields) means adding one class that overrides `transform()` — no existing file changes. That Open/Closed extensibility is the payoff.

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. `main()` begins.
2. An empty `ArrayList` named `data` is created.
3. A `LinkedHashMap` named `row` is created and populated to `{First Name=avinash, EMAIL=a@b.com}` (insertion order preserved).
4. `row` is added to `data`; `data` is now `[{First Name=avinash, EMAIL=a@b.com}]`.
5. `ContextPayloadProcessor` is instantiated and assigned to the abstract-typed variable `context`.
6. `BigQueryPayloadProcessor` is instantiated and assigned to the abstract-typed variable `bigquery`.
7. **First `println`** — `context.resourceType()` dispatches to `ContextPayloadProcessor.resourceType()`, returning `"CONTEXT"`.
8. `context.processPayload(data)` dispatches to the `final` `AbstractPayloadProcessor.processPayload()`:
   - `lowered` is created empty.
   - The single row `{First Name=avinash, EMAIL=a@b.com}` is visited.
   - `out` is created empty.
   - Field 1: key `"First Name"` → `"first name"`, value `"avinash"` → `out` = `{first name=avinash}`.
   - Field 2: key `"EMAIL"` → `"email"`, value `"a@b.com"` → `out` = `{first name=avinash, email=a@b.com}`.
   - `out` is added to `lowered` = `[{first name=avinash, email=a@b.com}]`.
   - `transform(lowered)` is called. `ContextPayloadProcessor` does not override it, so the base identity hook runs and returns `lowered` unchanged.
   - `processPayload` returns `[{first name=avinash, email=a@b.com}]`.
9. `"CONTEXT -> [{first name=avinash, email=a@b.com}]"` is printed.
10. **Second `println`** — `bigquery.resourceType()` returns `"BIGQUERY"`.
11. `bigquery.processPayload(data)` runs the *same* `final` template (the original `data` is still `[{First Name=avinash, EMAIL=a@b.com}]` because the first call did not mutate it):
    - Normalisation again produces `lowered` = `[{first name=avinash, email=a@b.com}]`.
    - `transform(lowered)` is called. This time `BigQueryPayloadProcessor.transform()` runs:
      - Key `"first name"` → `replaceAll("[^a-z0-9_]", "_")` → `"first_name"`.
      - Key `"email"` → already all `[a-z0-9_]` → `"email"` unchanged.
      - Returns `[{first_name=avinash, email=a@b.com}]`.
    - `processPayload` returns `[{first_name=avinash, email=a@b.com}]`.
12. `"BIGQUERY -> [{first_name=avinash, email=a@b.com}]"` is printed.
13. `main()` returns; the JVM exits.

---

## Expected output

```
CONTEXT -> [{first name=avinash, email=a@b.com}]
BIGQUERY -> [{first_name=avinash, email=a@b.com}]
```

The two lines differ in exactly one place — `first name` vs `first_name` — which is the pattern working: the same `final` template ran for both processors, and the only thing that varied was the overridable `transform()` step.

---

## How to run

```bash
# From the module root directory
JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile

java -cp target/classes com.realusecase.patterns.TemplateMethodDesignPattern
```

The `-o` (offline) flag works once the parent reactor and dependencies are already in your local Maven cache; drop it on a first build if resolution fails.

---

## Other real-world problems this pattern can solve

| Domain | Fixed template (invariant) | Hook / variant step |
|---|---|---|
| **Data ingestion (this module)** | Normalise field names to lower case | Sink-specific column shaping (BigQuery sanitisation vs none) |
| **Report generation** | Fetch data, format header, body, footer | Body formatting differs per report type (PDF vs CSV vs HTML) |
| **ETL pipelines** | Extract → validate schema → load | Transform step differs per source system |
| **Authentication flows** | Parse token → verify signature → check expiry | Token parsing differs per provider (JWT vs opaque) |
| **Test frameworks** | setUp → run test → tearDown | The actual test logic is the variant |
| **Database ORMs** | Open connection → build query → execute → close | Query building differs per operation (SELECT vs INSERT) |
| **HTTP request lifecycle** | Deserialise → authorise → handle → serialise | Handler logic is the variant; auth and serde are fixed |
| **Batch job frameworks** | Acquire lock → read chunk → write chunk → release | Read/write strategies differ per job |
