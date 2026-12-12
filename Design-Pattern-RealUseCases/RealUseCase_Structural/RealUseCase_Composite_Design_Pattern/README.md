# Composite Design Pattern (Structural)

Treat a tree of objects — individual nodes and whole branches — through one uniform interface, so callers never need to know what they are holding.

## Intent

The Composite pattern solves the problem of needing to work with tree structures where leaf nodes and branch nodes must be treated identically by the code that uses them. Without this pattern, every caller must contain an `instanceof` chain: "if this is a simple condition, do X; if this is a group, loop and recurse." That knowledge leaks into every corner of the codebase.

The pattern composes objects into tree structures to represent part-whole hierarchies. It defines a common abstract type shared by both leaves (which hold data and have no children) and composites (which hold children of the same abstract type). Any operation declared on that common type propagates through the tree automatically via recursion — callers invoke the operation once on the root and the whole tree evaluates itself.

The result is that adding a new kind of leaf or composite does not require any changes to the calling code; the tree can grow in depth and breadth without the consumer knowing or caring.

## How it mirrors production code

The project models a query-builder scenario that appears in virtually every data-driven web application. A user builds a filter in the UI: "age greater than 18, AND (country is India OR country is United States)." The UI works in terms of typed condition objects. The backend must turn those objects into a SQL `WHERE` clause.

Without Composite, the SQL-serialization code would have a conditional tree of its own: check if the object is a simple `UICondition`, then format it; check if it is a group, then loop, then check each child again. Any nesting beyond two levels makes that code branch exponentially.

With Composite, every node — whether a single predicate or a nested AND/OR group — answers the same question: "what is your SQL?" The serialization code is a single `tree.toSql()` call. This mirrors how frameworks like Spring Data's `Specification`, Hibernate's `Predicate`, Elasticsearch's `QueryBuilder`, and Apache Calcite's expression trees all use the same structural idea.

## How the pattern works

Three roles define the pattern:

1. **Component** — the abstract supertype that declares the uniform operation(s). Both leaves and composites extend or implement it.
2. **Leaf** — a concrete subtype with no children. It holds data directly and provides a concrete body for the Component's operations.
3. **Composite** — a concrete subtype that holds a collection of Components (which may themselves be Leaves or other Composites). Its implementation of the Component operation delegates to each child's implementation, typically by iterating and collecting results.

The self-referential nature is the key: the Composite's child list is typed to *Component*, not to a specific concrete type. This is what allows arbitrary nesting — a Composite can contain other Composites to any depth.

## UML class diagram (ASCII)

```
                  ┌─────────────────────────────┐
                  │   «abstract»                │
                  │   AbstractUICondition        │  <── Component
                  ├─────────────────────────────┤
                  │ + toSql(): String            │
                  └──────────────┬──────────────┘
                                 │  extends
              ┌──────────────────┴──────────────────┐
              │                                      │
  ┌───────────▼──────────────┐       ┌──────────────▼─────────────────────────┐
  │      UICondition         │       │         UIComboCondition                │
  │  (Leaf)                  │       │  (Composite)                            │
  ├──────────────────────────┤       ├─────────────────────────────────────────┤
  │ - field    : String      │       │ - comboOp    : Op                       │
  │ - operator : String      │       │ - conditions : List<AbstractUICondition>│
  │ - value    : String      │       ├─────────────────────────────────────────┤
  ├──────────────────────────┤       │ + toSql(): String                       │
  │ + toSql(): String        │       │   (joins children via comboOp)          │
  └──────────────────────────┘       └──────────────────┬──────────────────────┘
                                                         │ holds 1..*
                                                         ▼
                                              AbstractUICondition (self-ref)

  ┌─────────────────┐
  │      Op         │  <── used by UIComboCondition
  ├─────────────────┤
  │  AND            │
  │  OR             │
  └─────────────────┘
```

## The players

- **`AbstractUICondition`** — Component. Abstract base class declaring `toSql()`. The single type reference all callers and child lists are typed to; enforces the uniform interface without which the tree cannot be traversed homogeneously.
- **`UICondition`** — Leaf. Holds one atomic SQL predicate (field, operator, value). Has no children. Implements `toSql()` by formatting its three fields into a SQL comparison string.
- **`UIComboCondition`** — Composite. Holds an `Op` and a list of `AbstractUICondition` children (leaves or other composites). Implements `toSql()` by mapping each child to its SQL, joining them with the operator, and wrapping the result in parentheses.
- **`Op`** — Value type / enum. Represents the boolean combining operator (`AND` / `OR`). Not part of the Composite pattern itself; it is a domain value that `UIComboCondition` uses to produce correct SQL.
- **`CompositeDesignPattern`** — Client / entry point. Assembles the tree using constructors and calls `toSql()` on the root. Declares the root as `AbstractUICondition` to demonstrate that the client does not need to know the concrete type it holds.

---

## Code walkthrough — every line explained

The five source files are read in dependency order: the Component, the operator enum, the Leaf, the Composite, and finally the main class that assembles everything.

---

### `AbstractUICondition.java`

```java
package com.realusecase.patterns.composite;

public abstract class AbstractUICondition {

    public abstract String toSql();
}
```

Line by line:

- `package com.realusecase.patterns.composite;` — Declares the Java package for this file, placing it in the `composite` sub-package of the broader `patterns` module. All five Composite-pattern types live together in this package; the main demo class lives one level up at `com.realusecase.patterns`.
- *(blank line)* — A blank line separating the package statement from the class declaration, as required by Java convention.
- `public abstract class AbstractUICondition {` — `public` makes the type visible to any package, including the main demo class. `abstract` prevents direct instantiation — no caller can do `new AbstractUICondition()`. This forces every concrete subclass to provide an implementation of `toSql()`. The name "AbstractUICondition" signals its role: it is the abstract Component in the Composite pattern, representing any node in a UI-filter tree. The opening brace `{` begins the class body.
- *(blank line)* — Visual separation between the class declaration and its single member declaration.
- `public abstract String toSql();` — Declares the one operation every node in the tree must support. `public` ensures it is callable from outside the package (the main class needs to call it on the root). `abstract` means no body is provided here; concrete subclasses are obligated to override it. The return type `String` is exactly right for this domain: SQL is text, so a `String` output is the natural common currency. The method name `toSql()` is self-documenting and mirrors conventions in frameworks like Hibernate and Spring Data. The semicolon (no braces) ends the abstract method signature with no body.
- `}` — The closing brace that ends the `AbstractUICondition` class body.

---

### `Op.java`

```java
package com.realusecase.patterns.composite;

public enum Op {
    AND, OR;
}
```

Line by line:

- `package com.realusecase.patterns.composite;` — Declares the same package as the other composite types so that `UIComboCondition` can reference `Op` without an import statement, and so that the type is logically grouped with the rest of the pattern's pieces.
- *(blank line)* — Blank line between the package declaration and the enum declaration, per Java convention.
- `public enum Op {` — `public` makes the enum accessible from other packages (the main class uses it as `Op.AND` and `Op.OR`). `enum` rather than a `String` constant or integer constant is a deliberate type-safety choice: the compiler rejects any value other than `AND` or `OR` at compile time, eliminating runtime bugs from typos like `"and"` or `"&&"`. The opening brace begins the enum body.
- `AND, OR;` — Declares the two enum constants. `AND` corresponds to the SQL `AND` operator (all conditions must be true); `OR` corresponds to SQL `OR` (any condition may be true). `Op.name()` — used later in `UIComboCondition.toSql()` — returns the name of the constant as a `String` (e.g., `"AND"`, `"OR"`), which is exactly what must be placed between SQL clauses. The trailing semicolon is required by Java's enum syntax when the constants are followed by a closing brace even with no additional members.
- `}` — The closing brace that ends the `Op` enum body.

---

### `UICondition.java`

```java
package com.realusecase.patterns.composite;

public class UICondition extends AbstractUICondition {

    private final String field;
    private final String operator;
    private final String value;

    public UICondition(String field, String operator, String value) {
        this.field = field;
        this.operator = operator;
        this.value = value;
    }

    @Override
    public String toSql() {
        return field + " " + operator + " '" + value + "'";
    }
}
```

Line by line:

- `package com.realusecase.patterns.composite;` — Declares the file's package, placing `UICondition` alongside `AbstractUICondition` and the other composite types.
- *(blank line)* — Blank line separating the package declaration from the class declaration.
- `public class UICondition extends AbstractUICondition {` — `public` allows instantiation from the main demo class in a different package. `extends AbstractUICondition` makes `UICondition` a concrete subtype of the Component — it can now be stored in any variable or list typed as `AbstractUICondition`, and it is required by the compiler to implement `toSql()`. This is the Leaf role in the Composite pattern: it has data but no children. The opening brace begins the class body.
- *(blank line)* — Blank line between the class declaration and the field declarations.
- `private final String field;` — Stores the SQL column name (e.g., `"age"`, `"country"`). `private` encapsulates the field so it cannot be mutated from outside the class. `final` ensures the field is assigned exactly once — in the constructor — and never reassigned, making the object effectively immutable. Immutability is the right default for value objects like this condition node.
- `private final String operator;` — Stores the SQL comparison operator (e.g., `">"`, `"="`, `"!="`). `private final` for the same encapsulation and immutability reasons as `field`. Using a raw `String` gives flexibility — any valid SQL operator token can be passed without creating a new enum constant — while the enum approach for `Op` is reserved for the closed set of logical combinators.
- `private final String value;` — Stores the right-hand side of the comparison (e.g., `"18"`, `"IN"`, `"US"`). `private final` for the same reasons as the fields above. In a production system this might be typed more richly (e.g., `Object` with a type hint, or a parameterized binding), but `String` is sufficient for demonstrating the pattern's structure.
- *(blank line)* — Blank line separating the field block from the constructor.
- `public UICondition(String field, String operator, String value) {` — Opens the constructor. `public` lets the main class (in a different package) create instances. The three parameters mirror the three fields; all are typed `String`. The constructor is the only way to set the fields, which reinforces immutability. The opening brace begins the constructor body.
- `this.field = field;` — Assigns the constructor parameter `field` to the instance field `this.field`. The `this.` qualifier is required because the parameter and the instance field share the same name; without it, the assignment would be a no-op (assigning the local variable to itself).
- `this.operator = operator;` — Assigns the constructor parameter `operator` to the instance field `this.operator`. Same name-shadowing disambiguation pattern as the previous line.
- `this.value = value;` — Assigns the constructor parameter `value` to the instance field `this.value`. Same pattern. After these three assignments, all `final` fields are initialized and the object is fully constructed and immutable.
- `}` — The closing brace that ends the constructor body.
- *(blank line)* — Blank line separating the constructor from the `toSql` method.
- `@Override` — Annotation that instructs the Java compiler to verify that the method immediately below actually overrides a method inherited from a supertype. If the signature does not match `AbstractUICondition.toSql()` exactly (wrong name, wrong return type, wrong parameters), the compiler reports an error. This is a safety net against accidental overloading instead of overriding.
- `public String toSql() {` — Opens the concrete implementation of the abstract operation inherited from `AbstractUICondition`. `public` matches the visibility of the abstract declaration (you cannot narrow visibility in an override). `String` is the return type. This is the only method the Composite pattern requires of a Leaf; all business logic lives in this one method. The opening brace begins the method body.
- `return field + " " + operator + " '" + value + "'";` — Builds and returns a SQL predicate string by concatenating the three fields with appropriate separators. A space separates each token: `field`, then the comparison `operator`, then the `value` enclosed in single quotes. Single quotes are the SQL standard for string literals, so this produces output like `age > '18'` or `country = 'IN'`. In production, value quoting and escaping would be handled by a parameterized query builder to prevent SQL injection; here, literal concatenation is acceptable for the pattern demonstration.
- `}` — The closing brace that ends the `toSql()` method body.
- `}` — The closing brace that ends the `UICondition` class body.

---

### `UIComboCondition.java`

```java
package com.realusecase.patterns.composite;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class UIComboCondition extends AbstractUICondition {

    private final Op comboOp;
    private final List<AbstractUICondition> conditions;

    public UIComboCondition(Op comboOp, AbstractUICondition... conditions) {
        this.comboOp = comboOp;
        this.conditions = new ArrayList<>(Arrays.asList(conditions));
    }

    @Override
    public String toSql() {
        return "(" + conditions.stream().map(AbstractUICondition::toSql)
                .collect(Collectors.joining(" " + comboOp.name() + " ")) + ")";
    }
}
```

Line by line:

- `package com.realusecase.patterns.composite;` — Declares the package, placing the Composite class alongside the Component and Leaf it depends on. Being in the same package means it can reference `Op` without an import.
- *(blank line)* — Blank line between the package declaration and the import block.
- `import java.util.ArrayList;` — Brings `ArrayList` into scope. It is used in the constructor to create a mutable copy of the varargs array, stored as the child list. `ArrayList` is preferred over `Arrays.asList`'s fixed-size list because it allows future extension (e.g., an `addCondition` method could be added later without changing this line).
- `import java.util.Arrays;` — Brings `Arrays` into scope. The static method `Arrays.asList()` is used in the constructor to convert the varargs `AbstractUICondition[]` into a `List` before wrapping it in an `ArrayList`.
- `import java.util.List;` — Brings the `List` interface into scope so the field declaration `List<AbstractUICondition>` compiles. Using the interface type for the field (rather than `ArrayList`) is a standard best practice: the field declaration is insulated from any future change of the concrete list implementation.
- `import java.util.stream.Collectors;` — Brings `Collectors` into scope for use in `toSql()`. Specifically, `Collectors.joining(delimiter)` is a terminal stream operation that concatenates all string elements in the stream into a single `String`, placing `delimiter` between them.
- *(blank line)* — Blank line separating the import block from the class declaration.
- `public class UIComboCondition extends AbstractUICondition {` — `public` allows instantiation from the main class in the parent package. `extends AbstractUICondition` makes `UIComboCondition` a Component: it can be stored anywhere a `UICondition` can be stored, and crucially, it can be stored inside another `UIComboCondition`'s child list — this is the self-referential closure that enables arbitrary tree nesting. The opening brace begins the class body.
- *(blank line)* — Blank line between the class declaration and the field declarations.
- `private final Op comboOp;` — Stores the boolean combining operator for this node (`Op.AND` or `Op.OR`). `private` encapsulates it. `final` makes it immutable after construction. It is an `Op` enum value rather than a `String` because the set of valid values is closed and known at compile time — using an enum makes the constraint machine-checked.
- `private final List<AbstractUICondition> conditions;` — The child collection. Typed to `List<AbstractUICondition>` — the Component type, not a concrete leaf or composite type — so it can hold any mix of `UICondition` instances and other `UIComboCondition` instances, interchangeably. This is the structural heart of the Composite pattern: the Composite's children are typed to the abstract Component, enabling recursive composition to any depth. `private final` ensures the reference itself cannot be reassigned after construction (though the list's contents can be modified, which is intentional for extensibility).
- *(blank line)* — Blank line separating the fields from the constructor.
- `public UIComboCondition(Op comboOp, AbstractUICondition... conditions) {` — Opens the constructor. `public` allows instantiation from other packages. The first parameter `comboOp` takes the boolean operator. The second uses Java's varargs syntax (`AbstractUICondition... conditions`): the caller can pass two, three, four, or any number of children inline as a comma-separated argument list; the compiler packs them into an `AbstractUICondition[]` array. This varargs design means the usage site reads naturally — `new UIComboCondition(Op.AND, cond1, cond2, cond3)` — without requiring callers to construct a list themselves. The opening brace begins the constructor body.
- `this.comboOp = comboOp;` — Assigns the constructor parameter `comboOp` to the instance field `this.comboOp`. The `this.` qualifier disambiguates the parameter from the field as both share the same name.
- `this.conditions = new ArrayList<>(Arrays.asList(conditions));` — Two steps in one expression. First, `Arrays.asList(conditions)` converts the varargs array (`AbstractUICondition[]`) into a `List<AbstractUICondition>` — but `Arrays.asList` returns a fixed-size list backed by the array, which does not support `add` or `remove`. Second, `new ArrayList<>(...)` wraps that fixed-size list in a proper, mutable `ArrayList`, using the copy constructor. The result is an independent, mutable list of children. The diamond `<>` lets the compiler infer the generic type parameter from context.
- `}` — The closing brace that ends the constructor body.
- *(blank line)* — Blank line separating the constructor from the `toSql` method.
- `@Override` — Annotation confirming that the method below overrides `toSql()` from `AbstractUICondition`. The compiler verifies the signature; any mismatch is a compile error, not a silent bug.
- `public String toSql() {` — Opens the Composite's implementation of the uniform operation. This is the Composite pattern's recursive step: when called, it will call `toSql()` on each of its children, each of which may in turn call `toSql()` on their own children, producing depth-first recursive traversal of the whole subtree rooted here.
- `return "(" + conditions.stream().map(AbstractUICondition::toSql)` — Starts building the return value. `conditions.stream()` creates a sequential stream over the child list. `.map(AbstractUICondition::toSql)` applies the method reference `toSql` to each child element, transforming each `AbstractUICondition` to its `String` SQL fragment. Because the children are typed to `AbstractUICondition`, the JVM dispatches polymorphically: a `UICondition` child produces a simple predicate string; a `UIComboCondition` child recursively produces its own parenthesised group. This line is the Composite pattern's core mechanism. The leading `"("` string opens the SQL parenthesis for this group. The expression continues on the next line.
- `.collect(Collectors.joining(" " + comboOp.name() + " ")) + ")";` — `comboOp.name()` returns the enum constant's name as a `String` — either `"AND"` or `"OR"` — exactly the SQL keyword needed between clauses. The full delimiter string is therefore `" AND "` or `" OR "` (with surrounding spaces). `Collectors.joining(delimiter)` concatenates all the stream's string elements into one string, placing the delimiter between adjacent elements. The trailing `+ ")"` closes the SQL parenthesis, wrapping the entire joined expression. This parenthesisation is essential for correct SQL operator-precedence semantics: an AND group containing an OR subgroup must be parenthesised to evaluate correctly.
- `}` — The closing brace that ends the `toSql()` method body.
- `}` — The closing brace that ends the `UIComboCondition` class body.

---

### `CompositeDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.composite.AbstractUICondition;
import com.realusecase.patterns.composite.Op;
import com.realusecase.patterns.composite.UICondition;
import com.realusecase.patterns.composite.UIComboCondition;

public class CompositeDesignPattern {

    public static void main(String[] args) {
        AbstractUICondition tree = new UIComboCondition(Op.AND,
                new UICondition("age", ">", "18"),
                new UIComboCondition(Op.OR,
                        new UICondition("country", "=", "IN"),
                        new UICondition("country", "=", "US")));
        System.out.println(tree.toSql());
    }
}
```

Line by line:

- `package com.realusecase.patterns;` — Declares the main class's package. It lives one level above the composite sub-package, reflecting its role as the entry point for the demonstration rather than as part of the pattern's own type hierarchy.
- *(blank line)* — Blank line between the package statement and the import block.
- `import com.realusecase.patterns.composite.AbstractUICondition;` — Brings the abstract Component type into scope. This import is what allows the local variable `tree` to be declared as `AbstractUICondition` — the supertype — rather than as the concrete `UIComboCondition`. Declaring it as the supertype is a deliberate demonstration that the client code does not need to know the concrete type it holds; it only needs to know it can call `toSql()`.
- `import com.realusecase.patterns.composite.Op;` — Brings the `Op` enum into scope so the main method can reference `Op.AND` and `Op.OR` as constructor arguments without the fully-qualified name.
- `import com.realusecase.patterns.composite.UICondition;` — Brings the Leaf class into scope so the main method can call `new UICondition(...)` to create leaf nodes.
- `import com.realusecase.patterns.composite.UIComboCondition;` — Brings the Composite class into scope so the main method can call `new UIComboCondition(...)` to create branch nodes. Although the variable `tree` is typed as `AbstractUICondition`, the constructor call on the right-hand side must still name the concrete class.
- *(blank line)* — Blank line between the import block and the class declaration.
- `public class CompositeDesignPattern {` — `public` makes the class visible to the JVM launcher. The class name matches the filename (Java requires this for public classes). This class has no role in the Composite pattern's type hierarchy; it exists solely to assemble and exercise the tree. The opening brace begins the class body.
- *(blank line)* — Blank line between the class declaration and the `main` method declaration.
- `public static void main(String[] args) {` — The standard Java entry point signature required by the JVM launcher. `public` lets the JVM call it from outside the class. `static` means no instance of `CompositeDesignPattern` needs to exist before the method runs. `void` declares no return value. `String[] args` receives any command-line arguments (unused here). The opening brace begins the method body.
- `AbstractUICondition tree = new UIComboCondition(Op.AND,` — Declares and initialises the root of the condition tree. The variable type is `AbstractUICondition` — the Component supertype — not `UIComboCondition`. This is a key design statement: from this point forward, the code only interacts with the tree through the abstract interface; the fact that the root happens to be a `UIComboCondition` is irrelevant to anything below this line. The right-hand side constructs the root node: a Composite with `Op.AND` as its combining operator. The constructor expects varargs children; those follow on the next lines. The opening parenthesis is not yet closed — this is a multi-line constructor call.
- `new UICondition("age", ">", "18"),` — Creates the first child of the `AND` composite: a Leaf that will produce `age > '18'` when `toSql()` is called on it. The three arguments are the column name, comparison operator, and value. This is passed as the first varargs element to the outer `UIComboCondition` constructor. The trailing comma separates it from the next varargs element.
- `new UIComboCondition(Op.OR,` — Creates the second child of the `AND` composite: another Composite, this time an `OR` group. Passing a `UIComboCondition` where an `AbstractUICondition` is expected is legal because `UIComboCondition extends AbstractUICondition`. This is the nesting that demonstrates the pattern's power — a composite inside a composite, to arbitrary depth. This constructor call is itself not yet complete; its children follow on the next lines.
- `new UICondition("country", "=", "IN"),` — Creates the first child of the `OR` composite: a Leaf that will produce `country = 'IN'`. Passed as the first varargs element to the inner `UIComboCondition(Op.OR, ...)` constructor. The trailing comma separates it from the next argument.
- `new UICondition("country", "=", "US")));` — Creates the second child of the `OR` composite: a Leaf that will produce `country = 'US'`. The three closing parentheses are meaningful: the first closes the inner `UIComboCondition(Op.OR, ...)` constructor call; the second closes the outer `UIComboCondition(Op.AND, ...)` constructor call; the third closes the assignment expression's right-hand side. The semicolon ends the whole statement.
- `System.out.println(tree.toSql());` — Calls `toSql()` on the root node, which recursively traverses the entire tree and returns a complete SQL fragment as a single `String`. `System.out.println` prints that string to standard output and appends a newline. This is the payoff of the Composite pattern: the caller invokes one method on one object and the entire tree serialises itself, regardless of its depth or shape.
- `}` — The closing brace that ends the `main` method body.
- `}` — The closing brace that ends the `CompositeDesignPattern` class body.

---

## Why these design decisions

**Why Composite for a query builder?**
SQL WHERE clauses form a strict boolean expression tree: leaves are predicates (`age > 18`), branches are logical groups (`AND`, `OR`). Any solution that handles "flat" conditions separately from "nested" conditions forces conditional logic into the caller every time conditions are processed — serialised, counted, validated, modified. Composite eliminates this by making the tree self-describing: the caller asks "what is your SQL?" and the tree answers for itself.

**Why an abstract class instead of an interface?**
Both would work for this minimal example because there is no shared state in the Component. An abstract class was chosen to leave open the possibility of adding shared default behaviour (e.g., a `negate()` wrapper or a `validate()` method with a default implementation) without breaking all existing subclasses. In production systems this is often the trade-off: interface for maximum flexibility, abstract class when you anticipate shared behaviour.

**Why varargs in the Composite constructor?**
Requiring callers to build a `List` before constructing a `UIComboCondition` would make the demo code at least twice as long. Varargs let the tree be assembled in a single nested expression, which directly mirrors how the logical tree is mentally structured. The defensive `new ArrayList<>(Arrays.asList(...))` inside the constructor means callers are never exposed to the original array reference.

**Why wrap with parentheses in the Composite's toSql?**
Without parentheses, `a AND b OR c AND d` would have ambiguous precedence in SQL (different databases have different precedence rules). Wrapping every composite group in `(...)` produces unambiguous output regardless of nesting depth. It also makes the output human-readable — the parentheses directly reflect the tree structure.

| Aspect | Benefit | Trade-off |
|---|---|---|
| Uniform interface | Callers are decoupled from tree shape and depth | All Component operations must make sense for both leaves and composites |
| Recursive structure | Arbitrary nesting depth without changing any code | Deep trees may produce stack-overflow in pathological cases |
| Immutable leaves | Thread-safe by default; safe to share across threads | Modifying a leaf requires constructing a new one |
| Op enum | Compile-time enforcement; easy to add `NOT`, `XOR` later | Not as easily extensible by third parties as an interface would be |

---

## Execution flow (step-by-step trace of main())

1. The JVM calls `CompositeDesignPattern.main()`. Three `UICondition` leaf objects are constructed first (Java evaluates inner constructors before outer ones): `UICondition("age",">","18")`, `UICondition("country","=","IN")`, and `UICondition("country","=","US")`.
2. The inner `UIComboCondition(Op.OR, leaf_IN, leaf_US)` is constructed. Its `conditions` list holds the two country leaf objects.
3. The outer `UIComboCondition(Op.AND, leaf_age, inner_OR)` is constructed. Its `conditions` list holds the age leaf and the OR composite. The result is assigned to `tree` as an `AbstractUICondition` reference pointing at the outer AND composite.
4. `tree.toSql()` is called on the root (the AND composite). It opens a stream over its two children.
5. First child: `leaf_age.toSql()` is called. Returns `"age > '18'"`.
6. Second child: `inner_OR.toSql()` is called. It opens a stream over its two children.
7. First child of OR: `leaf_IN.toSql()` is called. Returns `"country = 'IN'"`.
8. Second child of OR: `leaf_US.toSql()` is called. Returns `"country = 'US'"`.
9. The OR composite collects the stream: joins `"country = 'IN'"` and `"country = 'US'"` with delimiter `" OR "`, wraps in parentheses. Returns `"(country = 'IN' OR country = 'US')"`.
10. Back in the AND composite's stream: collects `"age > '18'"` and `"(country = 'IN' OR country = 'US')"`, joins with `" AND "`, wraps in parentheses. Returns `"(age > '18' AND (country = 'IN' OR country = 'US'))"`.
11. `System.out.println` prints the final string to standard output followed by a newline.

## Expected output

```
(age > '18' AND (country = 'IN' OR country = 'US'))
```

The outer parentheses enclose the top-level AND group. Inside, the first predicate is `age > '18'`. After the `AND` keyword comes the OR subgroup, itself enclosed in parentheses: `(country = 'IN' OR country = 'US')`. The nesting directly mirrors the tree structure built in `main()`.

## How to run

```bash
# Build and package (offline, using the local Maven repository)
mvn -o clean package -DskipTests

# Run the main class directly from the compiled output
java -cp target/classes com.realusecase.patterns.CompositeDesignPattern
```

Alternatively, run through Maven:

```bash
mvn -o exec:java -Dexec.mainClass="com.realusecase.patterns.CompositeDesignPattern"
```

## Other real-world problems this pattern can solve

- **File system tree** — A `FileSystemNode` component with `getSize()`. Leaf is a `File` that returns its own byte count. Composite is a `Directory` that sums its children's sizes recursively. Used by `du`, `find`, and every IDE project-view panel.
- **UI widget hierarchy** — Every GUI framework (AWT, Swing, Android View, React) models its component tree with Composite: a `View` component, leaf widgets (`Button`, `Label`) and container widgets (`LinearLayout`, `Panel`). `render()` on the root repaints the whole tree.
- **Organisation chart / reporting tree** — An `Employee` component with `getSalaryBudget()`. Individual contributors are leaves. Managers are composites that sum their direct reports' budgets. Any node can be treated uniformly for payroll or headcount reporting.
- **Arithmetic expression tree** — A compiler or calculator builds an expression tree: leaves are literals or variables (`evaluate()` returns their value), composites are operators (`Add`, `Multiply`) that recursively evaluate their operands. Used in parsers, calculators, and rule engines.
- **Permission / ACL rules** — A `Rule` component with `allows(user, resource)`. Leaf rules check individual attributes. Composite rules combine them with AND/OR. An authorisation engine evaluates the whole rule tree by calling `allows()` on the root — the same pattern this project demonstrates, applied to access control rather than SQL.
- **Build task graph** — Maven and Gradle model their build lifecycles as task composites: a `Task` component with `execute()`. Leaf tasks run a specific job. Composite tasks group others. Calling `execute()` on the root runs the whole build pipeline in the correct order.
- **Document / rich text model** — A document tree (`Node` → `Paragraph`, `Section`, `TextRun`, `Table`). Operations like `wordCount()`, `render()`, or `findAndReplace()` are called on the root and propagate through the tree. This is how OOXML (Word/Docs) and HTML DOM parsers work internally.
- **Elasticsearch / Lucene query DSL** — Elasticsearch's `QueryBuilder` hierarchy is a textbook Composite: `TermQuery` (leaf), `RangeQuery` (leaf), `BoolQuery` (composite with `must`, `should`, `mustNot` children). `toQuery()` on the root serialises the entire query to JSON.
