# IrisScript Language (v.1.5.1)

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
- [CLI Reference](#cli-reference)
- [Tooling and VS Code Extension](#tooling-and-vs-code-extension)
- [Comprehensive Code Examples](#comprehensive-code-examples)
- [License](#license)

---

## Overview and Core Philosophy

IrisScript is built around four guiding principles:

1. Explicitness and Determinism: Types, mutability, and cross-file visibility are explicitly declared. Re-declaring variables in the same scope and implicit narrowing conversions are disallowed.
2. Definite Safety: Non-void functions undergo control-flow reachability analysis to ensure every possible execution path returns a value.
3. Frictionless Transpilation: IrisScript generates Java source code, enabling debugging, profiling, and integration with existing JVM infrastructure.
4. Resilient Diagnostics: Lexer, parser, and semantic stages use structured error codes (E0xxx, E1xxx, E2xxx, E3xxx, W2xxx) and source locations to identify faults precisely.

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

Create a file named hello.iris:

    terminal "Hello, World!\n";

Run directly:

Windows:

    .\iris.bat run hello.iris

Linux/macOS:

    ./iris run hello.iris

### 2. Structured Program Mode (Main Function)

Create program.iris:

    function main void() {
        variable message text = "Welcome to IrisScript 1.0!\n";
        terminal message;
    }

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

    boolean    break      constant   decimal    else
    elseif     false      for        function   global
    if         integer    length     otherwise  return
    size       skip       switch     terminal   text
    true       type       typecast   variable   void
    when       while      foreach    import     as

#### Comments

Both single-line and multi-line comments are supported.

Single-line comment:

    // This is a single-line comment.

Multi-line comment:

    /*
       This is a multi-line
       block comment.
    */

#### Text Interpolation and Escapes

Text literals are enclosed in double quotes. Prefixing a text literal with `i` enables text interpolation:

    variable name text = "Iris";
    variable count integer = 5;
    terminal i"Hello, ${name}! Count is ${count * 2}.\n";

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

    variable x integer = 42;
    variable nums integer[] = { 1, 2, 3 };

    terminal type(x);          // "integer"
    terminal type(nums);       // "integer[]"
    terminal type(1.5);        // "decimal"
    terminal type(x > 0);      // "boolean"
    terminal type("hello");    // "text"
    terminal type(type(x));    // "text"

The returned text representation uses IrisScript's type nomenclature, with `[]` for each array dimension (e.g. `integer`, `decimal[]`, `integer[][]`). Because IrisScript is statically typed, `type(expr)` is evaluated at compile time.

#### Numeric Conversion Semantics

- Widening (Implicit): An integer value can be implicitly widened to decimal in assignments and arithmetic expressions.
- Narrowing (Warning): Assigning a decimal to an integer emits warning W2001, indicating potential loss of precision.

#### Type-Casting: `typecast(expr, type)`

IrisScript provides a built-in `typecast(expr, type)` operator that casts an expression according to a provided type name. This operator can be used to cast expressions from and to integer, decimal and text types, while arrays and booleans are not castable types.

Using `typecast` for numeric conversions has the same functionality detailed in the previous section, but a warning will not be emitted for the narrowing conversion in this case, because explicitness in numeric conversions (using `typecast`) is interpreted as user-aware, intentional behvaior.

Using `typecast` to cast a numeric expression (integer or decimal) to text type returns a text representation of the numeric expression equivalent to Java's `String.valueOf(expr)`.

    variable x decimal = 15.6;

    variable y integer = typecast(x, integer); 
    terminal y; // 15, no warning for precision loss

    variable z text = typecast(x, text);
    terminal z; // "15.6"

The following are the rules for type-casting to be valid:
1. An array expression or boolean expression cannot be casted, unless it is being casted to the same type (e.g. boolean to boolean, integer[] to integer[]... etc).
2. A text expression currently cannot be casted to numeric types, even if the underlying text literal represents a numeric value.
3. Numeric conversions (decimal to integer, integer to decimal) are valid. However, a  precision-loss warning is not emitted for the narrowing conversion (decimal to integer).
4. Numeric expressions (decimal, integer) can be casted to text type, resulting in a text representation of the numeric expression.

#### Text Equality Semantics

The equality operators (==, !=) applied to text operands generate java.util.Objects.equals() in the target code, ensuring structural equality rather than object identity.

---

### Variables and Constants

Variables and constants are declared at the top level or within block statements.

#### Mutable Variables (`variable`)

    variable counter integer = 0;
    counter = counter + 1;

#### Immutable Constants (`constant`)

Constants cannot be reassigned once initialized. An initializer is mandatory:

    constant MAX_RETRIES integer = 5;

Reassigning MAX_RETRIES produces error E2012.

#### Multi-Variable Declarations

Multiple variables or constants sharing the same type can be declared in a single statement using a comma-separated list of identifiers:

    variable x, y integer = 12, 15;
    constant a, b, c text = "alpha", "beta", "gamma";

General syntax:

    [global] variable v1, v2, ..., vn <type> [= expr1, expr2, ..., exprn];
    [global] constant c1, c2, ..., cn <type> = expr1, expr2, ..., exprn;

Rules:
1. All identifiers declared within the statement share the specified <type>.
2. When initializing with =, the number of initializer expressions must match the number of declared identifiers (otherwise error E1025 is raised).
3. Mutable variables may be declared without initializers:
       variable i, j, k integer;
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

    if (score >= 90) {
        terminal "Grade: A\n";
    } elseif (score >= 80) {
        terminal "Grade: B\n";
    } else {
        terminal "Grade: C or below\n";
    }

The condition expression must evaluate strictly to boolean.

#### Ternary Operator

It can be used as a short form of conditionals. Formally:

    ? (expr) -> br1 : br2

is exactly equivalent, in terms of the result, to calling this function:

    function ternary <return-type> (expr, br1, br2) {
        if (expr) {
            return br1;
        }
        return br2;
    }

Both `br1` and `br2` must be expressions, and they must have compatible types. And `expr` must be a boolean expression, otherwise an error is raised. A simple example would be:

    variable x integer = 12;
    variable y text = ? (x % 2 == 0) -> "even" : "odd";
    terminal y; // prints 'even'

**Note:** The requirement of the ternary condition to be grouped inside a pair of `()` was explicitly added as a consequence of the imported identifier expression, to avoid ambiguity when it comes to the use of the `->` operator. 

#### Switch Conditional

There are two kinds of switch conditionals, switch statements and switch expressions. A switch statement is another form of if-elseif-else branching where a target is compared with values. Formally:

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

is exactly equivalent, in terms of the result, to writing:

    if (target equals val1) {
        statements1
    } elseif (target equals val2) {
        statements2
    } else {
        statements3
    }

However, these rules apply to switch statements:
1. Duplicate `when` branches are not allowed. In the previous example, `val1` and `val2` cannot be expressions of the same value.
2. Expressions of `when` branches can only be literal primitive expressions (integer, decimal, text, boolean).
3. The target of a switch statement must be an expression that returns a primitive (integer, decimal, text, boolean). An array, for example, is not a valid switch statement target.
4. The `otherwise` branch is not mandatory, equivalent to the `else` branch.

A switch expression, on the other hand, replaces statements of each branch with an expression to return. It can be thought of as a multi-branch ternary operator. Formally:

    switch(target) {
        case val1 -> expr1;
        case val2 -> expr2;
        otherwise -> expr3;
    }

is exactly equivalent, in terms of the result, to calling this function:

    function switch <return-type> (target, val1, val2, expr1, expr2, expr3) {
        if (target equals val1) {
            return expr1;
        } elseif (target equals val2) {
            return expr2;
        } else {
            return expr3;
        }
    }

And it follows the same rules of a switch statement mentioned above, except for rule 4, as an `otherwise` branch is required in a switch expression to ensure all paths return a value. An example:

    variable x integer = 12;
    terminal switch(x) {
        when 10 -> 20;
        otherwise -> 50;
    }; // prints 50

---

### Loops (while, for, foreach)

IrisScript provides both `while` loops and C/Java-style `for` loops for structured repetition, as well as modern range-based `for` loops via the `foreach` loop construct. Braces are strictly mandatory for all loop bodies.

#### The `while` Loop

The while loop continues executing as long as its condition remains true:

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

#### The `for` Loop

The `for` loop provides structured iteration over ranges and sequences with three distinct, optional clauses:

    for ( [initializations] ; [condition] ; [updates] ) {
        // loop body
    }

##### 1. Initializations

The initialization clause executes once before the loop begins. It supports:

- **Variable or Constant Declarations:** Declaring one or more loop-scoped variables or constants sharing the same type. The variables declared are scoped exclusively to the loop header and body:
```
for (variable i integer = 0; i < 10; i = i + 1) { ... }
for (variable i, j integer = 0, 10; i < j; i = i + 1, j = j - 1) { ... }
```

- **Comma-Separated Expressions:** Reusing existing variables or executing side-effects:
```
for (i = 0, j = 100; i < j; i = i + 1) { ... }
```
- **Empty:** Omitting initialization altogether:
```
for (; i < 10; i = i + 1) { ... }
```

##### 2. Condition

Evaluated *before* every iteration:

- Must evaluate strictly to a `boolean` expression.
- When omitted (e.g. `for (;;) { ... }`), the condition implicitly defaults to `true`, creating an infinite loop until terminated by `break` or `return`.

##### 3. Updates

Executes at the end of each iteration, *and immediately whenever `skip` is encountered*:

- Accepts a comma-separated list of side-effect expressions (assignments, increments/decrements, calls):
```
for (variable i integer = 0; i < 10; i = i + 1, counter = counter + 2) { ... }
```

- Can be omitted if step updates are handled within the loop body.

#### The `foreach` Loop

The foreach loop provides a convenient way to iterate over the elements of an iterable expression without manually managing an index or iteration counter. Unlike traditional for loops, foreach automatically retrieves each element from the iterable and assigns it to a loop variable.

##### Syntax
    foreach ([variable | constant] name : expression) {
        // Statements
    }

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

The loop variable does not require an explicit type declaration. Its type is automatically inferred from the type of the elements contained in the iterable expression. For example:

    variable numbers integer[] = {10, 20, 30};

    foreach (variable number : numbers) {
        terminal number;
    }

In this example, number is automatically inferred to be of type integer, since numbers is an array of integers. The same principle applies to other array element types and text expressions.

##### Variable Mutability

The foreach loop supports both mutable and immutable iteration variables.

- Mutable variable:
```
variable numbers integer[] = {1, 2, 3};

foreach (variable number : numbers) {
    number = number * 2;
    terminal number;
}
```
- Immutable variable:
```
variable numbers integer[] = {1, 2, 3};

foreach (constant number : numbers) {
    terminal number;
}
```
When declared using `constant`, the loop variable cannot be reassigned within the loop body.

##### Iterating Over Text

When the iterable expression evaluates to text, the loop iterates over its individual characters.

    variable message text = "IrisScript";

    foreach (constant character : message) {
        terminal character;
    }

Each iteration assigns the next character to 'character'. Note that in IrisScript, individual characters in a text expression are also of type `text`.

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

Arrays in IrisScript represent a list or a sequence of ordered and indexed elements. Arrays come in four basic types, integer[], decimal[], text[], boolean[]. Arrays require a fixed size to be determined at declaration. It can be determined in two ways, either via a size-declaration:

    variable numbers integer[10]; // an array of integers with size 10 (10 elements)
    variable names text[5];

Or via the array literal initialization:

    variable numbers integer[] = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9}; // an array of integers with size 10 (10 elements)
    variable flags boolean[] = {true, false, true, false};

Similar to variables, arrays can also either be declared as variable arrays or constant arrays. A constant array has to be initialized with an array literal initialization:

    constant names text[] = {"Alice", "Bob", "Charlie", "David", "Eve"};
    constant numbers integer[]; // error

Constant arrays, like constant variables, are not reassignable. However, this does not prohibit reassigning the elements of a constant array, as the constraint only applies to the array reference. Also, an initialized array cannot specify a fixed-size:

    variable test integer[] = {1, 2, 3};
    variable test2 integer[3] = {1, 2, 3}; // error

IrisScript supports multi-dimensional arrays in the same way. A simple 2D array can be defined as follows:

    variable test integer[][] = {{1,2},{3,4},{5,6,7}};
    variable test2 integer[2][3];
    variable test3 integer[2][]; // error, no partial-size declarations are allowed
    variable test4 integer[2][2] = {{1,2},{3,4},{5,6}}; // error, size-declared arrays can't be initialized

Elements of an array in IrisScript can be accessed using the index operator just like any other language. Some examples:

    arr[i]; // 1D-array element access
    arr[i][j]; // 2D-array element access

Formally, if `arr` is an n-dimensional array, `arr[i]` returns the i'th (n-1)-dimensional element of `arr`. Note that indices can be used as well with text variables to return a specific character.

    variable x text = "hello";
    variable part text = x[4]; // part = "o"

You can use the `length` keyword to retrieve the length of an array, or even just a text.

    variable x integer[] = {1,2,3};
    variable y text = "hello";
    terminal length(x); // 3
    terminal length(y); // 5

---

### Console Output: The Terminal Statement

IrisScript uses the dedicated keyword `terminal` for standard output:

    terminal <expression>;

- The expression must not be void.
- The transpiler maps `terminal <expression>;` to `System.out.print(<expression>);`.
- While arrays are references, using `terminal <array-identifier>;` will print a text representation of the array's elements instead of the array reference, unlike Java.

---

### Functions and Signatures

Functions are defined with the function keyword, followed by the function name, return type, formal parameters, and a block body:

    function add integer(variable a integer, variable b integer) {
        return a + b;
    }

#### Function Rules

1. The return type appears between the function name and the parameter list.
2. Every parameter must specify `variable` or `constant`, an identifier name, and an explicit type.
3. For any non-void function, every possible control-flow branch must conclude with a return statement carrying an expression.
4. Void functions may use bare return statements or omit them. Returning an expression from a void function triggers an error.

#### Default Parameters

A function parameter can have a default value that is assigned to it in cases where the call expression fails to provide a corresponding argument.

```
function check void(variable a integer, variable b integer = 1) {
    terminal b;
}
check(1,5); // b = 5
check(3);   // b = 1
check();    // error
```

In this example, parameter `b` received a default value (`=1`). This default value is only used when a corresponding argument is not provided in the call expression. 

In the first test, `check(1,5)` provided two arguments, one for each parameter. Thus, `b` will be set to 5, ignoring the default value when a valid argument is provided.

In the second test, `check(3)` provided one argument only, for parameter `a`. Thus, parameter `b` will be set to the default value (1) as no valid argument was provided by the call expression. 

Note that `check()` still fails and raises an error since parameter `a` neither has a default value nor was provided a fallback default value. Under these rules, a call expression fails when a parameter that __has no default__ value fails to receive a corresonding argument.

**Note**: Default parameters are only permitted at the end of the parameters list in a function declaration. If a parameter with no default value appears after any default parameter, error E1029 is raised.

A default parameter's default value **does not** live in the local scope of the function. A direct result of this is that a parameter's default value can never be an identifier of another parameter within the function's declaration, as parameter declarations live in the function's local scope, but it can be any valid expression otherwise.

```
function f void (variable x integer, variable y integer = x) {...} // illegal

variable t integer = 12;
function h void (variable k integer, variable m integer = t) {...} // legal
```

#### Function Overloading

IrisScript supports function overloading as of v1.4. Two declared functions can have the same name as long as at least one of the following is true:

1. The two functions have a different number of parameters.
2. The two functions differ in the type of at least one parameter. In this case, only parameters of the same order from each function are checked.

Call expressions are optimized to look for the best-matching function declaration among the overloads. If no function declaration matches the arguments list in the call expression, error E2019 is raised.

There may be multiple matching function declarations per call expression. In this case, the compiler assigns scores to each function declaration based on criteria like exact match, widening conversions and narrowing conversions, and the declaration with the highest score is chosen.

```
function f void (variable x integer) {
    terminal 1;
}

function f void (variable x integer, variable y integer) {
    terminal 2;
}

function f void (variable x integer, variable y decimal) {
    terminal 3;
}

f(1);     // 1
f(1,1);   // 2
f(1,1.0); // 3
f(1.0,1); // 2
```

The main idea in matching is that exact matches have precedence over widening converions, and widening conversions have precedence over narrowing conversions.

In the case of one or more function declarations having the maximum score, error E2046 is raised to indicate ambiguity in the arguments list provided.

**Special Case**: If a call expression `f(a,b,c)` finds two matching function declarations: `f(x,y,z)` and `f(x,y,z,w=1)` (one with 3 parameters and one with 4 parameters where one is a default parameter), the compiler will choose the declaration with the least amount of parameters. Thus, in this case, `f(x,y,z)` is chosen over `f(x,y,z,w=1)`.

---

### Scope Rules: Unit-Local vs Global

IrisScript supports modular compilation across multiple .iris files simultaneously.

#### Unit-Local Declarations (Default)

Any function or top-level variable declared without `global` is visible only within the file in which it is defined.

Example in FileA.iris:

    function helper integer() {
        return 42;
    }

FileB.iris cannot access `helper()` unless it is declared global.

#### Global Declarations (global)

Prefixing a declaration with `global` makes it accessible across all compilation units in the build:

    global variable appVersion text = "1.0.0";

    global function computeBonus decimal(variable salary decimal) {
        return salary * 0.15;
    }

Other source files in the same compilation can access these declarations without import statements.

#### Block Scoping and Variable Shadowing

IrisScript uses lexical block scoping. Variables declared inside a block (`{ ... }`) or loop header are visible only within that block and its nested child scopes.

- **Re-declaration (Disallowed in Same Scope):** Declaring two variables with the same identifier in the *exact same* scope produces diagnostic error `E2003`.
- **Variable Shadowing (Allowed in Inner Scopes):** Declaring a variable in an inner block or loop with the same name as a variable in an outer (enclosing) scope is fully permitted. Inside the inner block, the inner declaration *shadows* the outer variable, and any references to that name resolve to the innermost declaration:

      variable count integer = 10;
      if (count > 0) {
          variable count integer = 99; // Legal: shadows outer 'count'
          terminal count;              // Prints 99
      }
      terminal count;                  // Prints 10

- **Nested Loops and Shadowing:**
  A `for` loop's initialization clause creates its own scope. A loop variable can shadow an outer variable or parameter:

      variable i integer = 50;
      for (variable i integer = 0; i < 5; i = i + 1) {
          terminal i; // Prints 0, 1, 2, 3, 4
      }
      terminal i;     // Prints 50

- **Target Java Transpilation Workaround:**
  While Java normally forbids an inner local variable from shadowing another local variable in the same method, the IrisScript compiler (`JavaCodeGenerator`) transparently tracks lexical scopes and mangles shadowed variable names in the emitted Java source code (e.g., `iris$count$1`). Top-level fields are always explicitly class-qualified. As a result, developers enjoy natural, intuitive block scoping and variable shadowing in IrisScript with zero Java compiler collisions or leaky side effects.

---

### Modules & Importing

A typical IrisScript project consists of multiple `.iris` files, called *modules*. Each file, or module, consists of independent declarations. Any declaration within a module is private to that module, unless:

1. The declaration is global, declared using the `global` keyword. A global declaration is directly accessible by any other module within the same project by reference, and is subject to *variable shadowing*.
2. The module is imported by another module using the `import` keyword. An imported module's declarations become visible within the module in which it was imported only, and the declarations are only accessible via an *imported-identifier expression*, avoiding naming conflicts and unwanted variable shadowing.

#### Import Declarations

The syntax for import declarations is as follows:

```
import "modulename.iris" as module_name;
```

- `"modulename.iris"` is a text literal that represents the module file's name, including the `.iris` extension. This works for files in the root directory of the project. For any files in other directories or subdirectories, a relative or absolute path may be required. Writing a nonexistent module file's name or path raises error E2048.
- `module_name` is an identifier that can be used to reference the imported module. This identifier is registered as a symbol and cannot be reused to declare functions or variables within the same file.

**Note:** Import declarations are always analyzed before top-level declarations. A result of this decision is that even if an import declaration was declared at the end of the file, it will be analyzed, and its symbol registered, before any function or variable declarations within the file.

#### Imported-Identifier Expressions

An *imported-identifier expression* is the kind of expression that can be used to access declarations within an **imported** module. Attempting to use this expression for nonexistent modules or modules that are not imported will raise error E2050. The syntax is as follows:

```
module_name -> identifier
```

#### An Example

File: library.iris

```
variable x integer = 12;

function f void () {
    terminal "hi\n";
}
```

File: main.iris

```
import "library.iris" as lib;

function main void () {
    terminal i"${lib->x}\n";
    lib->f();
}
```

Module `main.iris` is able to access declarations from `library.iris` using the `->` syntax explained earlier. This way, both unit scopes are protected from variable shadowing and naming conflicts.

#### The `noexport` Keyword

A declaration declared with `noexport` is excluded from access when its module is imported. Attempting to access `noexport` declarations with an imported-identifier expression raises error E2052.

```
noexport variable x integer = 12;
noexport function f void () {}
```

Much like `global`, a `noexport` declaration must be a top-level declaration, and it is prohibited to declare `noexport` variables within a local scope. Additionally, a declaration must either be `global`, `noexport` or neither (default). Both declaration keywords cannot be given for the same declaration. The following is the table of access levels for declarations:

| Access Level | `noexport` Declarations | Default Declarations | `global` Declarations |
|:---|:---|:---|:---|
| **Within its Module** | Accessible | Accessible | Accessible |
| **Within an Importing Module** | **Inaccessible** | Accessible | Accessible |
| **Within an Independent Module** | **Inaccessible** | **Inaccessible** | Accessible |

**Note:** A function declaration declared with `noexport` only hides that specific override of the function. When a call expression is evaluated to pick the best-matching function declaration among the overloads, the specific overloads marked as `noexport` are excluded from the evaluation, and a secondary best-match might be picked, if it exists.

If no match is found among the remaining function declarations in the evaluation, but a match *did exist* among the excluded `noexport` function declarations, the compiler will report that no matching overload is found, and **not** that a matching overload was found but is inaccessible due to `noexport`. This behavior is intentional and documented to avoid confusion.

#### Standard Libraries

Standard libraries are built-in IrisScript module files that can be imported by any IrisScript file anywhere. These standard libraries provide various essential functionalities that are free to access within any IrisScript project.

To import a standard library, the import declaration must be of the form:

```
import "std:library_name.iris" as lib;
```

The `std:` prefix is necessary for the compiler to distinguish the module as a standard library and try to load it from the compiler's resources. A list of standard libraries, their names & functionalities, is available in the [documentation for standard libraries](LIBRARIES.md).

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
| E1003 | Error | Expected closing parenthesis. |
| E1004 | Error | Invalid assignment target; target must be an identifier or an index. |
| E1005 | Error | Expected semicolon. |
| E1006 | Error | Expected closing brace. |
| E1007 | Error | Expected opening brace. |
| E1008 | Error | Expected opening parenthesis. |
| E1009 | Error | Expected identifier name. |
| E1010 | Error | Constant declaration must have an initializer. |
| E1011 | Error | Expected `variable` or `constant` keyword. |
| E1012 | Error | Expected function or variable declaration after `global`. |
| E1013 | Error | `global` declaration attempted inside a local block. |
| E1014 | Error | Expected closing bracket for array declaration. |
| E1015 | Error | Expected closing brace after array literal. |
| E1016 | Error | Expected closing bracket for index expression. |
| E1017 | Error | Expected arrow operator after ternary condition. |
| E1018 | Error | Expected colon between ternary branches. |
| E1019 | Error | Duplicate `otherwise` branches in `switch`. |
| E1020 | Error | Expected `when` or `otherwise` branch keyword. |
| E1021 | Error | Expected arrow operator after `switch` branch. |
| E1022 | Error | Missing `otherwise` branch in `switch` expression. |
| E1023 | Error | Expected text or expression in interpolated text. |
| E1024 | Error | Unterminated interpolated text. |
| E1025 | Error | Number of initializers does not match number of variables. |
| E1026 | Error | Expected comma. |
| E1027 | Error | Missing semicolon or illegal statement in `for` initializations. |
| E1028 | Error | Expected semicolon after variable declaration in `foreach`. |
| E1029 | Error | Parameter with no default value appeared after default parameter. |
| E1030 | Error | Expected module-file-name text literal after `import`. |
| E1031 | Error | Expected `as` clause for `import` declaration. |
| E1032 | Error | Expected function or variable declaration after `noexport`. |
| E1033 | Error | `import` declaration attempted inside a local block. |
| E1034 | Error | `noexport` declaration attempted inside a local block. |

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
| W2001 | Warning | Potential loss of precision converting decimal to integer. |

### Build and Execution Diagnostics (E3xxx)

| Code | Severity | Description |
|:---|:---|:---|
| E3001 | Error | Failed to generate Java source code to disk. |
| E3002 | Error | Invalid program entry point. |
| E3003 | Error | Program execution was interrupted. |
| E3004 | Error | JDK discovery, Java compilation, or Java execution failed. |
| E3005 | Error | Failed to generate Java source code to disk due to illegal top-level statements in script mode. |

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

### 1. Factorial and Recursion

    function factorial integer(variable n integer) {
        if (n <= 1) {
            return 1;
        }
        return n * factorial(n - 1);
    }

    function main void() {
        variable num integer = 7;
        terminal i"Factorial of ${num} is: ${factorial(num)}\n";
    }

### 2. Multi-File Global State and Functions

File: config.iris

    global constant APP_NAME text = "IrisEngine";
    global variable currentRuns integer = 0;

    global function logRun void(variable label text) {
        currentRuns = currentRuns + 1;
        terminal i"[${APP_NAME}] Run #${currentRuns}: ${label}\n";
    }

File: main.iris

    function main void() {
        logRun("Initializing core services");
        logRun("Executing primary workload");
        logRun("Shutdown complete");
    }

Run both files together:

    iris run config.iris main.iris

### 3. Numeric Types and Precision Conversion

    function main void() {
        variable intVal integer = 42;
        variable decVal decimal = 10.5;

        variable sum decimal = intVal + decVal;
        terminal i"Sum: ${sum}\n";

        variable truncated integer = decVal;
        terminal i"Truncated: ${truncated}\n";
    }

### 4. While Loops with Skip and Break

    function main void() {
        variable count integer = 0;
        terminal "Even numbers up to 10:\n";
        while (count < 20) {
            count = count + 1;
            if (count % 2 != 0) {
                skip;
            }
            if (count > 10) {
                break;
            }
            terminal "  -> ";
            terminal count;
            terminal "\n";
        }
    }

### 5. Arrays and the length keyword

    function evensAndOdds void (constant arr integer[]) {
        variable evens integer = 0;
        variable odds integer = 0;
        variable index integer = 0;
        while (index < length(arr)) {
            if (arr[index++] % 2 == 0) {
                evens++;
            }
            else {
                odds++;
            }
        }
        terminal evens;
        terminal " ";
        terminal odds;
    }

    evensAndOdds({2,2,4,5,7,4,3});

Note that the `length` keyword can be used with text as well.

---

### 6. For Loop

This example populates an integer array and prints all its elements on a single line using a `for` loop.

    variable nums integer[] = {10, 25, 3, 47, 8};
    variable line text = "";

    for (variable i integer = 0; i < length(nums); i++) {
        line += i"${nums[i]} ";
    }

    terminal line;

Output:

    10 25 3 47 8

A few things worth noting:

- The `for` loop's init clause (`variable i integer = 0`) declares `i` in the loop's own block scope; `i` is not accessible outside the loop.
- The update clause (`i++`) runs after every iteration before the condition is re-evaluated.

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