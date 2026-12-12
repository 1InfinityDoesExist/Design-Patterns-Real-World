# Chain of Responsibility Design Pattern (Behavioral)

A behavioral pattern that passes a request along a chain of handlers, each of which either processes the request and/or forwards it to the next handler in the chain.

---

## Intent

Traditional conditional logic (`if/else` or `switch`) forces the sender of a request to know which processor can handle it, creating tight coupling. The Chain of Responsibility pattern decouples the sender from the receivers by giving multiple objects a chance to handle the request. Each handler holds a reference to the next handler; when it has finished its work it decides — for itself — whether to call the next link or stop the chain, allowing handlers to be composed at runtime without the sender knowing who ultimately responds or how far the request travels.

---

## How it mirrors production code

This project models the **substrate stage chain** used by `CapabilitySubstratePlanner` in the real `pi-substrate-service` codebase (`src/main/java/com/aidtaas/mobius/platform/handler/substrate/planner/CapabilitySubstratePlanner.java`), which wires three handlers — `PlanStage`, `ExecuteStage`, `ProvisionStage` (all under `.../substrate/planner/chain/`) — into exactly the same `plan -> execute -> provision` topology used here. The same `SubstrateStageContext` object travels the whole chain, each stage stamping its result into it, just like the toy `SubstrateStageContext` in this module.

Two genuine, production-grounded decision points are reproduced:

- **`PlanStage` short-circuits in `PLAN_ONLY` mode.** Production checks `SubstrateInvocationMode.from(context.getSpec().getMode()) == SubstrateInvocationMode.PLAN_ONLY` and returns without calling `next.handle()` — exactly the way `terraform plan` stops before applying. The toy `PlanStage` reproduces this with `"plan_only".equalsIgnoreCase(context.getMode())`.
- **`ExecuteStage` aborts on a failed, non-fail-open execution.** Production's `ExecuteStage` runs `artifactExecutor.execute(...)` and then does `if (!context.getSpec().isFailOpen() && execResult.hasFailures()) { throw new IllegalStateException(...); }` before forwarding to `ProvisionStage`. That is a genuine handler decision — abort the chain versus continue it — driven by request-scoped state (`spec.isFailOpen()`) and the outcome of the handler's own work (`execResult.hasFailures()`). The toy `ExecuteStage` reproduces the same shape: it derives a simulated `failed` outcome, and if `failed && !context.isFailOpen()`, it throws `IllegalStateException` instead of forwarding — otherwise it proceeds to `next` exactly like production does when fail-open is set or there were no failures.

`ProvisionStage` mirrors production too, in both directions: production's `ProvisionStage` only logs the outcome and unconditionally forwards to `next` (which is `null` in the real wiring, since `ProvisionStage` is last in `CapabilitySubstratePlanner`'s chain), and the toy `ProvisionStage` does the same — unconditional work, forward-if-present, vestigial because it's last. No stage needs to know about any other stage; adding a new stage (e.g., a `ValidateStage` before `PlanStage`) requires zero changes to existing handlers, in either codebase.

---

## How the pattern works

The roles/players involved:

| Role | GoF name | This project |
|---|---|---|
| Handler interface | `Handler` | `ISubstrateStage` |
| Concrete handlers | `ConcreteHandler` | `PlanStage`, `ExecuteStage`, `ProvisionStage` |
| Request / context | request object | `SubstrateStageContext` |
| Client | Client | `ChainOfResponsibilityDesignPattern` (main) |

The **client** builds the chain by calling `setNext()` on each handler. It then calls `handle()` on the **first handler only**. Each concrete handler does its work, then decides whether to forward to its `next` handler, stop silently, or abort by throwing. The chain terminates when a handler returns without calling `next`, when a handler throws, or when `next` is `null`.

---

## UML class diagram (ASCII)

```
  <<interface>>
  ISubstrateStage
  +handle(context: SubstrateStageContext): void
  +setNext(next: ISubstrateStage): void
        ^
        | implements
        |
  +-----------+-----------+-----------+
  |           |           |           |
PlanStage  ExecuteStage  ProvisionStage
-next        -next        -next
+handle()   +handle()    +handle()
+setNext()  +setNext()   +setNext()

  PlanStage ----uses----> SubstrateStageContext
  ExecuteStage --uses---> SubstrateStageContext
  ProvisionStage -uses--> SubstrateStageContext

  SubstrateStageContext
  -mode: String            (immutable)
  -failOpen: boolean       (immutable)
  -plan: String
  -executed: String
  -provisioned: String
  -executionFailed: boolean
  +getMode(): String
  +isFailOpen(): boolean
  +setPlan(String)
  +setExecuted(String)
  +setProvisioned(String)
  +isExecutionFailed(): boolean
  +setExecutionFailed(boolean)
  +toString(): String

  ChainOfResponsibilityDesignPattern   (client / main)
   - creates PlanStage, ExecuteStage, ProvisionStage
   - wires chain: plan -> execute -> provision
   - creates SubstrateStageContext instances and fires plan.handle()
   - catches IllegalStateException thrown by ExecuteStage's abort path
```

---

## The players

- **`ISubstrateStage`** — The handler interface. Defines the two contracts every stage must honour: `handle()` to do the stage's work, and `setNext()` to wire the chain.
- **`SubstrateStageContext`** — The request / shared-state object that travels the entire chain. Carries two immutable inputs from the caller — `mode` (which can cause `PlanStage` to short-circuit) and `failOpen` (which tells `ExecuteStage` whether a failure should abort the chain or be tolerated) — plus mutable result fields (`plan`, `executed`, `provisioned`, `executionFailed`) that each stage writes into as it does its work.
- **`PlanStage`** — First concrete handler. Sets the `plan` result, then inspects `mode`; if `"plan_only"`, it short-circuits by `return`ing and never calls `next`.
- **`ExecuteStage`** — Second concrete handler. Derives a simulated execution outcome from `mode`, records it into `executionFailed`/`executed`, and then makes a genuine handle-or-abort decision: if the (simulated) execution failed **and** the context is not fail-open, it throws `IllegalStateException` and the chain stops there; otherwise it forwards to `next`.
- **`ProvisionStage`** — Third concrete handler. Sets the `provisioned` result and always forwards to `next` if one exists (none is wired in this demo, so it terminates the chain).
- **`ChainOfResponsibilityDesignPattern`** — The client / entry point. Constructs all handlers, wires the chain, and fires three different `SubstrateStageContext` runs to demonstrate full-chain completion, short-circuit, and abort behaviour.

---

## Code walkthrough — every line explained

### `ISubstrateStage.java`

```java
package com.realusecase.patterns.chain;

public interface ISubstrateStage {

	void handle(SubstrateStageContext context);

	void setNext(ISubstrateStage next);
}
```

Line by line:

- `package com.realusecase.patterns.chain;` — Declares that this compilation unit belongs to the `com.realusecase.patterns.chain` package, grouping all chain-related classes together under one namespace and preventing class-name collisions.
- *(blank line)* — Visual separation between the package declaration and the type declaration.
- `public interface ISubstrateStage {` — Declares a `public` Java interface named `ISubstrateStage`. Using an interface (rather than an abstract class) means that any class can implement it regardless of its existing inheritance hierarchy. The `I` prefix is a common Java/C# convention signalling "this is an interface". The opening brace starts the interface body.
- *(blank line)* — Visual separation between the opening brace and the first method declaration.
- `void handle(SubstrateStageContext context);` — Declares the **processing contract**: every handler in the chain must accept a `SubstrateStageContext` and produce no return value. The pattern stores results in the context object itself rather than returning them, so the same context can accumulate results from multiple handlers as it travels the chain.
- *(blank line)* — Visual separation between the two method declarations.
- `void setNext(ISubstrateStage next);` — Declares the **wiring contract**: every handler must be capable of accepting a reference to its successor. By accepting `ISubstrateStage` (the interface type) rather than a concrete class, any handler can be linked to any other handler, keeping handlers interchangeable and independently extensible.
- `}` — Closes the interface body.

---

### `SubstrateStageContext.java`

```java
package com.realusecase.patterns.chain;

public class SubstrateStageContext {

	private final String mode;
	private final boolean failOpen;
	private String plan;
	private String executed;
	private String provisioned;
	private boolean executionFailed;

	public SubstrateStageContext(String mode, boolean failOpen) {
		this.mode = mode;
		this.failOpen = failOpen;
	}

	public String getMode() {
		return mode;
	}

	public boolean isFailOpen() {
		return failOpen;
	}

	public void setPlan(String plan) {
		this.plan = plan;
	}

	public void setExecuted(String executed) {
		this.executed = executed;
	}

	public void setProvisioned(String provisioned) {
		this.provisioned = provisioned;
	}

	public boolean isExecutionFailed() {
		return executionFailed;
	}

	public void setExecutionFailed(boolean executionFailed) {
		this.executionFailed = executionFailed;
	}

	@Override
	public String toString() {
		return "plan=" + plan + ", executed=" + executed + ", provisioned=" + provisioned + ", executionFailed="
				+ executionFailed;
	}
}
```

Line by line:

- `package com.realusecase.patterns.chain;` — Places this class in the same package as the handlers, giving them package-level visibility to each other while keeping them isolated from unrelated code.
- *(blank line)* — Visual separation.
- `public class SubstrateStageContext {` — Declares a `public` concrete class. "Context" in this pattern carries the request data and any accumulated state. It is passed by reference through every handler, so mutations made by one handler are visible to all subsequent handlers. The opening brace starts the class body.
- *(blank line)* — Visual separation before field declarations.
- `private final String mode;` — Declares `mode` as `private` (encapsulated) and `final` (immutable after construction). `mode` drives the short-circuit decision inside `PlanStage`; making it immutable guarantees that no handler can tamper with the intended run type mid-chain.
- `private final boolean failOpen;` — A second immutable, caller-supplied input, mirroring `CapabilityInvocationSpec.isFailOpen()` in production. It tells `ExecuteStage` whether a failed execution should still be allowed to reach `ProvisionStage` (`true`) or should abort the chain (`false`). Being `final`, no handler downstream of the caller can flip this policy mid-chain.
- `private String plan;` — Mutable field that `PlanStage` will write `"planned"` into. Starts as `null`; `null` in `toString()` will render as the literal string `"null"`.
- `private String executed;` — Mutable field that `ExecuteStage` will write `"executed"` or `"execution_failed"` into, depending on the outcome it derives. Same `null`-default semantics until the stage runs.
- `private String provisioned;` — Mutable field that `ProvisionStage` will write `"provisioned"` into. Same `null`-default semantics.
- `private boolean executionFailed;` — Mutable output field, defaulting to `false` (Java's default for `boolean`). `ExecuteStage` sets this to record whether its own work failed, giving later stages (and the caller, via `toString()`) visibility into the outcome without inspecting `executed`'s string content.
- *(blank line)* — Visual separation before the constructor.
- `public SubstrateStageContext(String mode, boolean failOpen) {` — Constructor that the client calls to create a new context. Accepts `mode` (the run type, e.g. `"apply"`, `"plan_only"`, `"apply_fail"`) and `failOpen` (the caller's abort-tolerance policy for this run). The opening brace starts the constructor body.
- `this.mode = mode;` — Assigns the parameter to the `final` field. `this.` disambiguates the field from the parameter, which share the same name. This is the only place `mode` can ever be set, enforcing immutability.
- `this.failOpen = failOpen;` — Assigns the parameter to the `final` field, the only place `failOpen` can ever be set.
- `}` — Closes the constructor body.
- *(blank line)* — Visual separation before the getter.
- `public String getMode() {` — Declares a public read-only accessor for `mode`. Handlers call this to make routing decisions without being able to change the value. The opening brace starts the method body.
- `return mode;` — Returns the stored mode string to the caller.
- `}` — Closes `getMode()`.
- *(blank line)* — Visual separation.
- `public boolean isFailOpen() {` — Declares a public read-only accessor for `failOpen`, using the `is`-prefixed convention for boolean getters. `ExecuteStage` calls this to decide whether a failure should abort the chain. The opening brace starts the method body.
- `return failOpen;` — Returns the stored policy flag.
- `}` — Closes `isFailOpen()`.
- *(blank line)* — Visual separation.
- `public void setPlan(String plan) {` — Setter that `PlanStage` calls to record its outcome. Keeping it a dedicated setter (rather than a generic `put(key, value)` map) makes the field names explicit and type-safe. Opening brace starts the method body.
- `this.plan = plan;` — Assigns the given value to the `plan` field. `this.` is needed because the parameter and field share the name.
- `}` — Closes `setPlan()`.
- *(blank line)* — Visual separation.
- `public void setExecuted(String executed) {` — Setter that `ExecuteStage` calls to record its outcome.
- `this.executed = executed;` — Assigns the parameter to the `executed` field.
- `}` — Closes `setExecuted()`.
- *(blank line)* — Visual separation.
- `public void setProvisioned(String provisioned) {` — Setter that `ProvisionStage` calls to record its outcome.
- `this.provisioned = provisioned;` — Assigns the parameter to the `provisioned` field.
- `}` — Closes `setProvisioned()`.
- *(blank line)* — Visual separation.
- `public boolean isExecutionFailed() {` — Read-only accessor for `executionFailed`. Available so the caller, or any stage after `ExecuteStage`, can react to the outcome without re-deriving it. The opening brace starts the method body.
- `return executionFailed;` — Returns the stored flag.
- `}` — Closes `isExecutionFailed()`.
- *(blank line)* — Visual separation.
- `public void setExecutionFailed(boolean executionFailed) {` — Setter that `ExecuteStage` calls to record whether its work failed. The opening brace starts the method body.
- `this.executionFailed = executionFailed;` — Assigns the parameter to the field.
- `}` — Closes `setExecutionFailed()`.
- *(blank line)* — Visual separation before `toString`.
- `@Override` — Annotation instructing the compiler to verify that this method genuinely overrides a method from a supertype (here `Object.toString()`). Catches typo mistakes at compile time.
- `public String toString() {` — Overrides `Object.toString()` so that when the context is concatenated into a `String` (e.g. inside `System.out.println`), it produces a human-readable summary of the stage results. Opening brace starts the method body.
- `return "plan=" + plan + ", executed=" + executed + ", provisioned=" + provisioned + ", executionFailed=" + executionFailed;` — Builds and returns a formatted string showing the current value of all four result fields. Fields that have not been set yet will render using their type's default text (`null` for the `String` fields, `false` for `executionFailed`), which makes it easy to see which stages ran, which were short-circuited, and whether the run failed.
- `}` — Closes `toString()`.
- `}` — Closes the class body.

---

### `PlanStage.java`

```java
package com.realusecase.patterns.chain;

public class PlanStage implements ISubstrateStage {

	private ISubstrateStage next;

	@Override
	public void setNext(ISubstrateStage next) {
		this.next = next;
	}

	@Override
	public void handle(SubstrateStageContext context) {
		context.setPlan("planned");
		if ("plan_only".equalsIgnoreCase(context.getMode())) {
			System.out.println("plan_only mode, stopping chain after plan");
			return;
		}
		if (next != null) {
			next.handle(context);
		}
	}
}
```

Line by line:

- `package com.realusecase.patterns.chain;` — Places `PlanStage` in the chain sub-package alongside the interface and other handlers.
- *(blank line)* — Visual separation.
- `public class PlanStage implements ISubstrateStage {` — Declares `PlanStage` as a concrete handler that fulfils the `ISubstrateStage` contract. The `implements` keyword binds the class to the handler interface; the compiler will enforce that both `handle()` and `setNext()` are present. Opening brace starts the class body.
- *(blank line)* — Visual separation.
- `private ISubstrateStage next;` — Declares the reference to the successor handler. It is typed as the interface (not a concrete class) so that any handler can follow `PlanStage` in the chain. It starts as `null`, meaning no successor by default.
- *(blank line)* — Visual separation.
- `@Override` — Signals that the following method implements the `setNext` contract declared in `ISubstrateStage`.
- `public void setNext(ISubstrateStage next) {` — The wiring method. The client calls this to attach the next handler in the chain. Opening brace starts the method body.
- `this.next = next;` — Stores the given handler reference in the field. `this.` disambiguates the field from the parameter.
- `}` — Closes `setNext()`.
- *(blank line)* — Visual separation.
- `@Override` — Signals that the following method implements the `handle` contract.
- `public void handle(SubstrateStageContext context) {` — The processing method. Receives the shared context object by reference. Opening brace starts the method body.
- `context.setPlan("planned");` — Writes the stage's result into the context. This is `PlanStage`'s **unconditional work**: it always records `"planned"` regardless of mode, because the plan step always runs (even in `plan_only` mode).
- `if ("plan_only".equalsIgnoreCase(context.getMode())) {` — Checks whether the run mode is `"plan_only"` (case-insensitively). Using `"plan_only".equalsIgnoreCase(...)` (string literal on the left) is a null-safe idiom: if `context.getMode()` were `null`, this form would return `false` rather than throwing a `NullPointerException`. This is the **short-circuit guard** — a genuine Chain of Responsibility decision point that allows a handler to stop the chain rather than forwarding the request.
- `System.out.println("plan_only mode, stopping chain after plan");` — Prints a diagnostic message to standard output so the caller can see that chain propagation was intentionally halted, not silently dropped.
- `return;` — Exits `handle()` immediately without calling `next.handle()`, terminating chain propagation. This is the mechanism by which `PlanStage` owns the decision to stop the chain.
- `}` — Closes the `if` block.
- `if (next != null) {` — Guards against a `NullPointerException`: only forwards to the next handler if one was actually wired. This makes `PlanStage` safe to use at the tail of a chain or in isolation.
- `next.handle(context);` — Delegates to the successor, passing the same context object. Because `next` is typed as `ISubstrateStage`, this call is polymorphic — the runtime type of the actual handler determines which `handle()` executes.
- `}` — Closes the null-guard `if` block.
- `}` — Closes the `handle()` method body.
- `}` — Closes the `PlanStage` class body.

---

### `ExecuteStage.java`

```java
package com.realusecase.patterns.chain;

public class ExecuteStage implements ISubstrateStage {

	private ISubstrateStage next;

	@Override
	public void setNext(ISubstrateStage next) {
		this.next = next;
	}

	@Override
	public void handle(SubstrateStageContext context) {
		boolean failed = "apply_fail".equalsIgnoreCase(context.getMode());
		context.setExecutionFailed(failed);
		context.setExecuted(failed ? "execution_failed" : "executed");
		if (failed && !context.isFailOpen()) {
			throw new IllegalStateException("substrate execution failed and fail-open is disabled, aborting chain");
		}
		if (next != null) {
			next.handle(context);
		}
	}
}
```

Line by line:

- `package com.realusecase.patterns.chain;` — Declares the package for `ExecuteStage`, keeping it co-located with the other chain members.
- *(blank line)* — Visual separation.
- `public class ExecuteStage implements ISubstrateStage {` — Declares the second concrete handler in the chain. `implements ISubstrateStage` binds it to the same interface contract. Opening brace starts the class body.
- *(blank line)* — Visual separation.
- `private ISubstrateStage next;` — Holds the reference to the successor handler (`ProvisionStage` in the demo). Typed as the interface for the same decoupling reason as in `PlanStage`.
- *(blank line)* — Visual separation.
- `@Override` — Compiler check that `setNext` implements the interface method.
- `public void setNext(ISubstrateStage next) {` — Wiring method; called by the client to attach `ProvisionStage`. Opening brace starts the method body.
- `this.next = next;` — Stores the successor reference.
- `}` — Closes `setNext()`.
- *(blank line)* — Visual separation.
- `@Override` — Compiler check that `handle` implements the interface method.
- `public void handle(SubstrateStageContext context) {` — Processing method for the execute stage. Opening brace starts the method body.
- `boolean failed = "apply_fail".equalsIgnoreCase(context.getMode());` — This module has no real artifact executor to call (unlike production's `SubstrateArtifactExecutor`), so this line stands in for that call with the simplest possible simulated outcome: the run mode `"apply_fail"` represents a request whose execution fails. As in `PlanStage`, the string literal sits on the left of `equalsIgnoreCase` so a `null` mode safely evaluates to `false` rather than throwing.
- `context.setExecutionFailed(failed);` — Records the derived outcome into the context so it is visible to the caller and to any stage further down the chain.
- `context.setExecuted(failed ? "execution_failed" : "executed");` — Records a human-readable summary of the same outcome into `executed`, mirroring how the other stages record their result string.
- `if (failed && !context.isFailOpen()) {` — This is `ExecuteStage`'s **genuine decision point**, the fix this module was missing: it aborts the chain only when the execution failed **and** the caller did not opt into fail-open tolerance. If the run is fail-open, or if execution did not fail, this branch is skipped and the stage forwards normally.
- `throw new IllegalStateException("substrate execution failed and fail-open is disabled, aborting chain");` — Aborts the chain by throwing, exactly mirroring production `ExecuteStage`'s `throw new IllegalStateException(...)` when `!context.getSpec().isFailOpen() && execResult.hasFailures()`. Throwing (rather than a silent `return`) makes the failure impossible to ignore — it propagates up through every `handle()` call on the stack until something catches it, which in this demo is `main()`.
- `}` — Closes the abort `if` block.
- `if (next != null) {` — Null-guard before forwarding, identical in purpose to the same guard in `PlanStage`. Reached only when the abort branch above was skipped.
- `next.handle(context);` — Forwards the context to `ProvisionStage` (or whatever handler was wired as `next`), continuing the pipeline.
- `}` — Closes the null-guard `if` block.
- `}` — Closes the `handle()` method body.
- `}` — Closes the `ExecuteStage` class body.

---

### `ProvisionStage.java`

```java
package com.realusecase.patterns.chain;

public class ProvisionStage implements ISubstrateStage {

	private ISubstrateStage next;

	@Override
	public void setNext(ISubstrateStage next) {
		this.next = next;
	}

	@Override
	public void handle(SubstrateStageContext context) {
		context.setProvisioned("provisioned");
		if (next != null) {
			next.handle(context);
		}
	}
}
```

Line by line:

- `package com.realusecase.patterns.chain;` — Declares the package; keeps `ProvisionStage` co-located with its peers.
- *(blank line)* — Visual separation.
- `public class ProvisionStage implements ISubstrateStage {` — Declares the third concrete handler. It is the last handler wired in the demo chain, but its structure is identical to the others, showing that no handler needs special knowledge of its position. Opening brace starts the class body.
- *(blank line)* — Visual separation.
- `private ISubstrateStage next;` — Successor reference field. In this demo it will remain `null` because no handler is wired after `ProvisionStage`, but the field exists so `ProvisionStage` can be placed in the middle of a longer chain in other configurations.
- *(blank line)* — Visual separation.
- `@Override` — Compiler check for `setNext`.
- `public void setNext(ISubstrateStage next) {` — Wiring method, same contract as the other handlers.
- `this.next = next;` — Stores the successor reference (will be `null` in the demo, but the method is ready for other uses).
- `}` — Closes `setNext()`.
- *(blank line)* — Visual separation.
- `@Override` — Compiler check for `handle`.
- `public void handle(SubstrateStageContext context) {` — Processing method. Opening brace starts the method body.
- `context.setProvisioned("provisioned");` — Writes `"provisioned"` into the context's `provisioned` field, recording that the provisioning stage completed.
- `if (next != null) {` — Null-guard. In the demo, `next` is `null`, so the chain stops here naturally — there is no extra `return` needed.
- `next.handle(context);` — Would forward to the next handler if one existed, making `ProvisionStage` extensible (e.g. a `NotifyStage` could be appended without editing `ProvisionStage`).
- `}` — Closes the null-guard `if` block.
- `}` — Closes the `handle()` method body.
- `}` — Closes the `ProvisionStage` class body.

---

### `ChainOfResponsibilityDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.chain.ExecuteStage;
import com.realusecase.patterns.chain.ISubstrateStage;
import com.realusecase.patterns.chain.PlanStage;
import com.realusecase.patterns.chain.ProvisionStage;
import com.realusecase.patterns.chain.SubstrateStageContext;

public class ChainOfResponsibilityDesignPattern {

	public static void main(String[] args) {
		ISubstrateStage plan = new PlanStage();
		ISubstrateStage execute = new ExecuteStage();
		ISubstrateStage provision = new ProvisionStage();
		plan.setNext(execute);
		execute.setNext(provision);

		SubstrateStageContext full = new SubstrateStageContext("apply", false);
		plan.handle(full);
		System.out.println("apply: " + full);

		SubstrateStageContext planOnly = new SubstrateStageContext("plan_only", false);
		plan.handle(planOnly);
		System.out.println("plan_only: " + planOnly);

		SubstrateStageContext failClosed = new SubstrateStageContext("apply_fail", false);
		try {
			plan.handle(failClosed);
			System.out.println("apply_fail: " + failClosed);
		} catch (IllegalStateException e) {
			System.out.println("apply_fail: aborted - " + e.getMessage());
		}
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — Places the entry-point class one level above the chain sub-package. This is conventional: the client (main class) lives in a parent package while the pattern's internal classes live in a dedicated sub-package.
- *(blank line)* — Visual separation.
- `import com.realusecase.patterns.chain.ExecuteStage;` — Brings `ExecuteStage` into scope. Without this import the compiler would not resolve the simple name `ExecuteStage` used on line 13.
- `import com.realusecase.patterns.chain.ISubstrateStage;` — Brings `ISubstrateStage` into scope. The variables `plan`, `execute`, and `provision` are declared against this interface type, not the concrete types — this is programming to an interface, a core principle of the pattern.
- `import com.realusecase.patterns.chain.PlanStage;` — Brings `PlanStage` into scope for the `new PlanStage()` constructor call.
- `import com.realusecase.patterns.chain.ProvisionStage;` — Brings `ProvisionStage` into scope for the `new ProvisionStage()` constructor call.
- `import com.realusecase.patterns.chain.SubstrateStageContext;` — Brings `SubstrateStageContext` into scope for constructing context objects.
- *(blank line)* — Visual separation.
- `public class ChainOfResponsibilityDesignPattern {` — Declares the public driver class. Its sole purpose is to act as the **client** that constructs the chain and demonstrates its behaviour. Opening brace starts the class body.
- *(blank line)* — Visual separation.
- `public static void main(String[] args) {` — The JVM entry point. `public` so the JVM can call it from outside the class; `static` so it runs without needing a class instance; `void` because it has no return value; `String[] args` captures command-line arguments (unused here). Opening brace starts the method body.
- `ISubstrateStage plan = new PlanStage();` — Instantiates `PlanStage` and stores it in a variable typed as `ISubstrateStage`. Declaring against the interface (not `PlanStage`) means the rest of the client code is insulated from implementation details of the handler; swapping in a different plan handler requires no further changes.
- `ISubstrateStage execute = new ExecuteStage();` — Instantiates `ExecuteStage` behind the interface reference, for the same decoupling reason.
- `ISubstrateStage provision = new ProvisionStage();` — Instantiates `ProvisionStage` behind the interface reference.
- `plan.setNext(execute);` — Wires the first link: after `PlanStage` completes (when not short-circuited), it will call `execute.handle()`. This is the chain assembly step — the sender (`main`) is the only place that knows the chain topology.
- `execute.setNext(provision);` — Wires the second link: after `ExecuteStage` completes without aborting, it will call `provision.handle()`. `ProvisionStage`'s `next` remains `null`, making it the terminal handler.
- *(blank line)* — Visual separation between chain setup and the first test run.
- `SubstrateStageContext full = new SubstrateStageContext("apply", false);` — Creates a context in `"apply"` mode with `failOpen = false`. In infrastructure tooling, `apply` means "go all the way through — plan, execute, and provision"; `failOpen = false` is irrelevant here because nothing fails in this run, but it is supplied explicitly since the constructor now requires it.
- `plan.handle(full);` — Fires the chain starting from `PlanStage`. The client calls only the first handler; the chain propagates internally without any further client involvement — this is the core of the pattern. No handler aborts or short-circuits on this run, so all three stages execute.
- `System.out.println("apply: " + full);` — Prints the label `"apply: "` concatenated with `full.toString()`, which was auto-invoked by the `+` string concatenation operator. This shows the accumulated state of the context after the full chain has run.
- *(blank line)* — Visual separation between test scenarios.
- `SubstrateStageContext planOnly = new SubstrateStageContext("plan_only", false);` — Creates a second, independent context in `"plan_only"` mode. Using a fresh context guarantees that the first run's mutations do not bleed into this run.
- `plan.handle(planOnly);` — Fires the chain again from `PlanStage`, this time with the `plan_only` context. The same chain object (`plan`, `execute`, `provision`) is reused with a different context — handlers are stateless with respect to the request, so the same chain can safely handle multiple requests. `PlanStage` short-circuits here, so `execute` and `provision` never run.
- `System.out.println("plan_only: " + planOnly);` — Prints the label `"plan_only: "` concatenated with `planOnly.toString()`. Because `PlanStage` short-circuited the chain, `executed`, `provisioned`, and `executionFailed` remain at their default values (`null`, `null`, `false`).
- *(blank line)* — Visual separation before the third scenario.
- `SubstrateStageContext failClosed = new SubstrateStageContext("apply_fail", false);` — Creates a third context whose `mode` (`"apply_fail"`) will make `ExecuteStage` derive `failed = true`, and whose `failOpen` is `false` — i.e., a caller that does **not** want to tolerate execution failures. This combination is designed to exercise `ExecuteStage`'s abort branch.
- `try {` — Opens a `try` block because this run is expected to throw: `ExecuteStage` will throw `IllegalStateException` rather than returning normally.
- `plan.handle(failClosed);` — Fires the chain. `PlanStage` runs and forwards normally (mode is not `"plan_only"`). `ExecuteStage` derives `failed = true`, sees `!context.isFailOpen()` is also `true`, and throws — unwinding back through this call.
- `System.out.println("apply_fail: " + failClosed);` — Only reached if `handle()` returns normally, which does not happen on this run; included so the code reads symmetrically with the other two scenarios and so a future fail-**open** variant (which would not throw) would print here instead.
- `} catch (IllegalStateException e) {` — Catches the specific exception type `ExecuteStage` throws, rather than a broad `Exception`, so only the expected abort signal is handled here.
- `System.out.println("apply_fail: aborted - " + e.getMessage());` — Prints the label together with the exception's message, giving visible, deterministic proof that the chain was aborted by `ExecuteStage`'s decision rather than crashing the program.
- `}` — Closes the `catch` block.
- `}` — Closes the `main()` method body.
- `}` — Closes the `ChainOfResponsibilityDesignPattern` class body.

---

## Why these design decisions

**The Chain of Responsibility judgment call: is a staged pipeline with per-stage decisions genuine CoR?**

At a glance, `PlanStage -> ExecuteStage -> ProvisionStage` looks like it could just be a hardcoded three-step pipeline rather than real Chain of Responsibility — CoR's defining trait is that each handler has the *autonomy* to decide whether to process, forward, or stop, without the sender dictating that decision. A sequence where every stage unconditionally does its work and unconditionally calls `next` is **not** CoR; it is just three method calls that happen to be split across classes.

That is exactly why this module's original `ExecuteStage` was a gap: it set `executed` and called `next.handle()` unconditionally, with zero decision logic — a pure pass-through. Only `PlanStage` had genuine autonomy (the `plan_only` short-circuit), so two of three handlers in the chain had no decision-making power at all. That is a weak, partial demonstration of the pattern.

The fix makes this module a legitimate example of CoR: **every handler that has a place in production's real decision points now has that same autonomy here.**
- `PlanStage` decides stop-vs-continue based on `mode` (short-circuit — a handler can choose to *not* forward, terminating the chain silently).
- `ExecuteStage` decides abort-vs-continue based on `failed && !failOpen` (abort — a handler can choose to *not* forward and instead signal failure loudly, terminating the chain via exception).
- `ProvisionStage` remains a pure pass-through by design, and that is faithful too: production's real `ProvisionStage` is also just a terminal logging stage with no branching. Not every handler in a real chain needs a decision; what matters is that the chain as a whole is built from handlers capable of independent decisions, and here two of three demonstrably are, while the third's simplicity is itself accurate to what it models.

In short: a staged pipeline is genuine CoR exactly when its stages have the autonomy to short-circuit, abort, or otherwise deviate from "always call next" — and this module now demonstrates two structurally different forms of that autonomy (a silent `return`-based stop, and a thrown-exception-based abort), not just one.

**Why the `ExecuteStage` abort logic was added, specifically**

Reading the real `pi-substrate-service` implementation of `ExecuteStage` (`.../substrate/planner/chain/ExecuteStage.java`) shows it has a genuine decision the toy was missing: `if (!context.getSpec().isFailOpen() && execResult.hasFailures()) { throw new IllegalStateException(...); }`. This is not incidental — it is the real safety mechanism that stops a partially-failed infrastructure execution from being silently handed to the provisioning stage as if it succeeded. Omitting it from the toy meant the toy demonstrated a materially weaker (and less accurate) version of the pattern than the code it claims to model. Reproducing it — via a simulated `failed` flag derived from `mode`, a `failOpen` flag carried on the context, and the same "throw `IllegalStateException` to abort, otherwise forward" shape — closes that gap with the smallest possible change: two new context fields/accessors, four new lines in `ExecuteStage.handle()`, and one new demo scenario in `main()`. No new stages, no retries, no logging framework, no unrelated features were introduced.

**Why `ISubstrateStage` instead of an abstract base class**

An interface imposes no inheritance cost. In a real Spring/Quarkus application, handlers are often Spring Beans with their own inheritance hierarchies; forcing them to extend a base class would require multiple inheritance workarounds. An interface lets any existing class become a chain handler without refactoring.

**Why `SubstrateStageContext` carries mutable state**

The context acts as a shared blackboard. Each stage writes its outcome into the same object so that at the end of the chain the caller can interrogate the full accumulated result in one place. The alternative — returning values from `handle()` — would require each handler to collect, merge, and pass along the growing result set, coupling each handler to the structure of every predecessor's output.

**Why `mode` and `failOpen` are `final` in `SubstrateStageContext`**

Both are routing/policy instructions from the caller. Allowing handlers to mutate either would be a correctness risk: a handler could silently redirect the remainder of the chain to a different mode, or flip a strict caller into a tolerant one (or vice versa) mid-flight. Making them `final` enforces that only the caller decides the run type and the failure-tolerance policy; handlers may only read them, never rewrite them.

**Why the null-guard `if (next != null)` appears in every handler**

It makes every handler self-contained and safe regardless of its position in the chain. A handler placed at the tail of the chain has no successor; without the guard it would throw a `NullPointerException`. With the guard, any handler can stand alone in a single-handler chain, making unit testing trivial.

**Why `PlanStage` and `ExecuteStage` both use `"literal".equalsIgnoreCase(field)` (literal on the left)**

If `context.getMode()` returned `null`, calling `null.equalsIgnoreCase("plan_only")` would throw a `NullPointerException`. By placing the non-null string literal on the left, the comparison safely returns `false` when the mode is `null`. Both handlers that branch on `mode` use this idiom consistently.

**Why `ExecuteStage` throws instead of silently returning**

`PlanStage`'s short-circuit is an *expected, successful* outcome — `plan_only` is a legitimate run mode, not a failure, so a quiet `return` after printing a message is appropriate. `ExecuteStage`'s abort is different: it represents something going *wrong* that the caller explicitly said it does not want tolerated (`failOpen = false`). Throwing `IllegalStateException` makes that distinction visible in the code's control flow and forces the caller to consciously handle it (as `main()` does with `try`/`catch`), rather than letting a failed run look identical to a successful one. This exactly matches production's choice to throw rather than merely skip provisioning.

**Trade-offs**

| Pro | Con |
|---|---|
| Open/Closed: add stages without modifying existing ones | Execution order is implicit; you must read `main()` to understand the topology |
| Handlers are independently testable (pass a mock context) | No built-in mechanism to guarantee a stage ran; context fields start at their default values |
| Chain can be reconfigured at runtime | Deeply chained calls can be harder to debug in a stack trace |
| Handlers are stateless; one chain can serve many requests concurrently | If the chain is long, the call stack grows linearly with chain depth |
| Two distinct, real decision mechanisms (silent short-circuit, thrown abort) are now demonstrated | The caller must know which handlers can throw and handle those exceptions explicitly |

---

## Execution flow (step-by-step trace of what happens when main() runs)

```
main() starts
 |
 +-- new PlanStage()      → plan (next=null)
 +-- new ExecuteStage()   → execute (next=null)
 +-- new ProvisionStage() → provision (next=null)
 +-- plan.setNext(execute)      → plan.next = execute
 +-- execute.setNext(provision) → execute.next = provision
 |
 |  === Run 1: mode="apply", failOpen=false ===
 +-- new SubstrateStageContext("apply", false) → full {mode="apply", failOpen=false, plan=null, executed=null, provisioned=null, executionFailed=false}
 +-- plan.handle(full)
 |     context.setPlan("planned")      → full.plan = "planned"
 |     "plan_only".equalsIgnoreCase("apply") → false → do NOT short-circuit
 |     next != null → true → call execute.handle(full)
 |       failed = "apply_fail".equalsIgnoreCase("apply") → false
 |       context.setExecutionFailed(false) → full.executionFailed = false
 |       context.setExecuted("executed")   → full.executed = "executed"
 |       failed && !failOpen → false && true → false → do NOT abort
 |       next != null → true → call provision.handle(full)
 |         context.setProvisioned("provisioned") → full.provisioned = "provisioned"
 |         next != null → false → return   ← chain ends naturally
 |       provision.handle returns
 |     execute.handle returns
 |   plan.handle returns
 +-- System.out.println("apply: " + full)
 |     prints: apply: plan=planned, executed=executed, provisioned=provisioned, executionFailed=false
 |
 |  === Run 2: mode="plan_only", failOpen=false ===
 +-- new SubstrateStageContext("plan_only", false) → planOnly {mode="plan_only", failOpen=false, plan=null, executed=null, provisioned=null, executionFailed=false}
 +-- plan.handle(planOnly)
 |     context.setPlan("planned")      → planOnly.plan = "planned"
 |     "plan_only".equalsIgnoreCase("plan_only") → true → enter short-circuit block
 |       System.out.println("plan_only mode, stopping chain after plan")
 |         prints: plan_only mode, stopping chain after plan
 |       return  ← chain stops; execute and provision are never called
 |   plan.handle returns
 +-- System.out.println("plan_only: " + planOnly)
 |     prints: plan_only: plan=planned, executed=null, provisioned=null, executionFailed=false
 |
 |  === Run 3: mode="apply_fail", failOpen=false ===
 +-- new SubstrateStageContext("apply_fail", false) → failClosed {mode="apply_fail", failOpen=false, plan=null, executed=null, provisioned=null, executionFailed=false}
 +-- try { plan.handle(failClosed)
 |     context.setPlan("planned")      → failClosed.plan = "planned"
 |     "plan_only".equalsIgnoreCase("apply_fail") → false → do NOT short-circuit
 |     next != null → true → call execute.handle(failClosed)
 |       failed = "apply_fail".equalsIgnoreCase("apply_fail") → true
 |       context.setExecutionFailed(true) → failClosed.executionFailed = true
 |       context.setExecuted("execution_failed") → failClosed.executed = "execution_failed"
 |       failed && !failOpen → true && true → true → ABORT
 |       throw new IllegalStateException("substrate execution failed and fail-open is disabled, aborting chain")
 |     ← exception propagates up through execute.handle() and plan.handle(), out of the try block
 +-- } catch (IllegalStateException e) {
 |     System.out.println("apply_fail: aborted - " + e.getMessage())
 |       prints: apply_fail: aborted - substrate execution failed and fail-open is disabled, aborting chain
 |   }
 |
main() ends
```

---

## Expected output

This is the real, captured output of running the built module (see *How to run* below) — not hand-written:

```
apply: plan=planned, executed=executed, provisioned=provisioned, executionFailed=false
plan_only mode, stopping chain after plan
plan_only: plan=planned, executed=null, provisioned=null, executionFailed=false
apply_fail: aborted - substrate execution failed and fail-open is disabled, aborting chain
```

The three lines correspond to the three genuinely distinct decision outcomes the chain can produce:
1. `apply` — every handler forwards; the chain runs to completion.
2. `plan_only` — `PlanStage` decides to stop the chain by returning without forwarding.
3. `apply_fail` — `ExecuteStage` decides to abort the chain by throwing, because the simulated failure was not fail-open-tolerated.

---

## How to run

```bash
# From the project root directory
mvn -o clean package -pl RealUseCase_Chain_Of_Responsibility_Design_Pattern

# Then run the main class
java -cp RealUseCase_Chain_Of_Responsibility_Design_Pattern/target/classes \
     com.realusecase.patterns.ChainOfResponsibilityDesignPattern
```

If building from the module directory directly:

```bash
cd RealUseCase_Behavioral/RealUseCase_Chain_Of_Responsibility_Design_Pattern
mvn -o clean package
java -cp target/classes com.realusecase.patterns.ChainOfResponsibilityDesignPattern
```

---

## Other real-world problems this pattern can solve

- **HTTP middleware / servlet filters** — Each filter (authentication, rate-limiting, logging, CORS) either processes and forwards the request, or short-circuits with an error response. Java's `javax.servlet.Filter` and Spring's `HandlerInterceptor` are built directly on this pattern.
- **Logging frameworks** — `java.util.logging` and Log4j route a log record up through `Handler`/`Appender` objects; each checks whether the record's level meets its threshold before writing and/or forwarding.
- **Event bubbling in UI frameworks** — A click event propagates up the component tree; any component can consume it (stopping propagation) or let it continue to a parent.
- **Approval / escalation workflows** — An expense report is first reviewed by a team lead; if the amount exceeds their approval limit they forward it to a manager, then a director — each handler checks authority and either approves or escalates.
- **Network protocol stacks** — Incoming packets pass through decryption, decompression, deserialization, and routing layers. Each layer can drop a malformed packet (short-circuit) or pass it up.
- **Input validation pipelines** — A form submission passes through a chain of validators (required-field check, format check, business-rule check); the first failing validator short-circuits with an error, preventing unnecessary downstream validation.
- **CI/CD stage gates** — A pipeline (lint -> test -> build -> deploy) can be halted at any stage; each stage either passes the artifact forward or fails the run, directly mirroring both the `plan_only` short-circuit and the `apply_fail` abort in this example.
- **Rate limiting and circuit-breaker middleware** — A request passes through a token-bucket rate-limiter handler; if the bucket is empty the handler returns a `429` immediately without ever reaching the business logic handler further down the chain.
- **Infrastructure-as-code fail-open/fail-closed execution** — Multi-resource deployment tools (Terraform, Pulumi, Ansible) must decide whether a partially failed apply should still hand off to post-provisioning steps (fail-open) or abort the whole run (fail-closed) — precisely the decision `ExecuteStage.handle()` makes here and its production counterpart makes via `CapabilityInvocationSpec.isFailOpen()`.
