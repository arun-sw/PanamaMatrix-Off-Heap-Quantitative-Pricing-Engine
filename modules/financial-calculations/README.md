# Financial Calculations Module

Part of the PanamaMatrix – Off-Heap Quantitative Pricing Engine.

## Overview

This module implements financial option pricing models and calculates option sensitivities using Java 25.

## Technologies

- Java 25
- Black-Scholes Model
- Monte Carlo Simulation
- Java Math API
- JUnit 5

## Features

1. European Call option pricing.
2. European Put option pricing.
3. Monte Carlo simulation.
4. Option Greeks calculation:
   - Delta
   - Gamma
   - Vega
   - Theta
5. Unit testing and validation.

## Main Components

| File | Responsibility |
|---|---|
| BlackScholesService.java | Call and Put pricing |
| MonteCarloService.java | Monte Carlo simulation |
| OptionGreeks.java | Greeks calculation |
| NormalDistribution.java | Normal distribution calculations |
| OptionType.java | Call and Put option types |

## Expected Output

A financial calculation module that returns option prices and Greeks for the PanamaMatrix application.

## Development Status

In Progress

**Assigned Module:** Person 2 – Financial Calculations
