PanamaMatrix – Off-Heap Quantitative Pricing Engine

Project Overview

PanamaMatrix is a Java 25-based quantitative pricing engine designed to perform financial calculations using modern Java technologies. It combines financial pricing models, off-heap memory management, vector computation, and backend API integration.

Objectives

- Calculate European Call and Put option prices.
- Implement Black-Scholes and Monte Carlo models.
- Calculate option Greeks.
- Explore efficient off-heap memory management.
- Improve numerical computations using the Java Vector API.
- Integrate Java with native C functions.
- Develop REST APIs using Spring Boot.

Technologies Used

- Java 25
- Project Panama (FFM API)
- Arena API and MemorySegment API
- Java Vector API
- C Programming
- Black-Scholes Model
- Monte Carlo Simulation
- Spring Boot and REST APIs
- Maven and JUnit
- Postman and JMH

Project Modules

1. Project Panama & Off-Heap Memory

Person 1

- Develop "OffHeapMemoryManager".
- Allocate and manage native memory.
- Store, retrieve, and update financial data.
- Implement safe memory cleanup.

2. Financial Calculations

Person 2

- Develop "BlackScholesService".
- Implement Call and Put option pricing.
- Develop Monte Carlo simulation.
- Calculate Delta, Gamma, Vega, and Theta.
- Perform unit testing using JUnit.

3. Vector API & Native C Integration

Person 3

- Develop "VectorMathEngine".
- Implement vector addition and multiplication.
- Compare normal and vectorized calculations.
- Integrate native C functions with Java.

4. Spring Boot Backend & API Integration

Person 4

- Develop the Spring Boot application.
- Create REST APIs for financial pricing.
- Integrate the calculation modules.
- Test APIs using Postman.
- Perform performance benchmarking using JMH.

System Workflow

1. Receive financial input data.
2. Process pricing requests through the backend.
3. Perform financial calculations.
4. Utilize memory management and vector computation modules where required.
5. Return pricing results through REST APIs.
6. Test and validate application performance.

Expected Outcome

A modular Java-based quantitative pricing engine that combines financial calculations, optimized numerical processing, native memory management, and backend API integration.

Development Status

Status: In Progress

Individual modules are being developed and tested before final integration.

---

PanamaMatrix – Quantitative Finance Meets High-Performance Java Computing.
