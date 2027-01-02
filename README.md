# PanamaMatrix-Off-Heap-Quantitative-Pricing-Engine
PanamaMatrix is a Java-based quantitative pricing engine that uses Project Panama for off-heap memory management and Java Vector API for high-performance SIMD calculations. The wider project targets Black-Scholes and Monte Carlo option pricing. The `Arun` branch supplies reusable numerical kernels for memory-efficient computation; it is not a complete pricing service.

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

The native bridge also accepts caller-owned off-heap inputs via
`NativeMathEngine.dot(leftSegment, rightSegment, count)`. This path passes the
buffers directly to C without copying. Use live, float-aligned native segments
with at least `count` native-order floats per input. The caller keeps ownership
and must not modify or close the buffers during the call. The array overload
still works and copies its input into native buffers.

The native scale kernel also supports a zero-copy overload,
`NativeMathEngine.scale(inputSegment, outputSegment, count, factor)`, for
repeated batches without allocating a new array. The output buffer must be
writable and have space for `count` floats; both buffers must be live,
float-aligned native segments. Exact in-place scaling is supported, but
partially overlapping used ranges are rejected. Only the first `count`
floats are written. For example:

```java
try (var arena = java.lang.foreign.Arena.ofConfined();
     var engine = new com.panamamatrix.nativebridge.NativeMathEngine(libraryPath)) {
    var layout = java.lang.foreign.ValueLayout.JAVA_FLOAT;
    var input = arena.allocateFrom(layout, 2f, -4f, 7f);
    var output = arena.allocate(layout, 3);
    engine.scale(input.asReadOnly(), output, 3, -2f);
    // output contains -4f, 8f, -14f; input is unchanged.
    engine.scale(output, output, 3, 0.5f); // exact in-place scaling
}
```

As with native dot, the caller owns both buffers and must keep them alive
and unmodified by other threads throughout the call.

## Dot product benchmark (JMH)

The benchmark compares scalar Java, Java SIMD on arrays, and Java SIMD on
off-heap buffers at 1,024 and 1,000,003 floats per input. The larger case
also exercises the scalar tail when the input is not a multiple of the
vector width. All three use the same deterministic data; buffer allocation
and input copying happen before timing. Native C is checked by the parity
tests above, but is not timed in this benchmark.

Build and run with Java 25 and Maven (works from Bash or PowerShell):

```text
mvn clean package
java --add-modules=jdk.incubator.vector -jar target/PanamaMatrix-1.0.0.jar DotBenchmark
```

For a quick check that every benchmark runs (not a performance result):

```text
java --add-modules=jdk.incubator.vector -jar target/PanamaMatrix-1.0.0.jar DotBenchmark -wi 1 -i 1 -w 100ms -r 100ms -f 1 -foe true
```

Use the default warmup and measurement settings for comparisons. Report the
JDK, CPU, input size and units with any results; timings vary by machine.

## Native C transfer benchmark (JMH)

`NativeTransferBenchmark` compares two Java FFM calls to the **same C dot
product kernel** with identical deterministic input data. It isolates whether
reusing already-allocated native buffers avoids the per-call transfer cost:

- `copyArrays`: each invocation allocates native memory and copies both Java
  arrays before calling C.
- `reuseOffHeap`: allocates and populates the buffers once during trial setup,
  then passes their addresses directly to C on each invocation.

Both routes are checked for identical results during trial setup. The benchmark
runs at 1,024 and 1,000,003 floats per input, reports average microseconds per
operation, and releases the native buffers and library after each trial.

Build and run with Java 25, Maven and a C compiler on Linux:

```sh
mvn clean package
./scripts/build-native.sh
java --add-modules=jdk.incubator.vector -jar target/PanamaMatrix-1.0.0.jar NativeTransferBenchmark -p libraryPath=target/native/libpanama_math.so -foe true
```

On Windows PowerShell:

```powershell
mvn clean package
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\build-native.ps1
java --add-modules=jdk.incubator.vector -jar target/PanamaMatrix-1.0.0.jar NativeTransferBenchmark -p libraryPath=target/native/panama_math.dll -foe true
```

On macOS use `target/native/libpanama_math.dylib`. For a smoke check, append
`-wi 1 -i 1 -w 100ms -r 100ms -f 1` to the benchmark command.
Use the default longer measurements for comparing performance. This comparison
does not include the cost of initially filling the reused buffers and does not
establish a universal speedup or measure option-pricing throughput.

## Integration and verification

The scalar, SIMD and C implementations expose math kernels rather than a
standalone option pricing service. A teammate can integrate them by calling
`ScalarMathEngine.dot(float[], float[])`, `VectorMathEngine.dot(float[], float[])`,
or `OffHeapVectorEngine.dot(MemorySegment, MemorySegment, long)`. For native C,
construct one `NativeMathEngine` with the compiled library path, use
`dot(MemorySegment, MemorySegment, int)` for existing native buffers, and close
the engine when finished. Native access must be enabled for the JVM. Use
try-with-resources for the engine and any arenas your code owns.

For a clean build with native integration tests enabled, run from the repo root
with Java 25, Maven and a C compiler installed. Set JAVA_HOME to the JDK 25
directory and make its bin directory available on PATH.

Linux/macOS:

```sh
./scripts/verify-all.sh
./scripts/verify-all.sh --smoke
```

Windows PowerShell (GCC/MSYS2 on PATH):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-all.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-all.ps1 -Smoke
```

Both scripts clean first, compile the platform library, and then verify the
Maven project using the native library path. The optional smoke flag also
runs both JMH benchmark suites with short iterations. Confirm that the test
summary reports zero failures, errors, and skipped tests. Fractional input
tests compare all five call paths against a double-precision reference with
a fixture-specific tolerance; they are not a guarantee of pricing accuracy.
The benchmark smoke commands check execution only, not meaningful performance.

## Choosing the math implementation

| Input and use case | Implementation |
| --- | --- |
| Small Java arrays or a reference calculation | `ScalarMathEngine.dot(left, right)` |
| Java arrays with SIMD processing | `VectorMathEngine.dot(left, right)` |
| Buffers already allocated outside the Java heap | `OffHeapVectorEngine.dot(leftSegment, rightSegment, count)` |
| Calling the C kernel with those same native buffers | `NativeMathEngine.dot(leftSegment, rightSegment, count)` |

Use the array overload of the native engine when convenience matters more than
buffer reuse. For repeated native calls, keep one engine open and allocate the
input segments once. The engine serializes calls on each instance; separate
benchmark results are needed before making claims about concurrent throughput.

### Example: sharing one pair of buffers between Java and C

Inside an application using Java 25:

```java
import java.lang.foreign.Arena;
import java.nio.file.Path;
import com.panamamatrix.nativebridge.NativeMathEngine;
import com.panamamatrix.vector.OffHeapVectorEngine;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;

// On Linux, use target/native/libpanama_math.so.
// On macOS, use target/native/libpanama_math.dylib.
try (var arena = Arena.ofConfined();
     var engine = new NativeMathEngine(Path.of("target/native/panama_math.dll"))) {
    var left = arena.allocateFrom(JAVA_FLOAT, new float[]{1f, 2f, 3f});
    var right = arena.allocateFrom(JAVA_FLOAT, new float[]{4f, 5f, 6f});

    float javaResult = OffHeapVectorEngine.dot(left, right, 3);
    float cResult = engine.dot(left, right, 3);

    System.out.printf("Java SIMD: %.1f, native C: %.1f%n", javaResult, cResult);
    // Expected: Java SIMD: 32.0, native C: 32.0
}
```

Launch the application with both JVM options:
`--add-modules=jdk.incubator.vector --enable-native-access=ALL-UNNAMED`.
Only access confined segments from the thread that allocated them, and keep
the arena open until every calculation using its buffers has returned. This
three-element example shows correct use of the API, not SIMD throughput.


### Numerical kernel handoff checklist

Use the following matrix when wiring a pricing or market-data module into the
math layer. The off-heap operations write only the requested output prefix;
the array operations return a new array.

| Operation | Scalar arrays | SIMD arrays | Off-heap SIMD | Native C bridge |
| --- | --- | --- | --- | --- |
| Elementwise addition | Yes | Yes | Yes | No (scalar double addition only) |
| Elementwise subtraction | Yes | Yes | No | No |
| Elementwise multiplication | Yes | Yes | Yes | No |
| Elementwise division | Yes | Yes | No | No |
| Scaling by a float | Yes | Yes | Yes | Yes (array overload) |
| Dot product | Yes | Yes | Yes | Yes (array or native segment overload) |

Before connecting an upper-layer service:

1. Validate that paired arrays have equal lengths. For native segments, count
   **float elements**, not bytes; pass at least `count * Float.BYTES` bytes
   of live native-order storage, with a float-aligned starting address.
2. Allocate shared inputs in `Arena.ofShared()` when worker threads must
   read them. Confined segments belong to the allocating thread. Keep all
   inputs alive and unchanged until calculations return. Use a separate
   writable, non-overlapping output segment for elementwise operations.
3. Reuse one `NativeMathEngine` while a batch is running and close it after
   all workers have completed. Closing it does not close caller-owned
   segments. The native dot count is an `int`; partition larger datasets
   into bounded batches rather than narrowing a large `long` count.
4. Check results against a trusted baseline before benchmarking. The
   kernels use single-precision floats, and reduction order varies. For
   sensitive financial calculations choose a reference precision and an
   error tolerance justified by the pricing model; avoid assuming bitwise
   equality or using SIMD timings as an accuracy guarantee.

#### Small integration fixture

Use `left = [2, -4, 7]` and `right = [3, -1, 5]` as an initial
smoke-test fixture. Expected results (exact for these simple inputs):

| Calculation | Expected output |
| --- | --- |
| Dot product | 45 |
| Addition | [5, -5, 12] |
| Multiplication | [6, 4, 35] |
| Scale left by -2 | [-4, 8, -14] |

Repeat with a zero-length input, eight floats (one 256-bit off-heap SIMD
block), nine floats (block plus scalar tail), and a large deterministic
fixture. Check input preservation and output guard values beyond the
requested count. The existing native integration tests also exercise a
shared engine from different threads and reject confined input accessed by
the wrong thread.

Run the relevant platform verification script above before a teammate
integrates the module. Record the commit SHA, OS, JDK, native compiler,
test totals (including skips), and—only if measured—benchmark configuration
and results. The math kernels alone do not implement option pricing,
market-data ingestion, or the Spring Boot API.

### Troubleshooting

| Symptom | Check |
| --- | --- |
| Maven reports an unsupported release or class version | Check `java -version` and `mvn -version`; both must use JDK 25. |
| PowerShell cannot find GCC | Add the MSYS2 toolchain's bin directory to PATH or pass `-Compiler` to the native build script. |
| Native library not found | Run the platform build script and pass the actual generated library path. Rebuild after `mvn clean`. |
| Native tests are skipped | Run the full verification script so Maven receives `panama.native.path`. |
| Missing native symbol | Rebuild the library from this branch; do not reuse an unrelated or older DLL. |
| Invalid or undersized segment | Check that the count is in floats, not bytes, and that each live native segment contains at least count × 4 bytes. |
| Small differences between calculations | Compare with a suitable tolerance; scalar, SIMD and C may accumulate float products in different orders. |
