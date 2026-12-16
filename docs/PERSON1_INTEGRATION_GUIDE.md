# PanamaMatrix — Person 1 Integration Guide (Off-Heap Memory)

**Branch**: `feature/person1-offheap-memory`  
**Java**: 25 (Project Panama FFM API in `java.base`)  
**Person 1 modules**:
- `com.panamamatrix.memory.OffHeapMemoryManager` (core off-heap memory manager)
- `com.panamamatrix.memory.market.*` (`MarketDataOffHeapStore`, `MarketDataRecord`, `StockMetadata`)
- `com.panamamatrix.memory.options.*` (`OptionsDataOffHeapStore`, `OptionDataRecord`, `OptionType`)
- `com.panamamatrix.memory.example.*` (integration examples)
- `com.panamamatrix.memory.verify.TwoGiBAllocationVerify` (standalone 2 GiB verification program; **not** a JUnit test)

---

## 1. What Person 1 Provides

Person 1 owns the native-memory foundation used by the rest of PanamaMatrix:

1. **`OffHeapMemoryManager`** wraps a Panama `Arena` and a set of validated allocation/access helpers over `MemorySegment`/`ValueLayout`. It is the only place that should manage raw off-heap allocation, alignment, bounds checks, and cleanup for Person 1-owned memory.
2. **`MarketDataOffHeapStore`** stores NSE metadata on the heap and numerical market-data columns in 64-byte aligned off-heap `MemorySegment`s.
3. **`OptionsDataOffHeapStore`** stores option contract inputs and pricing/Greeks outputs in 64-byte aligned off-heap `MemorySegment`s.

The store-level integration contracts for other team members remain below (sections 4–6). This section documents the **`OffHeapMemoryManager` API** that Person 1 exposes directly.

---

## 2. `OffHeapMemoryManager` API (Core)

### 2.1 Arena lifecycle, ownership, and cleanup

- **Arena ownership**: each `OffHeapMemoryManager` owns exactly one Panama `Arena` created at construction time.
  - `AllocationScope.CONFINED` -> `Arena.ofConfined()` (single-thread owner).
  - `AllocationScope.SHARED` -> `Arena.ofShared()` (multi-thread access).
- **Scope selection**:
  - `OffHeapMemoryManager.confined()` / `new OffHeapMemoryManager(...)` for single-threaded use.
  - `OffHeapMemoryManager.shared()` / `new OffHeapMemoryManager(AllocationScope.SHARED, ...)` for multi-threaded use over disjoint offsets.
- **Primary segment**: constructors/factories with an initial size allocate a *primary* segment. `allocate(...)` also sets the primary segment on the first allocation if none exists. Primary-segment convenience methods (`writeDouble(offset, ...)`, `slice(...)`, etc.) operate on that primary segment.
- **Cleanup**: call `close()` (or use try-with-resources). `close()` closes the Arena, marks the manager closed, and clears the primary-segment reference. It is **idempotent**.
- **Post-close behavior**: any allocation/access after close throws `IllegalStateException` ("OffHeapMemoryManager is closed..."). For confined arenas, `close()` must be called by the owning thread (Panama enforces this).
- **Reallocation note**: `reallocatePrimary(newByteSize, preserveContents)` allocates a new segment and makes it primary; it may copy overlapping bytes. Previously allocated segments remain valid until the Arena is closed (Panama arena lifetime model).

### 2.2 Allocation APIs

| API | Purpose |
|---|---|
| `allocate(byteSize)` / `allocate(byteSize, byteAlignment)` | Allocate a zero-initialized native segment (default 8-byte alignment). |
| `allocateDoubles(elementCount[, byteAlignment])` | Allocate `elementCount * 8` bytes for `double` values. |
| `allocateFloats(elementCount[, byteAlignment])` | Allocate `elementCount * 4` bytes for `float` values. |
| `allocateInts(elementCount[, byteAlignment])` | Allocate `elementCount * 4` bytes for `int` values. |
| `allocateLongs(elementCount[, byteAlignment])` | Allocate `elementCount * 8` bytes for `long` values. |
| `allocateRecords(recordCount, recordStrideBytes[, byteAlignment])` | Allocate fixed-stride record storage (`recordCount * recordStrideBytes`). |
| `reallocatePrimary(newByteSize, preserveContents)` | Allocate a new primary segment and optionally preserve existing bytes. |

Constants:
- `DEFAULT_ALIGNMENT = 8` bytes
- `CACHE_LINE_ALIGNMENT = 64` bytes (useful for cache-line/SIMD-friendly layouts)

### 2.3 Read / write / update APIs (scalar)

All scalar operations use native-order `ValueLayout`s and validate that the manager is open, the segment belongs to this manager, the offset is in bounds, and the offset/address is naturally aligned.

- **Double**: `writeDouble`, `readDouble`, `updateDouble` (primary-segment and `(segment, offset, ...)` overloads)
- **Float**: `writeFloat`, `readFloat`, `updateFloat` (primary-segment and `(segment, offset, ...)` overloads)
- **Int**: `writeInt`, `readInt`, `updateInt`
- **Long**: `writeLong`, `readLong`, `updateLong`

`update*` is an in-place validated write (same semantics/validation as `write*`).

### 2.4 Indexed access APIs

Indexed access computes `index * ValueLayout.<TYPE>.byteSize()` with overflow checks and then performs the same validated access:

- `writeDoubleAtIndex` / `readDoubleAtIndex`
- `writeFloatAtIndex` / `readFloatAtIndex`
- `writeIntAtIndex` / `readIntAtIndex`
- `writeLongAtIndex` / `readLongAtIndex`

### 2.5 Bulk array operations

Bulk methods use `MemorySegment.copy` (no per-element Java boxing) and validate array ranges, bounds, and alignment:

- Doubles: `writeDoubles(segment, offset, src[, srcIndex, len])`, `readDoubles(segment, offset, dst[, dstIndex, len])`
- Floats: `writeFloats(segment, offset, src[, srcIndex, len])`, `readFloats(segment, offset, dst[, dstIndex, len])`
- Ints: `writeInts(...)`, `readInts(...)`
- Longs: `writeLongs(...)`, `readLongs(...)`

Other utilities: `copySegment(...)`, `zeroMemory(...)`, `slice(...)`, `alignUp(...)`, `recordByteOffset(...)`.

### 2.6 Bounds validation, alignment, and memory-safety rules

- **Closed-state guard**: all operations check manager/arena liveness; closed manager -> `IllegalStateException`.
- **Ownership guard**: segment must be non-null, alive, and belong to this manager's arena scope; foreign segments -> `IllegalArgumentException`.
- **Bounds checks**: negative offsets, overflow past segment size, and invalid slice/copy ranges throw `IndexOutOfBoundsException` with details.
- **Alignment checks**: offsets must satisfy the value layout's natural alignment and the actual segment address alignment; misalignment -> `IllegalArgumentException`. Allocation alignments must be positive powers of two and >= the type's natural alignment.
- **Size/range checks**: non-positive sizes/counts, invalid array ranges, and arithmetic overflow throw `IllegalArgumentException` / `IndexOutOfBoundsException` as appropriate.
- **Thread safety**:
  - `CONFINED`: manager/arena access is confined to the owning thread (Panama enforces; cross-thread access/close raises `WrongThreadException`).
  - `SHARED`: allocation accounting and close are thread-safe. Concurrent reads/writes are safe only for **disjoint** offsets/slices; overlapping writes require external synchronization (plain MemorySegment accesses are non-atomic).

---

## 3. Java Usage Examples

### 3.1 Confined manager: allocate, write/read/update, cleanup

```java
import com.panamamatrix.memory.OffHeapMemoryManager;
import java.lang.foreign.MemorySegment;

try (OffHeapMemoryManager memory = OffHeapMemoryManager.confined(64L)) { // 64-byte primary segment
    memory.writeDouble(0L, 152.75);      // price
    memory.writeInt(8L, 1_000);          // quantity
    memory.writeLong(16L, 1_715_000_000_000L); // epoch millis
    memory.updateDouble(0L, 153.10);     // in-place update

    double price = memory.readDouble(0L);
    int qty = memory.readInt(8L);
    long ts = memory.readLong(16L);
    // use values...
} // Arena closed here; native memory released
```

### 3.2 Float allocation, indexed access, and bulk operations

```java
import com.panamamatrix.memory.OffHeapMemoryManager;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

try (OffHeapMemoryManager memory = OffHeapMemoryManager.confined()) {
    MemorySegment floats = memory.allocateFloats(6L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);

    // Indexed (element-based) access
    memory.writeFloatAtIndex(floats, 0L, 185.25f);
    memory.writeFloatAtIndex(floats, 1L, 186.00f);
    memory.updateFloat(floats, 1L * ValueLayout.JAVA_FLOAT.byteSize(), 186.50f);
    float first = memory.readFloatAtIndex(floats, 0L);

    // Bulk write/read (MemorySegment.copy-backed)
    float[] batch = {10.5f, 11.0f, 11.5f, 12.0f};
    memory.writeFloats(floats, 2L * Float.BYTES, batch); // write 4 values starting at index 2
    float[] readBack = new float[4];
    memory.readFloats(floats, 2L * Float.BYTES, readBack);

    // Partial bulk copy (source/destination ranges)
    float[] tail = new float[2];
    memory.readFloats(floats, 4L * Float.BYTES, tail, 0, 2); // reads 11.5f, 12.0f
}
```

### 3.3 Shared manager for disjoint worker slices (zero-copy)

```java
import com.panamamatrix.memory.OffHeapMemoryManager;
import java.lang.foreign.MemorySegment;

try (OffHeapMemoryManager memory = OffHeapMemoryManager.shared()) {
    MemorySegment prices = memory.allocateDoubles(1_000L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);

    // Worker A owns [0, 500), Worker B owns [500, 1000) - disjoint offsets, no overlap.
    MemorySegment workerASlice = memory.slice(prices, 0L, 500L * Double.BYTES);
    MemorySegment workerBSlice = memory.slice(prices, 500L * Double.BYTES, 500L * Double.BYTES);

    memory.writeDoubleAtIndex(workerASlice, 0L, 100.0);
    memory.writeDoubleAtIndex(workerBSlice, 0L, 200.0);
    // After workers finish: read results from `prices` (same backing memory).
}
```

### 3.4 Borrowing a shared manager across stores

```java
import com.panamamatrix.memory.OffHeapMemoryManager;
import com.panamamatrix.memory.market.MarketDataOffHeapStore;
import com.panamamatrix.memory.options.OptionsDataOffHeapStore;

try (OffHeapMemoryManager mm = OffHeapMemoryManager.shared();
     MarketDataOffHeapStore marketStore = new MarketDataOffHeapStore(mm, 100);
     OptionsDataOffHeapStore optionsStore = new OptionsDataOffHeapStore(mm, 100)) {
    // Stores borrow `mm`; closing stores marks them closed.
    // Closing `mm` releases the shared Arena/native memory.
}
```

---

## 4. Integration Contract for Person 2 (Black-Scholes, Monte Carlo & Greeks)

Person 2 does not need to manage `Arena`, byte offsets, or `ValueLayout` alignment when reading inputs or saving pricing/Greeks outputs:

- **Single-contract / batch inputs & results** via `OptionsDataOffHeapStore`:
  - Read inputs with `readRecord(index)` or individual getters (`readOptionType`, `readUnderlyingPrice`, `readStrikePrice`, `readVolatility`, `readRiskFreeRate`, `readTimeToMaturity`).
  - Write pricing outputs without overwriting contract inputs using `writePricingResults(index, price, delta, gamma, vega, theta, rho)` or `writePricingResultsBatch(startIndex, prices, deltas, gammas, vegas, thetas, rhos)`.
- **Monte Carlo simulation buffers**:
  - For single-threaded Monte Carlo, use `OffHeapMemoryManager.confined()` and `allocateDoubles(simulationCount, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT)`.
  - For multi-threaded Monte Carlo across worker threads, use `OffHeapMemoryManager.shared()` and assign each worker a **disjoint** index range or a zero-copy `manager.slice(segment, byteOffset, byteSize)`.

```java
try (OffHeapMemoryManager mm = OffHeapMemoryManager.shared();
     MarketDataOffHeapStore marketStore = new MarketDataOffHeapStore(mm, 100);
     OptionsDataOffHeapStore optionsStore = new OptionsDataOffHeapStore(mm, 100)) {

    double spot = marketStore.readLastTradedPrice(0);
    optionsStore.writeContractInputs(0, OptionType.CALL, spot, spot + 50.0, 0.22, 0.065, 0.25);

    MemorySegment mcPayoffs = mm.allocateDoubles(100_000L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
    // Worker threads write disjoint slices/indices of mcPayoffs...

    optionsStore.writePricingResults(0, computedPrice, delta, gamma, vega, theta, rho);
}
```

---

## 5. Integration Contract for Person 3 (Vector API & Native SIMD)

`MarketDataOffHeapStore` and `OptionsDataOffHeapStore` expose contiguous 64-byte cache-line aligned column segments for zero-copy `DoubleVector.fromMemorySegment(...)` / `intoMemorySegment(...)` usage:

- **Market Data columns**: `lastTradedPricesSegment()`, `previousClosesSegment()`, `percentageChangesSegment()`, `volumesSegment()`, `timestampsSegment()`, `stockIdsSegment()`.
- **Options columns**: `underlyingPricesSegment()`, `strikePricesSegment()`, `volatilitiesSegment()`, `riskFreeRatesSegment()`, `timesToMaturitySegment()`, `optionPricesSegment()`, `deltasSegment()`, `gammasSegment()`, `vegasSegment()`, `thetasSegment()`, `rhosSegment()`, `optionTypesSegment()`.

```java
VectorSpecies<Double> species = DoubleVector.SPECIES_PREFERRED;
ByteOrder order = ByteOrder.nativeOrder();

MemorySegment spots = optionsStore.underlyingPricesSegment();
MemorySegment strikes = optionsStore.strikePricesSegment();
MemorySegment pricesOut = optionsStore.optionPricesSegment();

int count = optionsStore.getCapacity();
int loopBound = species.loopBound(count);
int i = 0;
for (; i < loopBound; i += species.length()) {
    long offset = (long) i * Double.BYTES;
    DoubleVector sVec = DoubleVector.fromMemorySegment(species, spots, offset, order);
    DoubleVector kVec = DoubleVector.fromMemorySegment(species, strikes, offset, order);
    DoubleVector intrinsic = sVec.sub(kVec).max(DoubleVector.zero(species)); // replace with pricing math
    intrinsic.intoMemorySegment(pricesOut, offset, order);
}
for (; i < count; i++) {
    double s = optionsStore.readUnderlyingPrice(i);
    double k = optionsStore.readStrikePrice(i);
    optionsStore.getMemoryManager().writeDoubleAtIndex(pricesOut, i, Math.max(s - k, 0.0));
}
```

> **JDK 25 / Maven note for Person 3**: `jdk.incubator.vector` is an incubator module. Add `--add-modules jdk.incubator.vector` to compiler/runtime JVM flags when introducing Vector API code.

---

## 6. Integration Contract for Person 4 (Backend & REST API)

- **Startup**: create one `OffHeapMemoryManager` (use `SHARED` if request threads read while a feed thread updates disjoint slots) and register NSE equities via `registerStocks(List<StockMetadata>)`.
- **Lookup**: `findIndexBySymbol` / `getMetadataBySymbol` / `readBySymbol` / `readBatch(startIndex, count)`.
- **Ingestion**: `updateLastTradedPrice(...)` / `updateQuote(...)` / `updateLastTradedPricesBatch(...)`.
- **Shutdown**: close stores/manager in a shutdown hook or `@PreDestroy`.

```java
OffHeapMemoryManager memoryManager = OffHeapMemoryManager.shared();
MarketDataOffHeapStore marketStore = new MarketDataOffHeapStore(memoryManager, 2_500);
marketStore.registerStocks(nseStockMetadataList);

MarketDataRecord quote = marketStore.readBySymbol(symbol); // e.g. for GET /api/stocks/{symbol}
List<MarketDataRecord> page = marketStore.readBatch(0, 50); // paged endpoint

marketStore.close();
memoryManager.close();
```

---

## 7. Thread-Safety & Memory-Safety Rules

1. **`AllocationScope.CONFINED`**: single-thread access/close enforced by Panama (`WrongThreadException` on cross-thread misuse).
2. **`AllocationScope.SHARED`**: allocation accounting, store metadata registration, and `close()` are thread-safe. Concurrent numerical reads/writes are safe only on **disjoint** slot indices/offsets; overlapping writes require external synchronization.
3. **Validation**: negative/out-of-bounds indices/offsets throw `IndexOutOfBoundsException`; invalid sizes/alignments/foreign segments/range mismatches throw `IllegalArgumentException`; duplicate symbols, mismatched IDs, and `NaN`/`Infinity`/negative numeric inputs throw `IllegalArgumentException` where documented; post-close access throws `IllegalStateException`.
4. **Atomic batch validation**: bulk/batch store operations validate inputs before mutating native memory.

---

## 8. Build, Test & Standalone 2 GiB Verification (Windows PowerShell)

```powershell
# Full clean build + compiler lint checks + all JUnit tests
mvn -B clean verify

# Run the simulated NSE integration example
java -cp target\classes com.panamamatrix.memory.example.NseMarketDataIntegrationExample

# Run JMH benchmarks (after test-compile)
mvn -B -q dependency:build-classpath -DincludeScope=test "-Dmdep.outputFile=$env:TEMP\panama-cp.txt"
$cp = "target\test-classes;target\classes;" + (Get-Content "$env:TEMP\panama-cp.txt" -Raw).Trim()
java -cp $cp com.panamamatrix.memory.benchmark.OffHeapStorageJmhBenchmark
```

### Standalone 2 GiB verification (separate from Maven tests)

`TwoGiBAllocationVerify` is a **standalone** `main` program under `src/main/java` (package `com.panamamatrix.memory.verify`). It is **not** a JUnit test and is **not** executed by `mvn test` or `mvn -B clean verify`.

Run it manually after compilation (requires enough native memory available):

```powershell
mvn -B -DskipTests compile
java -cp target\classes com.panamamatrix.memory.verify.TwoGiBAllocationVerify
```

The program allocates exactly 2 GiB (2,147,483,648 bytes), verifies read/write at beginning/middle/end offsets, closes the Arena, and confirms post-close access fails with `IllegalStateException`. It prints `PASS`/`FAIL` per step and exits with code `1` on failure.
