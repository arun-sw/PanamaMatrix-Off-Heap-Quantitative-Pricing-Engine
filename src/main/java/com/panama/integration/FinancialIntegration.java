<<<<<<< HEAD

package com.panama.integration;

=======
package com.panama.integration;

//person 2

//wait for Person 2


>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
import com.panama.dto.PricingRequest;

public class FinancialIntegration {

<<<<<<< HEAD
=======
    // Contract for Person 2's financial module
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
    public interface FinancialEngine {

        double calculateCall(PricingRequest request);

        double calculatePut(PricingRequest request);

        double calculateMonteCarlo(PricingRequest request);
    }

    private final FinancialEngine financialEngine;

    public FinancialIntegration(FinancialEngine financialEngine) {
        this.financialEngine = financialEngine;
    }

<<<<<<< HEAD
=======
    // Call option calculation
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
    public double calculateCall(PricingRequest request) {
        return financialEngine.calculateCall(request);
    }

<<<<<<< HEAD
=======
    // Put option calculation
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
    public double calculatePut(PricingRequest request) {
        return financialEngine.calculatePut(request);
    }

<<<<<<< HEAD
    public double calculateMonteCarlo(PricingRequest request) {
        return financialEngine.calculateMonteCarlo(request);
    }
}
=======
    // Monte Carlo calculation
    public double calculateMonteCarlo(PricingRequest request) {
        return financialEngine.calculateMonteCarlo(request);
    }
}
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
