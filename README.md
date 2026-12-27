# IrisScript Language (v1.6)

IrisScript is a statically typed, structured programming language designed for clarity, safety, and seamless execution on the Java Virtual Machine. IrisScript compiles into Java source code, which is then compiled and executed using an installed Java Development Kit (JDK).

This repository contains the language specification, compiler pipeline, diagnostic engine, code generator, CLI runtime, and VS Code language support for IrisScript.

---

## Table of Contents

- [Overview and Core Philosophy](#overview-and-core-philosophy)
- [System Requirements and Installation](#system-requirements-and-installation)
  - [Prerequisites](#prerequisites)
  - [Building from Source](#building-from-source)
  - [Platform Scripts](#platform-scripts)
  - [JDK Discovery and Configuration](#jdk-discovery-and-configuration)
- [Quick Start Guide](#quick-start-guide)
- [Language Specification](#language-specification)
  - [Lexical Structure and Comments](#lexical-structure-and-comments)
  - [Type System and Primitives](#type-system-and-primitives)
  - [Variables and Constants](#variables-and-constants)
  - [Operators and Expression Precedence](#operators-and-expression-precedence)
  - [Control Flow Statements](#control-flow-statements)
  - [Loops (while, for, foreach)](#loops-while-for-foreach)
  - [Arrays](#arrays)
  - [Console Output: The Terminal Statement](#console-output-the-terminal-statement)
  - [Functions and Signatures](#functions-and-signatures)
  - [Scope Rules: Unit-Local vs Global](#scope-rules-unit-local-vs-global)
  - [Modules & Importing](#modules--importing)
  - [Native Java Interoperability (nativereturn)](#native-java-interoperability-nativereturn)
  - [Program Entry Points and Execution Modes](#program-entry-points-and-execution-modes)
- [Diagnostic and Error Code Catalog](#diagnostic-and-error-code-catalog)
- [Compiler Architecture and Pipeline](#compiler-architecture-and-pipeline)
  - [1. Source Management](#1-source-management)
  - [2. Lexical Analysis (IrisLexer)](#2-lexical-analysis-irislexer)
  - [3. Syntactic Analysis (IrisParser)](#3-syntactic-analysis-irisparser)
  - [4. Semantic Analysis and Binding (IrisSemanticAnalyzer)](#4-semantic-analysis-and-binding-irissemanticanalyzer)
  - [5. Java Code Generation (JavaCodeGenerator)](#5-java-code-generation-javacodegenerator)
  - [6. Compilation and Runtime Launcher (CompilerServices)](#6-compilation-and-runtime-launcher-compilerservices)
  - [7. JDK Discovery (JdkLocator)](#7-jdk-discovery-jdklocator)
- [Advanced Syntax Error Recovery](#advanced-syntax-error-recovery)
- [CLI Reference](#cli-reference)
- [Comprehensive Code Examples](#comprehensive-code-examples)
- [Tooling and VS Code Extension](#tooling-and-vs-code-extension)
- [License](#license)

---

## Overview and Core Philosophy

IrisScript is built around four guiding principles:

1. **Explicitness by Design:** Every declaration makes its type, mutability (`variable` vs `constant`), and visibility scope (`unit-local`, `noexport`, or `global`) explicit. Clear boundaries between modules and types eliminate hidden state and implicit surprises.
2. **Compile-Time Safety:** Strong static typing, mandatory constant initialization, exhaustive return-path verification for non-void functions, and strict scope isolation (including safety locks on `native` code) catch structural and logical bugs before execution.
3. **Direct JVM Compilation:** Rather than relying on a custom interpreter or heavyweight runtime, IrisScript transpiles cleanly into readable Java source code and compiles directly via standard `javac` and `java` toolchains.
4. **Actionable Diagnostics:** Every compiler stage—from lexing and parsing through semantic analysis, standard library resolution, and code generation—reports structured, source-mapped diagnostics (`E0xxx`–`E4xxx`, `W2xxx`) with recovery so multiple issues can be surfaced in a single pass.

---

## System Requirements and Installation

### Prerequisites

- Java Development Kit (JDK): Version 23 or newer. IrisScript needs both java and javac to compile and execute generated Java programs.
- Apache Maven: Version 3.8 or newer when building from source.
- Operating System: Windows, Linux, or macOS.

A JDK does not need to be discoverable exclusively through the system PATH. IrisScript's JDK discovery mechanism checks configured environment variables, the currently running JVM's installation, and executable locations in PATH.

### Building from Source

Clone the repository and build it with Maven:

    git clone https://github.com/Edward-Assaf/IrisScript.git
    cd IrisScript
    mvn clean package

The build compiles the project, runs configured tests, and packages the compiler into a JAR under target/.

Adjust the working directory if your repository's Maven project is located in a subdirectory.

### Platform Scripts

IrisScript can be launched through platform-specific scripts:

- Windows: iris.bat
- Linux/macOS: iris

These scripts provide a convenient CLI entry point. Their actual behavior depends on the scripts included in the distribution.

On Linux or macOS, if the executable permission was not preserved:

    chmod +x ./iris

Example on Linux/macOS:

    ./iris run hello.iris

Example on Windows PowerShell:

    .\iris.bat run hello.iris

You can provide multiple files to the run/build commands. Each provided file will be parsed for any dependencies that it requires, and all the required dependencies will be added to the build.

### JDK Discovery and Configuration

IrisScript uses `JdkLocator` to locate a complete JDK instead of assuming that java and javac are always located under the current JVM's `java.home`.

The discovery process checks candidate locations in this order:

1. `IRISSCRIPT_JDK_HOME` — an IrisScript-specific override.
2. `JAVA_HOME` — the standard Java installation environment variable.
3. `java.home` — the installation associated with the currently running JVM, followed by its parent directory where applicable.
4. `PATH` — directories containing executable files.

A candidate JDK is accepted only when both the Java runtime and Java compiler executables are present in the same bin directory.

Typical JDK layout:

    jdk/
    ├── bin/
    │   ├── java
    │   └── javac
    └── ...

On Windows, the executables are typically named java.exe and javac.exe.

#### Configuring a JDK

Set either `IRISSCRIPT_JDK_HOME` or `JAVA_HOME` to the JDK root directory, not its bin directory.

Windows PowerShell:

    $env:JAVA_HOME = "C:\path\to\your\jdk"

Or:

    $env:IRISSCRIPT_JDK_HOME = "C:\path\to\your\jdk"

Linux:

    export JAVA_HOME="/path/to/your/jdk"

Or:

    export IRISSCRIPT_JDK_HOME="/path/to/your/jdk"

macOS:

    export JAVA_HOME="/path/to/your/jdk"

Or:

    export IRISSCRIPT_JDK_HOME="/path/to/your/jdk"

Replace the example paths with the actual JDK installation directory.

`IRISSCRIPT_JDK_HOME` takes precedence over `JAVA_HOME`. If a candidate is invalid or lacks either required executable, discovery continues to the next candidate.

IrisScript does not scan the entire filesystem. It checks known configuration locations and directories listed in `PATH`.

Important: JDK discovery inside IrisScript occurs only after the compiler JVM has started. If a launcher starts the compiler using `java -jar`, that initial Java invocation must itself be able to locate Java. Internal discovery cannot resolve a missing Java runtime before the compiler starts.

---

## Quick Start Guide

### 1. Script Mode (Hello World)

Create a file named `hello.iris`:

```IrisScript
terminal "Hello, World!\n";
```

Run directly:

Windows:

    .\iris.bat run hello.iris

Linux/macOS:

    ./iris run hello.iris

### 2. Structured Program Mode (Main Function)

Create `program.iris`:

```IrisScript
function main void() {
    variable message text = "Welcome to IrisScript 1.0!\n";
    terminal message;
}
```

Run:

Windows:

    .\iris.bat run program.iris

Linux/macOS:

    ./iris run program.iris

---

## Language Specification

### Lexical Structure and Comments

IrisScript source code is encoded in UTF-8.

#### Identifiers

Identifiers must start with an ASCII letter (a-z, A-Z) or an underscore (_), followed by any combination of letters, digits (0-9), and underscores.

#### Keywords

The following reserved words cannot be used as identifiers:

    as            boolean       break         constant      decimal
    else          elseif        false         for           foreach
    function      global        if            import        integer
    length        nativereturn  noexport      otherwise     return
    size          skip          switch        terminal      text
    true          type          typecast      variable      void
    when          while

#### Comments

Both single-line and multi-line comments are supported.

Single-line comment:

```IrisScript
// This is a single-line comment.
```

Multi-line comment:

```IrisScript
/*
   This is a multi-line
   block comment.
*/
```

#### Text Interpolation and Escapes

Text literals are enclosed in double quotes. Prefixing a text literal with `i` enables text interpolation:

```IrisScript
variable name text = "Iris";
variable count integer = 5;
terminal i"Hello, ${name}! Count is ${count * 2}.\n";
```

Inside `${...}`, any valid IrisScript expression can be evaluated and converted to text.

The following escape sequences are recognized:

- \n: Line feed (newline)
- \t: Horizontal tab
- \r: Carriage return
- \\": Double quote
- \\\\: Backslash
- \\$: Dollar sign (prevents interpolation when followed by `{`)

---

### Type System and Primitives

IrisScript provides five built-in types:

| IrisScript Type | JVM Representation | Description | Example Literals |
|:---|:---|:---|:---|
| integer | long (64-bit signed) | Signed two's complement integer | 0, 42, -1000 |
| decimal | double (64-bit IEEE 754) | Double-precision floating-point | 3.14, 0.0, -0.5 |
| text | java.lang.String | Immutable UTF-16 character sequence | "hello", "line\n" |
| boolean | boolean | Logical truth values | true, false |
| void | void | Absence of a return value | Allowed only on function return types |

#### Type Inspection: `type(expr)`

IrisScript provides a built-in `type(expr)` operator that returns the compile-time type of any expression as a `text` value:

```IrisScript
variable x integer = 42;
variable nums integer[] = { 1, 2, 3 };

terminal type(x);          // "integer"
terminal type(nums);       // "integer[]"
terminal type(1.5);        // "decimal"
terminal type(x > 0);      // "boolean"
terminal type("hello");    // "text"
terminal type(type(x));    // "text"
```

The returned text representation uses IrisScript's type nomenclature, with `[]` for each array dimension (e.g. `integer`, `decimal[]`, `integer[][]`). Because IrisScript is statically typed, `type(expr)` is evaluated at compile time.

#### Numeric Conversion Semantics

- Widening (Implicit): An integer value can be implicitly widened to decimal in assignments and arithmetic expressions.
- Narrowing (Warning): Assigning a decimal to an integer emits warning W2001, indicating potential loss of precision.

#### Type-Casting: `typecast(expr, type)`

IrisScript provides a built-in `typecast(expr, type)` operator that explicitly casts an expression to a target type. This operator supports conversions among `integer`, `decimal`, and `text` types; arrays and `boolean` values cannot be cast to other types.

Using `typecast` for numeric conversions follows the same semantics detailed in the previous section, except that narrowing conversions (`decimal` to `integer`) do not emit precision-loss warning `W2001`, because explicit casting is treated as an intentional conversion by the programmer.

Casting a numeric expression (`integer` or `decimal`) to `text` produces its string representation, equivalent to Java's `String.valueOf(expr)`.

```IrisScript
variable x decimal = 15.6;

variable y integer = typecast(x, integer);
terminal y; // 15, no warning for precision loss

variable z text = typecast(x, text);
terminal z; // "15.6"
```

The following rules govern valid type-casting:
1. An array or `boolean` expression cannot be cast to a different type; only identity casts (e.g., `boolean` to `boolean`, `integer[]` to `integer[]`) are permitted.
2. A `text` expression cannot currently be cast to numeric types, even if the underlying literal represents a numeric value.
3. Numeric conversions (`decimal` to `integer`, `integer` to `decimal`) are valid, and narrowing conversions via `typecast` suppress warning `W2001`.
4. Numeric expressions (`decimal`, `integer`) can be cast to `text`, producing a text representation of the numeric value.

#### Text Equality Semantics

The equality operators (==, !=) applied to text operands generate java.util.Objects.equals() in the target code, ensuring structural equality rather than object identity.

---

### Variables and Constants

Variables and constants are declared at the top level or within block statements.

#### Mutable Variables (`variable`)

```IrisScript
variable counter integer = 0;
counter = counter + 1;
```

#### Immutable Constants (`constant`)

Constants cannot be reassigned once initialized. An initializer is mandatory:

```IrisScript
constant MAX_RETRIES integer = 5;
```

Reassigning `MAX_RETRIES` produces error `E2012`.

#### Multi-Variable Declarations

Multiple variables or constants sharing the same type can be declared in a single statement using a comma-separated list of identifiers:

```IrisScript
variable x, y integer = 12, 15;
constant a, b, c text = "alpha", "beta", "gamma";
```

General syntax:

```IrisScript
[global | noexport] variable v1, v2, ..., vn <type> [= expr1, expr2, ..., exprn];
[global | noexport] constant c1, c2, ..., cn <type> = expr1, expr2, ..., exprn;
```

Rules:
1. All identifiers declared within the statement share the specified `<type>`.
2. When initializing with `=`, the number of initializer expressions must match the number of declared identifiers (otherwise error `E1025` is raised).
3. Mutable variables may be declared without initializers:

```IrisScript
variable i, j, k integer;
```

4. Constants must each have an initializer expression.

---

### Operators and Expression Precedence

Expressions are evaluated according to the following precedence hierarchy, from lowest to highest:

| Precedence | Category | Operators | Associativity | Supported Types |
|:---|:---|:---|:---|:---|
| 1 (Lowest) | Assignment | =, +=, -=, *=, /=, %=, &=, \|= | Right | Variable name = Compatible Expression |
| 2 | Logical OR | \|\| | Left | boolean |
| 3 | Logical AND | && | Left | boolean |
| 4 | Bitwise OR | \| | Left | integer |
| 5 | Bitwise AND | & | Left | integer |
| 6 | Equality | ==, != | Left | Compatible types; text uses Objects.equals |
| 7 | Relational | <, <=, >, >= | Left | integer, decimal |
| 8 | Additive | +, - | Left | integer, decimal; + also concatenates text |
| 9 | Multiplicative | *, /, % | Left | * and / on numbers; % strictly on integer |
| 10 | Unary | !, +, -, ++, -- | Right | ! on boolean; +, -, ++, -- on numbers |
| 11 (Highest) | Primary and Call | (), literals, identifiers, calls | N/A | Function calls and grouped expressions |

---

### Control Flow Statements

#### Conditionals (if, elseif, else)

Braces are mandatory for block bodies:

```IrisScript
if (score >= 90) {
    terminal "Grade: A\n";
} elseif (score >= 80) {
    terminal "Grade: B\n";
} else {
    terminal "Grade: C or below\n";
}
```

The condition expression must evaluate strictly to `boolean`.

#### Ternary Operator

The ternary operator provides a concise conditional expression. Formally:

```IrisScript
? (expr) -> br1 : br2
```

is semantically equivalent to evaluating the following function:

```IrisScript
function ternary <return-type> (expr, br1, br2) {
    if (expr) {
        return br1;
    }
    return br2;
}
```

Both `br1` and `br2` must be expressions with compatible types, and `expr` must evaluate to `boolean`; otherwise, a semantic error is raised. For example:

```IrisScript
variable x integer = 12;
variable y text = ? (x % 2 == 0) -> "even" : "odd";
terminal y; // prints 'even'
```

**Note:** Requiring parentheses around the ternary condition resolves syntactic ambiguity with the `->` operator used in imported-identifier expressions.

#### Switch Conditional

There are two kinds of switch conditionals: switch statements and switch expressions. A switch statement is a multi-way branching construct where a target expression is compared against literal values. Formally:

```IrisScript
switch (target) {
    when val1 {
        statements1
    }
    when val2 {
        statements2
    }
    otherwise {
        statements3
    }
}
```

is semantically equivalent to writing:

```IrisScript
if (target == val1) {
    statements1
} elseif (target == val2) {
    statements2
} else {
    statements3
}
```

The following rules apply to switch statements:
1. Duplicate `when` branches are disallowed; `val1` and `val2` cannot evaluate to the same value.
2. `when` branch expressions must be primitive literals (`integer`, `decimal`, `text`, or `boolean`).
3. The switch target must evaluate to a primitive type (`integer`, `decimal`, `text`, or `boolean`); arrays are not valid switch targets.
4. The `otherwise` branch is optional, analogous to an `else` branch.

A switch expression replaces statement blocks with value-producing expressions, acting as a multi-branch ternary operator. Formally:

```IrisScript
switch (target) {
    when val1 -> expr1;
    when val2 -> expr2;
    otherwise -> expr3;
}
```

is semantically equivalent to evaluating:

```IrisScript
function switch <return-type> (target, val1, val2, expr1, expr2, expr3) {
    if (target == val1) {
        return expr1;
    } elseif (target == val2) {
        return expr2;
    } else {
        return expr3;
    }
}
```

Switch expressions follow the same rules as switch statements, except that an `otherwise` branch is mandatory to guarantee that every branch yields a value (and all branch expressions must have compatible types). Example:

```IrisScript
variable x integer = 12;
terminal switch (x) {
    when 10 -> 20;
    otherwise -> 50;
}; // prints 50
```

---

### Loops (while, for, foreach)

IrisScript provides both `while` loops and C/Java-style `for` loops for structured repetition, as well as modern range-based `for` loops via the `foreach` loop construct. Braces are strictly mandatory for all loop bodies.

#### The `while` Loop

The `while` loop continues executing as long as its condition evaluates to `true`:

```IrisScript
variable i integer = 0;

while (i < 10) {
    i = i + 1;
    if (i == 5) {
        skip;
    }
    if (i == 8) {
        break;
    }
    terminal i;
    terminal "\n";
}
```

#### The `for` Loop

The `for` loop provides structured iteration over ranges and sequences with three distinct, optional clauses:

```IrisScript
for ( [initializations] ; [condition] ; [updates] ) {
    // loop body
}
```

##### 1. Initializations

The initialization clause executes once before the loop begins. It supports:

- **Variable or Constant Declarations:** Declaring one or more loop-scoped variables or constants sharing the same type. The variables declared are scoped exclusively to the loop header and body:

```IrisScript
for (variable i integer = 0; i < 10; i = i + 1) { ... }
for (variable i, j integer = 0, 10; i < j; i = i + 1, j = j - 1) { ... }
```

- **Comma-Separated Expressions:** Reusing existing variables or executing side effects:

```IrisScript
for (i = 0, j = 100; i < j; i = i + 1) { ... }
```

- **Empty:** Omitting initialization altogether:

```IrisScript
for (; i < 10; i = i + 1) { ... }
```

##### 2. Condition

Evaluated *before* every iteration:

- Must evaluate strictly to a `boolean` expression.
- When omitted (e.g. `for (;;) { ... }`), the condition implicitly defaults to `true`, creating an infinite loop until terminated by `break` or `return`.

##### 3. Updates

Executes at the end of each iteration, *and immediately whenever `skip` is encountered*:

- Accepts a comma-separated list of side-effect expressions (assignments, increments/decrements, calls):

```IrisScript
for (variable i integer = 0; i < 10; i = i + 1, counter = counter + 2) { ... }
```

- Can be omitted if step updates are handled within the loop body.

#### The `foreach` Loop

The `foreach` loop provides a concise way to iterate over the elements of an iterable expression without manually managing an index or loop counter.

##### Syntax

```IrisScript
foreach ([variable | constant] name : expression) {
    // Statements
}
```

##### Components

- `foreach`: Keyword that initiates the iteration.
- `variable | constant`: Determines whether the loop variable is mutable or immutable.
- `name`: Identifier of the loop variable. Its type is inferred automatically from the iterable’s element type.
- `expression`: An expression that evaluates to a supported iterable value.

##### Supported Iterable Types

Currently, foreach supports the following iterable types:

| Iterable | Iterated Elements |
|:---|:---|
| Text | Individual characters |
| Array | Individual array elements |

The expression must evaluate to one of these supported types. Other types are not currently iterable.

##### Type Inference

The loop variable does not require an explicit type declaration. Its type is automatically inferred from the element type of the iterable expression:

```IrisScript
variable numbers integer[] = {10, 20, 30};

foreach (variable number : numbers) {
    terminal number;
}
```

In this example, `number` is inferred to be of type `integer`, since `numbers` is an array of `integer` values. The same principle applies to other array element types and `text` expressions.

##### Variable Mutability

The `foreach` loop supports both mutable and immutable iteration variables.

- Mutable variable:

```IrisScript
variable numbers integer[] = {1, 2, 3};

foreach (variable number : numbers) {
    number = number * 2;
    terminal number;
}
```

- Immutable variable:

```IrisScript
variable numbers integer[] = {1, 2, 3};

foreach (constant number : numbers) {
    terminal number;
}
```

When declared using `constant`, the loop variable cannot be reassigned within the loop body.

##### Iterating Over Text

When the iterable expression evaluates to `text`, the loop iterates over its individual characters:

```IrisScript
variable message text = "IrisScript";

foreach (constant character : message) {
    terminal character;
}
```

Each iteration assigns the next character to `character`. Note that in IrisScript, individual characters extracted from a `text` value are also of type `text`.

##### Iteration Behavior

A foreach loop follows these general steps:

1. Evaluates the iterable expression.
2. Determines the type of its elements.
3. Iterates over the elements in their iteration order.
4. Assigns the current element to the loop variable.
5. Executes the loop body.
6. Repeats until all elements have been processed.

The loop terminates automatically after the last element has been visited. No manual index management or termination condition is required.

#### Loop Control Keywords

- **break**: Immediately terminates the innermost loop.
- **skip**: Bypasses the rest of the loop body and advances immediately to the loop update clause (in a `for` loop) or the condition check (in a `while` loop). Because `skip` triggers the `updates` clause in a `for` loop, loop index progression is naturally protected from accidental infinite loops.
- Using `break` or `skip` outside a loop produces semantic error `E2004` or `E2009`.

---

### Arrays

Arrays in IrisScript represent an ordered, fixed-size sequence of indexed elements across four primitive element types: `integer[]`, `decimal[]`, `text[]`, and `boolean[]`. An array's size must be fixed at declaration, either via explicit size declaration:

```IrisScript
variable numbers integer[10]; // an array of 10 integers
variable names text[5];
```

or via array literal initialization:

```IrisScript
variable numbers integer[] = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9}; // 10 elements
variable flags boolean[] = {true, false, true, false};
```

Like scalar variables, arrays can be declared with `variable` or `constant`. A `constant` array must be initialized with an array literal:

```IrisScript
constant names text[] = {"Alice", "Bob", "Charlie", "David", "Eve"};
constant numbers integer[]; // error
```

Constant arrays cannot be reassigned to a new array reference, though individual elements may still be modified. Furthermore, an initialized array cannot specify an explicit size:

```IrisScript
variable test integer[] = {1, 2, 3};
variable test2 integer[3] = {1, 2, 3}; // error
```

IrisScript supports multi-dimensional arrays in the same manner:

```IrisScript
variable test integer[][] = {{1, 2}, {3, 4}, {5, 6, 7}};
variable test2 integer[2][3];
variable test3 integer[2][]; // error: partial size declarations are disallowed
variable test4 integer[2][2] = {{1, 2}, {3, 4}, {5, 6}}; // error: size-declared arrays cannot be initialized
```

Array elements are accessed using standard bracket indexing:

```IrisScript
arr[i];    // 1D-array element access
arr[i][j]; // 2D-array element access
```

Formally, if `arr` is an $n$-dimensional array, `arr[i]` yields the $i$-th $(n-1)$-dimensional element. Indexing is also supported on `text` values to retrieve an individual character as a `text`:

```IrisScript
variable x text = "hello";
variable part text = x[4]; // "o"
```

The `length` operator retrieves the number of elements in an array or the number of characters in a `text` value:

```IrisScript
variable x integer[] = {1, 2, 3};
variable y text = "hello";
terminal length(x); // 3
terminal length(y); // 5
```

---

### Console Output: The Terminal Statement

IrisScript uses the dedicated keyword `terminal` for standard output:

```IrisScript
terminal <expression>;
```

- The expression must not be `void`.
- The transpiler maps `terminal <expression>;` to `System.out.print(<expression>);`.
- For array expressions, `terminal` formats and prints the array's contents rather than its JVM object reference.

---

### Functions and Signatures

Functions are defined with the `function` keyword, followed by the function name, return type, formal parameters, and a block body:

```IrisScript
function add integer(variable a integer, variable b integer) {
    return a + b;
}
```

#### Function Rules

1. The return type appears between the function name and the parameter list.
2. Every parameter must specify `variable` or `constant`, an identifier name, and an explicit type.
3. For any non-void function, every possible control-flow branch must conclude with a return statement carrying an expression.
4. Void functions may use bare return statements or omit them. Returning an expression from a void function triggers an error.

#### Default Parameters

A function parameter may specify a default value that is used when a call expression omits the corresponding argument:

```IrisScript
function check void(variable a integer, variable b integer = 1) {
    terminal b;
}
check(1, 5); // b = 5
check(3);    // b = 1
check();     // error
```

In this example, `b` has a default value of `1`. When `check(1, 5)` supplies both arguments, `b` receives `5`. When `check(3)` supplies only one argument, `a` receives `3` and `b` falls back to `1`. Calling `check()` fails because parameter `a` has no default value and was not provided an argument.

**Note:** Default parameters are permitted only at the end of a parameter list. Declaring a required parameter after a parameter with a default value raises error `E1029`.

A parameter's default expression is evaluated in the enclosing unit scope rather than the function's local scope. Consequently, a default expression cannot reference another parameter of the same function, though it may reference top-level or global symbols:

```IrisScript
function f void (variable x integer, variable y integer = x) { ... } // illegal

variable t integer = 12;
function h void (variable k integer, variable m integer = t) { ... } // legal
```

#### Function Overloading

IrisScript supports function overloading as of v1.4. Multiple functions may share the same name provided that at least one of the following holds:

1. The functions have different numbers of parameters.
2. At least one pair of corresponding parameters differs in type.

Call expressions select the best-matching overload among all visible candidates. If no overload matches the supplied argument list, error `E2019` is raised.

When multiple overloads are compatible, the compiler scores each candidate based on exact type matches, widening conversions, and narrowing conversions, selecting the highest-scoring overload:

```IrisScript
function f void (variable x integer) {
    terminal 1;
}

function f void (variable x integer, variable y integer) {
    terminal 2;
}

function f void (variable x integer, variable y decimal) {
    terminal 3;
}

f(1);      // 1
f(1, 1);   // 2
f(1, 1.0); // 3
f(1.0, 1); // 2
```

Exact matches take precedence over widening conversions, which in turn take precedence over narrowing conversions.

If multiple overloads tie for the highest score, error `E2046` is raised to report an ambiguous call.

**Special Case:** When a call `f(a, b, c)` matches both `f(x, y, z)` (3 parameters) and `f(x, y, z, w = 1)` (4 parameters with a default), the compiler selects the overload with the fewest parameters—in this case, `f(x, y, z)`.

---

### Scope Rules: Unit-Local vs Global

IrisScript supports modular compilation across multiple .iris files simultaneously.

#### Unit-Local Declarations (Default)

Any function or top-level variable declared without `global` is visible only within the file in which it is defined.

Example in `FileA.iris`:

```IrisScript
function helper integer() {
    return 42;
}
```

`FileB.iris` cannot access `helper()` directly unless it is declared `global` or `FileA.iris` is imported.

#### Global Declarations (global)

Prefixing a top-level declaration with `global` makes it accessible across all compilation units in the build:

```IrisScript
global variable appVersion text = "1.0.0";

global function computeBonus decimal(variable salary decimal) {
    return salary * 0.15;
}
```

Other source files in the same compilation can access these declarations without import statements.

#### Block Scoping and Variable Shadowing

IrisScript uses lexical block scoping. Variables declared inside a block (`{ ... }`) or loop header are visible only within that block and its nested child scopes.

- **Re-declaration (Disallowed in Same Scope):** Declaring two variables with the same identifier in the *exact same* scope produces diagnostic error `E2003`.
- **Variable Shadowing (Allowed in Inner Scopes):** Declaring a variable in an inner block or loop with the same name as a variable in an outer (enclosing) scope is permitted. Inside the inner block, the inner declaration *shadows* the outer variable, and references to that name resolve to the innermost declaration:

```IrisScript
variable count integer = 10;
if (count > 0) {
    variable count integer = 99; // Legal: shadows outer 'count'
    terminal count;              // Prints 99
}
terminal count;                  // Prints 10
```

- **Nested Loops and Shadowing:**
  A `for` loop's initialization clause creates its own scope. A loop variable can shadow an outer variable or parameter:

```IrisScript
variable i integer = 50;
for (variable i integer = 0; i < 5; i = i + 1) {
    terminal i; // Prints 0, 1, 2, 3, 4
}
terminal i;     // Prints 50
```

- **Target Java Transpilation Workaround:**
  While Java normally forbids an inner local variable from shadowing another local variable in the same method, the IrisScript compiler (`JavaCodeGenerator`) transparently tracks lexical scopes and mangles shadowed variable names in the emitted Java source code (e.g., `iris$count$1`). Top-level fields are always explicitly class-qualified. As a result, developers enjoy natural, intuitive block scoping and variable shadowing in IrisScript with zero Java compiler collisions or leaky side effects.

---

### Modules & Importing

A typical IrisScript project consists of multiple `.iris` files, called *modules*. Each file, or module, consists of independent declarations. Any declaration within a module is private to that module, unless:

1. The declaration is global, declared using the `global` keyword. A global declaration is directly accessible by any other module within the same project by reference, and is subject to *variable shadowing*.
2. The module is imported by another module using the `import` keyword. An imported module's declarations become visible within the module in which it was imported only, and the declarations are only accessible via an *imported-identifier expression*, avoiding naming conflicts and unwanted variable shadowing.

#### Import Declarations

The syntax for import declarations is as follows:

```IrisScript
import "modulename.iris" as module_name;
```

- `"modulename.iris"` is a text literal specifying the module file's name, including the `.iris` extension. This resolves relative to the working directory for project files, or bundled resources when prefixed with `std:`. Referencing a nonexistent module file or path raises error `E2048`.
- `module_name` is an identifier bound to the imported module. This identifier is registered as a symbol in the importing unit's scope and cannot be reused for functions or variables within the same file.

**Note:** Import declarations are resolved before top-level declarations. Consequently, even if an `import` appears later in a file, its module alias is registered before top-level functions and variables are analyzed.

#### Imported-Identifier Expressions

An *imported-identifier expression* accesses declarations exported by an **imported** module. Attempting to reference an unimported or nonexistent module alias raises error `E2050`. The syntax is:

```IrisScript
module_name->identifier
```

#### An Example

File: `library.iris`

```IrisScript
variable x integer = 12;

function f void () {
    terminal "hi\n";
}
```

File: `main.iris`

```IrisScript
import "library.iris" as lib;

function main void () {
    terminal i"${lib->x}\n";
    lib->f();
}
```

`main.iris` accesses declarations from `library.iris` using the `->` operator, keeping both unit scopes isolated from naming conflicts and unintended shadowing.

#### The `noexport` Keyword

A top-level declaration marked with `noexport` is excluded from external access when its module is imported. Attempting to reference a `noexport` variable via an imported-identifier expression raises error `E2052`.

```IrisScript
noexport variable x integer = 12;
noexport function f void () {}
```

Like `global`, `noexport` is valid only on top-level declarations and is disallowed inside local blocks (error `E1034`). A declaration may specify `global`, `noexport`, or neither (unit-local default); the two modifiers are mutually exclusive.

| Access Level | `noexport` Declarations | Default Declarations | `global` Declarations |
|:---|:---|:---|:---|
| **Within its Module** | Accessible | Accessible | Accessible |
| **Within an Importing Module** | **Inaccessible** | Accessible | Accessible |
| **Within an Independent Module** | **Inaccessible** | **Inaccessible** | Accessible |

**Note:** Marking a function with `noexport` hides only that specific overload. During overload resolution for an imported call, `noexport` overloads are excluded from evaluation; if another compatible exported overload exists, it is selected. If no exported overload matches—even when a `noexport` overload would have matched—the compiler reports that no matching overload exists (`E2019`) rather than exposing the hidden signature.

#### Standard Libraries

Standard libraries are built-in IrisScript modules bundled with the compiler that can be imported from any project.

To import a standard library, prefix the module path with `std:`:

```IrisScript
import "std:library_name.iris" as lib;
```

The `std:` prefix instructs the compiler to resolve the module from its bundled standard library resources (raising `E4001` if not found). Available standard libraries and their APIs are documented in [LIBRARIES.md](LIBRARIES.md).

---

### Native Java Interoperability (`nativereturn`)

IrisScript provides the `nativereturn` statement to embed raw Java code directly inside standard library implementations when low-level JVM APIs or Java standard library methods are needed.

#### Syntax

```IrisScript
nativereturn <text-literal | interpolated-text>;
```

When using an interpolated text literal (`i"..."`), IrisScript expressions inside `${...}` are transpiled to their corresponding Java expressions and substituted into the emitted Java code. For example, from `std:math.iris`:

```IrisScript
function power decimal (constant base decimal, constant exponent decimal) {
    nativereturn i"Math.pow(${base}, ${exponent})";
}
```

#### Restrictions and Semantics

1. **Standard-Library Safety Lock (`E2053`):**
   `nativereturn` is restricted exclusively to standard library modules (compilation units loaded with the `std:` prefix). Using `nativereturn` in regular user source files raises error `E2053` (`Safety lock: keyword 'nativereturn' is restricted in this scope`).
2. **Text-Only Operand (`E2054`, `E2055`):**
   The `nativereturn` statement accepts only a plain text literal (`"..."`) or an interpolated text expression (`i"..."`). Providing a non-text literal (such as an integer or boolean) raises `E2054`, and providing any other expression (such as a variable, call, or binary expression) raises `E2055`.
3. **Top-Level Statement Position:**
   Like other executable statements, `nativereturn` is parsed as a statement terminated by `;` and is intended for use inside function bodies. It is a special type of `return` statements that is used to return from functions using Java source code.
4. **Return-Path Analysis:**
   Because a `nativereturn` statement is a `return` statement, the semantic analyzer treats `nativereturn` as satisfying return-path reachability for non-void functions.
5. **Direct Java Emission:**
   During code generation, the compiler emits the resolved Java string verbatim into the generated Java method body without additional wrapping. Authors of standard libraries are therefore responsible for ensuring the emitted Java code is syntactically and type-wise valid.

---

### Program Entry Points and Execution Modes

IrisScript supports two execution paradigms.

#### 1. Explicit Main Mode

When at least one function named main exists across the compilation units:

- Exactly one main function must exist.
- It must have the signature `function main void()` or `global function main void()`.
- It must take zero parameters and return void.
- Top-level executable statements across modules are not executed automatically in this mode; execution transfers directly to `main()`.

#### 2. Top-Level Script Mode

When no main function is defined:

- Top-level executable statements in each .iris file are gathered into synthetic entry methods.
- All top-level initializers and statements execute sequentially in the order files are supplied to the compiler.

---

## Diagnostic and Error Code Catalog

The compiler features categorized error reporting.

### Lexical Diagnostics (E0xxx)

| Code | Severity | Description |
|:---|:---|:---|
| E0001 | Error | Unterminated block comment. |
| E0002 | Error | Invalid decimal literal. |
| E0003 | Error | Integer literal too large. |
| E0004 | Error | Unterminated text literal. |
| E0005 | Error | Invalid escape sequence inside text literal. |
| E0006 | Error | Unexpected character encountered. |

### Syntactic Diagnostics (E1xxx)

| Code | Severity | Description |
|:---|:---|:---|
| E1001 | Error | Expected type name. |
| E1002 | Error | Expected expression. |
| E1003 | Error | Expected closing parenthesis `)`. |
| E1004 | Error | Invalid assignment target; target must be an identifier or an index. |
| E1005 | Error | Expected semicolon `;`. |
| E1006 | Error | Expected closing brace `}`. |
| E1007 | Error | Expected opening brace `{`. |
| E1008 | Error | Expected opening parenthesis `(`. |
| E1009 | Error | Expected identifier name. |
| E1010 | Error | Constant declaration must have an initializer. |
| E1011 | Error | Expected `variable` or `constant` keyword. |
| E1012 | Error | Expected function or variable declaration after `global`. |
| E1013 | Error | `global` declaration attempted inside a local block. |
| E1014 | Error | Expected closing bracket `]` for array declaration. |
| E1015 | Error | Expected closing brace `}` after array literal. |
| E1016 | Error | Expected closing bracket `]` for index expression. |
| E1017 | Error | Expected arrow operator `->` after ternary condition. |
| E1018 | Error | Expected colon `:` between ternary branches. |
| E1019 | Error | Duplicate `otherwise` branches in `switch`. |
| E1020 | Error | Expected `when` or `otherwise` branch keyword. |
| E1021 | Error | Expected arrow operator `->` after `switch` branch. |
| E1022 | Error | Missing `otherwise` branch in `switch` expression. |
| E1023 | Error | Expected text or expression in interpolated text. |
| E1024 | Error | Unterminated interpolated text. |
| E1025 | Error | Number of initializers does not match number of variables. |
| E1026 | Error | Expected comma `,`. |
| E1027 | Error | Missing semicolon `;` or illegal statement in `for` initializations. |
| E1028 | Error | Expected colon `:` after variable declaration in `foreach`. |
| E1029 | Error | Parameter with no default value appeared after default parameter. |
| E1030 | Error | Expected module-file-name text literal after `import`. |
| E1031 | Error | Expected `as` clause for `import` declaration. |
| E1032 | Error | Expected function or variable declaration after `noexport`. |
| E1033 | Error | `import` declaration attempted inside a local block. |
| E1034 | Error | `noexport` declaration attempted inside a local block. |
| E1035 | Error | Unmatched closing brace `}` was found. |
| E1036 | Error | Functions cannot be declared inside a block statement. |
| E1037 | Error | An `else` or `elseif` found without a matching `if` branch. |
| E1038 | Error | `else if` is not recognized; `elseif` must be used. |
| E1039 | Error | Unexpected token in the middle of a statement, expression or declaration. |
| E1040 | Error | Too many syntax errors; the rest are discarded. |

### Semantic Diagnostics (E2xxx, W2xxx)

| Code | Severity | Description |
|:---|:---|:---|
| E2001 | Error | Unknown type name. |
| E2002 | Error | `void` type is not allowed in this position. |
| E2003 | Error | Duplicate declaration of a symbol in the same scope. |
| E2004 | Error | `break` statement outside a loop body. |
| E2005 | Error | Type mismatch between expected type and provided expression type. |
| E2006 | Error | `return` statement outside a function body. |
| E2007 | Error | Void function cannot return an expression value. |
| E2008 | Error | Non-void function must return an expression value. |
| E2009 | Error | `skip` statement outside a loop body. |
| E2010 | Error | Unresolved identifier name. |
| E2011 | Error | Cannot assign a value to a function symbol. |
| E2012 | Error | Cannot reassign a constant. |
| E2013 | Error | Operator requires numeric operands. |
| E2014 | Error | Operator requires integer operands. |
| E2015 | Error | Incompatible operand types for equality comparison. |
| E2016 | Error | Operator requires boolean operands. |
| E2017 | Error | Function call must target a named function. |
| E2018 | Error | Expression being invoked is not a function. |
| E2019 | Error | No existing overload of function matches arguments list. |
| E2020 | Error | Functions cannot be passed or assigned as first-class variable values. |
| E2021 | Error | Unsupported literal value type. |
| E2022 | Error | Unary plus or minus requires a numeric operand. |
| E2023 | Error | Unary logical NOT requires a boolean operand. |
| E2024 | Error | Not all execution paths return a value in a non-void function. |
| E2025 | Error | Statement requires a non-void expression. |
| E2026 | Error | Cannot infer the type of an empty array literal. |
| E2027 | Error | Array literal elements must have compatible types. |
| E2028 | Error | Array size must be an integer expression. |
| E2029 | Error | Increment and decrement operators require an identifier or an index operand. |
| E2030 | Error | Increment and decrement operators require a numeric operand. |
| E2031 | Error | Arrays with an explicit size cannot have an initializer. |
| E2032 | Error | Size-declaration for arrays is only permitted in declaration statements. |
| E2033 | Error | Array size must be non-negative. |
| E2034 | Error | Indices must be integer expressions. |
| E2035 | Error | Index target must be an array or a text. |
| E2036 | Error | Multidimensional array cannot have partial size-declaration. |
| E2037 | Error | `length` operator requires an array or text operand. |
| E2038 | Error | Ternary operator's branches must have compatible types. |
| E2039 | Error | Invalid expression type for switch target. |
| E2040 | Error | Only literal expressions are allowed in `switch`'s `when` branches. |
| E2041 | Error | Only unique `when` branch expressions are allowed in `switch`. |
| E2042 | Error | All branches of a `switch` expression must return the same type. |
| E2043 | Error | Invalid operands for `typecast` expression. |
| E2044 | Error | Only iterable expressions can be used in a `foreach` loop. |
| E2045 | Error | Assignment expression's target is an index expression with an invalid target type. |
| E2046 | Error | Ambiguous call expression. |
| E2047 | Error | A file cannot import itself. |
| E2048 | Error | No such file was found to import. |
| E2049 | Error | Duplicate imports of a file found within the same target file. |
| E2050 | Error | No such file was imported. |
| E2051 | Error | Only module-file symbols can be used in imported-identifier expressions. |
| E2052 | Error | Attempted to access a declaration declared with 'noexport' from an imported module. |
| E2053 | Error | Safety lock: keyword `nativereturn` is restricted outside standard library (`std:`) modules. |
| E2054 | Error | `nativereturn` statement does not accept non-text literals. |
| E2055 | Error | `nativereturn` statement accepts text literals or interpolated text expressions only. |
| W2001 | Warning | Potential loss of precision converting decimal to integer. |

### Build and Execution Diagnostics (E3xxx)

| Code | Severity | Description |
|:---|:---|:---|
| E3001 | Error | Failed to generate Java source code to disk. |
| E3002 | Error | No 'main' function and no top-level statements were found. |
| E3003 | Error | Program execution was interrupted. |
| E3004 | Error | JDK discovery, Java compilation, or Java execution failed. |
| E3005 | Error | Failed to generate Java source code to disk due to illegal top-level statements in script mode. |
| E3006 | Error | Function 'main' must return void and take no parameters. |
| E3007 | Error | Multiple 'main' functions found and a program can have only one. |

### Post-syntactic, Pre-semantic Diagnostics (E4xxx)
| Code | Severity | Description |
|:---|:---|:---|
| E4001 | Error | Standard library is either missing or nonexistent. |
| E4002 | Error | Internal error while resolving standard libraries. |

---

## Compiler Architecture and Pipeline

The compiler is organized as an end-to-end multi-stage pipeline:

    Source (.iris)
       |
       v
    SourceManager
       |
       v
    IrisLexer
       |
       v
    IrisParser
       |
       v
    IrisSemanticAnalyzer
       |
       v
    JavaCodeGenerator
       |
       v
    CompilerServices
       |
       +--> JdkLocator
       |
       +--> javac
       |
       +--> java

### 1. Source Management

SourceManager loads .iris files, assigns source IDs, maps offsets to line and column numbers, and caches line-break information to generate source excerpts for diagnostics.

### 2. Lexical Analysis (IrisLexer)

The lexer consumes source characters and converts them into strongly typed Token objects. Each token retains its TokenType, lexeme, optional parsed literal value, and SourceSpan.

### 3. Syntactic Analysis (IrisParser)

The recursive-descent parser constructs an Abstract Syntax Tree (AST) rooted in CompilationUnit. It uses expression precedence rules and error recovery to report syntax errors.

### 4. Semantic Analysis and Binding (IrisSemanticAnalyzer)

Semantic analysis validates declarations, types, scopes, function calls, control flow, and return paths.

The analyzer collects declarations and then checks function bodies and expressions. It records symbol resolutions in SemanticModel and reports semantic errors and warnings.

### 5. Java Code Generation (JavaCodeGenerator)

The code generator translates validated ASTs into Java source code.

Generated code can include:

- A global container for global declarations.
- Module classes for file-local declarations.
- A launcher class that dispatches execution to main() or top-level statements.

Identifier mangling prevents IrisScript identifiers from colliding with Java keywords and generated names.

### 6. Compilation and Runtime Launcher (CompilerServices)

CompilerServices coordinates build and run operations.

The build operation generates Java source files in the configured output directory.

The run operation:

1. Locates a valid JDK through JdkLocator.
2. Uses the discovered javac executable to compile generated Java sources.
3. Stops if compilation fails.
4. Uses java from the same JDK to execute the generated launcher.
5. Forwards program arguments and returns the program's exit code.

Using a single toolchain avoids compiling with one JDK and running with another.

### 7. JDK Discovery (JdkLocator)

JdkLocator encapsulates the search for a complete Java Development Kit.

It checks, in priority order:

1. `IRISSCRIPT_JDK_HOME`.
2. `JAVA_HOME`.
3. The current JVM's `java.home` and its parent directory.
4. Directories listed in `PATH`.

It uses platform-aware Java path APIs, the platform's `PATH` separator, and platform-appropriate executable names. It does not hardcode common installation paths or scan the entire filesystem.

A candidate is accepted only if java and javac are present in the same bin directory. If no valid candidate is found, JdkLocator throws an IOException explaining that a complete JDK could not be found.

---

## Advanced Syntax Error Recovery

The parser aims to report **one diagnostic per mistake** and to keep checking the rest of the file. The logic lives in `ParserRecovery`, which `IrisParser` uses for all syntax error handling.

- **In-place repair:** A missing `;`, `)` or `]`, or a single stray token, is often reported and then repaired, so parsing continues normally.
- **Panic mode:** After a more serious error, further reports are suppressed until the parser reaches a safe point.
- **Structure-aware synchronization:** Skipping broken code respects nested braces and parentheses. A broken `switch` branch is skipped on its own.
- **Body checking:** When an `if`, `while` or function header is broken, the parser still tries to check the `{ }` body.
- **Targeted messages:** Common mistakes are identified explicitly:

| Code    | Meaning                                                |
|---------|--------------------------------------------------------|
| `E1035` | Unmatched `}`                                          |
| `E1036` | Function declared inside a block                       |
| `E1037` | `else` or `elseif` without a matching `if`             |
| `E1038` | `else if` used instead of `elseif`                     |
| `E1039` | Unexpected stray token                                 |
| `E1040` | Error limit (50 per file) reached                      |

Semantic analysis is skipped while syntax errors exist, which prevents misleading follow-up errors from a partly parsed program. Recovery relies on heuristics, so an unusual mistake may still produce more than one diagnostic.

---

## CLI Reference

### CLI Syntax

    iris <command> [options] <files...> [-- <program-args...>]

### Commands

| Command | Description |
|:---|:---|
| build | Parses, analyzes, and transpiles IrisScript files into Java source code. |
| run | Builds the project, compiles generated Java to bytecode, and executes the program. |
| help | Displays compiler usage and available options. |

### Options

| Option | Alias | Description |
|:---|:---|:---|
| --output <dir> | -o <dir> | Specifies the output directory. |
| --no-color | -nc | Disables ANSI color output. |
| -- | N/A | Forwards subsequent arguments to the IrisScript program. |

### CLI Examples

Build multiple source files:

    iris build -o out math.iris main.iris

Run with color disabled:

    iris run -nc main.iris

Pass arguments to the program:

    iris run server.iris -- 8080 127.0.0.1

---

## Comprehensive Code Examples

### 1. Standard Library Math & Geometry Calculator (`import`, `std:math.iris`, `->`, `i"..."`)

Demonstrates importing a built-in standard library with `std:`, accessing exported constants and functions via `->`, and formatting output with interpolated text.

```IrisScript
import "std:math.iris" as math;

function distance decimal (constant x1 decimal, constant y1 decimal, constant x2 decimal, constant y2 decimal) {
    constant dx decimal = x2 - x1;
    constant dy decimal = y2 - y1;
    return math->squareRoot(math->power(dx, 2.0) + math->power(dy, 2.0));
}

function main void () {
    constant radius decimal = math->clamp(7.5, 1.0, 10.0);
    constant area decimal = math->PI * math->power(radius, 2.0);
    constant dist decimal = distance(0.0, 0.0, 3.0, 4.0);

    terminal i"Clamped radius: ${radius}\n";
    terminal i"Circle area: ${area}\n";
    terminal i"Distance from origin to (3, 4): ${dist}\n";
}
```

---

### 2. Modular Visibility: `global`, `import`, and `noexport`

Demonstrates multi-file project organization: `global` symbols are shared across all files, unit-local symbols are accessed via `module->member`, and `noexport` helpers stay private to their own module.

File: `session.iris`

```IrisScript
global constant APP_NAME text = "IrisEngine";
global variable totalEvents integer = 0;

noexport constant INTERNAL_PREFIX text = "[INTERNAL]";
variable activeUser text = "guest";

noexport function formatTag text (constant level text) {
    return i"${INTERNAL_PREFIX}[${level}]";
}

function setUser void (constant username text) {
    activeUser = username;
}

global function logEvent void (constant level text, constant message text) {
    totalEvents++;
    terminal i"${APP_NAME} ${formatTag(level)} (${activeUser}) #${totalEvents}: ${message}\n";
}
```

File: `main.iris`

```IrisScript
import "session.iris" as session;

function main void () {
    session->setUser("alice");
    logEvent("INFO", "Service initialized");
    logEvent("WARN", "Cache miss on startup");
    terminal i"Total logged events: ${totalEvents}\n";
}
```

Run `main.iris`:

    iris run main.iris

---

### 3. Branching: `switch` Statements, `switch` Expressions, and Ternary Operator

Demonstrates both forms of `switch` (`when`/`otherwise`), `if`/`elseif`/`else`, and the parenthesized ternary operator `? (cond) -> a : b`.

```IrisScript
function describeHttpStatus text (constant code integer) {
    return switch (code) {
        when 200 -> "OK";
        when 404 -> "Not Found";
        when 500 -> "Internal Server Error";
        otherwise -> "Unknown Status";
    };
}

function main void () {
    constant status integer = 404;
    constant label text = describeHttpStatus(status);
    constant severity text = ? (status >= 500) -> "CRITICAL" : "NORMAL";

    switch (status) {
        when 200 {
            terminal i"[${severity}] Request succeeded: ${label}\n";
        }
        when 404 {
            terminal i"[${severity}] Missing resource: ${label}\n";
        }
        otherwise {
            terminal i"[${severity}] Status ${status}: ${label}\n";
        }
    }
}
```

---

### 4. Function Overloading and Default Parameters

Demonstrates multiple overloads distinguished by parameter count and types, paired with trailing default parameters.

```IrisScript
function formatValue text (constant value integer, constant unit text = "items") {
    return i"${value} ${unit}";
}

function formatValue text (constant value decimal, constant unit text = "kg", constant prefix text = "~") {
    return i"${prefix}${value} ${unit}";
}

function main void () {
    terminal formatValue(42) + "\n";             // "42 items"
    terminal formatValue(42, "users") + "\n";    // "42 users"
    terminal formatValue(3.75) + "\n";           // "~3.75 kg"
    terminal formatValue(9.81, "m/s^2", "") + "\n"; // "9.81 m/s^2"
}
```

---

### 5. Loops in Action: `for`, `while`, `foreach`, `skip`, and `break`

Demonstrates all three loop constructs, `skip`/`break` control flow, and `foreach` iteration over both arrays and `text` characters.

```IrisScript
function isPrime boolean (constant n integer) {
    if (n < 2) {
        return false;
    }
    variable d integer = 2;
    while (d * d <= n) {
        if (n % d == 0) {
            return false;
        }
        d++;
    }
    return true;
}

function main void () {
    terminal "Primes under 20 (skipping 2):\n";
    for (variable i integer = 2; i < 30; i++) {
        if (i == 2) {
            skip;
        }
        if (i >= 20) {
            break;
        }
        if (isPrime(i)) {
            terminal i"${i} ";
        }
    }
    terminal "\n";

    constant scores integer[] = {85, 92, 78};
    variable total integer = 0;
    foreach (constant s : scores) {
        total += s;
    }
    terminal i"Total score: ${total}\n";

    constant word text = "Iris";
    foreach (constant ch : word) {
        terminal i"[${ch}]";
    }
    terminal "\n";
}
```

---

### 6. Multi-Dimensional Arrays, Indexing, and `length`

Demonstrates size-declared and literal 2D arrays, nested `for` iteration with `length`, `text` indexing, and direct array output via `terminal`.

```IrisScript
function main void () {
    constant matrix integer[][] = {
        {1, 2, 3},
        {4, 5, 6},
        {7, 8, 9}
    };

    variable rowSums integer[3];
    for (variable r integer = 0; r < length(matrix); r++) {
        variable sum integer = 0;
        for (variable c integer = 0; c < length(matrix[r]); c++) {
            sum += matrix[r][c];
        }
        rowSums[r] = sum;
    }

    terminal "Matrix: ";
    terminal matrix;
    terminal "\nRow sums: ";
    terminal rowSums;
    terminal "\n";

    constant tag text = "IRIS";
    terminal i"First char: ${tag[0]}, Last char: ${tag[length(tag) - 1]}\n";
}
```

---

### 7. Multi-Variable Declarations, Block Scoping, and Shadowing

Demonstrates declaring multiple variables in one statement and lexical block shadowing across nested blocks and `for` loop headers.

```IrisScript
function main void () {
    variable x, y integer = 10, 20;
    terminal i"Outer: x=${x}, y=${y}\n";

    {
        variable x text = "shadowed in block";
        terminal i"Inner block: x='${x}', y=${y}\n";
    }

    for (variable x integer = 0; x < 3; x++) {
        terminal i"Loop x=${x}\n";
    }

    terminal i"Back in outer: x=${x}, y=${y}\n";
}
```

---

### 8. Type Inspection, Explicit `typecast`, and Recursive Computation

Demonstrates compile-time `type(expr)`, implicit integer-to-decimal widening, explicit `typecast` (both narrowing without `W2001` and numeric-to-`text` formatting), and recursion.

```IrisScript
function factorial integer (constant n integer) {
    if (n <= 1) {
        return 1;
    }
    return n * factorial(n - 1);
}

function main void () {
    constant count integer = 5;
    constant rawAverage decimal = factorial(count) / 7.0;
    constant wholeAverage integer = typecast(rawAverage, integer); // Explicit narrowing (no W2001)
    constant formatted text = "avg=" + typecast(rawAverage, text);

    terminal i"${formatted} (truncated=${wholeAverage})\n";
    terminal i"Types -> count: ${type(count)}, rawAverage: ${type(rawAverage)}, formatted: ${type(formatted)}\n";
}
```

---

## Tooling and VS Code Extension

IrisScript includes a VS Code extension located in the repository's VS Code extension directory.

### Features

- Syntax highlighting for IrisScript keywords, types, operators, texts, numbers, and comments.
- Run and Compile buttons in the editor title bar for .iris files.
- Real-time diagnostics displayed through editor squiggles and the Problems panel.
- Compiler integration through the IrisScript CLI.

### JDK Requirements

The extension's Java-launch mechanism and the compiler's internal JDK discovery are separate responsibilities.

If the extension launches the compiler using `java -jar`, Java must be available to that initial launch command. JdkLocator operates only after the compiler JVM has started.

For compiling and executing IrisScript programs, a complete JDK containing both java and javac must be discoverable through the supported configuration paths.