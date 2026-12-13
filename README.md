# PanamaMatrix – Off-Heap Quantitative Pricing Engine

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
│
├── src/
│   ├── main/
│   │   └── java/com/panamamatrix/
│   │       ├── memory/
│   │       │   ├── OffHeapMemoryManager.java
│   │       │   ├── example/
│   │       │   ├── market/
│   │       │   └── options/
│   │       │
│   │       └── pricing/
│   │
│   └── test/
│       └── java/com/panamamatrix/
│           └── memory/
│               ├── benchmark/
│               ├── example/
│               ├── market/
│               └── options/
│
├── docs/
│   └── PERSON1_INTEGRATION_GUIDE.md
│
├── pom.xml
└── README.md
```

## Core Modules

### 1. Off-Heap Memory Management

Provides reusable native memory management infrastructure using Java Project Panama.

Responsibilities:
- Native memory allocation.
- Memory read and write operations.
- Memory lifecycle management.
- Safe resource cleanup.
- Reusable memory infrastructure for other modules.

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
mvn clean test
```

### Run the Application

Application entry points and execution commands will be documented as the pricing and integration modules are completed.

## Testing

The Person 1 Off-Heap Memory Management module includes automated tests covering:

- Core off-heap memory allocation and management.
- Primitive data read, write, and update operations.
- Double, integer, and float data support.
- Memory alignment and boundary validation.
- Memory lifecycle management and resource cleanup.
- Float-specific operations with corresponding JUnit tests.

**Build Verification:**
- Java 25 compilation.
- Maven clean compile.
- Compiler warnings treated as errors using `-Xlint:all -Werror`.

**Additional Verification:**

A standalone 2 GiB native memory allocation verification is used to validate large memory allocation, read/write operations across different memory offsets, and memory accessibility after Arena closure.

## Team Contributions

The project is developed collaboratively, with responsibilities divided across individual modules.

| Contributor | Responsibility |
|---|---|
| Person 1 | Off-Heap Memory Management |
| Other contributors | Assigned quantitative engine modules |

### Person 1 – Off-Heap Memory Management

Responsible for developing the off-heap memory management infrastructure using Java 25 and Project Panama's Foreign Function & Memory (FFM) API.

**Implementation Highlights:**

- Native memory allocation using `Arena` and `MemorySegment`.
- Primitive data support for `double`, `int`, `long`, and `float`.
- Read, write, and update operations for primitive data types.
- Memory alignment and boundary validation.
- Memory lifecycle management and safe resource cleanup.
- Float-specific memory operations with corresponding JUnit tests.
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

**PanamaMatrix – Exploring High-Performance Financial Computing with Modern Java.**
