# Builder Design Pattern (Creational)

Construct a complex object step-by-step through a fluent interface, keeping the finished object immutable and the construction logic separate from the object itself.

---

## Intent

Many objects require several configuration fields, some mandatory and some optional, making constructors unwieldy as the number of parameters grows. The Builder pattern replaces a single large constructor with a separate builder object that accumulates each field through named setter-like methods and then produces the fully validated, immutable product in one terminal `build()` call. This eliminates "telescoping constructor" anti-patterns, prevents partially-initialised objects from escaping, and makes call sites self-documenting because every field is set by name.

---

## How it mirrors production code (RealUseCase)

This project models a **data-retrieval API request** — the kind of object a microservice constructs before calling a downstream data service to fetch paginated, schema-scoped records. In production the request object may carry a dozen optional knobs (sort order, filters, locale, timeout, masking flag, cursor token, etc.). Passing all of these as constructor arguments is unreadable and fragile; a caller can accidentally transpose two `int` arguments and the compiler will not catch it. The Builder lets callers name each field explicitly, set only what they need, and rely on sensible defaults for the rest, then hand an immutable `DataRetrievalRequest` to the HTTP client layer where nothing can mutate it mid-flight.

---

## How the pattern works

The roles involved are:

| Role | Responsibility |
|---|---|
| **Product** | The immutable object being constructed (`DataRetrievalRequest`). Its constructor is private so it can only be created via the Builder. |
| **Concrete Builder** | The static inner class `DataRetrievalRequestBuilder`. Holds mutable working copies of every field, exposes one fluent setter per field, and owns the `build()` method that validates and instantiates the Product. |
| **Director (implicit)** | In this implementation the caller (`BuilderDesignPattern.main()`) acts as director: it decides which fields to set and in what order before calling `build()`. |

The key invariant: the Product never exposes a public constructor and has no setters; the only path to a `DataRetrievalRequest` instance is through `DataRetrievalRequestBuilder.build()`.

---

## UML class diagram (ASCII)

```
  ┌─────────────────────────────────────────────────────────────┐
  │                   DataRetrievalRequest                      │
  │─────────────────────────────────────────────────────────────│
  │ - schemaId       : String   (final)                         │
  │ - pageNumber     : int      (final)                         │
  │ - pageSize       : int      (final)                         │
  │ - maskingEnabled : boolean  (final)                         │
  │─────────────────────────────────────────────────────────────│
  │ - DataRetrievalRequest(builder: DataRetrievalRequestBuilder)│
  │ + getSchemaId()       : String                              │
  │ + getPageNumber()     : int                                 │
  │ + getPageSize()       : int                                 │
  │ + isMaskingEnabled()  : boolean                             │
  │                                                             │
  │  ┌──────────────────────────────────────────────────────┐   │
  │  │           <<static inner>>                           │   │
  │  │        DataRetrievalRequestBuilder                   │   │
  │  │──────────────────────────────────────────────────────│   │
  │  │ - schemaId       : String                            │   │
  │  │ - pageNumber     : int      = 0                      │   │
  │  │ - pageSize       : int      = 10                     │   │
  │  │ - maskingEnabled : boolean  = false                  │   │
  │  │──────────────────────────────────────────────────────│   │
  │  │ + schemaId(String)         : DataRetrievalRequestBuilder│ │
  │  │ + pageNumber(int)          : DataRetrievalRequestBuilder│ │
  │  │ + pageSize(int)            : DataRetrievalRequestBuilder│ │
  │  │ + maskingEnabled(boolean)  : DataRetrievalRequestBuilder│ │
  │  │ + build()                  : DataRetrievalRequest    │   │
  │  └──────────────────────────────────────────────────────┘   │
  └─────────────────────────────────────────────────────────────┘
                          ▲ uses
  ┌────────────────────────────────────┐
  │       BuilderDesignPattern         │
  │────────────────────────────────────│
  │ + main(args: String[]) : void      │
  └────────────────────────────────────┘
```

---

## The players

- **`DataRetrievalRequest`** — the immutable Product. Every field is `final`. The only constructor is private, accepting the builder. Callers can only read fields through getters, never write them.
- **`DataRetrievalRequest.DataRetrievalRequestBuilder`** — the Concrete Builder (static inner class). Carries mutable fields with defaults, exposes a fluent setter per field (each returns `this` to enable chaining), and terminates the chain with `build()` which hands `this` to the Product's private constructor.
- **`BuilderDesignPattern`** — the driver / implicit Director. Contains `main()` and demonstrates constructing a `DataRetrievalRequest` by chaining the builder's methods.

---

## Code walkthrough — every line explained

### `DataRetrievalRequest.java`

```java
package com.realusecase.patterns.builder;

public class DataRetrievalRequest {

	private final String schemaId;
	private final int pageNumber;
	private final int pageSize;
	private final boolean maskingEnabled;

	private DataRetrievalRequest(DataRetrievalRequestBuilder builder) {
		this.schemaId = builder.schemaId;
		this.pageNumber = builder.pageNumber;
		this.pageSize = builder.pageSize;
		this.maskingEnabled = builder.maskingEnabled;
	}

	public String getSchemaId() {
		return schemaId;
	}

	public int getPageNumber() {
		return pageNumber;
	}

	public int getPageSize() {
		return pageSize;
	}

	public boolean isMaskingEnabled() {
		return maskingEnabled;
	}

	public static class DataRetrievalRequestBuilder {
		private String schemaId;
		private int pageNumber = 0;
		private int pageSize = 10;
		private boolean maskingEnabled = false;

		public DataRetrievalRequestBuilder schemaId(String schemaId) {
			this.schemaId = schemaId;
			return this;
		}

		public DataRetrievalRequestBuilder pageNumber(int pageNumber) {
			this.pageNumber = pageNumber;
			return this;
		}

		public DataRetrievalRequestBuilder pageSize(int pageSize) {
			this.pageSize = pageSize;
			return this;
		}

		public DataRetrievalRequestBuilder maskingEnabled(boolean maskingEnabled) {
			this.maskingEnabled = maskingEnabled;
			return this;
		}

		public DataRetrievalRequest build() {
			return new DataRetrievalRequest(this);
		}
	}
}
```

Line by line:

- `package com.realusecase.patterns.builder;` — declares that this compilation unit belongs to the `com.realusecase.patterns.builder` package, establishing the namespace so the class can be referenced as a fully-qualified name from other packages.

- *(blank line)* — whitespace for readability; has no semantic effect.

- `public class DataRetrievalRequest {` — declares a `public` top-level class named `DataRetrievalRequest`. Being `public` means other packages can reference it. This is the **Product** in the Builder pattern — the object that callers ultimately want to hold. The opening brace `{` begins the class body.

- *(blank line)* — whitespace.

- `private final String schemaId;` — declares an instance field `schemaId` of type `String`. `private` means only code inside this class (including its inner class) can access it. `final` means the field must be assigned exactly once (in the constructor) and can never be reassigned afterward, guaranteeing immutability. `schemaId` identifies which data schema this retrieval request targets.

- `private final int pageNumber;` — declares `pageNumber` as a `private final int`. `int` is a primitive; `final` prevents any code from changing the page cursor after construction. It records which page of results the caller wants.

- `private final int pageSize;` — declares `pageSize` as a `private final int`. It records how many records per page the caller expects. `final` again locks the value in at construction time.

- `private final boolean maskingEnabled;` — declares `maskingEnabled` as a `private final boolean`. It controls whether personally-identifiable fields in the returned data should be masked. `final` ensures a request's masking policy cannot change mid-flight.

- *(blank line)* — whitespace.

- `private DataRetrievalRequest(DataRetrievalRequestBuilder builder) {` — declares the sole constructor. It is `private` intentionally: no code outside this class (not even a subclass) can call `new DataRetrievalRequest(...)` directly. The only legal caller is `DataRetrievalRequestBuilder.build()` (which lives inside the same top-level class, making the private access legal). The parameter type `DataRetrievalRequestBuilder` means the builder hands itself (`this`) to the product so the product can read accumulated values. The opening brace `{` begins the constructor body.

- `this.schemaId = builder.schemaId;` — copies `schemaId` from the builder into this product's `final` field. Because `DataRetrievalRequestBuilder` is a static inner class of `DataRetrievalRequest`, it can access the builder's `private` (package/inner) fields directly. This is the one and only assignment allowed for a `final` field; it satisfies the compiler's definite-assignment requirement.

- `this.pageNumber = builder.pageNumber;` — copies `pageNumber` from the builder. Same access and finality reasoning as above.

- `this.pageSize = builder.pageSize;` — copies `pageSize` from the builder. Same reasoning.

- `this.maskingEnabled = builder.maskingEnabled;` — copies `maskingEnabled` from the builder. Same reasoning.

- `}` — closes the private constructor body.

- *(blank line)* — whitespace.

- `public String getSchemaId() {` — declares a `public` getter for `schemaId`. Getters are the only way external code can read the product's state, since all fields are `private`. The return type is `String` matching the field. The opening brace `{` begins the method body.

- `return schemaId;` — returns the value of the `private final` field. This is a read-only operation; there is no corresponding setter, enforcing immutability.

- `}` — closes `getSchemaId()`.

- *(blank line)* — whitespace.

- `public int getPageNumber() {` — declares a `public` getter for `pageNumber`. Returns an `int` primitive. Opening brace begins the method body.

- `return pageNumber;` — returns the stored page number value.

- `}` — closes `getPageNumber()`.

- *(blank line)* — whitespace.

- `public int getPageSize() {` — declares a `public` getter for `pageSize`. Returns an `int` primitive.

- `return pageSize;` — returns the stored page size value.

- `}` — closes `getPageSize()`.

- *(blank line)* — whitespace.

- `public boolean isMaskingEnabled() {` — declares a `public` getter for `maskingEnabled`. Java convention names `boolean` getters with the `is` prefix rather than `get`. Returns a `boolean` primitive.

- `return maskingEnabled;` — returns the stored masking flag value.

- `}` — closes `isMaskingEnabled()`.

- *(blank line)* — whitespace.

- `public static class DataRetrievalRequestBuilder {` — declares a `public static` nested class named `DataRetrievalRequestBuilder`. `static` means instances of this builder do not hold an implicit reference to an enclosing `DataRetrievalRequest` instance; the builder exists independently. Nesting it inside `DataRetrievalRequest` groups builder and product together, makes the access relationship obvious, and allows `build()` to call the outer class's private constructor. Being `public` lets external callers write `new DataRetrievalRequest.DataRetrievalRequestBuilder()`. The opening brace `{` begins the builder class body.

- `private String schemaId;` — declares a mutable (non-`final`) `private` field in the builder. It is not `final` because the builder must accept this value incrementally via a setter call rather than through a constructor. It starts as `null` (Java default for `String`) which will be overwritten when the caller chains `.schemaId(...)`.

- `private int pageNumber = 0;` — declares `pageNumber` with an explicit default of `0`, meaning "first page". If the caller never calls `.pageNumber(...)`, the product will receive page 0. Providing defaults directly in the builder field declaration is the idiomatic way to express optional parameters in the Builder pattern.

- `private int pageSize = 10;` — declares `pageSize` with a sensible default of `10` records per page. Callers who only care about a small result set can skip this setter entirely.

- `private boolean maskingEnabled = false;` — declares `maskingEnabled` with a default of `false`. Masking is opt-in; callers must explicitly enable it. Assigning `false` here makes the intent explicit rather than relying on Java's implicit zero-value.

- *(blank line)* — whitespace.

- `public DataRetrievalRequestBuilder schemaId(String schemaId) {` — declares a fluent setter for `schemaId`. The method name matches the field name (not `setSchemaId`), which is the Lombok/fluent-builder convention that reads naturally when chained. The return type is `DataRetrievalRequestBuilder` (the builder itself) rather than `void`, enabling method chaining. The parameter `String schemaId` shadows the field name; the next line uses `this.` to distinguish them. Opening brace begins the method body.

- `this.schemaId = schemaId;` — assigns the caller-supplied value to the builder's `schemaId` field. `this.` disambiguates the field from the same-named parameter.

- `return this;` — returns the current builder instance so the next method call can be chained immediately. This is the core mechanism of the fluent interface.

- `}` — closes the `schemaId` setter.

- *(blank line)* — whitespace.

- `public DataRetrievalRequestBuilder pageNumber(int pageNumber) {` — fluent setter for `pageNumber`. Parameter type is `int` (primitive, no null risk). Return type is the builder for chaining.

- `this.pageNumber = pageNumber;` — stores the supplied page number into the builder field.

- `return this;` — returns the builder for further chaining.

- `}` — closes the `pageNumber` setter.

- *(blank line)* — whitespace.

- `public DataRetrievalRequestBuilder pageSize(int pageSize) {` — fluent setter for `pageSize`. Same structure as `pageNumber`.

- `this.pageSize = pageSize;` — stores the supplied page size.

- `return this;` — returns the builder for chaining.

- `}` — closes the `pageSize` setter.

- *(blank line)* — whitespace.

- `public DataRetrievalRequestBuilder maskingEnabled(boolean maskingEnabled) {` — fluent setter for `maskingEnabled`. Parameter is a `boolean` primitive. Return type is the builder.

- `this.maskingEnabled = maskingEnabled;` — stores the supplied masking flag.

- `return this;` — returns the builder for chaining.

- `}` — closes `maskingEnabled` setter.

- *(blank line)* — whitespace.

- `public DataRetrievalRequest build() {` — the terminal method of the builder. Its return type is `DataRetrievalRequest` (the Product). It does not return `this`; after this call the chain ends. This is where validation logic (e.g., null-check on `schemaId`) would be added in a production system.

- `return new DataRetrievalRequest(this);` — calls the **private** constructor of `DataRetrievalRequest`, passing the fully-configured builder (`this`) as the argument. Because `DataRetrievalRequestBuilder` is a static inner class of `DataRetrievalRequest`, Java's access rules permit it to call the outer class's private constructor. This is the only place in the entire codebase where `new DataRetrievalRequest(...)` is ever called.

- `}` — closes `build()`.

- `}` — closes the `DataRetrievalRequestBuilder` static inner class body.

- `}` — closes the `DataRetrievalRequest` outer class body.

---

### `BuilderDesignPattern.java`

```java
package com.realusecase.patterns;

import com.realusecase.patterns.builder.DataRetrievalRequest;

public class BuilderDesignPattern {

	public static void main(String[] args) {
		DataRetrievalRequest request = new DataRetrievalRequest.DataRetrievalRequestBuilder()
				.schemaId("schema-1").pageNumber(2).pageSize(50).maskingEnabled(true).build();
		System.out.println("schemaId=" + request.getSchemaId() + " page=" + request.getPageNumber()
				+ " size=" + request.getPageSize() + " masking=" + request.isMaskingEnabled());
	}
}
```

Line by line:

- `package com.realusecase.patterns;` — declares this class belongs to the `com.realusecase.patterns` package. It is one level above the `builder` sub-package, representing the "driver" or demo layer.

- *(blank line)* — whitespace.

- `import com.realusecase.patterns.builder.DataRetrievalRequest;` — brings the `DataRetrievalRequest` class from its sub-package into scope. Without this import the compiler would not resolve the unqualified name `DataRetrievalRequest` used below.

- *(blank line)* — whitespace.

- `public class BuilderDesignPattern {` — declares the driver class. `public` makes it visible across packages. The opening brace `{` begins the class body.

- *(blank line)* — whitespace.

- `public static void main(String[] args) {` — the JVM entry point. `public` so the JVM can call it. `static` so it needs no object instance. `void` because it returns nothing. `String[] args` holds any command-line arguments (none are used here). The opening brace `{` begins the method body.

- `DataRetrievalRequest request = new DataRetrievalRequest.DataRetrievalRequestBuilder()` — declares a local variable `request` of type `DataRetrievalRequest` and begins constructing its value. `new DataRetrievalRequest.DataRetrievalRequestBuilder()` calls the no-argument default constructor of the static inner class, creating a fresh builder instance with all default values (`pageNumber=0`, `pageSize=10`, `maskingEnabled=false`, `schemaId=null`). The result is not assigned yet; the chain continues on the next line.

- `.schemaId("schema-1").pageNumber(2).pageSize(50).maskingEnabled(true).build();` — this is a single chained expression continuing from the previous line. Each segment:
  - `.schemaId("schema-1")` — calls the builder's `schemaId` setter, storing `"schema-1"` in `builder.schemaId`, then returns the same builder instance.
  - `.pageNumber(2)` — calls the builder's `pageNumber` setter, overriding the default `0` with `2`, then returns the same builder.
  - `.pageSize(50)` — calls the builder's `pageSize` setter, overriding the default `10` with `50`, then returns the same builder.
  - `.maskingEnabled(true)` — calls the builder's `maskingEnabled` setter, overriding the default `false` with `true`, then returns the same builder.
  - `.build()` — calls `build()` on the fully-configured builder, which invokes `new DataRetrievalRequest(this)` to construct and return the immutable product. The assignment at the start of the statement captures this product into `request`. The semicolon `;` terminates the statement.

- `System.out.println("schemaId=" + request.getSchemaId() + " page=" + request.getPageNumber()` — begins a call to `System.out.println` which prints a string to standard output followed by a newline. The argument is a string concatenation starting with the literal `"schemaId="` joined with the return value of `request.getSchemaId()` (which is `"schema-1"`), then the literal `" page="`, then the return value of `request.getPageNumber()` (which is `2`, auto-boxed to string `"2"` by the `+` operator). The statement continues on the next line.

- `+ " size=" + request.getPageSize() + " masking=" + request.isMaskingEnabled());` — continues the string concatenation: literal `" size="` joined with the return of `request.getPageSize()` (which is `50`), then literal `" masking="`, then the return of `request.isMaskingEnabled()` (which is `true`, rendered as the string `"true"`). The closing `)` ends the argument list of `println`; the `;` terminates the statement.

- `}` — closes the `main` method body.

- `}` — closes the `BuilderDesignPattern` class body.

---

## Why these design decisions

**Why the Builder pattern here?**
`DataRetrievalRequest` has four fields, two of which are optional with defaults. A four-argument constructor is already ambiguous — `new DataRetrievalRequest("schema-1", 2, 50, true)` does not tell the reader what `2`, `50`, and `true` mean. With eight fields the problem compounds. The Builder names each assignment at the call site (`pageSize(50)`) so the code is self-documenting without an IDE tooltip.

**Why is the product immutable (`final` fields, private constructor, no setters)?**
A request object passed between layers of a microservice must not change between the moment it is created and the moment it is executed. If any layer could write `request.setPageSize(1)` the system would be unpredictable. `final` fields enforced by a private constructor make it structurally impossible to mutate the request after `build()` returns — this is a compile-time guarantee, not a documentation convention.

**Why is `DataRetrievalRequestBuilder` a static inner class rather than a separate top-level class?**
Nesting it inside `DataRetrievalRequest` achieves two things simultaneously: (a) it keeps the builder co-located with the product it constructs, improving discoverability, and (b) it grants the builder access to `DataRetrievalRequest`'s private constructor, which would be inaccessible from a separate class. The `static` modifier means the builder holds no hidden reference to a product instance, keeping memory behaviour predictable.

**Why do builder setters return `this` instead of `void`?**
Returning `this` enables the fluent chaining style (`.schemaId(...).pageNumber(...).build()`). Each setter call consumes the builder and returns it, so the entire construction can be a single expression — no temporary variable is needed, and the compiler can see the full chain at a glance. It also prevents partial construction: a caller cannot forget to call `build()` without a compile-time error on the type mismatch (`DataRetrievalRequestBuilder` cannot be assigned to `DataRetrievalRequest`).

**Why are default values placed on the builder fields rather than in the `build()` method?**
Placing defaults in the field declarations (`private int pageSize = 10;`) makes them visible and self-documenting at their declaration site. A reader scanning the builder class immediately sees "page size defaults to 10" without having to read `build()` logic.

**Trade-offs:**

| Pro | Con |
|---|---|
| Call sites are readable and self-documenting | More boilerplate: every field needs a fluent setter |
| Immutable product is thread-safe | The builder itself is mutable and should not be shared across threads |
| Optional fields have explicit defaults | Two classes (`DataRetrievalRequest` + `DataRetrievalRequestBuilder`) instead of one |
| Adding a new optional field is non-breaking | A missed required field (e.g., `schemaId` left null) fails only at runtime unless `build()` validates |

---

## Execution flow (step-by-step trace of what happens when `main()` runs)

1. The JVM locates `BuilderDesignPattern.main(String[])` and begins execution.
2. `new DataRetrievalRequest.DataRetrievalRequestBuilder()` — the JVM allocates a new `DataRetrievalRequestBuilder` object on the heap. Its fields initialise to their declared defaults: `schemaId = null`, `pageNumber = 0`, `pageSize = 10`, `maskingEnabled = false`.
3. `.schemaId("schema-1")` — `builder.schemaId` is set to `"schema-1"`. The method returns the same builder reference.
4. `.pageNumber(2)` — `builder.pageNumber` is set to `2` (overrides default `0`). Returns the builder.
5. `.pageSize(50)` — `builder.pageSize` is set to `50` (overrides default `10`). Returns the builder.
6. `.maskingEnabled(true)` — `builder.maskingEnabled` is set to `true` (overrides default `false`). Returns the builder.
7. `.build()` — the builder calls `new DataRetrievalRequest(this)`. Inside the private constructor, the four `final` fields of the new product are assigned from the builder: `schemaId = "schema-1"`, `pageNumber = 2`, `pageSize = 50`, `maskingEnabled = true`. The constructor returns and `build()` returns the new immutable `DataRetrievalRequest` object.
8. The product is assigned to the local variable `request`.
9. `System.out.println(...)` — Java evaluates the concatenation expression:
   - `"schemaId=" + "schema-1"` → `"schemaId=schema-1"`
   - `+ " page=" + 2` → `"schemaId=schema-1 page=2"`
   - `+ " size=" + 50` → `"schemaId=schema-1 page=2 size=50"`
   - `+ " masking=" + true` → `"schemaId=schema-1 page=2 size=50 masking=true"`
10. `println` writes `schemaId=schema-1 page=2 size=50 masking=true` to standard output followed by a newline.
11. `main()` returns; the JVM exits.

---

## Expected output

```
schemaId=schema-1 page=2 size=50 masking=true
```

---

## How to run

```bash
# from the module root
cd /home/gaian/Videos/Design-Pattern-RealUseCase/RealUseCase_Creational/RealUseCase_Builder_Design_Pattern

# build (online — resolves parent pom from repository)
mvn clean package

# run
java -cp target/classes com.realusecase.patterns.BuilderDesignPattern
```

If you are working in the offline Maven environment documented in the project memory (vendor tarball + settings.xml), use:

```bash
mvn -o -s /path/to/offline-settings.xml clean package
java -cp target/classes com.realusecase.patterns.BuilderDesignPattern
```

---

## Other real-world problems this pattern can solve

- **HTTP request objects** — constructing a `HttpRequest` with optional headers, query parameters, timeout, retry policy, authentication scheme, and body type; all optional except the URL.
- **SQL query builders** — assembling a SELECT statement with optional WHERE clauses, ORDER BY columns, LIMIT, OFFSET, and JOIN hints without a dozen method overloads.
- **Email/notification messages** — building a `NotificationMessage` with mandatory recipient but optional CC list, subject template, priority, attachments, and HTML body vs plain-text fallback.
- **Configuration objects for test fixtures** — constructing test data objects where most fields have sensible defaults so each test only specifies the fields relevant to the scenario being verified.
- **Kafka producer/consumer configs** — building a `ProducerConfig` with required broker addresses and optional batch size, linger, compression type, retry count, and idempotence flag.
- **Payment processing requests** — assembling a `PaymentRequest` with mandatory amount and currency but optional metadata, idempotency key, capture delay, and 3DS preference.
- **Report generation specs** — building a `ReportSpec` with required date range and output format but optional grouping dimensions, filters, locale, and watermark text.
