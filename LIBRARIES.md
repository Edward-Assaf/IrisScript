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

| Function | Parameters | Return Type | Description |
|:---|:---|:---|:---|
| `absoluteValue` | `x` (integer)<br><br>`x` (decimal) | `integer`<br><br>`decimal` | Returns the non-negative magnitude of `x`. |
| `maximum` | `x` (integer), `y` (integer)<br><br>`x` (decimal), `y` (decimal) | `integer`<br><br>`decimal` | Returns the greater of `x` and `y`. |
| `minimum` | `x` (integer), `y` (integer)<br><br>`x` (decimal), `y` (decimal) | `integer`<br><br>`decimal` | Returns the lesser of `x` and `y`. |
| `clamp` | `value` (integer), `begin` (integer), `end` (integer)<br><br>`value` (decimal), `begin` (decimal), `end` (decimal) | `integer`<br><br>`decimal` | Restricts `value` to lie within the inclusive range from `begin` to `end`. |
| `sign` | `x` (integer)<br><br>`x` (decimal) | `integer`<br><br>`integer` | Returns `1` if `x` is positive, `-1` if `x` is negative, or `0` if `x` is zero. |
| `gcd` | `x` (integer), `y` (integer) | `integer` | Computes the non-negative greatest common divisor of `x` and `y`. |
| `lcm` | `x` (integer), `y` (integer) | `integer` | Computes the least common multiple of `x` and `y`, returning `0` if either input is `0`. |

### Powers and Logarithms

| Function | Parameters | Return Type | Description |
|:---|:---|:---|:---|
| `power` | `base` (decimal), `exponent` (decimal) | `decimal` | Raises `base` to the power of `exponent`. |
| `squareRoot` | `x` (decimal) | `decimal` | Returns the square root of `x`. |
| `cubeRoot` | `x` (decimal) | `decimal` | Returns the cube root of `x`. |
| `root` | `base` (decimal), `rootDegree` (decimal) | `decimal` | Returns the `rootDegree`-th root of `base`. |
| `eulerExp` | `exponent` (decimal) | `decimal` | Raises Euler's number (`E`) to the power of `exponent`. |
| `ln` | `x` (decimal) | `decimal` | Returns the natural logarithm (base `E`) of `x`. |
| `log2` | `x` (decimal) | `decimal` | Returns the base-2 logarithm of `x`. |
| `log10` | `x` (decimal) | `decimal` | Returns the base-10 logarithm of `x`. |
| `logn` | `x` (decimal), `n` (decimal) | `decimal` | Returns the base-`n` logarithm of `x`. |

### Rounding

| Function | Parameters | Return Type | Description |
|:---|:---|:---|:---|
| `floor` | `x` (decimal) | `integer` | Returns the largest integer less than or equal to `x`. |
| `truncate` | `x` (decimal) | `integer` | Truncates the fractional part of `x`, rounding toward zero. |
| `ceil` | `x` (decimal) | `integer` | Returns the smallest integer greater than or equal to `x`. |
| `round` | `x` (decimal) | `integer` | Rounds `x` to the nearest integer (halves round up toward positive infinity). |
| `roundTo` | `x` (decimal), `precision` (integer) | `decimal` | Rounds `x` to the specified number of decimal places (`precision`). |

### Trigonometry

| Function | Parameters | Return Type | Description |
|:---|:---|:---|:---|
| `toDegrees` | `radians` (decimal) | `decimal` | Converts an angle measured in radians to degrees. |
| `toRadians` | `degrees` (decimal) | `decimal` | Converts an angle measured in degrees to radians. |
| `sinRadians` | `radians` (decimal) | `decimal` | Returns the sine of an angle given in radians. |
| `cosRadians` | `radians` (decimal) | `decimal` | Returns the cosine of an angle given in radians. |
| `tanRadians` | `radians` (decimal) | `decimal` | Returns the tangent of an angle given in radians. |
| `sinDegrees` | `degrees` (decimal) | `decimal` | Returns the sine of an angle given in degrees. |
| `cosDegrees` | `degrees` (decimal) | `decimal` | Returns the cosine of an angle given in degrees. |
| `tanDegrees` | `degrees` (decimal) | `decimal` | Returns the tangent of an angle given in degrees. |
| `sinHyperbolic` | `x` (decimal) | `decimal` | Returns the hyperbolic sine of `x`. |
| `cosHyperbolic` | `x` (decimal) | `decimal` | Returns the hyperbolic cosine of `x`. |
| `tanHyperbolic` | `x` (decimal) | `decimal` | Returns the hyperbolic tangent of `x`. |
| `arcsinRadians` | `x` (decimal) | `decimal` | Returns the arc sine of `x` in radians. |
| `arcsinDegrees` | `x` (decimal) | `decimal` | Returns the arc sine of `x` in degrees. |
| `arccosRadians` | `x` (decimal) | `decimal` | Returns the arc cosine of `x` in radians. |
| `arccosDegrees` | `x` (decimal) | `decimal` | Returns the arc cosine of `x` in degrees. |
| `arctanRadians` | `x` (decimal) | `decimal` | Returns the arc tangent of `x` in radians. |
| `arctanDegrees` | `x` (decimal) | `decimal` | Returns the arc tangent of `x` in degrees. |

### Numerical Utilities

| Function | Parameters | Return Type | Description |
|:---|:---|:---|:---|
| `isPrime` | `x` (integer) | `boolean` | Returns `true` if `x` is a prime number, `false` otherwise. |
| `factorial` | `x` (integer) | `integer` | Returns the factorial of `x` (x!). |
| `hypotenuse` | `side1` (decimal), `side2` (decimal) | `decimal` | Returns the hypotenuse of a right triangle with sides `side1` and `side2`. |
| `lerp` | `begin` (decimal), `end` (decimal), `t` (decimal) | `decimal` | Returns the linear interpolation between `begin` and `end` at parameter `t` (0.0 to 1.0). |
| `approximatelyEqual` | `x` (decimal), `y` (decimal), `error` (decimal) | `boolean` | Returns `true` if `x` and `y` are approximately equal within the specified error margin (`\|x-y\| <= error`). |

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