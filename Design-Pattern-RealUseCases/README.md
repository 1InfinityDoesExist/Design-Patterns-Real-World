# Design-Pattern-RealUseCase

Design pattern examples **modelled on the real production service code**.

Same folder layout as `Design-Pattern-GO4` (Creational / Structural / Behavioral → one Maven module per pattern), but where GO4 uses generic textbook examples (shapes, furniture, traffic lights), these use the **same class/interface names and structure as the actual production implementation** — simplified and dependency-free so each one compiles and runs on its own.

Use this to line up three things side by side:
`GO4 generic example`  ↔  `RealUseCase example`  ↔  `real production code`.

- groupId `com.realusecase.patterns`, Spring Boot parent 2.7.7, Java 1.8 — builds exactly like GO4.
- Build: `JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 mvn clean package`
- Run any example: `java -cp <module>/target/classes com.realusecase.patterns.<XxxDesignPattern>`

## Mapping — example → real production source (module : class)

### Creational
| Pattern | Example class | Mirrors (module : class) |
|---|---|---|
| Singleton | `singleton/ObjectMapperSingleton` | datalake-java-common-lib : `ObjectMapperSingleton` (holder idiom) |
| Factory Method | `factory/CrudFactory` (DBType → ICrudService) | datalake-get-data-quarkus : `CrudFactory` |
| Builder | `builder/DataRetrievalRequest` (nested builder) | datalake-get-data-quarkus : `DataRetrivalRequest` (Lombok `@Builder`) |
| Prototype | `prototype/CloningService` + `EntitySchema.cloneSchema()` | datalake-java-common-lib : `CloningService` |
| Abstract Factory | `abstractfactory/DataOperationServiceFactory` (matched delete+update family per DBType) | datalake-data-operation : `DataOperationServiceFactory` + `DataOperationServices` |

### Structural
| Pattern | Example class | Mirrors (module : class) |
|---|---|---|
| Adapter | `adapter/DeclarativeDbSubstrateAdapter` + `adaptee/IDbSubstrateAdaptee`, `EngineStatement` | datalake-substrate-service : `DeclarativeDbSubstrateAdapter` (+ adaptee, EngineStatement) |
| Bridge | `bridge/QueryExecutor` + `IDBSpecificQueryService` | datalake-java-common-lib : `DBSpecificQueryServiceFactory` + `IDBSpecificQueryService` |
| Composite | `composite/UIComboCondition` / `AbstractUICondition` | datalake-common-model-lib : `UIComboCondition` |
| Decorator | `decorator/MultiLevelCache` (wraps L0+L1) | datalake-common-libs : `MultiLevelCache` |
| Facade | `facade/QueryFacade` | datalake-core-lib : `QueryFacade` |
| Flyweight | `flyweight/ObjectMapperFlyweightFactory` (shared pool) | shared `ObjectMapper` / per-type singletons |
| Proxy | `proxy/CachingConstructServiceProxy` | Spring AOP caching proxy (`@Cacheable`); hand-written here |

### Behavioral
| Pattern | Example class | Mirrors (module : class) |
|---|---|---|
| Command | `command/DataOperationCommand` + `Delete/UpdateDataCommand` (reified, queueable requests) | datalake-data-operation : `DataOperationCommand` + `Delete/UpdateDataCommand` |
| State | `state/DLQStatus.canTransitionTo` + `DLQRecord.transitionTo` guard | datalake-dlq-handler : `DLQStatus` + `DLQManagementService` transition guard |
| Chain of Responsibility | `chain/ISubstrateStage` → PlanStage/ExecuteStage/ProvisionStage (with `plan_only` short-circuit) | datalake-substrate-service : `ISubstrateStage` chain (also `IDbResolver` chain) |
| Interpreter | `interpreter/IExpression` + Condition/And/Or | datalake-common-libs : filter grammar (Condition/Filter → SQL) |
| Iterator | `iterator/JSNodeIterator implements Iterator` | datalake-core-lib : `JSNodeIterator` |
| Mediator | `mediator/OperationDispatcher` (registry by `artifactType#operation`) | datalake-operation-consumer : `OperationDispatcher` |
| Memento | `memento/AuditSnapshot` + `Resource` + `ReplayService` | datalake-actionlog-replay : `AuditSnapshot` + `ReplayService` |
| Observer | `observable/DeletedInstancesEvent` + `IObserver`/`IObservable` + Cohorts/Context observers | datalake-data-operation : `observable` / `observer` packages |
| Strategy | `strategy/OperatorHandlers` (EnumMap<ComparisonOperator, BiFunction>) | datalake-get-data-quarkus : `MongoCrudServiceImpl` (`OPERATOR_HANDLERS`) |
| Template Method | `template/AbstractPayloadProcessor` (final `processPayload` + hook) | datalake-consumer-service : `AbstractPayloadProcessor` |
| Visitor | `visitor/AbstractFilterVisitor` + SqlWhereVisitor / MongoFilterVisitor | datalake-common-libs : `AbstractFilterVisitor` + Sql/Mongo builders |

## Notes
- All **23 GoF patterns** are covered. Abstract Factory, Command, and State mirror the implementations recently added to the production code (datalake-data-operation and datalake-dlq-handler).
- The real code wires collaborators through Spring (constructor injection, `List<T>`/`Map<String,T>` autowiring, `@Component`). These examples wire them **manually in `main`** so each runs standalone — the pattern structure is identical; only the wiring mechanism differs.
