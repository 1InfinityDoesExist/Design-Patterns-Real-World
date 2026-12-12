# Interpreter Design Pattern (Behavioral)

> Represent sentences in a language as a composable tree of expression objects, each knowing how to interpret itself.

---

## Intent

The Interpreter pattern defines a grammar for a language and provides an interpreter that uses the grammar to evaluate sentences written in that language. The problem it solves is translating structured input — such as a filter rule, a query clause, or a configuration expression — into a concrete result without hard-coding the parsing logic inside every consumer. By giving each grammar rule its own class with an `interpret()` method, new rules can be added without touching existing ones, and complex sentences are built by composing simple rule objects in a tree.

---

## How it mirrors production code

This implementation models a **dynamic SQL WHERE-clause builder**. Production systems frequently receive filter criteria from a UI, an API query-string, or a rule engine, and must translate them into a database predicate. Hard-coding every possible combination of AND/OR conditions is unmaintainable. The Interpreter pattern lets the application build an expression tree at runtime — `ConditionExpression` for a single field comparison, `AndExpression` to join two sub-clauses with AND, `OrExpression` to join them with OR — and call `interpret()` on the root to get the complete SQL fragment. This is exactly how ORM criteria builders (Hibernate `CriteriaBuilder`, Spring Data `Specification`) work internally.

---

## How the pattern works

Three kinds of participants collaborate:

1. **AbstractExpression** (`IExpression`) — declares the `interpret()` contract that every node in the tree must fulfil.
2. **TerminalExpression** (`ConditionExpression`) — a leaf node. It holds a single atomic fact (a field, an operator, and a value) and knows how to render it as a string. It does not delegate to any child.
3. **NonTerminalExpression** (`AndExpression`, `OrExpression`) — an inner node. It wraps two child `IExpression` objects and combines their interpreted strings with a logical operator. The recursion stops at the terminal leaves.
4. **Client** (`InterpreterDesignPattern`) — assembles the tree and fires `interpret()` on the root. It never knows the recursive depth; the tree structure handles that automatically.

---

## UML class diagram (ASCII)

```
         <<interface>>
          IExpression
         +interpret(): String
               ^
    ___________|___________
   |           |           |
ConditionExpr  AndExpr   OrExpr
-field: String -left: IExpr -left: IExpr
-operator: Str -right:IExpr -right:IExpr
-value: String
+interpret()   +interpret()  +interpret()
  (terminal)   (delegates)   (delegates)

Client (InterpreterDesignPattern)
  +main(): builds tree, calls root.interpret()
```

---

## The players

- **`IExpression`** — Abstract Expression interface; the single method `interpret()` is the grammar contract every node must satisfy.
- **`ConditionExpression`** — Terminal Expression; a leaf holding one field/operator/value triple that produces a raw SQL-like predicate string.
- **`AndExpression`** — Non-terminal Expression; wraps two child expressions and joins their outputs with the logical AND keyword inside parentheses.
- **`OrExpression`** — Non-terminal Expression; wraps two child expressions and joins their outputs with the logical OR keyword inside parentheses.
- **`InterpreterDesignPattern`** — Client / entry point; constructs the expression tree and prints the interpreted result.

---

## Code walkthrough — every line explained

### `IExpression.java`

```java
package com.realusecase.patterns.interpreter;

public interface IExpression {

	String interpret();
}
```

Line by line:

- `package com.realusecase.patterns.interpreter;` — declares that this type belongs to the `com.realusecase.patterns.interpreter` sub-package, keeping the interpreter grammar classes grouped apart from the client entry point.
- *(blank line)* — whitespace separating the package declaration from the type declaration, a Java style convention.
- `public interface IExpression {` — opens the definition of a public interface named `IExpression`. Using an interface (rather than an abstract class) means any class — regardless of its own inheritance hierarchy — can become part of the grammar tree simply by implementing this one method. The name `IExpression` follows the common "I-prefix" convention for interfaces.
- *(blank line)* — whitespace separating the interface header from its member.
- `String interpret();` — declares the sole contract method. It takes no arguments because every expression node is self-contained: it already holds everything it needs (child nodes or literal field/operator/value data). It returns `String` because the real-world use case is building a SQL predicate fragment that will later be concatenated or logged. The method has no body because this is an interface; implementing classes supply the logic.
- `}` — closes the `IExpression` interface block.

---

### `ConditionExpression.java`

```java
package com.realusecase.patterns.interpreter;

public class ConditionExpression implements IExpression {

	private final String field;
	private final String operator;
	private final String value;

	public ConditionExpression(String field, String operator, String value) {
		this.field = field;
		this.operator = operator;
		this.value = value;
	}

	@Override
	public String interpret() {
		return field + " " + operator + " '" + value + "'";
	}
}
```

Line by line:

- `package com.realusecase.patterns.interpreter;` — places this class in the same interpreter sub-package as its siblings so they are co-located and share the package namespace.
- *(blank line)* — conventional whitespace after the package declaration.
- `public class ConditionExpression implements IExpression {` — opens the class declaration. `public` makes it visible to the client in the parent package. `implements IExpression` formally binds this class to the grammar contract; the compiler will enforce that `interpret()` is present.
- *(blank line)* — separates the class header from its fields.
- `private final String field;` — stores the database column name (e.g., `"age"`, `"country"`). `private` enforces encapsulation — only this class's own methods read it. `final` prevents accidental reassignment after construction, making the object safely immutable.
- `private final String operator;` — stores the comparison operator (e.g., `">"`, `"="`). `private final` for the same immutability and encapsulation reasons as `field`.
- `private final String value;` — stores the literal value to compare against (e.g., `"18"`, `"IN"`). `private final` for the same reasons; the value is supplied at construction time and never changes.
- *(blank line)* — separates fields from the constructor.
- `public ConditionExpression(String field, String operator, String value) {` — opens the constructor. It is `public` so that the client class (in the parent package) can instantiate terminal expressions. The three parameters mirror the three fields, allowing a concise one-shot initialisation.
- `this.field = field;` — assigns the `field` parameter to the instance variable of the same name. `this.` disambiguates the instance variable from the parameter.
- `this.operator = operator;` — assigns the `operator` parameter to the instance variable; same disambiguation rationale.
- `this.value = value;` — assigns the `value` parameter to the instance variable; same disambiguation rationale.
- `}` — closes the constructor block.
- *(blank line)* — separates the constructor from the method.
- `@Override` — signals to the compiler that the following method is intentionally fulfilling a contract from a supertype (`IExpression`). If the interface signature ever changes and this method no longer matches, the compiler reports an error rather than silently creating an unrelated overload.
- `public String interpret() {` — opens the implementation of the grammar contract. `public` is required because the interface method is implicitly public. `String` matches the return type declared in `IExpression`.
- `return field + " " + operator + " '" + value + "'";` — concatenates the three stored pieces into a SQL-like predicate fragment. A space separates `field` from `operator`. The `value` is wrapped in single quotes (SQL string literal convention). For example, `new ConditionExpression("age", ">", "18")` produces `age > '18'`. This is the terminal interpretation — no child nodes are consulted because a single condition is the atomic unit of the grammar.
- `}` — closes the `interpret()` method block.
- `}` — closes the `ConditionExpression` class block.

---

### `AndExpression.java`

```java
package com.realusecase.patterns.interpreter;

public class AndExpression implements IExpression {

	private final IExpression left;
	private final IExpression right;

	public AndExpression(IExpression left, IExpression right) {
		this.left = left;
		this.right = right;
	}

	@Override
	public String interpret() {
		return "(" + left.interpret() + " AND " + right.interpret() + ")";
	}
}
```

Line by line:

- `package com.realusecase.patterns.interpreter;` — places this class in the interpreter grammar sub-package alongside all other expression types.
- *(blank line)* — conventional whitespace after the package declaration.
- `public class AndExpression implements IExpression {` — opens the class. `public` so the client can instantiate it. `implements IExpression` binds it to the grammar contract. This is a **non-terminal** expression: it holds references to child expressions rather than raw data.
- *(blank line)* — separates class header from fields.
- `private final IExpression left;` — stores the left operand of the AND. The type is `IExpression`, not a concrete class — this is the key polymorphism: `left` can be a `ConditionExpression`, another `AndExpression`, an `OrExpression`, or any future grammar node, enabling arbitrary tree depth without changing this class.
- `private final IExpression right;` — stores the right operand of the AND. Same polymorphic reasoning as `left`. Both fields are `final` so the tree structure is immutable after construction, preventing accidental mutation of a shared sub-tree.
- *(blank line)* — separates fields from constructor.
- `public AndExpression(IExpression left, IExpression right) {` — opens the constructor. Accepts both child expressions at creation time, enforcing that `AndExpression` is always fully wired — there is no half-initialised state.
- `this.left = left;` — assigns the left child parameter to the instance variable.
- `this.right = right;` — assigns the right child parameter to the instance variable.
- `}` — closes the constructor block.
- *(blank line)* — separates constructor from method.
- `@Override` — marks the method as fulfilling the `IExpression` contract; same compiler-safety rationale as in `ConditionExpression`.
- `public String interpret() {` — opens the non-terminal interpretation method.
- `return "(" + left.interpret() + " AND " + right.interpret() + ")";` — this single line encodes the recursive descent. `left.interpret()` is called first, which may itself recurse arbitrarily deep into a sub-tree. Then the literal string `" AND "` is inserted as the joining keyword. Then `right.interpret()` recurses into the right sub-tree. The whole result is wrapped in parentheses `( ... )` to ensure correct SQL operator precedence when this AND clause is itself nested inside an OR or another AND. For example, if `left` produces `age > '18'` and `right` produces `(country = 'IN' OR country = 'US')`, the result is `(age > '18' AND (country = 'IN' OR country = 'US'))`.
- `}` — closes the `interpret()` method block.
- `}` — closes the `AndExpression` class block.

---

### `OrExpression.java`

```java
package com.realusecase.patterns.interpreter;

public class OrExpression implements IExpression {

	private final IExpression left;
	private final IExpression right;

	public OrExpression(IExpression left, IExpression right) {
		this.left = left;
		this.right = right;
	}

	@Override
	public String interpret() {
		return "(" + left.interpret() + " OR " + right.interpret() + ")";
	}
}
```

Line by line:

- `package com.realusecase.patterns.interpreter;` — places this class in the interpreter grammar sub-package.
- *(blank line)* — conventional whitespace after the package declaration.
- `public class OrExpression implements IExpression {` — opens the class. Structurally identical to `AndExpression` except for the logical operator it emits; the same design rationale (non-terminal, polymorphic children, implements grammar contract) applies.
- *(blank line)* — separates class header from fields.
- `private final IExpression left;` — left child expression, typed as the interface for polymorphism; `final` for immutability. Identical rationale to `AndExpression.left`.
- `private final IExpression right;` — right child expression, typed as the interface for polymorphism; `final` for immutability. Identical rationale to `AndExpression.right`.
- *(blank line)* — separates fields from constructor.
- `public OrExpression(IExpression left, IExpression right) {` — opens the constructor; both children are required at construction time for the same reason as `AndExpression`.
- `this.left = left;` — assigns the left child parameter to the instance variable.
- `this.right = right;` — assigns the right child parameter to the instance variable.
- `}` — closes the constructor block.
- *(blank line)* — separates constructor from method.
- `@Override` — compiler-checked interface fulfilment marker.
- `public String interpret() {` — opens the non-terminal interpretation method.
- `return "(" + left.interpret() + " OR " + right.interpret() + ")";` — same recursive descent as `AndExpression.interpret()` but emits the keyword `" OR "` instead of `" AND "`. The parentheses serve the same SQL precedence purpose. For example, with `left = ConditionExpression("country", "=", "IN")` and `right = ConditionExpression("country", "=", "US")`, this produces `(country = 'IN' OR country = 'US')`.
- `}` — closes the `interpret()` method block.
- `}` — closes the `OrExpression` class block.

---

### `InterpreterDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.interpreter.AndExpression;
import com.realusecase.patterns.interpreter.ConditionExpression;
import com.realusecase.patterns.interpreter.IExpression;
import com.realusecase.patterns.interpreter.OrExpression;

public class InterpreterDesignPattern {

	public static void main(String[] args) {
		IExpression expression = new AndExpression(
				new ConditionExpression("age", ">", "18"),
				new OrExpression(new ConditionExpression("country", "=", "IN"),
						new ConditionExpression("country", "=", "US")));
		System.out.println(expression.interpret());
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — places the client class in the parent package `com.realusecase.patterns`, one level above the grammar sub-package. This reflects that the client is not part of the grammar itself; it is the consumer that assembles and evaluates the grammar.
- *(blank line)* — conventional whitespace after the package declaration.
- `import com.realusecase.patterns.interpreter.AndExpression;` — brings `AndExpression` into scope so the client can reference it by simple name. It is needed because the client is in a different package.
- `import com.realusecase.patterns.interpreter.ConditionExpression;` — brings `ConditionExpression` into scope; same cross-package import rationale.
- `import com.realusecase.patterns.interpreter.IExpression;` — brings the `IExpression` interface into scope so the root variable can be declared with the abstract type, not a concrete class. Programming to the interface here means the main method does not care whether the root is an AND, OR, or anything else.
- `import com.realusecase.patterns.interpreter.OrExpression;` — brings `OrExpression` into scope; same cross-package import rationale.
- *(blank line)* — whitespace separating imports from the class declaration.
- `public class InterpreterDesignPattern {` — opens the public client class. The class name matches the file name, as required by Java. `public` makes it runnable from the command line by the JVM launcher.
- *(blank line)* — whitespace separating class header from its method.
- `public static void main(String[] args) {` — opens the standard Java entry point. `public` so the JVM can call it. `static` so it runs without instantiating the class. `void` because the JVM does not use a return value. `String[] args` receives any command-line arguments (none are used here, but the signature is mandated by the JVM spec).
- `IExpression expression = new AndExpression(` — declares the root of the expression tree as type `IExpression` (the abstract type). This is the client's only interaction point with the tree — it holds a reference to the root and later calls `interpret()` on it, without knowing or caring what the internal structure looks like. The `new AndExpression(` call begins constructing the root node, whose constructor will receive two child expressions.
- `new ConditionExpression("age", ">", "18"),` — constructs the **left child** of the root `AndExpression`. This is a terminal leaf: field `"age"`, operator `">"`, value `"18"`. When interpreted it will produce `age > '18'`. The trailing comma indicates that more arguments to `AndExpression(...)` follow.
- `new OrExpression(new ConditionExpression("country", "=", "IN"),` — constructs the **right child** of the root `AndExpression`. The right child is itself a non-terminal `OrExpression`, showing the composability of the pattern. `OrExpression`'s left child is `ConditionExpression("country", "=", "IN")`, a terminal that will produce `country = 'IN'`. The trailing comma indicates the second argument to `OrExpression(...)` follows.
- `new ConditionExpression("country", "=", "US")));` — constructs the right child of the `OrExpression`: a terminal leaf for `country = 'US'`. The three closing parentheses close, in order: the `OrExpression(...)` constructor call, the `AndExpression(...)` constructor call, and the `new AndExpression(...)` that forms the right-hand side of the variable assignment. The semicolon ends the statement.
- `System.out.println(expression.interpret());` — calls `interpret()` on the root of the tree and prints the result to standard output. `System.out` is the standard output stream. `println` prints the string followed by a newline. The single call to `expression.interpret()` triggers the entire recursive tree traversal — each node delegates to its children before composing the result.
- `}` — closes the `main` method block.
- `}` — closes the `InterpreterDesignPattern` class block.

---

## Why these design decisions

**Why the Interpreter pattern?**
The domain requirement is to compose arbitrary filter conditions (AND/OR trees of field comparisons) at runtime. Hard-coding every combination as a series of `if` branches would produce O(n^2) code that is impossible to extend. The Interpreter pattern maps the grammar directly onto an object tree: one class per grammar rule. Adding a NOT expression, a LIKE expression, or a BETWEEN expression means adding one new class without touching existing code — this is the Open/Closed Principle in practice.

**Why `IExpression` as an interface rather than an abstract class?**
An interface imposes the least constraint on implementors. `ConditionExpression`, `AndExpression`, and `OrExpression` share no state and no common behaviour — they only share the `interpret()` contract. An abstract class would unnecessarily couple them via a shared inheritance chain.

**Why are the fields `final` in every class?**
Expression trees are structural: once assembled, a node's meaning should not change. Immutability makes trees safe to share across threads and prevents subtle bugs where a node is mutated between assembly and evaluation.

**Why does `AndExpression`/`OrExpression` accept `IExpression` (not a concrete type) for its children?**
Typing children as the interface is the mechanism that gives the pattern its composability. It allows any grammar node — terminal or non-terminal — to appear as a child, enabling unlimited nesting depth without any change to the combinator classes.

**Why are the single-value comparison and the logical combinators in separate classes?**
Single Responsibility Principle: `ConditionExpression` knows only how to render a leaf predicate; `AndExpression` and `OrExpression` know only how to combine two sub-expressions. Neither needs to know the other's implementation details.

**Trade-offs:**
- The pattern excels when the grammar is small and the number of rules is bounded. With dozens of operators (LIKE, BETWEEN, IN, NOT, IS NULL, etc.) the number of classes grows linearly with the grammar, which can become verbose.
- Each call to `interpret()` rebuilds the string from scratch; there is no caching. For extremely deep trees evaluated millions of times this could be a performance concern, though for the SQL-building use case it is negligible.
- The pattern does not validate operator syntax or data types; that responsibility would belong to a separate validation layer.

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. The JVM calls `InterpreterDesignPattern.main(String[])`.
2. Three `ConditionExpression` objects are created on the heap:
   - `leaf1` = `ConditionExpression("age", ">", "18")`
   - `leaf2` = `ConditionExpression("country", "=", "IN")`
   - `leaf3` = `ConditionExpression("country", "=", "US")`
3. An `OrExpression` is created with `left = leaf2` and `right = leaf3`. Call it `orNode`.
4. An `AndExpression` is created with `left = leaf1` and `right = orNode`. Call it `andNode` (the root).
5. `expression.interpret()` is called on `andNode`.
6. `AndExpression.interpret()` evaluates `"(" + left.interpret() + " AND " + right.interpret() + ")"`.
7. It calls `left.interpret()` on `leaf1` (a `ConditionExpression`).
8. `ConditionExpression.interpret()` returns `"age" + " " + ">" + " '" + "18" + "'"` = `"age > '18'"`.
9. Back in `AndExpression.interpret()`, it calls `right.interpret()` on `orNode` (an `OrExpression`).
10. `OrExpression.interpret()` evaluates `"(" + left.interpret() + " OR " + right.interpret() + ")"`.
11. It calls `left.interpret()` on `leaf2` → returns `"country = 'IN'"`.
12. It calls `right.interpret()` on `leaf3` → returns `"country = 'US'"`.
13. `OrExpression.interpret()` returns `"(country = 'IN' OR country = 'US')"`.
14. Back in `AndExpression.interpret()`, the full string is assembled: `"(" + "age > '18'" + " AND " + "(country = 'IN' OR country = 'US')" + ")"`.
15. `AndExpression.interpret()` returns `"(age > '18' AND (country = 'IN' OR country = 'US'))"`.
16. `System.out.println(...)` prints that string followed by a newline.
17. `main()` returns; the JVM exits.

---

## Expected output

```
(age > '18' AND (country = 'IN' OR country = 'US'))
```

---

## How to run

```bash
# From the project root (offline build using the vendor cache if available)
mvn -o clean package -pl RealUseCase_Interpreter_Design_Pattern

# Run the entry point
java -cp target/classes com.realusecase.patterns.InterpreterDesignPattern
```

Or from the module directory directly:

```bash
cd RealUseCase_Behavioral/RealUseCase_Interpreter_Design_Pattern
mvn clean package
java -cp target/classes com.realusecase.patterns.InterpreterDesignPattern
```

---

## Other real-world problems this pattern can solve

1. **SQL WHERE-clause builder** — exactly the use case demonstrated here; ORM libraries use it internally to build `CriteriaQuery` trees.
2. **Rule engines** — business rules like "grant discount if (customer.tier == GOLD AND order.total > 500) OR customer.isVIP == true" map directly to an AND/OR tree of condition nodes.
3. **Search query parsers** — search engines parse user queries (`"java AND (spring OR boot)"`) into expression trees and evaluate them against an index.
4. **Mathematical expression evaluators** — arithmetic parsers build trees of `NumberExpression`, `AddExpression`, `MultiplyExpression`, etc. to compute results.
5. **Access-control policy engines** — ABAC (Attribute-Based Access Control) systems compose policy rules as trees of attribute conditions joined by AND/OR.
6. **Configuration filtering** — feature-flag systems evaluate conditions like `(env == 'prod' AND region == 'EU')` to decide whether to enable a flag.
7. **Spreadsheet formula engines** — each formula function (SUM, IF, AND, OR) is a non-terminal expression; cell references are terminals.
8. **Compiler front-ends** — abstract syntax trees (ASTs) are the canonical application of the Interpreter pattern; each AST node type implements an `evaluate()` or `codegen()` method.
