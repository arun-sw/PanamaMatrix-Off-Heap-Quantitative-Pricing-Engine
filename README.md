Financial Calculations Module

1. Overview

The Financial Calculations module is responsible for implementing financial option pricing models and calculating option sensitivities as part of the PanamaMatrix – Off-Heap Quantitative Pricing Engine.

This module uses Java 25 to perform accurate financial calculations using analytical and simulation-based approaches.

2. Technologies Used

- Java 25
- Core Java
- Black-Scholes Model
- Monte Carlo Simulation
- Java Math API
- JUnit 5

3. Key Features

Black-Scholes Model

- Calculate European Call option prices.
- Calculate European Put option prices.
- Process financial inputs such as stock price, strike price, time to expiry, interest rate, and volatility.

Monte Carlo Simulation

- Generate multiple possible future stock-price scenarios.
- Calculate option payoffs.
- Estimate option prices using simulation results.

Option Greeks

Calculate the four major option sensitivities:

- Delta: Sensitivity to changes in stock price.
- Gamma: Sensitivity of Delta to stock price.
- Vega: Sensitivity to changes in volatility.
- Theta: Sensitivity to the passage of time.

4. Main Components

Component| Responsibility
"BlackScholesService"| Call and Put option pricing
"MonteCarloService"| Simulation-based option pricing
"OptionGreeks"| Greeks calculation
JUnit Tests| Validate calculation results

5. Input Parameters

- Current Stock Price (S)
- Strike Price (K)
- Time to Expiry (T)
- Risk-Free Interest Rate (r)
- Volatility (σ)
- Option Type (Call / Put)

6. Expected Output

The module is expected to return:

- European Call option price.
- European Put option price.
- Monte Carlo estimated option price.
- Delta, Gamma, Vega, and Theta values.

7. Testing

JUnit 5 will be used to validate pricing calculations, test different input values, and verify expected results.

8. Project Status

Status: In Progress

The module is being developed and tested before integration with the PanamaMatrix backend.

---

Module: Financial Calculations
Project: PanamaMatrix – Off-Heap Quantitative Pricing Engine
Assigned Role: Person 2
