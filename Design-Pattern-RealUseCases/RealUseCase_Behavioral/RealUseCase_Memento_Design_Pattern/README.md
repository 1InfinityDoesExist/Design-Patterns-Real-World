# Memento Design Pattern (Behavioral)

Capture and externalize an object's internal state so it can be restored later — without violating encapsulation.

---

## Intent

The Memento pattern solves the problem of needing to undo or roll back an object to a previous state while keeping that state hidden from every other object. The originator creates a lightweight snapshot (the memento) that stores whatever state is needed for restoration. A separate caretaker holds onto those snapshots and hands them back on demand, but it never inspects or modifies them — the internal layout of the state stays private to the originator alone.

---

## How it mirrors production code

In event-sourced or audit-heavy platform services, every mutation to a resource is recorded as a named event (`created`, `updated`, `deleted`). Periodically the system takes a **snapshot** — a compact, point-in-time copy of the fully-reduced state — so a rollback or replay does not have to start from the beginning of the event log. When a rollback is requested (an operator reverting a bad configuration change, a compliance job replaying a resource's audit trail, or a saga step compensating a failed transaction), the service loads the nearest snapshot and resumes from there.

This module models exactly that workflow, and its final package layout is itself a deliberate production pattern: `Resource` (the originator) and `AuditSnapshot` (the memento) live together in `com.realusecase.patterns.memento`, while `ReplayService` (the caretaker — the audit/rollback job that would be triggered from an admin endpoint or a scheduled compliance sweep) lives in its own `com.realusecase.patterns.caretaker` package. That package boundary is what stops the replay job from ever peeking inside a stored audit record — it can only ask the resource itself to restore from one. This mirrors how a real Mobius-style audit/replay service is architected: the replay/rollback job is a separate deployable concern from the domain entity, and it is *structurally* prevented from reaching into a snapshot's serialized payload — it must always go back through the owning entity's `restore` contract.

---

## How the pattern works

The pattern has three roles:

| GoF role | Class in this project | Package | Responsibility |
|---|---|---|---|
| Originator | `Resource` | `com.realusecase.patterns.memento` | Owns the mutable state; creates snapshots and restores from them |
| Memento | `AuditSnapshot` | `com.realusecase.patterns.memento` | Opaque, immutable value object that carries the saved state |
| Caretaker | `ReplayService` | `com.realusecase.patterns.caretaker` | Stores and retrieves snapshots; structurally cannot read their internals |

The originator decides what to save (`createSnapshot`) and how to restore it (`restore`). The caretaker only ever calls `save(AuditSnapshot)` and `latest()`; it never touches the fields inside a snapshot, and — because of the package split described below — it is not *able* to, even if someone tried to add such a call later.

---

## UML class diagram (ASCII)

```
 package com.realusecase.patterns.memento                package com.realusecase.patterns.caretaker
 ┌────────────────────────────────┐  creates  ┌──────────────────────────┐        ┌──────────────────────────┐
 │            Resource            │──────────>│       AuditSnapshot      │        │       ReplayService      │
 │         (Originator)           │           │         (Memento)        │        │        (Caretaker)       │
 │ ────────────────────────────── │           │ ───────────────────────  │        │ ──────────────────────── │
 │ - state: String                │           │ - lastEventSequence: long│        │ - snapshots: List<>      │
 │ - eventSequence: long          │           │ - stateSnapshot: String  │        │ ──────────────────────── │
 │ ────────────────────────────── │           │ ───────────────────────  │        │ + save(snapshot)         │
 │ + apply(event)                 │           │ ~ AuditSnapshot(seq,     │<-------│ + latest()               │
 │ + createSnapshot()             │  reads via │     state)   (pkg-priv) │ stores/ └──────────────────────────┘
 │ + restore(snapshot)            │  package-  │ ~ getLastEventSequence()│ returns            │
 │ + getState()                   │  private   │     (pkg-private)       │  opaque             │ imports
 └────────────────────────────────┘  access -->│ ~ getStateSnapshot()   │  reference           v
                                                │     (pkg-private)      │           com.realusecase.patterns.memento.AuditSnapshot
                                                └──────────────────────────┘         (type only — accessors are unreachable
                                                                                       from this package)

 package com.realusecase.patterns
 ┌──────────────────────────────────────┐
 │        MementoDesignPattern           │
 │ ────────────────────────────────────  │
 │ + main(args: String[]): void          │
 └──────────────────────────────────────┘
   uses Resource (memento pkg) and ReplayService (caretaker pkg) by their public API only
```

`~` marks package-private (default-access) members: they compile only when called from another class in `com.realusecase.patterns.memento`. `Resource` qualifies; `ReplayService` (in `com.realusecase.patterns.caretaker`) and `MementoDesignPattern` (in `com.realusecase.patterns`) do not, so the compiler itself refuses any attempt by those classes to read or construct an `AuditSnapshot` directly.

---

## The players

- **`AuditSnapshot`** (`com.realusecase.patterns.memento`) — The memento. An immutable value object that packages a `Resource`'s state at one point in time. Its constructor and both accessors (`getLastEventSequence`, `getStateSnapshot`) are package-private, so only code inside `com.realusecase.patterns.memento` — i.e. `Resource` — can build one or read its contents. Outside that package, `AuditSnapshot` is just an opaque handle: it can be held, passed around, and returned, but never inspected or mutated.
- **`Resource`** (`com.realusecase.patterns.memento`) — The originator. Holds the live, mutable state of the domain entity being tracked (`state`, `eventSequence`). It is the only class that knows the meaning and structure of its own state, so it is also the only class that is allowed to construct and read `AuditSnapshot` instances.
- **`ReplayService`** (`com.realusecase.patterns.caretaker`) — The caretaker. A simple ordered store for snapshots, deliberately placed in its own package so it can hold `AuditSnapshot` references (the type is `public`) while being structurally unable to call its package-private constructor or getters. It only ever saves and returns the objects it is given.
- **`MementoDesignPattern`** (`com.realusecase.patterns`) — The entry point (`main`). Wires the originator and caretaker together, drives the apply/snapshot/restore lifecycle, and prints observable state to verify correctness.

---

## Code walkthrough — every line explained

### `AuditSnapshot.java`

```java
package com.realusecase.patterns.memento;

public class AuditSnapshot {

	private final long lastEventSequence;
	private final String stateSnapshot;

	AuditSnapshot(long lastEventSequence, String stateSnapshot) {
		this.lastEventSequence = lastEventSequence;
		this.stateSnapshot = stateSnapshot;
	}

	long getLastEventSequence() {
		return lastEventSequence;
	}

	String getStateSnapshot() {
		return stateSnapshot;
	}
}
```

Line by line:

- `package com.realusecase.patterns.memento;` — Declares that this compilation unit belongs to the `com.realusecase.patterns.memento` package. This placement is load-bearing: `Resource` (the only class allowed to touch this memento's internals) must live in the same package, and `ReplayService` (the caretaker) must **not**.
- `public class AuditSnapshot {` — The class itself is `public` because it must be usable as a method parameter and return type from `ReplayService`, which lives in a different package (`com.realusecase.patterns.caretaker`). Being `public` only grants visibility of the *type* — it says nothing about what a foreign package can do with an instance once it has one.
- `private final long lastEventSequence;` — Stores the event-sequence counter at the moment the snapshot was taken. `private` blocks direct field access from anywhere outside this class; `final` makes the value write-once, so a stored checkpoint can never silently change underneath the caretaker holding it.
- `private final String stateSnapshot;` — Stores the resource's reduced state string at snapshot time. Renamed from an earlier `stateJson` — the value was never actually JSON (it is a comma-joined event log), so `stateSnapshot` is the accurate name: "the state, as it was, at this snapshot."
- `AuditSnapshot(long lastEventSequence, String stateSnapshot) {` — **No access modifier — package-private.** This is the core encapsulation fix: only classes inside `com.realusecase.patterns.memento` can call `new AuditSnapshot(...)`. `ReplayService` never needs to construct one (it only stores objects `Resource` hands it), so this restriction costs nothing functionally while closing off a whole class of misuse (a caretaker or any other foreign code fabricating a fake "snapshot").
- `this.lastEventSequence = lastEventSequence;` / `this.stateSnapshot = stateSnapshot;` — Standard constructor assignment; `this.` is required because the parameters shadow the field names.
- `long getLastEventSequence() {` — **No access modifier — package-private.** Only `Resource`, being in the same package, can call this. `ReplayService`, sitting in `com.realusecase.patterns.caretaker`, physically cannot compile a call to this method — the compiler rejects it with "is not public ... cannot be accessed from outside package." This is what makes the memento *opaque* to the caretaker rather than merely "not currently read by convention."
- `return lastEventSequence;` — Returns the stored sequence number to the one caller class allowed to ask for it (`Resource.restore`).
- `String getStateSnapshot() {` / `return stateSnapshot;` — Same package-private treatment for the state string. `Resource.restore` is the only call site in the whole module.
- Closing braces end the constructor, each method, and the class.

---

### `Resource.java`

```java
package com.realusecase.patterns.memento;

public class Resource {

	private String state = "";
	private long eventSequence = 0;

	public void apply(String event) {
		state = state.isEmpty() ? event : state + "," + event;
		eventSequence++;
	}

	public AuditSnapshot createSnapshot() {
		return new AuditSnapshot(eventSequence, state);
	}

	public void restore(AuditSnapshot snapshot) {
		this.state = snapshot.getStateSnapshot();
		this.eventSequence = snapshot.getLastEventSequence();
	}

	public String getState() {
		return state;
	}
}
```

Line by line:

- `package com.realusecase.patterns.memento;` — Places `Resource` in the same package as `AuditSnapshot`. This is what grants it access to the memento's package-private constructor and getters — it is the *only* class outside `AuditSnapshot` itself with that access, which is exactly the Originator's privilege under the Memento pattern.
- `public class Resource {` — Declares the public originator class. In a real system this could be any domain entity — a configuration object, an order, a workflow instance.
- `private String state = "";` — The mutable state field, initialized empty. Private because the pattern requires that only the originator reads and writes its own internals.
- `private long eventSequence = 0;` — A monotonically increasing counter mirroring an event-log offset in a real event-sourced system. Renamed from `seq` — the abbreviation was terse enough to read as cryptic next to the fully-spelled `lastEventSequence` on the memento side; both now use the same full word so a reader does not have to mentally map `seq` to `lastEventSequence` across two files.
- `public void apply(String event) {` — The mutation method; the single place state advances, so it is also the single place the counter increments.
- `state = state.isEmpty() ? event : state + "," + event;` — Appends the new event to the accumulated log (or sets it, if this is the first event). Models the reduction of an event stream into a readable aggregate.
- `eventSequence++;` — Keeps the counter equal to the number of events applied so far.
- `public AuditSnapshot createSnapshot() {` — The originator's half of the Memento contract: a public factory method any client can call to request a checkpoint.
- `return new AuditSnapshot(eventSequence, state);` — Constructs a fresh, immutable memento. This call is legal only because `Resource` and `AuditSnapshot` share a package — this is the one and only place in the module where an `AuditSnapshot` is ever constructed.
- `public void restore(AuditSnapshot snapshot) {` — The originator's other half of the contract: accepts a previously captured memento and overwrites the live state with it.
- `this.state = snapshot.getStateSnapshot();` — Calls the memento's package-private getter — legal because `Resource` is in the same package — to recover the saved state string.
- `this.eventSequence = snapshot.getLastEventSequence();` — Recovers the sequence counter the same way, so after a restore `eventSequence` correctly reflects the event count of the *restored* state, not the higher value it had before rollback. This is what makes the restore a *full* state restore, not a partial one — both fields that define the resource's observable state are overwritten together, atomically, from the same snapshot.
- `public String getState() {` / `return state;` — A simple accessor so external code (`main`) can observe state for printing, without breaking encapsulation (there is no corresponding setter).

---

### `ReplayService.java`

```java
package com.realusecase.patterns.caretaker;

import com.realusecase.patterns.memento.AuditSnapshot;

import java.util.ArrayList;
import java.util.List;

public class ReplayService {

	private final List<AuditSnapshot> snapshots = new ArrayList<>();

	public void save(AuditSnapshot snapshot) {
		snapshots.add(snapshot);
	}

	public AuditSnapshot latest() {
		return snapshots.get(snapshots.size() - 1);
	}
}
```

Line by line:

- `package com.realusecase.patterns.caretaker;` — **Moved out of `com.realusecase.patterns.memento` into its own package.** This is the structural half of the encapsulation fix: being in a different package from `AuditSnapshot` means `ReplayService` cannot call `AuditSnapshot`'s package-private constructor or getters even if someone later tried to add such a call — the compiler enforces the boundary, not just code review discipline. (Putting `AuditSnapshot`'s getters at package-private *without* this move would have been useless, because the original `ReplayService` lived in the same `memento` package and would still have had access.)
- `import com.realusecase.patterns.memento.AuditSnapshot;` — Needed because `AuditSnapshot` now lives in a different package. Only the *type* is imported — the caretaker can declare fields and parameters of this type, but cannot reach past the type name into its internals.
- `import java.util.ArrayList;` / `import java.util.List;` — Standard collection imports; the field is declared as the `List` interface to program to an abstraction.
- `public class ReplayService {` — The caretaker class, named for its production role: a service that stores snapshots for replay/rollback.
- `private final List<AuditSnapshot> snapshots = new ArrayList<>();` — The snapshot store. `private` blocks external manipulation of the list itself; `final` prevents the list reference from being reassigned. Ordered insertion means `get(size - 1)` always returns the most recent snapshot.
- `public void save(AuditSnapshot snapshot) {` — The method a client calls to hand a snapshot to the caretaker. The parameter type is the opaque `AuditSnapshot` — this method body never calls a getter on it, and (per the package fix above) it structurally could not even if it tried.
- `snapshots.add(snapshot);` — Appends the snapshot, preserving chronological order.
- `public AuditSnapshot latest() {` — Returns the most recently saved snapshot, unopened, to the caller (`Resource.restore`, driven from `main`).
- `return snapshots.get(snapshots.size() - 1);` — Standard "last element" lookup. Models "give me the nearest checkpoint to roll back to."

---

### `MementoDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.caretaker.ReplayService;
import com.realusecase.patterns.memento.Resource;

public class MementoDesignPattern {

	public static void main(String[] args) {
		Resource resource = new Resource();
		ReplayService replayService = new ReplayService();

		resource.apply("created");
		resource.apply("updated");
		replayService.save(resource.createSnapshot());

		resource.apply("deleted");
		System.out.println("current: " + resource.getState());

		resource.restore(replayService.latest());
		System.out.println("restored: " + resource.getState());
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — The entry-point class sits one level above both pattern packages. It is the client/demo driver, not a pattern participant, so it lives at the patterns root rather than inside `memento` or `caretaker`.
- `import com.realusecase.patterns.caretaker.ReplayService;` — Updated to the caretaker's new package.
- `import com.realusecase.patterns.memento.Resource;` — Brings the originator into scope. `AuditSnapshot` is never imported here because `main` never names that type — it flows through method calls (`createSnapshot()` → `save(...)` → `latest()` → `restore(...)`) without ever being assigned to a local variable, and even if it wanted to inspect one, its package-private members would be unreachable from here too.
- `public class MementoDesignPattern {` — The class name matches the file name, as Java requires for a public top-level class.
- `public static void main(String[] args) {` — Standard entry point signature.
- `Resource resource = new Resource();` — Instantiates the originator: `state=""`, `eventSequence=0`.
- `ReplayService replayService = new ReplayService();` — Instantiates the caretaker with an empty snapshot list.
- `resource.apply("created");` — First event. `state` becomes `"created"`, `eventSequence` becomes `1`.
- `resource.apply("updated");` — Second event. `state` becomes `"created,updated"`, `eventSequence` becomes `2`.
- `replayService.save(resource.createSnapshot());` — Takes a checkpoint right after `updated` and hands it to the caretaker. `createSnapshot()` returns `AuditSnapshot(lastEventSequence=2, stateSnapshot="created,updated")`; `save` appends it to the list. This is the checkpoint the demo will roll back to.
- `resource.apply("deleted");` — Third event, a destructive operation. `state` becomes `"created,updated,deleted"`, `eventSequence` becomes `3`.
- `System.out.println("current: " + resource.getState());` — Prints the post-delete state so the "before rollback" value is visible.
- `resource.restore(replayService.latest());` — Performs the rollback: `latest()` returns the sole stored snapshot; `restore` overwrites both `state` and `eventSequence` from it, undoing the `deleted` event.
- `System.out.println("restored: " + resource.getState());` — Prints the post-restore state, confirming the rollback succeeded.

---

## Why these design decisions

**Why the Memento pattern was chosen**

The scenario involves rolling back a mutable object to a past state. A naive approach would expose getter/setter pairs for every field and let the caller save copies externally — but that means every caller must know `Resource`'s internal structure. The Memento pattern instead lets `Resource` package its own state into a sealed object that other code stores and returns without ever understanding what is inside it. This is the canonical solution for undo, checkpointing, and snapshot/restore workflows.

**The encapsulation bug that was found, and exactly how it was fixed**

The module originally had a real Memento-pattern violation: `AuditSnapshot.getLastEventSeq()` and `AuditSnapshot.getStateJson()` were both `public`, and `ReplayService` (the caretaker) lived in the *same* package (`com.realusecase.patterns.memento`) as `AuditSnapshot`. Nothing in the code called those getters from `ReplayService` at the time, but nothing stopped it either — any class, anywhere, could call `snapshot.getStateJson()` and read a resource's serialized state straight out of a "sealed" checkpoint, and any class in the `memento` package specifically could have been given access to construct or forge one. That is precisely the classic pitfall this pattern exists to prevent: a memento whose contents leak past the originator.

The fix has two parts, and both were necessary together:

1. **`AuditSnapshot`'s constructor and both getters were changed from `public` to package-private** (no access modifier). This restricts real access to classes inside `com.realusecase.patterns.memento`.
2. **`ReplayService` was moved out of `com.realusecase.patterns.memento` into its own `com.realusecase.patterns.caretaker` package.** Step 1 alone would have been insufficient — `ReplayService` was previously *in* the `memento` package, so package-private access would still have let it read a snapshot's internals. Moving the caretaker to a sibling package makes the restriction real: `ReplayService` can still hold, save, and return `AuditSnapshot` references (the class itself stays `public` so it can cross the package boundary as a type), but it cannot construct one or call its accessors — the compiler rejects any such attempt at build time (verified directly: see "Verification of the fix" below), not merely by convention or code review.

This is the standard, idiomatic way to make a Java Memento genuinely opaque to its caretaker: keep the Originator and Memento together in one package (so the Originator retains full access), and put the Caretaker in a different package (so it is structurally locked out), rather than relying on documentation saying "please don't call the getters."

**Verification of the fix**

To confirm the fix is real and not cosmetic, a throwaway line calling `snapshots.get(0).getStateSnapshot()` was temporarily added inside `ReplayService.latest()` and the module was rebuilt. The build failed with:

```
[ERROR] ReplayService.java:[17,52] getStateSnapshot() is not public in com.realusecase.patterns.memento.AuditSnapshot; cannot be accessed from outside package
```

The line was then removed and the module rebuilt clean again. This proves the caretaker is structurally unable to inspect a memento's contents, not merely well-behaved by convention.

**Does `Resource.restore` perform a full restore?**

Yes. `restore` overwrites both fields that define the resource's observable state — `state` and `eventSequence` — from the same snapshot in the same call, so the originator is never left in a mixed state (e.g. new `state` with stale `eventSequence`). `ReplayService` never mutates state itself; `save` and `latest` only add to, or read from, its own `List<AuditSnapshot>` — they never touch a `Resource` or the contents of an `AuditSnapshot`.

**Why `eventSequence` and `lastEventSequence` instead of the original `seq` / `lastEventSeq`**

The original code used `seq` (on `Resource`) and `lastEventSeq` (on `AuditSnapshot`) for the same underlying concept, spelled two different ways in two different files. Both were renamed to the same fully-spelled word so a reader tracing state from `Resource` into `AuditSnapshot` and back does not have to mentally reconcile two abbreviations for one idea.

**Why `stateSnapshot` instead of the original `stateJson`**

The field never held JSON — it holds a comma-joined event log (`"created,updated"`). The old name promised a format the code never produced, which is exactly the kind of misleading name worth fixing. `stateSnapshot` says what the value actually is: the resource's state, as captured at snapshot time.

**Why `ReplayService` uses a `List` rather than a single field**

A list naturally models a history of checkpoints, which enables richer caretaker behavior later (rolling back to a specific version, finding the latest snapshot before a given sequence number, pruning old snapshots) without changing its public contract. `latest()` is the simplest useful retrieval strategy for this demo.

**Trade-offs**

| Benefit | Cost |
|---|---|
| Originator state stays fully encapsulated, enforced by the compiler | Every snapshot is a full copy of state — expensive for large objects |
| Rollback is a single method call | Deep object graphs would need careful deep-copying inside `createSnapshot` |
| Caretaker is extremely simple and cannot misuse a snapshot | Caretaker has no memory limit; unlimited snapshots can accumulate |
| Immutable, opaque snapshots are safe to pass around freely | Immutability means a snapshot cannot be incrementally patched |

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. `Resource` is constructed. Internal state: `state=""`, `eventSequence=0`.
2. `ReplayService` is constructed. Internal state: `snapshots=[]` (empty list).
3. `resource.apply("created")` — `state` was empty, so `state = "created"`; `eventSequence` becomes `1`.
4. `resource.apply("updated")` — `state` becomes `"created" + "," + "updated" = "created,updated"`; `eventSequence` becomes `2`.
5. `resource.createSnapshot()` returns `new AuditSnapshot(2, "created,updated")` — legal because `Resource` and `AuditSnapshot` share a package. That object is passed to `replayService.save(...)`, which appends it to `snapshots` (now one element).
6. `resource.apply("deleted")` — `state` becomes `"created,updated,deleted"`; `eventSequence` becomes `3`.
7. `System.out.println("current: " + resource.getState())` prints `current: created,updated,deleted`.
8. `replayService.latest()` returns `snapshots.get(0)`, the stored `AuditSnapshot(lastEventSequence=2, stateSnapshot="created,updated")`. `ReplayService` never opens it — it just hands back the reference.
9. `resource.restore(snapshot)` runs inside `Resource` (same package as `AuditSnapshot`, so its package-private getters are callable): `state = snapshot.getStateSnapshot()` sets `state = "created,updated"`; `eventSequence = snapshot.getLastEventSequence()` sets `eventSequence = 2`.
10. `System.out.println("restored: " + resource.getState())` prints `restored: created,updated`.
11. `main` returns; the JVM exits.

---

## Expected output

Real output captured from an actual run (`JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp target/classes com.realusecase.patterns.MementoDesignPattern`):

```
current: created,updated,deleted
restored: created,updated
```

---

## How to run

```bash
cd /home/gaian/Videos/Design-Pattern-RealUseCase/RealUseCase_Behavioral/RealUseCase_Memento_Design_Pattern

JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn -o clean compile

JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 java -cp target/classes com.realusecase.patterns.MementoDesignPattern
```

Run these commands from inside this module's own directory, not from the parent reactor. Drop `-o` only if offline dependency resolution fails.

---

## Other real-world problems this pattern can solve

- **Text editor undo/redo** — Each keystroke or save point creates a memento; Ctrl-Z pops the caretaker's stack and restores the editor document.
- **Database transaction savepoints** — A `SAVEPOINT` captures database state; `ROLLBACK TO SAVEPOINT` is a restore call. The transaction manager is the caretaker.
- **Game save states** — A game engine snapshots the player's position, inventory, and health at each checkpoint. Loading a save is `restore(caretaker.get(saveSlot))`.
- **Workflow / saga rollback** — A distributed saga coordinator snapshots each step's output; if a downstream step fails, it rolls compensating transactions back to the last known good snapshot.
- **Configuration change management** — Infrastructure-as-code tools take a state snapshot before applying changes; a failed apply triggers `restore(previousSnapshot)`.
- **UI wizard / multi-step forms** — Each step saves a memento of form state; clicking "Back" restores the previous step's values without re-fetching from the server.
- **Compiler intermediate representations** — A compiler optimization pass snapshots the IR before a transformation; if the pass makes things worse it can revert without re-parsing source.
