package com.panamamatrix.memory.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.panamamatrix.memory.example.NseMarketDataIntegrationExample.IntegrationRunSummary;
import com.panamamatrix.memory.market.StockMetadata;
import com.panamamatrix.memory.options.OptionType;
import java.util.List;
import org.junit.jupiter.api.Test;

class NseMarketDataIntegrationExampleTest {

    @Test
    void shouldRunSimulatedNseIntegrationWorkflowAndReleaseMemory() {
        List<StockMetadata> stocks = NseMarketDataIntegrationExample.buildConfigurableStockList(25);
        IntegrationRunSummary summary = NseMarketDataIntegrationExample.run(stocks);

        assertEquals(25, summary.stockCount());
        assertEquals(1001, summary.relianceInitial().stockId());
        assertEquals(
                summary.relianceInitial().lastTradedPrice() + 18.50,
                summary.relianceUpdated().lastTradedPrice(),
                1e-9);
        assertEquals(25, summary.batchAfterPriceUpdate().size());
        assertEquals(25, summary.batchLastPricesReadBack().length);
        assertEquals(
                summary.batchAfterPriceUpdate().get(0).lastTradedPrice(),
                summary.batchLastPricesReadBack()[0],
                1e-9);
        assertEquals(OptionType.CALL, summary.callOptionReadBack().optionType());
        assertEquals(OptionType.PUT, summary.putOptionReadBack().optionType());
        assertTrue(summary.totalAllocatedBytes() > 0L);
        assertTrue(summary.releasedOnExit());
    }
}
