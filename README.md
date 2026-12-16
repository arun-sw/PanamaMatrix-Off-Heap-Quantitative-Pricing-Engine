# PanamaMatrix — Off-Heap Quantitative Pricing Engine

**A high-performance quantitative finance engine built with Java Project Panama and the Java Vector API.**

PanamaMatrix is a Java-based quantitative pricing engine designed to explore high-performance financial computing through native memory management and SIMD (Single Instruction, Multiple Data) processing.

The project leverages **Java Project Panama (Foreign Function & Memory API)** for efficient off-heap memory operations and the **Java Vector API** for parallel numerical computation.

It focuses on developing optimized infrastructure for financial market data processing, derivatives pricing, and computational performance.

---

## Key Features

- **Off-Heap Memory Management:** Native memory allocation and access using Java's Foreign Function & Memory API.
- **Market Data Storage:** Off-heap storage structures for financial market data.
- **Options Data Management:** Specialized storage for financial options data.
- **Quantitative Pricing:** Black-Scholes option pricing model.
- **Monte Carlo Simulation:** Simulation-based quantitative pricing.
- **SIMD Computing:** Vectorized numerical operations using the Java Vector API.
- **Performance Benchmarking:** Evaluate memory and computational performance.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 25 | Core programming language |
| Project Panama | Native memory management |
| Foreign Function & Memory API | Off-heap memory operations |
| Java Vector API | SIMD computation |
| Maven | Build and dependency management |
| JUnit | Unit testing |
| JMH | Performance benchmarking |

## Project Architecture

```text
PanamaMatrix/
├── src/
│   ├── main/
│   │   └── java/com/panamamatrix/
│   │       └── memory/
│   │           ├── OffHeapMemoryManager.java
│   │           ├── example/
│   │           ├── market/
│   │           ├── options/
│   │           └── verify/
│   └── test/
│       └── java/com/panamamatrix/
│           └── memory/
│               ├── benchmark/
│               ├── example/
│               ├── market/
│               └── options/
├── docs/
│   └── PERSON1_INTEGRATION_GUIDE.md
├── pom.xml
└── README.md
```

## Core Modules

### 1. Off-Heap Memory Management

Provides reusable native memory management infrastructure using Java Project Panama.

Responsibilities:
- Native memory allocation via `Arena`/`MemorySegment` (confined or shared scope).
- Primitive read, write, and in-place update operations for `double`, `float`, `int`, and `long`.
- Indexed element access and bulk array transfers (`MemorySegment.copy`-backed).
- Memory alignment, bounds validation, and manager/segment ownership checks.
- Deterministic memory lifecycle management and safe cleanup (`AutoCloseable`/`close()`).

### 2. Market Data Management

Provides off-heap storage for financial market data.

Includes:
- Market data records.
- Stock metadata.
- Off-heap market data storage.
- NSE market data integration example.

### 3. Options Data Management

Provides memory-efficient storage structures for financial options data.

Includes:
- Option data records.
- Option type management.
- Off-heap options storage.

### 4. Quantitative Pricing Engine

The project's quantitative computing scope includes:

- Black-Scholes option pricing.
- Monte Carlo simulations.
- SIMD-based numerical computation.

## Build and Run

### Prerequisites

- JDK 25
- Apache Maven 3.9+
- Git

### Clone the Repository

```bash
git clone https://github.com/arun-sw/PanamaMatrix-Off-Heap-Quantitative-Pricing-Engine.git
cd PanamaMatrix-Off-Heap-Quantitative-Pricing-Engine
```

### Build the Project

```bash
mvn clean compile
```

### Run Tests

```bash
mvn -B clean verify
```

This runs the Maven build, compiler lint checks (`-Xlint:all -Werror` for main sources), and the JUnit 5 test suite. The standalone 2 GiB verification program is **not** part of this Maven test run (see below).

### Run the Application

Application entry points and execution commands will be documented as the pricing and integration modules are completed.

## Testing

The Person 1 Off-Heap Memory Management module includes automated JUnit 5 tests covering:

- Core off-heap memory allocation and manager lifecycle.
- Primitive read, write, and update operations for `double`, `int`, `long`, and `float`.
- Float-specific operations: `allocateFloats`, offset-based `writeFloat`/`readFloat`/`updateFloat`, indexed float access, and bulk float array read/write.
- Indexed access and bulk primitive transfers.
- Alignment, bounds/range validation, foreign-segment rejection, and post-close access failures.
- Confined/shared arena behavior.

**Build Verification:**
- Java 25 compilation.
- Maven clean verify.
- Compiler warnings treated as errors using `-Xlint:all -Werror`.

## Standalone 2 GiB Native Memory Verification

`TwoGiBAllocationVerify` (`com.panamamatrix.memory.verify.TwoGiBAllocationVerify`) is a **standalone Java `main` program**, not a JUnit test. It is intentionally located under `src/main/java` and is **not automatically executed by Maven Surefire** during `mvn test` or `mvn -B clean verify`.

What it verifies:
- Allocates exactly 2 GiB (2,147,483,648 bytes) of native off-heap memory using Panama `Arena`/`MemorySegment`.
- Writes and reads `double` values at the beginning, middle, and end offsets.
- Re-verifies all three offsets to detect aliasing/corruption.
- Closes the Arena and confirms post-close access fails with `IllegalStateException`.

Run it manually after compiling (ensure the machine has enough available native memory):

```powershell
mvn -B -DskipTests compile
java -cp target\classes com.panamamatrix.memory.verify.TwoGiBAllocationVerify
```

The program prints `[PASS]`/`[FAIL]` per step, prints an overall result, and exits with code `1` on failure.

## Team Contributions

The project is developed collaboratively, with responsibilities divided across individual modules.

| Contributor | Responsibility |
|---|---|
| Person 1 | Off-Heap Memory Management |
| Other contributors | Assigned quantitative engine modules |

### Person 1 — Off-Heap Memory Management

Responsible for developing the off-heap memory management infrastructure using Java 25 and Project Panama's Foreign Function & Memory (FFM) API.

**Implementation Highlights:**

- Native memory allocation using `Arena` and `MemorySegment` (confined/shared scopes).
- Primitive data support for `double`, `float`, `int`, and `long`.
- Read, write, and in-place update operations for supported primitive types (offset-based and indexed).
- Bulk primitive array transfers and zero-copy slicing for downstream consumers.
- Memory alignment and bounds validation.
- Memory lifecycle management and safe resource cleanup.
- Float-specific memory operations (allocation, scalar/indexed read-write-update, bulk float transfers) with corresponding JUnit tests.
- Reusable memory infrastructure for financial market data and options storage components.

**Technologies:**
- Java 25
- Project Panama
- Foreign Function & Memory API
- Arena API
- MemorySegment
- JUnit

## Project Goals

1. Explore modern Java native memory capabilities.
2. Reduce reliance on conventional heap-based data storage.
3. Develop efficient financial market data structures.
4. Implement high-performance quantitative pricing algorithms.
5. Evaluate computational performance through benchmarking.

## License

Add the project's agreed license here.

-----

**PanamaMatrix — Exploring High-Performance Financial Computing with Modern Java.**
