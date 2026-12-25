# IrisScript Standard Libraries

IrisScript provides a built-in standard library collection bundled directly with the compiler. Standard libraries supply reusable constants and functions without requiring external source files to be copied into a project directory.

---

## Importing Standard Libraries

Standard library modules are imported using the `std:` prefix inside a top-level `import` declaration:

```IrisScript
import "std:math.iris" as math;
```

Once imported, exported constants and functions are accessed through the assigned module alias using the `->` operator:

```IrisScript
import "std:math.iris" as math;

function main void() {
    variable root decimal = math->squareRoot(25.0);
    terminal i"PI = ${math->PI}, sqrt(25) = ${root}\n";
}
```

### Resolution and Access Rules

- **Resource Loading:** Modules prefixed with `std:` are resolved from the compiler's bundled `/stdlib/` resources. Specifying an unknown standard library raises error `E4001`.
- **Module Isolation:** Standard library members are not placed in the global namespace; they are accessed exclusively through their imported alias (`alias->member`), preventing naming collisions with user-defined symbols.
- **Export Visibility:** Any declaration marked `noexport` inside a standard library is private to that library and inaccessible from importing modules.
- **Native Interoperability:** Standard library modules may internally use the `native` keyword to delegate performance-critical or JVM-specific operations directly to Java standard APIs.

---

## Available Libraries

| Module | Import Path | Description |
|:---|:---|:---|
| [Mathematics](#std-math) | `"std:math.iris"` | Mathematical constants, arithmetic utilities, powers, roots, and logarithms. |

---

<a id="std-math"></a>
## `std:math.iris` — Mathematics

The `math` library provides core mathematical constants and functions operating on `integer` and `decimal` values.

```IrisScript
import "std:math.iris" as math;
```

### Constants

| Constant | Type | Value | Description |
|:---|:---|:---|:---|
| `PI` | `decimal` | `3.14159265358979` | Ratio of a circle's circumference to its diameter ($\pi$). |
| `E` | `decimal` | `2.71828182845904` | Base of the natural logarithm ($e$, Euler's number). |

### General Arithmetic

| Function | Signature | Parameters | Returns |
|:---|:---|:---|:---|
| `absoluteValue` | `absoluteValue(x integer) -> integer`<br>`absoluteValue(x decimal) -> decimal` | `x` — Input number. | Non-negative magnitude `\|x\|`. |
| `maximum` | `maximum(x integer, y integer) -> integer`<br>`maximum(x decimal, y decimal) -> decimal` | `x`, `y` — Numbers to compare. | The greater of `x` and `y`. |
| `minimum` | `minimum(x integer, y integer) -> integer`<br>`minimum(x decimal, y decimal) -> decimal` | `x`, `y` — Numbers to compare. | The lesser of `x` and `y`. |
| `clamp` | `clamp(value integer, begin integer, end integer) -> integer`<br>`clamp(value decimal, begin decimal, end decimal) -> decimal` | `value` — Input number.<br>`begin` — Inclusive lower bound.<br>`end` — Inclusive upper bound. | `value` clamped within `[begin, end]`. |
| `sign` | `sign(x integer) -> integer`<br>`sign(x decimal) -> integer` | `x` — Input number. | `1` if `x > 0`, `-1` if `x < 0`, `0` if `x == 0`. |
| `gcd` | `gcd(x integer, y integer) -> integer` | `x`, `y` — Input integers. | Greatest common divisor of `x` and `y` (non-negative). |
| `lcm` | `lcm(x integer, y integer) -> integer` | `x`, `y` — Input integers. | Least common multiple of `x` and `y`, or `0` if either is `0`. |

### Powers and Logarithms

| Function | Signature | Parameters | Returns |
|:---|:---|:---|:---|
| `power` | `power(base decimal, exponent decimal) -> decimal` | `base` — Base value.<br>`exponent` — Exponent value. | $\text{base}^{\text{exponent}}$ (via `java.lang.Math.pow`). |
| `squareRoot` | `squareRoot(x decimal) -> decimal` | `x` — Input value. | Square root $x^{0.5}$. |
| `cubeRoot` | `cubeRoot(x decimal) -> decimal` | `x` — Input value. | Cube root $x^{1/3}$. |
| `root` | `root(base decimal, rootDegree decimal) -> decimal` | `base` — Radicand.<br>`rootDegree` — Root degree. | $n$-th root $\text{base}^{1 / \text{rootDegree}}$. |
| `eulerExp` | `eulerExp(exponent decimal) -> decimal` | `exponent` — Exponent value. | $e^{\text{exponent}}$. |
| `ln` | `ln(x decimal) -> decimal` | `x` — Input value. | Natural logarithm $\ln(x)$ (via `java.lang.Math.log`). |
| `log2` | `log2(x decimal) -> decimal` | `x` — Input value. | Base-2 logarithm $\log_2(x)$. |
| `log10` | `log10(x decimal) -> decimal` | `x` — Input value. | Base-10 logarithm $\log_{10}(x)$. |
| `logn` | `logn(x decimal, n decimal) -> decimal` | `x` — Input value.<br>`n` — Logarithm base. | Base-n logarithm $\log_{n}(x)$. |

### Example Usage

```IrisScript
import "std:math.iris" as math;

function main void() {
    constant radius decimal = 4.0;
    constant area decimal = math->PI * math->power(radius, 2.0);

    terminal i"Circle area: ${area}\n";
    terminal i"gcd(48, 18) = ${math->gcd(48, 18)}\n";
    terminal i"clamp(15, 0, 10) = ${math->clamp(15, 0, 10)}\n";
    terminal i"log2(64) = ${math->log2(64.0)}\n";
}
```