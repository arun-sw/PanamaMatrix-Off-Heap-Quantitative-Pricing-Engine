# PanamaMatrix-Off-Heap-Quantitative-Pricing-Engine
PanamaMatrix is a Java-based quantitative pricing engine that uses Project Panama for off-heap memory management and Java Vector API for high-performance SIMD calculations. It implements Black-Scholes and Monte Carlo simulations for financial option pricing, focusing on memory optimization and computational performance.

## Dot product verification (Arun branch)

The math module supports scalar Java, Java Vector API on arrays, Vector API on
caller-owned off-heap memory, and native C via Java FFM. The parity suite checks
vector-width boundaries, partial segments, invalid inputs, and a dot product
with 1,000,000 floats per input across all four implementations. The large-input
test checks correctness, not speed. SIMD sums in a different order from scalar
code, so general floating-point inputs may require a tolerance.

With Java 25, Maven, and a C compiler, run on Linux:

```sh
./scripts/build-native.sh
mvn "-Dpanama.native.path=$PWD/target/native/libpanama_math.so" test
```

On macOS use `libpanama_math.dylib` in the Maven command. Omitting
`panama.native.path` skips the tests that require C.
