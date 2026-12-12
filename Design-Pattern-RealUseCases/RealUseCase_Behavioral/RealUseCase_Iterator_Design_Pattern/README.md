# Iterator Design Pattern (Behavioral)

A breadth-first traversal iterator over a JavaScript call-graph tree, implemented as a pure Java `Iterator<Set<String>>` with no external dependencies.

---

## Intent

The Iterator pattern provides a standard way to sequentially access elements of a collection without exposing the underlying data structure.
In this project the "collection" is a tree of JavaScript function-call nodes, and the iterator hides the BFS bookkeeping so the caller only invokes `hasNext()` / `next()`.
The aggregate (`JSNode`) manufactures its own iterator through a factory method (`levelOrderIterator()`), so the client never names the concrete iterator class — it decouples the traversal algorithm (level-order / BFS) from both the node representation and the client that consumes the results.

---

## How it mirrors production code

In a real JavaScript bundler or static-analysis tool (webpack, ESLint, Babel), the compiler builds an **Abstract Syntax Tree (AST)** or a **call graph** — a tree where every node is a function and edges are "calls" or "contains" relationships.
A tool that generates bundle manifests, dead-code reports, or flame graphs must walk this tree level by level to assign **tree depth / layer** information to each function.
Rather than hard-coding BFS loops throughout the tool, the team wraps the tree in a `JSNodeIterator` that yields one `Set<String>` of function IDs per call to `next()`, and exposes it only through a `levelOrderIterator()` factory method on the node itself — mirroring how `java.nio.file.Files.walk()` or a graph library's `DependencyGraph.iterator()` hides its concrete traversal class behind the aggregate's own API.
Any downstream consumer (manifest writer, logger, UI renderer) simply calls `hasNext()` / `next()` — the exact same interface used by Java's for-each loop and the Collections framework — with no knowledge of how the tree is stored or which class performs the walk.

---

## How the pattern works

| Role | Responsibility |
|---|---|
| **Iterator interface** | `java.util.Iterator<E>` — declares `hasNext()` and `next()` |
| **Concrete Iterator** | `JSNodeIterator` — implements BFS over the tree, yielding one level per `next()` call |
| **Aggregate / Element** | `JSNode` — stores one function's ID and its direct children, and manufactures a `JSNodeIterator` for itself via `levelOrderIterator()` |
| **Client** | `IteratorDesignPattern.main()` — builds the tree, obtains an iterator through `JSNode.levelOrderIterator()`, drives the loop |

The client talks only to `JSNode` and `java.util.Iterator<Set<String>>` — it never imports or names `JSNodeIterator` directly. This mirrors the canonical GoF shape where the aggregate (not the client) is responsible for handing out iterators.

---

## UML class diagram (ASCII)

```
 «interface»
 java.util.Iterator<Set<String>>
 ─────────────────────────────────
 + hasNext() : boolean
 + next()    : Set<String>
          △
          │ implements
          │
 JSNodeIterator
 ─────────────────────────────────
 - currentLevel : List<JSNode>
 ─────────────────────────────────
 + JSNodeIterator(root: JSNode)
 + hasNext() : boolean
 + next()    : Set<String>
          △
          │ creates
          │
 JSNode
 ─────────────────────────────────
 - functionId : String
 - children   : List<JSNode>
 ─────────────────────────────────
 + JSNode(functionId: String)
 + addChild(child: JSNode) : JSNode
 + getFunctionId() : String
 + getChildren()   : List<JSNode>
 + levelOrderIterator() : Iterator<Set<String>>

 IteratorDesignPattern  ──uses──▶  JSNode
                        (never references JSNodeIterator directly)
```

---

## The players

- **`JSNode`** — the node in the call graph (the *Aggregate*); holds a function identifier and an ordered list of child nodes (functions that this function calls or contains). Also exposes `levelOrderIterator()`, the *factory method* that manufactures a `JSNodeIterator` wired to itself, so callers obtain an iterator without ever naming the concrete iterator class.
- **`JSNodeIterator`** — the *ConcreteIterator*; wraps the root `JSNode` and walks the tree level by level, returning all function IDs at depth N before moving to depth N+1. Only `JSNode.levelOrderIterator()` constructs it.
- **`IteratorDesignPattern`** — the demo entry point / *Client*; constructs a small three-level tree, calls `root.levelOrderIterator()` to obtain an `Iterator<Set<String>>`, and drives it, printing each level's function IDs.

---

## Code walkthrough — every line explained

### `JSNode.java`

```java
package com.realusecase.patterns.iterator;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class JSNode {

	private final String functionId;
	private final List<JSNode> children = new ArrayList<>();

	public JSNode(String functionId) {
		this.functionId = functionId;
	}

	public JSNode addChild(JSNode child) {
		children.add(child);
		return this;
	}

	public String getFunctionId() {
		return functionId;
	}

	public List<JSNode> getChildren() {
		return children;
	}

	public Iterator<Set<String>> levelOrderIterator() {
		return new JSNodeIterator(this);
	}
}
```

Line by line:

- `package com.realusecase.patterns.iterator;` — declares the package; places this class in the `iterator` sub-package so it is logically grouped with `JSNodeIterator` and separate from the top-level demo class.
- _(blank line)_ — visual separator between the package declaration and imports.
- `import java.util.ArrayList;` — brings `ArrayList` into scope; it is the concrete `List` implementation used to back the `children` collection.
- `import java.util.Iterator;` — brings the `java.util.Iterator` interface into scope so `levelOrderIterator()` can declare it as its return type, hiding the concrete `JSNodeIterator` class from every caller.
- `import java.util.List;` — brings the `List` interface into scope so the field and method return type can be declared against the interface (programming to an interface, not an implementation).
- `import java.util.Set;` — brings the `Set` interface into scope; needed as the generic type argument of `Iterator<Set<String>>` on `levelOrderIterator()`'s return type.
- _(blank line)_ — visual separator between imports and the class declaration.
- `public class JSNode {` — declares the class as `public` so it is accessible from other packages (specifically from `IteratorDesignPattern` in the parent package); opens the class body block.
- _(blank line)_ — visual separator before field declarations.
- `private final String functionId;` — declares the function's unique identifier as `private` (encapsulated; external code must use the getter) and `final` (immutable after construction, making nodes safe to share without defensive copies).
- `private final List<JSNode> children = new ArrayList<>();` — declares the mutable list of direct child nodes; `private` enforces access only through `addChild` / `getChildren`; `final` means the reference cannot be reassigned (the list itself is still mutable, allowing children to be added); initialised inline with an empty `ArrayList` so no constructor boilerplate is needed.
- _(blank line)_ — visual separator before the constructor.
- `public JSNode(String functionId) {` — constructor accepting the function ID string; `public` so callers in any package can instantiate nodes; opens the constructor body block.
- `this.functionId = functionId;` — assigns the parameter to the instance field; `this.` disambiguates the field from the parameter, which share the same name.
- `}` — closes the constructor body block.
- _(blank line)_ — visual separator between constructor and first method.
- `public JSNode addChild(JSNode child) {` — method that appends a child to this node; returns `JSNode` (not `void`) to support method chaining — the caller can write `new JSNode("a").addChild(new JSNode("a1"))` in a single expression; opens the method body block.
- `children.add(child);` — appends the given child node to the `children` ArrayList; preserves insertion order, which will determine the order children appear in the BFS level.
- `return this;` — returns the current node so the result of `addChild(...)` is the parent node itself, enabling fluent / builder-style chaining.
- `}` — closes the `addChild` method body block.
- _(blank line)_ — visual separator between methods.
- `public String getFunctionId() {` — accessor (getter) for the `functionId` field; `public` so `JSNodeIterator` can read the ID during traversal; opens the method body block.
- `return functionId;` — returns the immutable string identifier for this node.
- `}` — closes the `getFunctionId` method body block.
- _(blank line)_ — visual separator between methods.
- `public List<JSNode> getChildren() {` — accessor for the children list; returns the `List` interface type (not `ArrayList`) to hide the concrete implementation; `public` so `JSNodeIterator` can access the children during BFS expansion; opens the method body block.
- `return children;` — returns the live `ArrayList` reference; the iterator reads it with `addAll` but does not mutate it, so returning the live reference is safe in this context.
- `}` — closes the `getChildren` method body block.
- _(blank line)_ — visual separator before the factory method.
- `public Iterator<Set<String>> levelOrderIterator() {` — the *factory method* of the aggregate. `public` so any caller can request a traversal. The return type is the abstract `java.util.Iterator<Set<String>>`, not the concrete `JSNodeIterator` — this is the same decoupling `Playlist.createIterator()` performs in the canonical Iterator module: the aggregate is the only place that names the concrete iterator class, and every caller receives the abstraction. Named `levelOrderIterator` (not a cryptic `iter()` or `getIt()`) so the traversal strategy it returns is unambiguous should a different strategy (e.g. depth-first) be added later; opens the method body block.
- `return new JSNodeIterator(this);` — constructs a fresh `JSNodeIterator`, passing `this` (the current `JSNode`) as the root to traverse from. A new iterator instance is returned on every call, so multiple independent traversals of the same tree (or of a subtree, since any `JSNode` can call this method on itself) never share cursor state.
- `}` — closes the `levelOrderIterator` method body block.
- `}` — closes the `JSNode` class body block.

---

### `JSNodeIterator.java`

```java
package com.realusecase.patterns.iterator;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class JSNodeIterator implements Iterator<Set<String>> {

	private List<JSNode> currentLevel;

	public JSNodeIterator(JSNode root) {
		this.currentLevel = new ArrayList<>();
		this.currentLevel.add(root);
	}

	@Override
	public boolean hasNext() {
		return !currentLevel.isEmpty();
	}

	@Override
	public Set<String> next() {
		Set<String> ids = new LinkedHashSet<>();
		List<JSNode> nextLevel = new ArrayList<>();
		for (JSNode node : currentLevel) {
			ids.add(node.getFunctionId());
			nextLevel.addAll(node.getChildren());
		}
		currentLevel = nextLevel;
		return ids;
	}
}
```

Line by line:

- `package com.realusecase.patterns.iterator;` — declares the package; same package as `JSNode` so both iterator and node are co-located in the same logical unit, and so the constructor can remain `public` while still being reachable only through `JSNode.levelOrderIterator()` by convention.
- _(blank line)_ — visual separator.
- `import java.util.ArrayList;` — brings `ArrayList` into scope; used to create the `currentLevel` list and the `nextLevel` scratch list inside `next()`.
- `import java.util.Iterator;` — brings the `java.util.Iterator` interface into scope; this is the GoF Iterator contract that `JSNodeIterator` will implement.
- `import java.util.LinkedHashSet;` — brings `LinkedHashSet` into scope; used to collect function IDs per level while preserving insertion order (so IDs appear in the same order children were added) and automatically deduplicating them (a node ID can only appear once per level).
- `import java.util.List;` — brings the `List` interface into scope for the `currentLevel` field and local variable type declarations.
- `import java.util.Set;` — brings the `Set` interface into scope; used as the generic type parameter in `Iterator<Set<String>>` and as the return type of `next()`.
- _(blank line)_ — visual separator.
- `public class JSNodeIterator implements Iterator<Set<String>> {` — declares the concrete iterator; `public` so `JSNode.levelOrderIterator()` in the same package can construct it (and so it can technically be constructed from other packages, though only `JSNode` does so by design); `implements Iterator<Set<String>>` binds it to the standard Java iterator contract where each "element" is a `Set<String>` (one set of function IDs per tree level); opens the class body block.
- _(blank line)_ — visual separator before field declaration.
- `private List<JSNode> currentLevel;` — the iterator's mutable state; holds the list of all nodes at the depth currently being processed; starts at the root level and advances one level per `next()` call; `private` because it is internal bookkeeping not meant for external access. This is the only place traversal state lives — `JSNode` itself carries no cursor, so the same tree can be traversed by any number of independent `JSNodeIterator` instances simultaneously without interference.
- _(blank line)_ — visual separator before constructor.
- `public JSNodeIterator(JSNode root) {` — constructor accepting the tree root; `public` so `JSNode.levelOrderIterator()` can instantiate it; opens the constructor body block.
- `this.currentLevel = new ArrayList<>();` — initialises `currentLevel` as an empty `ArrayList`; creates the mutable list that will track the current BFS frontier.
- `this.currentLevel.add(root);` — seeds the frontier with the root node so that the first call to `next()` will process depth 0 (the root itself).
- `}` — closes the constructor body block.
- _(blank line)_ — visual separator.
- `@Override` — annotation instructing the compiler to verify that the method below actually overrides a method from a supertype (`Iterator.hasNext()`); catches typos such as `hasNext` vs `hasnext` at compile time.
- `public boolean hasNext() {` — implementation of `Iterator.hasNext()`; returns `true` if there are more levels to visit; opens the method body block.
- `return !currentLevel.isEmpty();` — the iterator has more elements as long as the current-level frontier is non-empty; an empty frontier means all tree levels have been exhausted.
- `}` — closes the `hasNext` method body block.
- _(blank line)_ — visual separator.
- `@Override` — same compile-time contract check as above, now for `Iterator.next()`.
- `public Set<String> next() {` — implementation of `Iterator.next()`; processes the entire current frontier in one call and returns the set of function IDs at that depth; opens the method body block.
- `Set<String> ids = new LinkedHashSet<>();` — creates the result set for this level; `LinkedHashSet` preserves insertion order (IDs are added in the same order as the nodes in `currentLevel`) and silently deduplicates — though in a well-formed call graph a function ID is unique, the set guards against accidental duplicates.
- `List<JSNode> nextLevel = new ArrayList<>();` — scratch list for collecting all children of every node on the current level; these children form the next BFS frontier; created fresh on each `next()` call so it starts empty.
- `for (JSNode node : currentLevel) {` — iterates over every node in the current BFS frontier; opens the for-each loop body block.
- `ids.add(node.getFunctionId());` — adds the current node's function ID to the result set; because `Set` is used, a duplicate ID would be silently ignored.
- `nextLevel.addAll(node.getChildren());` — appends all of the current node's children to the next-level list; order is preserved because both `getChildren()` returns an `ArrayList` and `addAll` appends in encounter order.
- `}` — closes the for-each loop body block; after this, `ids` contains every ID at the current depth and `nextLevel` contains every node at the next depth.
- `currentLevel = nextLevel;` — advances the frontier by replacing `currentLevel` with the newly collected children; this is the state mutation that moves the iterator one level deeper on each call.
- `return ids;` — returns the set of function IDs for the level just processed.
- `}` — closes the `next` method body block.
- `}` — closes the `JSNodeIterator` class body block.

---

### `IteratorDesignPattern.java`

```java
package com.realusecase.patterns;

import java.util.Iterator;
import java.util.Set;

import com.realusecase.patterns.iterator.JSNode;

public class IteratorDesignPattern {

	public static void main(String[] args) {
		JSNode root = new JSNode("root");
		root.addChild(new JSNode("a").addChild(new JSNode("a1")));
		root.addChild(new JSNode("b"));

		Iterator<Set<String>> iterator = root.levelOrderIterator();
		while (iterator.hasNext()) {
			System.out.println("level: " + iterator.next());
		}
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — places this class at the top level of the `com.realusecase.patterns` package (one level above the `iterator` sub-package), acting as the demo entry point for the whole module.
- _(blank line)_ — visual separator.
- `import java.util.Iterator;` — brings the JDK's `Iterator` interface into scope; the local variable `iterator` is declared against this abstraction, not against the concrete `JSNodeIterator`.
- `import java.util.Set;` — brings `Set` into scope; needed to spell out the generic type `Iterator<Set<String>>` on the local variable declaration.
- _(blank line)_ — visual separator.
- `import com.realusecase.patterns.iterator.JSNode;` — brings `JSNode` from the sub-package into scope so the demo can instantiate tree nodes without a fully-qualified name. Note that `JSNodeIterator` is **not** imported here — the client never references the concrete iterator class by name; it obtains one exclusively through `JSNode.levelOrderIterator()`, mirroring how the canonical Iterator module's client never imports `PlaylistIterator`.
- _(blank line)_ — visual separator.
- `public class IteratorDesignPattern {` — declares the demo class; `public` makes it a valid Maven-compiled entry point visible from any context; opens the class body block.
- _(blank line)_ — visual separator before the `main` method.
- `public static void main(String[] args) {` — standard Java entry point; `public` so the JVM can call it; `static` so no instance is needed; `void` because the program returns by exiting; `String[] args` receives any command-line arguments (none are used here); opens the method body block.
- `JSNode root = new JSNode("root");` — creates the root node of the call graph with the identifier `"root"`; this represents the top-level JavaScript module entry point or the program's root function.
- `root.addChild(new JSNode("a").addChild(new JSNode("a1")));` — in a single chained expression: (1) creates a leaf node with ID `"a1"`, (2) creates an intermediate node with ID `"a"`, (3) calls `addChild(a1Node)` on the `"a"` node (returns the `"a"` node), (4) calls `root.addChild(aNode)` to attach `"a"` (with its child `"a1"`) as the first child of `root`; demonstrates the builder-style fluent API.
- `root.addChild(new JSNode("b"));` — creates a leaf node with ID `"b"` and adds it as the second child of `root`; `"b"` has no children, representing a function that makes no further calls.
- _(blank line)_ — visual separator between tree construction and iteration.
- `Iterator<Set<String>> iterator = root.levelOrderIterator();` — calls the factory method on the root node instead of constructing `JSNodeIterator` directly. `JSNode.levelOrderIterator()` returns `new JSNodeIterator(this)` internally, but the variable here is declared as `Iterator<Set<String>>`, so the concrete type `JSNodeIterator` is invisible to all code below this line — the same decoupling moment as `playlist.createIterator()` in the canonical module.
- `while (iterator.hasNext()) {` — standard iterator loop; continues as long as there are unseen tree levels; opens the loop body block.
- `System.out.println("level: " + iterator.next());` — calls `iterator.next()` to get the `Set<String>` for the current depth, concatenates it with the label `"level: "`, and prints the result to stdout; `Set.toString()` renders as `[elem1, elem2, ...]`.
- `}` — closes the while loop body block; after this line the iteration is complete and all levels have been printed.
- `}` — closes the `main` method body block.
- `}` — closes the `IteratorDesignPattern` class body block.

---

## Why these design decisions

**Why the Iterator pattern was chosen**

The tree traversal algorithm (BFS level-order) is non-trivial — it requires maintaining a frontier queue and swapping it on every step. Without the pattern, this logic would be duplicated in every consumer (the manifest writer, the dead-code reporter, the UI renderer). By encapsulating it in `JSNodeIterator`, the algorithm is written once, tested once, and reused everywhere through the `java.util.Iterator` interface that all Java developers already know.

**Why `JSNode.levelOrderIterator()` exists instead of the client calling `new JSNodeIterator(root)` directly**

The GoF Iterator pattern requires the *aggregate* to be the thing that hands out iterators, so client code stays decoupled from the concrete iterator class — exactly how `Playlist.createIterator()` works in the canonical Iterator module. Without a factory method on `JSNode`, the client would have to import and name `JSNodeIterator` directly, which couples it to one specific traversal strategy and one specific implementation class. With `levelOrderIterator()` in place, a future `depthFirstIterator()` or `reverseLevelOrderIterator()` could be added to `JSNode` without touching any existing client code, and the client's only dependency is `JSNode` plus the standard `java.util.Iterator` interface.

**Why `Iterator<Set<String>>` rather than `Iterator<String>`**

Yielding one `Set<String>` per call gives the caller the entire BFS level in one step. This is essential for use cases where level membership matters — e.g., "all functions at depth 2 will be in the same bundle chunk". If the element type were `String` (one ID per call, flattened), the level structure would be lost.

**Why `LinkedHashSet` for the result**

`LinkedHashSet` provides two properties simultaneously: (1) deduplication — no function ID appears twice on the same level; (2) deterministic ordering — IDs are returned in the same order children were added, making output predictable and test-friendly. A plain `HashSet` would deduplicate but not preserve order; a `List` would preserve order but not deduplicate.

**Why `addChild` returns `this` instead of `void`**

Returning `this` enables the fluent builder idiom (`new JSNode("a").addChild(new JSNode("a1"))`), eliminating the need for a separate local variable just to build a subtree. It is a common Java pattern when an operation belongs on the same object and intermediate variables have no other use.

**Why `functionId` is `final`**

A node's identity never changes after creation. Marking the field `final` communicates that guarantee to readers and prevents accidental reassignment. It also makes nodes inherently thread-safe with respect to their ID (though not their children list).

**Why traversal state lives only in `JSNodeIterator`, never in `JSNode`**

`currentLevel` is a field on `JSNodeIterator`, not on `JSNode`. This means calling `root.levelOrderIterator()` twice produces two independent iterators, each with its own frontier — exactly as calling `playlist.createIterator()` twice in the canonical module produces two independent cursors. If the cursor lived on `JSNode` instead, two simultaneous traversals of the same tree would corrupt each other's position.

**Trade-offs**

- The iterator is not rewindable: once `next()` has been called, the consumed levels are discarded. A second pass requires calling `levelOrderIterator()` again to get a fresh instance.
- `getChildren()` returns the live list, not a defensive copy. External code that holds a reference could mutate the tree while iteration is in progress, causing incorrect results. For production use, `getChildren()` should return `Collections.unmodifiableList(children)`.
- `next()` does not throw `NoSuchElementException` when the frontier is empty (it would return an empty set and then set `currentLevel` to an empty list). The `java.util.Iterator` contract requires `NoSuchElementException` to be thrown when there are no more elements. For production code, a guard should be added at the top of `next()`.
- `JSNodeIterator`'s constructor remains `public`, so a caller outside this package could technically still bypass `levelOrderIterator()` and construct it directly. Package-private visibility would close that loophole entirely, but was left `public` here to keep the smallest possible diff over the previous version; `IteratorDesignPattern` no longer does so, and no other caller in this module does either.

---

## Execution flow (step-by-step trace of what happens when main() runs)

**Tree construction:**

```
root
├── a
│   └── a1
└── b
```

1. `new JSNode("root")` creates root; `root.children = []`.
2. `new JSNode("a1")` creates the `a1` leaf; `a1.children = []`.
3. `new JSNode("a")` creates the `a` intermediate node; `a.children = []`.
4. `a.addChild(a1)` appends `a1` into `a.children`; returns `a`; `a.children = [a1]`.
5. `root.addChild(a)` appends `a` into `root.children`; returns `root`; `root.children = [a]`.
6. `new JSNode("b")` creates the `b` leaf; `b.children = []`.
7. `root.addChild(b)` appends `b`; returns `root`; `root.children = [a, b]`.

**Iterator construction:**

8. `root.levelOrderIterator()` is called — internally runs `new JSNodeIterator(root)` — `currentLevel = [root]`. The returned reference is typed `Iterator<Set<String>>`.

**Loop — iteration 1:**

9. `hasNext()` — `currentLevel = [root]`, not empty → `true`.
10. `next()` enters:
    - `ids = {}`, `nextLevel = []`.
    - Process `root`: `ids = {"root"}`, `nextLevel = [a, b]`.
    - `currentLevel = [a, b]`.
    - Returns `{"root"}`.
11. Prints: `level: [root]`.

**Loop — iteration 2:**

12. `hasNext()` — `currentLevel = [a, b]`, not empty → `true`.
13. `next()` enters:
    - `ids = {}`, `nextLevel = []`.
    - Process `a`: `ids = {"a"}`, `nextLevel = [a1]`.
    - Process `b`: `ids = {"a", "b"}`, `nextLevel = [a1]` (b has no children, `addAll` adds nothing).
    - `currentLevel = [a1]`.
    - Returns `{"a", "b"}`.
14. Prints: `level: [a, b]`.

**Loop — iteration 3:**

15. `hasNext()` — `currentLevel = [a1]`, not empty → `true`.
16. `next()` enters:
    - `ids = {}`, `nextLevel = []`.
    - Process `a1`: `ids = {"a1"}`, `nextLevel = []` (a1 has no children).
    - `currentLevel = []`.
    - Returns `{"a1"}`.
17. Prints: `level: [a1]`.

**Loop exits:**

18. `hasNext()` — `currentLevel = []`, empty → `false`.
19. While loop terminates. Program ends.

---

## Expected output

```
level: [root]
level: [a, b]
level: [a1]
```

---

## How to run

```bash
# Build (offline, from project root)
mvn -o clean package -pl RealUseCase_Behavioral/RealUseCase_Iterator_Design_Pattern

# Run
java -cp RealUseCase_Behavioral/RealUseCase_Iterator_Design_Pattern/target/classes \
     com.realusecase.patterns.IteratorDesignPattern
```

Or from inside the module directory:

```bash
mvn -o clean package
java -cp target/classes com.realusecase.patterns.IteratorDesignPattern
```

---

## Other real-world problems this pattern can solve

- **HTML/XML DOM traversal** — walk a document tree level by level to apply CSS specificity rules or find all elements at a given nesting depth.
- **Git commit graph** — iterate through commits breadth-first to find the nearest common ancestor of two branches (used by `git merge-base`).
- **Microservice dependency graph** — given a root service, yield all direct dependencies at depth 1, transitive at depth 2, etc., to compute deployment order or blast-radius analysis.
- **Folder/file tree listing** — implement a directory iterator that yields one `Set<Path>` per directory depth, enabling tools like `find -maxdepth`.
- **Social network BFS** — "friends of friends" queries: each `next()` call returns the set of accounts at the next degree of separation, enabling early stopping when the target is found.
- **Build system task graph** — iterate tasks level by level so that all tasks at the same depth (no inter-dependencies) can be dispatched in parallel, maximising throughput.
- **Neural network layer inspection** — traverse layers of a computation graph level by level for debugging gradient flow or visualising activation shapes.
