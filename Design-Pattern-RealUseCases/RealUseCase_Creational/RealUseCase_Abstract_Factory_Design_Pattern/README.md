# Abstract Factory Design Pattern (Creational)

Provide an interface for creating families of related objects — delete and update database operations — without specifying their concrete classes, so that the client can swap entire database back-ends (MongoDB, Elasticsearch) by changing a single token.

---

## Intent

When a system must work against multiple "families" of related objects (here: a delete service and an update service for each database type), hardcoding the concrete classes inside the client couples it to every variant. The Abstract Factory pattern extracts object creation into a dedicated interface — the factory — so the client only ever sees abstract types. Swapping the factory swaps the entire family at once, guaranteeing that mismatched products (e.g., a Mongo delete paired with an Elastic update) are impossible by construction.

---

## How it mirrors production code

A typical microservice must write the same business event to both MongoDB (the system of record) and Elasticsearch (the search index). When that event is updated or deleted, both stores must be notified. The operation router receives only a `DBType` token, asks a single factory for the correct suite of services, and fires the operations without knowing anything about how Mongo or Elastic implement them. Adding a third store (e.g., Cassandra) requires zero changes to the router: register a new pair of services and supply `DBType.CASSANDRA`.

---

## How the pattern works

The pattern has four layers:

1. **Abstract Product interfaces** — `IPerformDeleteOperationsService` and `IPerformUpdateOperationsService` declare the operations every product must support, independent of any database.
2. **Abstract Factory interface** — `IDataOperationServices` groups one delete-factory method and one update-factory method. Any object implementing it is a self-contained "toolkit" for one database family.
3. **Concrete Products** — four classes (`MongoDeleteOperationService`, `MongoUpdateOperationService`, `ElasticDeleteOperationService`, `ElasticUpdateOperationService`) each implement exactly one abstract product interface for one database family.
4. **Concrete Factory builder** — `DataOperationServiceFactory` is a registration registry. It stores all concrete products keyed by `DBType` and, when asked for a database family via `forDb()`, returns an anonymous `IDataOperationServices` whose two methods read from the registry.

---

## UML class diagram (ASCII)

```
  <<interface>>
  IDataOperationServices
  ──────────────────────
  + delete() : IPerformDeleteOperationsService
  + update() : IPerformUpdateOperationsService
          △
          │ implements (anonymous inner class)
          │
DataOperationServiceFactory
──────────────────────────────────────────────────────────────────
- deleteServices : Map<DBType, IPerformDeleteOperationsService>
- updateServices : Map<DBType, IPerformUpdateOperationsService>
+ register(DBType, IPerformDeleteOperationsService,
           IPerformUpdateOperationsService) : void
+ forDb(DBType) : IDataOperationServices
──────────────────────────────────────────────────────────────────
        │ creates / looks up
        ▼
  <<interface>>                        <<interface>>
  IPerformDeleteOperationsService      IPerformUpdateOperationsService
  ───────────────────────────          ───────────────────────────────
  + performDeleteOperations(           + performUpdateOperations(
      DataOperationModel)                  DataOperationModel)
        △                                        △
        │ implements                             │ implements
   ┌────┴──────────────────┐       ┌─────────────┴────────────────┐
   │                       │       │                              │
MongoDeleteOperationService  ElasticDeleteOperationService
MongoUpdateOperationService  ElasticUpdateOperationService

  DataOperationModel              DBType (enum)
  ───────────────────             ──────────────
  - entityId : String             MONGO
  + getEntityId() : String        ELASTIC

  AbstractFactoryDesignPattern (Client / main)
  ────────────────────────────────────────────
  + main(String[]) : void
```

---

## The players

- **`DBType`** — Enum sentinel that names each supported database family; used as the map key so there is no magic string comparison anywhere.
- **`DataOperationModel`** — Immutable data-carrier that holds the entity identifier passed to every operation; decouples the "what to operate on" from "how to operate."
- **`IPerformDeleteOperationsService`** — Abstract Product A; any class that can delete a document from some store must implement this single-method interface.
- **`IPerformUpdateOperationsService`** — Abstract Product B; analogous contract for update operations.
- **`IDataOperationServices`** — Abstract Factory; groups a delete accessor and an update accessor so the client always obtains a matched pair.
- **`DataOperationServiceFactory`** — Registry / Concrete Factory builder; accepts registrations at startup and synthesises anonymous `IDataOperationServices` instances on demand.
- **`MongoDeleteOperationService`** — Concrete Product A1; the Mongo-family implementation of delete.
- **`MongoUpdateOperationService`** — Concrete Product B1; the Mongo-family implementation of update.
- **`ElasticDeleteOperationService`** — Concrete Product A2; the Elastic-family implementation of delete.
- **`ElasticUpdateOperationService`** — Concrete Product B2; the Elastic-family implementation of update.
- **`AbstractFactoryDesignPattern`** — Client entry point; drives the entire flow from `main()`.

---

## Code walkthrough — every line explained

### `DBType.java`

```java
package com.realusecase.patterns.abstractfactory;

public enum DBType {
    MONGO, ELASTIC;
}
```

- `package com.realusecase.patterns.abstractfactory;` — declares the Java package; places this type in the `abstractfactory` sub-package so it is co-located with the factory infrastructure rather than with concrete implementations.
- *(blank line)* — visual separator between the package declaration and the type body, per Java convention.
- `public enum DBType {` — declares a public enum named `DBType`; using an enum rather than a `String` or `int` constant makes the set of supported database families closed, compile-time safe, and directly usable as an `EnumMap` key without hashing overhead.
- `MONGO, ELASTIC;` — declares the two constants of the enum: `MONGO` for MongoDB and `ELASTIC` for Elasticsearch; the semicolon is required by the Java grammar when an enum body contains only constants.
- `}` — closes the `enum DBType` declaration.

---

### `DataOperationModel.java`

```java
package com.realusecase.patterns.abstractfactory;

public class DataOperationModel {

    private final String entityId;

    public DataOperationModel(String entityId) {
        this.entityId = entityId;
    }

    public String getEntityId() {
        return entityId;
    }
}
```

- `package com.realusecase.patterns.abstractfactory;` — declares the package; keeps the model alongside the factory contracts it is passed to.
- *(blank line)* — separator.
- `public class DataOperationModel {` — declares a public class; it is a plain data-carrier (not an interface) because it holds state (the entity identifier) rather than behaviour.
- *(blank line)* — separator before the field declaration.
- `private final String entityId;` — the sole field; `private` enforces encapsulation so callers must use the accessor; `final` makes the model immutable — once constructed, the entity identifier cannot change, which prevents accidental mutation as the same model object is passed through multiple services.
- *(blank line)* — separator before the constructor.
- `public DataOperationModel(String entityId) {` — public constructor; takes the entity identifier as its only argument because that is the only data the operations need to know about the entity.
- `this.entityId = entityId;` — assigns the constructor argument to the instance field; `this.` disambiguates the field name from the parameter name which share the same identifier.
- `}` — closes the constructor body.
- *(blank line)* — separator before the accessor.
- `public String getEntityId() {` — public read accessor; allows the concrete product classes to read the entity identifier without giving them write access.
- `return entityId;` — returns the stored field value.
- `}` — closes `getEntityId()`.
- `}` — closes the `DataOperationModel` class.

---

### `IPerformDeleteOperationsService.java`

```java
package com.realusecase.patterns.abstractfactory;

public interface IPerformDeleteOperationsService {

    void performDeleteOperations(DataOperationModel dataOperationModel);
}
```

- `package com.realusecase.patterns.abstractfactory;` — declares the package; placing the interface here (not in `concrete`) means the contract is visible to both the factory layer and the concrete implementations.
- *(blank line)* — separator.
- `public interface IPerformDeleteOperationsService {` — declares a public interface; an interface rather than an abstract class is used because delete implementations for different databases share no implementation code, only the method signature.
- *(blank line)* — separator before the method signature.
- `void performDeleteOperations(DataOperationModel dataOperationModel);` — the single abstract method (SAM); `void` because deleting is a side-effecting operation with no return value needed by the caller; `DataOperationModel` carries the entity identifier so every implementation knows what to delete without the caller passing database-specific parameters.
- `}` — closes the interface.

---

### `IPerformUpdateOperationsService.java`

```java
package com.realusecase.patterns.abstractfactory;

public interface IPerformUpdateOperationsService {

    void performUpdateOperations(DataOperationModel dataOperationModel);
}
```

- `package com.realusecase.patterns.abstractfactory;` — declares the package; same reasoning as the delete interface.
- *(blank line)* — separator.
- `public interface IPerformUpdateOperationsService {` — declares the second Abstract Product interface; keeping delete and update as separate interfaces rather than one combined interface follows the Interface Segregation Principle — a class that can only delete does not have to implement an update method.
- *(blank line)* — separator.
- `void performUpdateOperations(DataOperationModel dataOperationModel);` — the SAM for update; `DataOperationModel` carries the entity identifier so the implementation knows which document to update.
- `}` — closes the interface.

---

### `IDataOperationServices.java`

```java
package com.realusecase.patterns.abstractfactory;

public interface IDataOperationServices {

    IPerformDeleteOperationsService delete();

    IPerformUpdateOperationsService update();
}
```

- `package com.realusecase.patterns.abstractfactory;` — declares the package; this is the central Abstract Factory interface and belongs with the other factory-layer types.
- *(blank line)* — separator.
- `public interface IDataOperationServices {` — declares the Abstract Factory interface; any object that implements it can supply a matched delete service and a matched update service for one database family; the client codes against this interface alone.
- *(blank line)* — separator before the first method.
- `IPerformDeleteOperationsService delete();` — factory method that returns Abstract Product A; the return type is the interface, not any concrete class, which is what makes the factory "abstract" — callers never see the concrete product type.
- *(blank line)* — separator between method declarations.
- `IPerformUpdateOperationsService update();` — factory method that returns Abstract Product B; together with `delete()` this interface guarantees that a caller who obtains an `IDataOperationServices` for a given `DBType` will always get a consistently matched pair of operations for that database.
- `}` — closes the interface.

---

### `DataOperationServiceFactory.java`

```java
package com.realusecase.patterns.abstractfactory;

import java.util.EnumMap;
import java.util.Map;

public class DataOperationServiceFactory {

    private final Map<DBType, IPerformDeleteOperationsService> deleteServices =
            new EnumMap<>(DBType.class);
    private final Map<DBType, IPerformUpdateOperationsService> updateServices =
            new EnumMap<>(DBType.class);

    public void register(DBType dbType, IPerformDeleteOperationsService deleteService,
            IPerformUpdateOperationsService updateService) {
        deleteServices.put(dbType, deleteService);
        updateServices.put(dbType, updateService);
    }

    public IDataOperationServices forDb(final DBType dbType) {
        return new IDataOperationServices() {
            @Override
            public IPerformDeleteOperationsService delete() {
                return deleteServices.get(dbType);
            }

            @Override
            public IPerformUpdateOperationsService update() {
                return updateServices.get(dbType);
            }
        };
    }
}
```

- `package com.realusecase.patterns.abstractfactory;` — declares the package; the factory belongs with the abstract contracts it manages.
- *(blank line)* — separator.
- `import java.util.EnumMap;` — brings `EnumMap` into scope; chosen over `HashMap` because `EnumMap` is backed by a simple array indexed by enum ordinal, which is faster and uses less memory than a general-purpose hash table for small, fixed key sets.
- `import java.util.Map;` — brings the `Map` interface into scope so the field type can be declared against the interface, not the implementation.
- *(blank line)* — separator.
- `public class DataOperationServiceFactory {` — declares a public concrete class; it is a class rather than an interface because it holds mutable state (the two maps) and provides a registration method.
- *(blank line)* — separator before fields.
- `private final Map<DBType, IPerformDeleteOperationsService> deleteServices =` — declares the delete-service registry; `private` hides the map from callers; `final` ensures the reference to the map itself never changes (the map is still mutable, but it cannot be replaced by a new instance); the key is `DBType` and the value is the abstract product interface so the map stores any delete implementation.
- `new EnumMap<>(DBType.class);` — continuation of the field initialiser; `DBType.class` is the key type token required by `EnumMap` to size its internal array correctly; this line completes the initialisation of `deleteServices`.
- `private final Map<DBType, IPerformUpdateOperationsService> updateServices =` — declares the update-service registry; structurally identical reasoning as `deleteServices`, but typed to the update abstract product interface.
- `new EnumMap<>(DBType.class);` — initialises `updateServices` with an `EnumMap` keyed on `DBType`.
- *(blank line)* — separator before the first method.
- `public void register(DBType dbType, IPerformDeleteOperationsService deleteService,` — opens the `register` method signature; accepts both a delete and an update service in one call so the caller is forced to supply a complete, matched pair — it is impossible to register only one half.
- `IPerformUpdateOperationsService updateService) {` — continuation of the parameter list; the parameter types are the abstract interfaces, so any concrete implementation (Mongo, Elastic, or future additions) can be registered without changing this class.
- `deleteServices.put(dbType, deleteService);` — stores the delete service under the given `DBType` key; `put` replaces any previously registered service for the same key, allowing re-registration.
- `updateServices.put(dbType, updateService);` — stores the update service under the same key; keeping the two maps separate rather than using a single map of pairs makes each lookup O(1) without needing to unpack a wrapper object.
- `}` — closes the `register` method body.
- *(blank line)* — separator.
- `public IDataOperationServices forDb(final DBType dbType) {` — returns an `IDataOperationServices` instance for the requested database family; the return type is the abstract factory interface so the caller never sees the anonymous class; `final` on the parameter is required because the parameter is captured by the anonymous inner class defined in the method body — Java mandates that captured local variables be effectively final.
- `return new IDataOperationServices() {` — creates and returns an anonymous class that implements `IDataOperationServices`; using an anonymous class here avoids the need to define separate `MongoDataOperationServices` and `ElasticDataOperationServices` concrete factory classes — the factory is synthesised on demand by closing over the `dbType` key and the two registry maps.
- `@Override` — annotation that tells the compiler to verify the following method actually overrides a method from `IDataOperationServices`; raises a compile error if the signature is wrong, which protects against typos.
- `public IPerformDeleteOperationsService delete() {` — implements the `delete()` factory method of the abstract factory; declared `public` to satisfy the interface contract.
- `return deleteServices.get(dbType);` — looks up the pre-registered delete service for the captured `dbType`; the `dbType` variable is captured from the enclosing method's parameter, which is why it had to be `final` — this is the closure that ties each anonymous factory instance to its database family.
- `}` — closes the `delete()` method body inside the anonymous class.
- *(blank line)* — separator.
- `@Override` — same verification annotation for the `update()` method.
- `public IPerformUpdateOperationsService update() {` — implements the `update()` factory method of the abstract factory.
- `return updateServices.get(dbType);` — looks up the update service for the same captured `dbType`, guaranteeing that `delete()` and `update()` always return services from the same registered family.
- `}` — closes the `update()` method body inside the anonymous class.
- `};` — closes the anonymous class body and the `return` statement; the semicolon terminates the statement.
- `}` — closes the `forDb()` method body.
- `}` — closes the `DataOperationServiceFactory` class.

---

### `MongoDeleteOperationService.java`

```java
package com.realusecase.patterns.abstractfactory.concrete;

import com.realusecase.patterns.abstractfactory.DataOperationModel;
import com.realusecase.patterns.abstractfactory.IPerformDeleteOperationsService;

public class MongoDeleteOperationService implements IPerformDeleteOperationsService {

    @Override
    public void performDeleteOperations(DataOperationModel dataOperationModel) {
        System.out.println("mongo: deleting references of " + dataOperationModel.getEntityId());
    }
}
```

- `package com.realusecase.patterns.abstractfactory.concrete;` — declares the `concrete` sub-package; all four concrete product classes share this package, segregating implementations from abstract contracts; if new database families are added their classes also land here without touching the factory layer.
- *(blank line)* — separator.
- `import com.realusecase.patterns.abstractfactory.DataOperationModel;` — brings `DataOperationModel` into scope so the method parameter type can be referenced by its simple name.
- `import com.realusecase.patterns.abstractfactory.IPerformDeleteOperationsService;` — brings the abstract product interface into scope so this class can declare `implements` against it.
- *(blank line)* — separator.
- `public class MongoDeleteOperationService implements IPerformDeleteOperationsService {` — declares the Mongo-family Concrete Product A; `implements IPerformDeleteOperationsService` is the compile-time contract that guarantees this class provides `performDeleteOperations` — without this declaration the class could not be stored in `Map<DBType, IPerformDeleteOperationsService>`.
- *(blank line)* — separator.
- `@Override` — verifies that the following method matches the inherited signature from the interface; a compile error would occur if the method name or parameters did not match.
- `public void performDeleteOperations(DataOperationModel dataOperationModel) {` — implements the single abstract method; `public` satisfies the interface visibility rule (interface methods are implicitly public, so the override must also be public).
- `System.out.println("mongo: deleting references of " + dataOperationModel.getEntityId());` — the concrete Mongo-specific behaviour; uses `System.out.println` to simulate the database call; calls `getEntityId()` on the model to include the target entity in the log message; string concatenation with `+` assembles the message.
- `}` — closes the `performDeleteOperations` method body.
- `}` — closes the `MongoDeleteOperationService` class.

---

### `MongoUpdateOperationService.java`

```java
package com.realusecase.patterns.abstractfactory.concrete;

import com.realusecase.patterns.abstractfactory.DataOperationModel;
import com.realusecase.patterns.abstractfactory.IPerformUpdateOperationsService;

public class MongoUpdateOperationService implements IPerformUpdateOperationsService {

    @Override
    public void performUpdateOperations(DataOperationModel dataOperationModel) {
        System.out.println("mongo: updating references of " + dataOperationModel.getEntityId());
    }
}
```

- `package com.realusecase.patterns.abstractfactory.concrete;` — declares the concrete sub-package, same as the other concrete classes.
- *(blank line)* — separator.
- `import com.realusecase.patterns.abstractfactory.DataOperationModel;` — brings `DataOperationModel` into scope for use as the parameter type.
- `import com.realusecase.patterns.abstractfactory.IPerformUpdateOperationsService;` — brings the Abstract Product B interface into scope so this class can declare `implements` against it.
- *(blank line)* — separator.
- `public class MongoUpdateOperationService implements IPerformUpdateOperationsService {` — declares the Mongo-family Concrete Product B; its `implements` clause makes it storable in `Map<DBType, IPerformUpdateOperationsService>`.
- *(blank line)* — separator.
- `@Override` — compile-time guard that the method signature matches the interface's abstract method.
- `public void performUpdateOperations(DataOperationModel dataOperationModel) {` — implements the single abstract method from `IPerformUpdateOperationsService`.
- `System.out.println("mongo: updating references of " + dataOperationModel.getEntityId());` — simulates a Mongo update by printing to stdout; the message prefix `"mongo: "` makes it immediately clear which database family is executing, which is useful when tracing the pattern's behaviour.
- `}` — closes `performUpdateOperations`.
- `}` — closes the class.

---

### `ElasticDeleteOperationService.java`

```java
package com.realusecase.patterns.abstractfactory.concrete;

import com.realusecase.patterns.abstractfactory.DataOperationModel;
import com.realusecase.patterns.abstractfactory.IPerformDeleteOperationsService;

public class ElasticDeleteOperationService implements IPerformDeleteOperationsService {

    @Override
    public void performDeleteOperations(DataOperationModel dataOperationModel) {
        System.out.println("elastic: deleting references of " + dataOperationModel.getEntityId());
    }
}
```

- `package com.realusecase.patterns.abstractfactory.concrete;` — places the class in the concrete sub-package alongside the other implementations.
- *(blank line)* — separator.
- `import com.realusecase.patterns.abstractfactory.DataOperationModel;` — brings the data-carrier into scope.
- `import com.realusecase.patterns.abstractfactory.IPerformDeleteOperationsService;` — brings the Abstract Product A interface into scope.
- *(blank line)* — separator.
- `public class ElasticDeleteOperationService implements IPerformDeleteOperationsService {` — declares the Elastic-family Concrete Product A; its structure is deliberately parallel to `MongoDeleteOperationService` — same interface, different implementation detail inside the method body.
- *(blank line)* — separator.
- `@Override` — compile-time verification of the method signature.
- `public void performDeleteOperations(DataOperationModel dataOperationModel) {` — implements the SAM from `IPerformDeleteOperationsService` for Elasticsearch.
- `System.out.println("elastic: deleting references of " + dataOperationModel.getEntityId());` — simulates an Elasticsearch delete-by-id request; the prefix `"elastic: "` distinguishes this output from the Mongo variant when both run in the same `main()`.
- `}` — closes the method body.
- `}` — closes the class.

---

### `ElasticUpdateOperationService.java`

```java
package com.realusecase.patterns.abstractfactory.concrete;

import com.realusecase.patterns.abstractfactory.DataOperationModel;
import com.realusecase.patterns.abstractfactory.IPerformUpdateOperationsService;

public class ElasticUpdateOperationService implements IPerformUpdateOperationsService {

    @Override
    public void performUpdateOperations(DataOperationModel dataOperationModel) {
        System.out.println("elastic: updating references of " + dataOperationModel.getEntityId());
    }
}
```

- `package com.realusecase.patterns.abstractfactory.concrete;` — concrete sub-package declaration.
- *(blank line)* — separator.
- `import com.realusecase.patterns.abstractfactory.DataOperationModel;` — brings the data-carrier into scope.
- `import com.realusecase.patterns.abstractfactory.IPerformUpdateOperationsService;` — brings Abstract Product B into scope.
- *(blank line)* — separator.
- `public class ElasticUpdateOperationService implements IPerformUpdateOperationsService {` — declares the Elastic-family Concrete Product B; completes the Elastic family by providing the update counterpart to `ElasticDeleteOperationService`.
- *(blank line)* — separator.
- `@Override` — verifies the method override.
- `public void performUpdateOperations(DataOperationModel dataOperationModel) {` — implements the SAM from `IPerformUpdateOperationsService` for Elasticsearch.
- `System.out.println("elastic: updating references of " + dataOperationModel.getEntityId());` — simulates an Elasticsearch update-by-id call; `dataOperationModel.getEntityId()` retrieves `"e1"` at runtime.
- `}` — closes the method body.
- `}` — closes the class.

---

### `AbstractFactoryDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.abstractfactory.DBType;
import com.realusecase.patterns.abstractfactory.DataOperationModel;
import com.realusecase.patterns.abstractfactory.DataOperationServiceFactory;
import com.realusecase.patterns.abstractfactory.IDataOperationServices;
import com.realusecase.patterns.abstractfactory.concrete.ElasticDeleteOperationService;
import com.realusecase.patterns.abstractfactory.concrete.ElasticUpdateOperationService;
import com.realusecase.patterns.abstractfactory.concrete.MongoDeleteOperationService;
import com.realusecase.patterns.abstractfactory.concrete.MongoUpdateOperationService;

public class AbstractFactoryDesignPattern {

    public static void main(String[] args) {
        DataOperationServiceFactory factory = new DataOperationServiceFactory();
        factory.register(DBType.MONGO, new MongoDeleteOperationService(),
                new MongoUpdateOperationService());
        factory.register(DBType.ELASTIC, new ElasticDeleteOperationService(),
                new ElasticUpdateOperationService());

        DataOperationModel model = new DataOperationModel("e1");

        IDataOperationServices mongo = factory.forDb(DBType.MONGO);
        mongo.delete().performDeleteOperations(model);
        mongo.update().performUpdateOperations(model);

        IDataOperationServices elastic = factory.forDb(DBType.ELASTIC);
        elastic.delete().performDeleteOperations(model);
        elastic.update().performUpdateOperations(model);
    }
}
```

- `package com.realusecase.patterns;` — places the entry-point class in the top-level `patterns` package, one level above the factory infrastructure; this reflects that the client class is a consumer of the pattern, not part of its implementation.
- *(blank line)* — separator.
- `import com.realusecase.patterns.abstractfactory.DBType;` — brings `DBType` into scope so its constants `MONGO` and `ELASTIC` can be used by simple name.
- `import com.realusecase.patterns.abstractfactory.DataOperationModel;` — brings the data-carrier into scope so the `model` variable can be declared.
- `import com.realusecase.patterns.abstractfactory.DataOperationServiceFactory;` — brings the registry/factory builder into scope so `factory` can be instantiated.
- `import com.realusecase.patterns.abstractfactory.IDataOperationServices;` — brings the Abstract Factory interface into scope; the variables `mongo` and `elastic` are declared against this interface, not against any concrete type — this is the key abstraction the pattern provides.
- `import com.realusecase.patterns.abstractfactory.concrete.ElasticDeleteOperationService;` — brings the Elastic delete concrete product into scope for the registration call; this is the only place in the client where a concrete product class appears directly — after registration all interactions go through interfaces.
- `import com.realusecase.patterns.abstractfactory.concrete.ElasticUpdateOperationService;` — brings the Elastic update concrete product into scope for registration.
- `import com.realusecase.patterns.abstractfactory.concrete.MongoDeleteOperationService;` — brings the Mongo delete concrete product into scope for registration.
- `import com.realusecase.patterns.abstractfactory.concrete.MongoUpdateOperationService;` — brings the Mongo update concrete product into scope for registration.
- *(blank line)* — separator.
- `public class AbstractFactoryDesignPattern {` — declares the public entry-point class; named after the pattern it demonstrates.
- *(blank line)* — separator.
- `public static void main(String[] args) {` — the standard Java entry point; `static` because the JVM calls it without instantiating the class; `String[] args` receives command-line arguments (none are used here).
- `DataOperationServiceFactory factory = new DataOperationServiceFactory();` — creates the registry; at this point both internal maps are empty `EnumMap` instances; declared as the concrete class (not an interface) because `DataOperationServiceFactory` is used for its `register()` method which is not part of any interface.
- `factory.register(DBType.MONGO, new MongoDeleteOperationService(),` — first registration call; passes `DBType.MONGO` as the key and a fresh `MongoDeleteOperationService` instance as the delete product; the line continues on the next line due to length.
- `new MongoUpdateOperationService());` — continuation: passes a fresh `MongoUpdateOperationService` as the update product; the closing `)` and `;` end the `register` call; after this line `deleteServices` and `updateServices` each have one entry keyed to `MONGO`.
- `factory.register(DBType.ELASTIC, new ElasticDeleteOperationService(),` — second registration; passes `DBType.ELASTIC` and a fresh `ElasticDeleteOperationService`.
- `new ElasticUpdateOperationService());` — continuation: passes a fresh `ElasticUpdateOperationService`; after this line both maps are fully populated with two entries each.
- *(blank line)* — separator between setup and usage.
- `DataOperationModel model = new DataOperationModel("e1");` — creates the shared data-carrier with entity ID `"e1"`; this single object is reused for all four operation calls to demonstrate that the same request can be processed by different database families without modification.
- *(blank line)* — separator.
- `IDataOperationServices mongo = factory.forDb(DBType.MONGO);` — asks the factory for the Mongo family; `factory.forDb` constructs and returns an anonymous `IDataOperationServices` instance that has captured `DBType.MONGO` in its closure; the variable type is the abstract factory interface `IDataOperationServices`, not a concrete class.
- `mongo.delete().performDeleteOperations(model);` — calls `mongo.delete()` which returns the `MongoDeleteOperationService` stored in the registry, then immediately calls `performDeleteOperations(model)` on it; this is a method chain; the call prints `"mongo: deleting references of e1"`.
- `mongo.update().performUpdateOperations(model);` — same chain for update; calls `mongo.update()` which returns `MongoUpdateOperationService`, then `performUpdateOperations(model)`; prints `"mongo: updating references of e1"`.
- *(blank line)* — separator.
- `IDataOperationServices elastic = factory.forDb(DBType.ELASTIC);` — asks the factory for the Elastic family; returns a different anonymous `IDataOperationServices` whose closure captures `DBType.ELASTIC`; assigned to a variable of type `IDataOperationServices` — the same abstract type as `mongo`, making the usage code structurally identical for both families.
- `elastic.delete().performDeleteOperations(model);` — dispatches to `ElasticDeleteOperationService.performDeleteOperations`; prints `"elastic: deleting references of e1"`.
- `elastic.update().performUpdateOperations(model);` — dispatches to `ElasticUpdateOperationService.performUpdateOperations`; prints `"elastic: updating references of e1"`.
- `}` — closes the `main` method body.
- `}` — closes the `AbstractFactoryDesignPattern` class.

---

## Why these design decisions

**Why Abstract Factory here?**
The system has two orthogonal axes of variation: the database family (Mongo vs Elastic) and the operation type (delete vs update). Without Abstract Factory the client would contain a switch or if/else tree to select both dimensions; adding a third database would require editing the client. With Abstract Factory the client is frozen — it calls `factory.forDb(type)` and then `.delete()` or `.update()` regardless of how many database families exist.

**Why `EnumMap` instead of `HashMap`?**
`EnumMap` uses an array indexed by enum ordinal internally. Because `DBType` has two constants, the map is backed by a two-element array. Lookup is an array read — O(1) with no hash computation, no collision handling, and minimal memory overhead. `HashMap` would work but wastes memory on load-factor management for a two-entry map.

**Why separate maps for delete and update rather than a map of pairs?**
Keeping two independent maps means a lookup for delete never touches the update map's memory and vice versa. It also means each map is typed precisely: `Map<DBType, IPerformDeleteOperationsService>` does not require any unchecked cast or unwrapping, whereas a `Map<DBType, Pair<...>>` would require accessing `.first` or `.second` and would be less self-documenting.

**Why an anonymous class in `forDb()` rather than named concrete factory classes?**
Named classes (`MongoDataOperationServices`, `ElasticDataOperationServices`) would each repeat the pattern of capturing a `DBType` and delegating to the same two maps. The anonymous class is synthesised once from a single template, closes over the `dbType` parameter, and is returned. Adding a third family requires one `register()` call only; no new class file is needed.

**Why `final` on the `dbType` parameter in `forDb()`?**
The anonymous class captures `dbType` as a closure variable. Java requires captured local variables to be effectively final (unchanged after capture) to prevent the captured value from diverging from the local variable. The explicit `final` keyword makes this requirement visible and enforced by the compiler rather than relying on the programmer to avoid reassignment.

**Trade-offs:**

| Benefit | Cost |
|---|---|
| Adding a database family is one `register()` call | Concrete product classes must be known at registration time (startup); late binding requires re-registration |
| Client code is identical for all families | A missing registration (`forDb()` called before `register()`) returns `null` from the map — no graceful error |
| Factory is open for extension (register new families) without modifying existing code | The factory itself does not validate that delete and update services belong to the same family — a caller could accidentally cross-wire Mongo delete with Elastic update |
| Two fine-grained product interfaces (ISP) | More files/interfaces than a single god-interface approach |

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. `new DataOperationServiceFactory()` is called. The constructor initialises `deleteServices` and `updateServices` as empty `EnumMap<DBType, ...>` instances.

2. `factory.register(DBType.MONGO, new MongoDeleteOperationService(), new MongoUpdateOperationService())` is called. `deleteServices` is now `{MONGO -> MongoDeleteOperationService@X}`. `updateServices` is now `{MONGO -> MongoUpdateOperationService@Y}`.

3. `factory.register(DBType.ELASTIC, new ElasticDeleteOperationService(), new ElasticUpdateOperationService())` is called. `deleteServices` is now `{MONGO -> ..., ELASTIC -> ElasticDeleteOperationService@Z}`. `updateServices` is now `{MONGO -> ..., ELASTIC -> ElasticUpdateOperationService@W}`.

4. `new DataOperationModel("e1")` is called. A model object is created; its `entityId` field is set to the string `"e1"`.

5. `factory.forDb(DBType.MONGO)` is called. An anonymous `IDataOperationServices` instance is created, capturing `dbType = DBType.MONGO`. The instance is assigned to `mongo`.

6. `mongo.delete()` is called on the anonymous instance. It executes `deleteServices.get(MONGO)` and returns `MongoDeleteOperationService@X`.

7. `.performDeleteOperations(model)` is called on `MongoDeleteOperationService@X`. It calls `model.getEntityId()` which returns `"e1"`. It prints:
   ```
   mongo: deleting references of e1
   ```

8. `mongo.update()` is called. It executes `updateServices.get(MONGO)` and returns `MongoUpdateOperationService@Y`.

9. `.performUpdateOperations(model)` is called on `MongoUpdateOperationService@Y`. It calls `model.getEntityId()` which returns `"e1"`. It prints:
   ```
   mongo: updating references of e1
   ```

10. `factory.forDb(DBType.ELASTIC)` is called. A new anonymous `IDataOperationServices` instance is created, capturing `dbType = DBType.ELASTIC`. Assigned to `elastic`.

11. `elastic.delete()` is called. It executes `deleteServices.get(ELASTIC)` and returns `ElasticDeleteOperationService@Z`.

12. `.performDeleteOperations(model)` is called on `ElasticDeleteOperationService@Z`. Prints:
    ```
    elastic: deleting references of e1
    ```

13. `elastic.update()` is called. It executes `updateServices.get(ELASTIC)` and returns `ElasticUpdateOperationService@W`.

14. `.performUpdateOperations(model)` is called on `ElasticUpdateOperationService@W`. Prints:
    ```
    elastic: updating references of e1
    ```

15. `main()` returns. The JVM exits.

---

## Expected output

```
mongo: deleting references of e1
mongo: updating references of e1
elastic: deleting references of e1
elastic: updating references of e1
```

---

## How to run

```bash
cd /home/gaian/Videos/Design-Pattern-RealUseCase/RealUseCase_Creational/RealUseCase_Abstract_Factory_Design_Pattern

# Build (requires the parent POM to be installed first if running standalone)
mvn clean package -DskipTests

# Run
java -cp target/classes com.realusecase.patterns.AbstractFactoryDesignPattern
```

If the parent multi-module reactor has already been built, the `-pl` shortcut from the root also works:

```bash
cd /home/gaian/Videos/Design-Pattern-RealUseCase
mvn clean package -pl RealUseCase_Creational/RealUseCase_Abstract_Factory_Design_Pattern -am -DskipTests
java -cp RealUseCase_Creational/RealUseCase_Abstract_Factory_Design_Pattern/target/classes \
     com.realusecase.patterns.AbstractFactoryDesignPattern
```

---

## Other real-world problems this pattern can solve

- **Payment gateways** — A checkout service needs to create an authorise, capture, and refund handler that all belong to the same provider (Stripe, PayPal, Braintree). Abstract Factory ensures a Stripe authorise is never paired with a PayPal refund.

- **Notification channels** — A platform must send an email-body formatter, an email-subject formatter, and an email-sender that all target the same carrier (SendGrid, SES, Mailgun). The factory guarantees channel consistency.

- **Cloud provider SDK wrappers** — An infrastructure library abstracts object-storage, secret-manager, and queue clients; the factory ensures all three are wired to the same provider (AWS, GCP, Azure) without any if/else in the application layer.

- **UI theme families** — A desktop toolkit must create a button, a text-field, and a scroll-bar that all render in the same visual theme (Light, Dark, High-Contrast). The factory prevents mixing widgets from different themes.

- **Test doubles** — A test harness must supply a mock HTTP client, a mock clock, and a mock ID generator that all share the same "simulated world" state. The Abstract Factory binds them together so test code can swap the entire simulated environment in one call.

- **Multi-tenant data pipelines** — A pipeline engine must route ingestion, transformation, and egress to the same tenant-specific implementations (TenantA uses Kafka + Avro + S3; TenantB uses Kinesis + Protobuf + GCS). Registering per-tenant factories at startup keeps the pipeline core free of tenant logic.
