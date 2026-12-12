# Command Design Pattern (Behavioral)

Encapsulate a request as an object so that callers are decoupled from the logic that fulfils it, enabling queueing, logging, and deferred execution.

---

## Intent

The Command pattern converts a method invocation into a first-class object. This object carries everything needed to perform the action — the receiver, the method to call, and the arguments — so the caller never needs to know how the work is done. Because commands are objects they can be stored in a list, scheduled for later, composed into macros, or undone if the concrete command keeps enough state to reverse itself.

---

## How it mirrors production code

In a data platform a single business event — "a schema was deleted" — may trigger several cascading operations: update cross-schema references, purge cached lineage graphs, clean up audit logs. Rather than hard-coding that cascade in one God method, each operation becomes an independent Command object that knows which service to call and which data to pass. The orchestrating code simply appends commands to a queue and fires them in order, completely ignorant of what each command actually does. Swapping, reordering, or adding new operations requires no change to the orchestrator.

---

## How the pattern works

The pattern has four collaborating roles:

1. **Command interface** — declares a single `execute()` method. All concrete commands implement this contract.
2. **Concrete Command** — holds a reference to a Receiver service and to the data (model) needed. Its `execute()` delegates to the receiver.
3. **Receiver** — the object that contains the real business logic. Here the receivers are interface types (`IPerformUpdateOperationsService`, `IPerformDeleteOperationsService`) so the concrete command is not coupled to any implementation class.
4. **Invoker / Client** — builds the concrete commands, puts them in a queue, and calls `execute()` on each one without caring which concrete type it holds.

---

## UML class diagram (ASCII)

```
 <<interface>>                        <<interface>>
IDataOperationCommand          IPerformUpdateOperationsService
 +execute(): void              +performUpdateOperations(DataOperationModel): void
       ^                                       ^
       |                                       |
       +--------------------+                  | (held as field)
                            |                  |
               UpdateDataCommand ──────────────+
               - updateService: IPerformUpdateOperationsService
               - dataOperationModel: DataOperationModel
               +execute(): void

       +--------------------+
                            |
               DeleteDataCommand ──────────────+
               - deleteService: IPerformDeleteOperationsService   <<interface>>
               - dataOperationModel: DataOperationModel   IPerformDeleteOperationsService
               +execute(): void                +performDeleteOperations(DataOperationModel): void


DataOperationModel
- schemaId: String
+getSchemaId(): String


CommandDesignPattern (Client / Invoker)
- queue: List<IDataOperationCommand>
+main(String[]): void
```

---

## The players

- **`IDataOperationCommand`** — Command interface; every concrete action must implement `execute()`.
- **`DataOperationModel`** — Value object / DTO carrying the data (schemaId) the commands need; passed into commands at construction time.
- **`IPerformUpdateOperationsService`** — Receiver interface for the update operation; decouples `UpdateDataCommand` from any concrete update implementation.
- **`IPerformDeleteOperationsService`** — Receiver interface for the delete operation; decouples `DeleteDataCommand` from any concrete delete implementation.
- **`UpdateDataCommand`** — Concrete Command that delegates to `IPerformUpdateOperationsService` when executed.
- **`DeleteDataCommand`** — Concrete Command that delegates to `IPerformDeleteOperationsService` when executed.
- **`CommandDesignPattern`** — Client and Invoker; builds the command queue and fires each command.

---

## Code walkthrough — every line explained

### `IDataOperationCommand.java`

```java
package com.realusecase.patterns.command;

public interface IDataOperationCommand {

	void execute();
}
```

Line by line:

- `package com.realusecase.patterns.command;` — Declares that this type belongs to the `com.realusecase.patterns.command` package. All Command-pattern types live in this sub-package to keep them cohesive and separate from the entry-point class.
- _(blank line)_ — Whitespace for readability; has no semantic effect.
- `public interface IDataOperationCommand {` — Declares a public interface named `IDataOperationCommand`. Using an interface (rather than an abstract class) means any class can become a command without occupying its single inheritance slot, and Java lambdas can implement it because it is a functional interface.
- _(blank line)_ — Whitespace inside the interface body.
- `void execute();` — Declares the single abstract method of the Command contract. Every concrete command must implement this; the invoker calls only this method, so it never needs to know what is behind it. Returning `void` keeps the contract simple — commands are fire-and-forget here; a richer design might return a result or throw a checked exception.
- `}` — Closes the `IDataOperationCommand` interface body.

---

### `DataOperationModel.java`

```java
package com.realusecase.patterns.command;

public class DataOperationModel {

	private final String schemaId;

	public DataOperationModel(String schemaId) {
		this.schemaId = schemaId;
	}

	public String getSchemaId() {
		return schemaId;
	}
}
```

Line by line:

- `package com.realusecase.patterns.command;` — Places `DataOperationModel` in the same package as the commands and receiver interfaces so they all share package-private visibility if needed and travel together.
- _(blank line)_ — Readability whitespace.
- `public class DataOperationModel {` — Declares a public concrete class. This is the value object (sometimes called a Parameter Object or DTO) that carries the contextual data a command needs. It is passed into commands at construction time rather than at execution time so the invoker does not have to know what data the command needs.
- _(blank line)_ — Whitespace inside the class body.
- `private final String schemaId;` — Declares an immutable field holding the schema identifier string. `private` enforces encapsulation — callers must use the accessor. `final` makes the object effectively immutable after construction, which is important because the same model instance is shared between multiple commands; mutability would risk one command corrupting data seen by another.
- _(blank line)_ — Whitespace between the field and the constructor.
- `public DataOperationModel(String schemaId) {` — Opens the single constructor. It is public so the client (`CommandDesignPattern.main`) can instantiate it. Accepting `schemaId` as a constructor argument enforces that a model can never be created in an uninitialised state.
- `this.schemaId = schemaId;` — Assigns the constructor parameter to the instance field. `this.` disambiguates the field from the parameter of the same name.
- `}` — Closes the constructor body.
- _(blank line)_ — Whitespace between the constructor and the accessor method.
- `public String getSchemaId() {` — Opens the getter. `public` makes it accessible to the receiver implementations (which may live in different packages). Returning `String` rather than exposing the field directly preserves the option to change internal representation later.
- `return schemaId;` — Returns the value of the private field to the caller.
- `}` — Closes `getSchemaId`.
- `}` — Closes the `DataOperationModel` class body.

---

### `IPerformUpdateOperationsService.java`

```java
package com.realusecase.patterns.command;

public interface IPerformUpdateOperationsService {

	void performUpdateOperations(DataOperationModel dataOperationModel);
}
```

Line by line:

- `package com.realusecase.patterns.command;` — Declares the package. Placing the receiver interface in the same package as the command that uses it keeps coupling localised and makes imports clean.
- _(blank line)_ — Readability whitespace.
- `public interface IPerformUpdateOperationsService {` — Declares a public interface named `IPerformUpdateOperationsService`. The `I` prefix is a Hungarian-notation convention common in enterprise Java to signal that this is an interface. Using an interface here rather than a concrete class is the key design decision: `UpdateDataCommand` depends on an abstraction, not an implementation, satisfying the Dependency Inversion Principle. In production the interface is wired to a real service (Spring bean); in the demo it is wired to a lambda.
- _(blank line)_ — Whitespace inside the interface body.
- `void performUpdateOperations(DataOperationModel dataOperationModel);` — Declares the single abstract method that any update-capable receiver must implement. It accepts the `DataOperationModel` so the receiver has access to all context it needs. Returning `void` keeps the receiver contract simple and consistent with the command's `execute()`. Being a single-method interface makes it a functional interface, allowing lambda expressions to be passed wherever this type is expected.
- `}` — Closes the `IPerformUpdateOperationsService` interface body.

---

### `IPerformDeleteOperationsService.java`

```java
package com.realusecase.patterns.command;

public interface IPerformDeleteOperationsService {

	void performDeleteOperations(DataOperationModel dataOperationModel);
}
```

Line by line:

- `package com.realusecase.patterns.command;` — Declares the package; same reasoning as for the update interface — colocation with its consumer.
- _(blank line)_ — Readability whitespace.
- `public interface IPerformDeleteOperationsService {` — Declares a public interface named `IPerformDeleteOperationsService`. Mirroring the structure of `IPerformUpdateOperationsService` makes both receiver contracts predictable and symmetric.
- _(blank line)_ — Whitespace inside the interface body.
- `void performDeleteOperations(DataOperationModel dataOperationModel);` — Declares the single abstract method for the delete receiver. Accepting `DataOperationModel` as the parameter gives the implementation access to the schema identifier. The method is a functional interface because it has exactly one abstract method.
- `}` — Closes the `IPerformDeleteOperationsService` interface body.

---

### `UpdateDataCommand.java`

```java
package com.realusecase.patterns.command;

public class UpdateDataCommand implements IDataOperationCommand {

	private final IPerformUpdateOperationsService updateService;
	private final DataOperationModel dataOperationModel;

	public UpdateDataCommand(IPerformUpdateOperationsService updateService,
			DataOperationModel dataOperationModel) {
		this.updateService = updateService;
		this.dataOperationModel = dataOperationModel;
	}

	@Override
	public void execute() {
		updateService.performUpdateOperations(dataOperationModel);
	}
}
```

Line by line:

- `package com.realusecase.patterns.command;` — Declares the package; keeps `UpdateDataCommand` co-located with the interface it implements and the receiver interface it depends on.
- _(blank line)_ — Readability whitespace.
- `public class UpdateDataCommand implements IDataOperationCommand {` — Declares a public concrete class that fulfils the `IDataOperationCommand` contract. The `implements` clause commits this class to providing a concrete `execute()`. Naming it `UpdateDataCommand` makes its intent self-documenting.
- _(blank line)_ — Whitespace before the field declarations.
- `private final IPerformUpdateOperationsService updateService;` — Declares an immutable reference to the receiver. `private` hides it from external code. `final` ensures it cannot be reassigned after construction, making the command's behaviour deterministic for its lifetime. Typed as the interface (not a concrete class) so the command has no compile-time dependency on any real service implementation.
- `private final DataOperationModel dataOperationModel;` — Declares an immutable reference to the data the command will act on. Pre-binding the model at construction time (rather than passing it at execute time) allows the invoker to call `execute()` without knowing anything about what data is needed. This is the "closure over state" aspect of the Command pattern.
- _(blank line)_ — Whitespace between fields and constructor.
- `public UpdateDataCommand(IPerformUpdateOperationsService updateService,` — Opens the constructor. `public` allows the client to instantiate it. The first parameter accepts any implementation of `IPerformUpdateOperationsService` — including a lambda — supporting dependency injection.
- `		DataOperationModel dataOperationModel) {` — Continues the constructor parameter list (continuation indentation). Accepts the model so the command captures it before the invoker forgets about it.
- `this.updateService = updateService;` — Assigns the injected receiver to the field. `this.` disambiguates.
- `this.dataOperationModel = dataOperationModel;` — Assigns the injected model to the field. Together with the previous line this is Constructor Injection — all dependencies are supplied at build time.
- `}` — Closes the constructor body.
- _(blank line)_ — Whitespace before the execute method.
- `@Override` — Annotation telling the compiler that the following method must be present in a supertype. Here it confirms `execute()` satisfies `IDataOperationCommand`. Causes a compile error if the signature drifts, providing a safety net.
- `public void execute() {` — Opens the concrete implementation of the Command's only method. `public` because the invoker accesses it through the `IDataOperationCommand` interface reference. `void` matches the interface declaration.
- `updateService.performUpdateOperations(dataOperationModel);` — The heart of the Concrete Command. It delegates entirely to the receiver (`updateService`), passing the pre-bound model. The command itself has no business logic — it is a pure dispatcher. This is intentional: business logic lives in the receiver, not the command, keeping each class focused on a single responsibility.
- `}` — Closes the `execute` method body.
- `}` — Closes the `UpdateDataCommand` class body.

---

### `DeleteDataCommand.java`

```java
package com.realusecase.patterns.command;

public class DeleteDataCommand implements IDataOperationCommand {

	private final IPerformDeleteOperationsService deleteService;
	private final DataOperationModel dataOperationModel;

	public DeleteDataCommand(IPerformDeleteOperationsService deleteService,
			DataOperationModel dataOperationModel) {
		this.deleteService = deleteService;
		this.dataOperationModel = dataOperationModel;
	}

	@Override
	public void execute() {
		deleteService.performDeleteOperations(dataOperationModel);
	}
}
```

Line by line:

- `package com.realusecase.patterns.command;` — Declares the package; colocation with `IDataOperationCommand` and the delete receiver interface it uses.
- _(blank line)_ — Readability whitespace.
- `public class DeleteDataCommand implements IDataOperationCommand {` — Declares the concrete delete command. The class name immediately communicates its intent. By implementing `IDataOperationCommand` it is interchangeable with `UpdateDataCommand` from the invoker's perspective.
- _(blank line)_ — Whitespace before field declarations.
- `private final IPerformDeleteOperationsService deleteService;` — Declares an immutable receiver reference typed to the delete receiver interface. `private final` for the same reasons as in `UpdateDataCommand`: encapsulation and immutability. Using the interface rather than a concrete class means the command works with any delete implementation.
- `private final DataOperationModel dataOperationModel;` — Declares an immutable reference to the data model. Pre-binding at construction time is what makes the invoker's loop trivially simple.
- _(blank line)_ — Whitespace before the constructor.
- `public DeleteDataCommand(IPerformDeleteOperationsService deleteService,` — Opens the constructor. Accepts the delete receiver as the first argument; being typed to the interface allows a lambda or any real service to be injected.
- `		DataOperationModel dataOperationModel) {` — Continues the parameter list. The model parameter delivers the data the command will operate on.
- `this.deleteService = deleteService;` — Stores the receiver in the final field.
- `this.dataOperationModel = dataOperationModel;` — Stores the model in the final field. Both assignments complete Constructor Injection.
- `}` — Closes the constructor body.
- _(blank line)_ — Whitespace before the execute method.
- `@Override` — Compiler check that `execute()` is genuinely overriding the interface method.
- `public void execute() {` — Opens the concrete `execute` implementation for the delete command.
- `deleteService.performDeleteOperations(dataOperationModel);` — Delegates to the pre-bound receiver with the pre-bound model. Exactly parallel to `UpdateDataCommand.execute()` — the structural symmetry shows the pattern's uniformity.
- `}` — Closes the `execute` method body.
- `}` — Closes the `DeleteDataCommand` class body.

---

### `CommandDesignPattern.java`

```java
package com.realusecase.patterns;

import java.util.ArrayList;
import java.util.List;
import com.realusecase.patterns.command.DataOperationModel;
import com.realusecase.patterns.command.DeleteDataCommand;
import com.realusecase.patterns.command.IDataOperationCommand;
import com.realusecase.patterns.command.UpdateDataCommand;

public class CommandDesignPattern {

	public static void main(String[] args) {
		DataOperationModel model = new DataOperationModel("schema-1");

		List<IDataOperationCommand> queue = new ArrayList<>();
		queue.add(new UpdateDataCommand(
				m -> System.out.println("updating references for " + m.getSchemaId()), model));
		queue.add(new DeleteDataCommand(
				m -> System.out.println("deleting references for " + m.getSchemaId()), model));

		System.out.println("queued " + queue.size() + " commands");
		for (IDataOperationCommand command : queue) {
			command.execute();
		}
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — Places the entry-point class one level above the `command` sub-package. This separation reflects that `CommandDesignPattern` is the orchestrator/client, while the sub-package holds the pattern's internals.
- _(blank line)_ — Readability whitespace.
- `import java.util.ArrayList;` — Brings `ArrayList` into scope. It is the concrete `List` implementation used for the command queue. Without this import, `ArrayList` would need to be fully qualified.
- `import java.util.List;` — Brings the `List` interface into scope. The queue variable is typed to the interface (`List`) not the implementation (`ArrayList`), following the "program to an interface" principle.
- `import com.realusecase.patterns.command.DataOperationModel;` — Brings the model class into scope so the client can construct it.
- `import com.realusecase.patterns.command.DeleteDataCommand;` — Brings the concrete delete command into scope for construction.
- `import com.realusecase.patterns.command.IDataOperationCommand;` — Brings the Command interface into scope so the queue can be typed `List<IDataOperationCommand>`.
- `import com.realusecase.patterns.command.UpdateDataCommand;` — Brings the concrete update command into scope for construction.
- _(blank line)_ — Readability whitespace.
- `public class CommandDesignPattern {` — Declares the public entry-point class. Naming the class after the pattern makes the demo self-describing. This class plays both the Client role (constructs commands) and the Invoker role (fires the queue).
- _(blank line)_ — Whitespace inside the class body.
- `public static void main(String[] args) {` — Opens the program entry point. `public static` is required by the JVM launcher. `void` because the JVM does not use a return value from `main`. `String[] args` accepts command-line arguments, though none are used here.
- `DataOperationModel model = new DataOperationModel("schema-1");` — Constructs the shared data model with the schema identifier `"schema-1"`. Creating it once and passing it to both commands demonstrates that the Command pattern supports sharing context across multiple commands without duplicating data. In production this model would carry a real schema UUID or composite key.
- _(blank line)_ — Whitespace between the model creation and the queue setup.
- `List<IDataOperationCommand> queue = new ArrayList<>();` — Declares the command queue. Typed to the `IDataOperationCommand` interface so the queue is homogeneous from the invoker's perspective — it does not matter whether the next entry is an update or a delete command. `ArrayList` gives O(1) iteration and is appropriate here because we add all commands before iterating.
- `queue.add(new UpdateDataCommand(` — Opens the construction of the first concrete command and immediately adds it to the queue. The `add` call is the Client role: assembling the command with its receiver and data.
- `		m -> System.out.println("updating references for " + m.getSchemaId()), model));` — This is the lambda that implements `IPerformUpdateOperationsService`. Because `IPerformUpdateOperationsService` is a functional interface (single abstract method), a lambda is syntactically valid here. `m` is the parameter name for the `DataOperationModel` argument. `m.getSchemaId()` retrieves the schema id string from the model. `System.out.println(...)` prints the update message. In a real application this lambda would be replaced by a Spring bean implementing the interface. The closing `, model))` passes the pre-created model as the second constructor argument and closes both the `new UpdateDataCommand(...)` and the `queue.add(...)` call.
- `queue.add(new DeleteDataCommand(` — Opens the construction and queuing of the second concrete command. Structurally identical to the update command addition, demonstrating the uniformity the pattern provides.
- `		m -> System.out.println("deleting references for " + m.getSchemaId()), model));` — Lambda implementing `IPerformDeleteOperationsService`. `m.getSchemaId()` retrieves the same schema id from the same shared model. The printed string differs to distinguish this operation from the update. Closing `, model))` passes the model and closes both the constructor call and the `add` call.
- _(blank line)_ — Whitespace before the invoker logic.
- `System.out.println("queued " + queue.size() + " commands");` — Prints the count of commands in the queue before executing them. `queue.size()` returns `2` at this point. This line represents the Invoker's awareness of the queue size; in a real system this might be a log statement before dispatching a batch job.
- `for (IDataOperationCommand command : queue) {` — Opens an enhanced for loop that iterates over every command in the queue. The loop variable `command` is typed to the `IDataOperationCommand` interface — the loop body has zero knowledge of whether it is holding an `UpdateDataCommand` or a `DeleteDataCommand`. This is the Invoker role in its purest form.
- `command.execute();` — Calls the Command interface's only method on each command. Polymorphic dispatch sends this call to the correct concrete implementation. The invoker has no `if/else` or `instanceof` check; the pattern eliminates all of that conditional logic.
- `}` — Closes the enhanced for loop body.
- `}` — Closes the `main` method body.
- `}` — Closes the `CommandDesignPattern` class body.

---

## Why these design decisions

**Why Command pattern instead of direct method calls?**
If `CommandDesignPattern.main()` called the update logic and delete logic directly, the orchestrator would be coupled to both service implementations. Adding a third operation (e.g., invalidate cache) would require modifying the orchestrator. With the Command pattern, adding the operation means creating one new class that implements `IDataOperationCommand`, and appending one `queue.add(...)` line. The orchestrator loop is closed for modification.

**Why separate `IPerformUpdateOperationsService` and `IPerformDeleteOperationsService` instead of a single service interface?**
Each receiver interface models exactly one cohesive responsibility, following the Interface Segregation Principle. A class that only performs updates does not need to implement a delete method. The separation also allows different Spring beans, mock objects, or lambdas to be injected per operation independently.

**Why pass the model to the constructor rather than to `execute()`?**
Binding data at construction time decouples the invoker from the data. The invoker's loop calls `command.execute()` with zero arguments — it does not need to know what data each command needs. This matches the real-world scenario where a scheduler or event queue fires commands without knowing their payloads.

**Why use `final` fields in `UpdateDataCommand` and `DeleteDataCommand`?**
The same command object could in principle be queued and executed multiple times. Immutable fields guarantee that repeated execution always uses the same receiver and model, preventing subtle bugs caused by external mutation.

**Why use a lambda instead of a concrete class for the receivers in main?**
The demo's goal is to show the Command pattern, not to implement a real service. Lambdas are the shortest, most readable way to provide a functional-interface implementation inline, keeping the demo's noise low. In production the lambda is replaced by `@Service`-annotated classes injected by Spring.

**Trade-offs:**
- Adding every new operation type requires a new Concrete Command class — the pattern has a class-per-operation cost.
- With only a single `execute()` method and no `undo()`, the current design does not support rollback. Extending it requires adding `undo()` to `IDataOperationCommand` and implementing reverse logic in each concrete command.
- The shared mutable `DataOperationModel` reference is safe here because the model is immutable (`final String`). If the model were mutable, concurrent command execution would require defensive copies.

---

## Execution flow (step-by-step trace of what happens when main() runs)

1. **JVM calls `CommandDesignPattern.main(new String[0])`.**
2. **Line 13:** `new DataOperationModel("schema-1")` is constructed. The `schemaId` field is set to `"schema-1"`. The reference is stored in `model`.
3. **Line 15:** `new ArrayList<>()` is constructed. The list is empty. Reference stored in `queue`.
4. **Lines 16-17:** `new UpdateDataCommand(lambda_A, model)` is constructed. Inside the constructor, `this.updateService` is set to `lambda_A` (a `IPerformUpdateOperationsService` backed by the print statement) and `this.dataOperationModel` is set to `model`. The finished command object is appended to `queue`. Queue size is now 1.
5. **Lines 18-19:** `new DeleteDataCommand(lambda_B, model)` is constructed. Inside the constructor, `this.deleteService` is set to `lambda_B` (a `IPerformDeleteOperationsService` backed by the print statement) and `this.dataOperationModel` is set to `model`. The finished command object is appended to `queue`. Queue size is now 2.
6. **Line 21:** `queue.size()` returns `2`. `System.out.println` outputs: `queued 2 commands`.
7. **Line 22:** The enhanced for loop begins. Iterator starts at index 0.
8. **First iteration — `command` = `UpdateDataCommand` instance:**
   - Line 23: `command.execute()` dispatches to `UpdateDataCommand.execute()`.
   - Inside `execute()`: `updateService.performUpdateOperations(dataOperationModel)` is called.
   - `updateService` is `lambda_A`; it receives `model`, calls `model.getSchemaId()` which returns `"schema-1"`, and `System.out.println` outputs: `updating references for schema-1`.
9. **Second iteration — `command` = `DeleteDataCommand` instance:**
   - Line 23: `command.execute()` dispatches to `DeleteDataCommand.execute()`.
   - Inside `execute()`: `deleteService.performDeleteOperations(dataOperationModel)` is called.
   - `deleteService` is `lambda_B`; it receives `model`, calls `model.getSchemaId()` which returns `"schema-1"`, and `System.out.println` outputs: `deleting references for schema-1`.
10. **Loop ends.** `main` returns. JVM exits.

---

## Expected output

```
queued 2 commands
updating references for schema-1
deleting references for schema-1
```

---

## How to run

```bash
# From the project root directory
mvn -o clean package -pl RealUseCase_Command_Design_Pattern

# Run the main class
java -cp RealUseCase_Command_Design_Pattern/target/classes \
  com.realusecase.patterns.CommandDesignPattern
```

Or from inside the module directory:

```bash
mvn -o clean package
java -cp target/classes com.realusecase.patterns.CommandDesignPattern
```

---

## Other real-world problems this pattern can solve

- **Database transaction batching** — Wrap each SQL statement (INSERT, UPDATE, DELETE) as a command and execute the batch inside a transaction. If any command fails the batch can be aborted cleanly because the invoker controls execution.
- **Undo/redo stacks in editors** — Each keystroke or formatting action is a command. Two stacks (undo/redo) hold command objects; undo calls `undo()` on the top-of-stack command; redo re-executes it.
- **Job queue / background worker** — HTTP request handlers push commands onto a durable queue (Kafka, RabbitMQ). Worker threads pull commands and call `execute()`, achieving decoupled async processing.
- **Macro recording in GUIs** — Every user action is a command. Recording stores the sequence; replay re-executes the sequence against the same or a different target.
- **Order processing pipelines** — An e-commerce platform builds a pipeline of commands for each order: validate payment, reserve inventory, send confirmation email. Each step is a command; a pipeline executor fires them in sequence and can retry failed commands individually.
- **Event sourcing** — Every state change to an aggregate is represented as an immutable command (event). Replaying the command log from the beginning reconstructs the current state, providing a full audit trail and the ability to project state to any historical point.
- **Schema lifecycle management (direct analogy)** — In a metadata platform, when a schema version is deprecated: update downstream pipeline configs, archive lineage metadata, notify subscribers, remove cached schemas. Each of these is an independent command; a schema lifecycle service queues and fires them, keeping the lifecycle orchestrator ignorant of each operation's internals.
