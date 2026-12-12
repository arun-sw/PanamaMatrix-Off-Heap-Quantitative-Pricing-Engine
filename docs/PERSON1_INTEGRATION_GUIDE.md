# PanamaMatrix – Person 1 Integration Contract (Market Data & Options Off-Heap Storage)

**Branch**: `feature/person1-offheap-memory`  
**Java Version**: 25 (Project Panama FFM API in `java.base`)  
**Modules Owned by Person 1**:
- `com.panamamatrix.memory.OffHeapMemoryManager`
- `com.panamamatrix.memory.market.*` (`MarketDataOffHeapStore`, `MarketDataRecord`, `StockMetadata`)
- `com.panamamatrix.memory.options.*` (`OptionsDataOffHeapStore`, `OptionDataRecord`, `OptionType`)
- `com.panamamatrix.memory.example.*` (`FinancialOffHeapExample`, `NseMarketDataIntegrationExample`)

---

## 1. Architecture Summary

Person 1 provides a **columnar (Struct-of-Arrays) off-heap storage layer** built on `OffHeapMemoryManager`:

1. **`OffHeapMemoryManager`** owns a Panama `Arena` (`CONFINED` or `SHARED`), enforces bounds/alignment/lifecycle checks, and provides primitive, indexed, bulk array, and zero-copy `MemorySegment` slice operations.
2. **`MarketDataOffHeapStore`** keeps NSE stock symbols and company names (`StockMetadata`) in **Java heap memory** with thread-safe `stockId`/`symbol` <-> slot-index lookups, while storing all numerical fields (`stockId`, `lastTradedPrice`, `previousClose`, `volume`, `percentageChange`, `timestampEpochMillis`) in **64-byte cache-line aligned native `MemorySegment` columns**.
3. **`OptionsDataOffHeapStore`** stores `CALL` and `PUT` option contract inputs (`underlyingPrice`, `strikePrice`, `volatility`, `riskFreeRate`, `timeToMaturity`, `optionType`) and computed outputs (`optionPrice`, `delta`, `gamma`, `vega`, `theta`, `rho`) in **64-byte aligned native `MemorySegment` columns**.

> **Borrowing vs. Owning `OffHeapMemoryManager`**:
> - `MarketDataOffHeapStore.create(capacity)` / `OptionsDataOffHeapStore.create(capacity)` allocate and own an `OffHeapMemoryManager`; calling `store.close()` releases all native memory.
> - `new MarketDataOffHeapStore(memoryManager, capacity)` and `new OptionsDataOffHeapStore(memoryManager, capacity)` **borrow** a shared `OffHeapMemoryManager` so multiple stores share one `Arena` lifecycle; closing an individual store marks only that store closed until the caller closes `memoryManager`.

---

## 2. Integration Contract for Person 2 (Black-Scholes, Monte Carlo & Greeks)

Person 2 does not need to manage `Arena`, byte offsets, or `ValueLayout` alignment when reading inputs or saving pricing/Greeks outputs:

- **Single-contract / batch inputs & results** via `OptionsDataOffHeapStore`:
  - Read inputs with `readRecord(index)` or individual getters (`readOptionType`, `readUnderlyingPrice`, `readStrikePrice`, `readVolatility`, `readRiskFreeRate`, `readTimeToMaturity`).
  - Write pricing outputs without overwriting contract inputs using `writePricingResults(index, price, delta, gamma, vega, theta, rho)` or `writePricingResultsBatch(startIndex, prices, deltas, gammas, vegas, thetas, rhos)`.
- **Monte Carlo simulation buffers**:
  - For single-threaded Monte Carlo, use `OffHeapMemoryManager.confined()` and `allocateDoubles(simulationCount, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT)`.
  - For multi-threaded Monte Carlo across worker threads, use `OffHeapMemoryManager.shared()` and assign each worker a **disjoint** index range or a zero-copy `manager.slice(segment, byteOffset, byteSize)`.

### Person 2 Usage Example
```java
try (OffHeapMemoryManager mm = OffHeapMemoryManager.shared();
     MarketDataOffHeapStore marketStore = new MarketDataOffHeapStore(mm, 100);
     OptionsDataOffHeapStore optionsStore = new OptionsDataOffHeapStore(mm, 100)) {

    // 1. Read spot price stored by market feed
    double spot = marketStore.readLastTradedPrice(0);

    // 2. Store option contract inputs
    optionsStore.writeContractInputs(0, OptionType.CALL, spot, spot + 50.0, 0.22, 0.065, 0.25);

    // 3. Allocate a shared off-heap buffer for Monte Carlo terminal payoffs
    MemorySegment mcPayoffs = mm.allocateDoubles(100_000L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
    // Worker threads write disjoint slices/indices of mcPayoffs...

    // 4. Persist computed price & Greeks back into OptionsDataOffHeapStore
    optionsStore.writePricingResults(0, computedPrice, delta, gamma, vega, theta, rho);
}
```

---

## 3. Integration Contract for Person 3 (Vector API & Native SIMD)

Because `MarketDataOffHeapStore` and `OptionsDataOffHeapStore` store every numerical column in a contiguous **64-byte cache-line aligned** `MemorySegment`, Person 3 can load vectors directly with `DoubleVector.fromMemorySegment(...)` and write results with `intoMemorySegment(...)` without copying data to heap arrays:

- **Market Data Columns**: `lastTradedPricesSegment()`, `previousClosesSegment()`, `percentageChangesSegment()`, `volumesSegment()`, `timestampsSegment()`, `stockIdsSegment()`.
- **Options Columns**: `underlyingPricesSegment()`, `strikePricesSegment()`, `volatilitiesSegment()`, `riskFreeRatesSegment()`, `timesToMaturitySegment()`, `optionPricesSegment()`, `deltasSegment()`, `gammasSegment()`, `vegasSegment()`, `thetasSegment()`, `rhosSegment()`, `optionTypesSegment()`.

### Person 3 Usage Example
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
    // Replace with Black-Scholes / vectorized pricing math:
    DoubleVector intrinsic = sVec.sub(kVec).max(DoubleVector.zero(species));
    intrinsic.intoMemorySegment(pricesOut, offset, order);
}
for (; i < count; i++) {
    double s = optionsStore.readUnderlyingPrice(i);
    double k = optionsStore.readStrikePrice(i);
    optionsStore.getMemoryManager().writeDoubleAtIndex(pricesOut, i, Math.max(s - k, 0.0));
}
```
> **Maven / JDK 25 Note for Person 3**: `jdk.incubator.vector` is an incubator module in JDK 25. When adding Vector API classes to the project, add `--add-modules jdk.incubator.vector` to compiler/Surefire configuration and runtime JVM flags.

---

## 4. Integration Contract for Person 4 (Backend & REST API)

Person 4's service/controller layer can treat `MarketDataOffHeapStore` and `OptionsDataOffHeapStore` as bounded off-heap repositories:

- **Startup initialization**: Create a single `OffHeapMemoryManager` (use `AllocationScope.SHARED` if HTTP request threads read concurrently while a market-feed thread updates disjoint slots, or synchronize updates externally when updating overlapping slots) and register NSE equities via `registerStocks(List<StockMetadata>)`.
- **REST Lookup by Symbol or ID**:
  - `findIndexBySymbol(symbol)` / `getMetadataBySymbol(symbol)`
  - `readBySymbol(symbol)` -> returns immutable `MarketDataRecord`
  - `readBatch(startIndex, count)` -> returns `List<MarketDataRecord>` for paginated endpoints
- **Quote Ingestion**:
  - Single quote: `updateLastTradedPrice(slot, ltp, timestamp)` or `updateQuote(...)`
  - Batch feed: `updateLastTradedPricesBatch(startIndex, newPrices, newTimestamps)`
- **Shutdown**: Register `store.close()` / `memoryManager.close()` in a shutdown hook / Spring `@PreDestroy` so native memory is released cleanly.

### Person 4 Usage Example
```java
// Service initialization
OffHeapMemoryManager memoryManager = OffHeapMemoryManager.shared();
MarketDataOffHeapStore marketStore = new MarketDataOffHeapStore(memoryManager, 2_500);
marketStore.registerStocks(nseStockMetadataList);

// REST GET /api/stocks/{symbol}
StockMetadata meta = marketStore.getMetadataBySymbol(symbol)
        .orElseThrow(() -> new IllegalArgumentException("Unknown symbol: " + symbol));
MarketDataRecord quote = marketStore.readBySymbol(symbol);

// REST GET /api/stocks?offset=0&limit=50
List<MarketDataRecord> page = marketStore.readBatch(0, 50);

// Application shutdown
marketStore.close();
memoryManager.close();
```

---

## 5. Thread-Safety & Memory Safety Rules

1. **`AllocationScope.CONFINED`**: Enforces single-thread access and close (`WrongThreadException` on cross-thread access).
2. **`AllocationScope.SHARED`**: Allocation accounting, metadata registration (`registerStock` / `registerStocks`), and `close()` are thread-safe. Concurrent numerical reads/writes are safe **only on disjoint slot indices**; concurrent writes to the same slot index require external synchronization.
3. **Validation**: Negative/out-of-bounds indices throw `IndexOutOfBoundsException`; capacity overflow on metadata registration throws `IllegalStateException`; `NaN`/`Infinity`/negative prices/volumes/duplicate symbols/mismatched `stockId`s throw `IllegalArgumentException`; post-`close()` access throws `IllegalStateException`.
4. **Atomic batch validation**: `writeBatch(...)` and `registerStocks(...)` validate all indices, capacities, and records before mutating native memory.

---

## 6. Build, Test & Benchmark Commands (Windows PowerShell)

```powershell
# Run full clean build, compiler lint checks, and all 24 JUnit 5 tests
mvn -B clean verify

# Run the simulated NSE integration example
java -cp target\classes com.panamamatrix.memory.example.NseMarketDataIntegrationExample

# Run the JMH performance benchmarks (after mvn clean verify / mvn test-compile)
mvn -B -q dependency:build-classpath -DincludeScope=test "-Dmdep.outputFile=$env:TEMP\panama-cp.txt"
$cp = "target\test-classes;target\classes;" + (Get-Content "$env:TEMP\panama-cp.txt" -Raw).Trim()
java -cp $cp com.panamamatrix.memory.benchmark.OffHeapStorageJmhBenchmark
```
