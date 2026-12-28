
package com.panama.controller;

import com.panama.dto.MemoryResponse;
import com.panama.dto.MemoryWriteRequest;
import com.panama.integration.MemoryIntegration;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/memory")
public class MemoryController {

    private final MemoryIntegration memory;

    public MemoryController(MemoryIntegration memory) {
        this.memory = memory;
    }

    /**
     * Write one double value into off-heap memory.
     */
    @PostMapping("/write")
    public ResponseEntity<MemoryResponse> write(
            @RequestBody MemoryWriteRequest request) {

        memory.storeDouble(
                request.index(),
                request.value()
        );

        return ResponseEntity.ok(
                createResponse(
                        "SUCCESS",
                        "Value written successfully.",
                        request.index(),
                        request.value()
                )
        );
    }

    /**
     * Read one double value from off-heap memory.
     */
    @GetMapping("/read/{index}")
    public ResponseEntity<MemoryResponse> read(
            @PathVariable int index) {

        double value = memory.readFinancialData(index);

        return ResponseEntity.ok(
                createResponse(
                        "SUCCESS",
                        "Value read successfully.",
                        index,
                        value
                )
        );
    }

    /**
     * Write multiple values into off-heap memory.
     */
    @PostMapping("/batch")
    public ResponseEntity<MemoryResponse> writeBatch(
            @RequestBody double[] values) {

        memory.storeFinancialData(values);

        return ResponseEntity.ok(
                createResponse(
                        "SUCCESS",
                        "Batch values stored successfully.",
                        -1,
                        values.length
                )
        );
    }

    /**
     * Get off-heap memory statistics.
     */
    @GetMapping("/info")
    public ResponseEntity<MemoryResponse> info() {

        return ResponseEntity.ok(
                new MemoryResponse(
                        "SUCCESS",
                        "Memory information retrieved.",
                        -1,
                        0.0,
                        memory.getCapacity(),
                        memory.getStoredSize(),
                        memory.getAllocatedBytes(),
                        memory.getTotalWrites(),
                        memory.getTotalReads(),
                        memory.getMemoryUtilization()
                )
        );
    }

    /**
     * Clear off-heap memory.
     */
    @DeleteMapping("/clear")
    public ResponseEntity<MemoryResponse> clear() {

        memory.clear();

        return ResponseEntity.ok(
                createResponse(
                        "SUCCESS",
                        "Off-heap memory cleared.",
                        -1,
                        0.0
                )
        );
    }

    private MemoryResponse createResponse(
            String status,
            String message,
            int index,
            double value) {

        return new MemoryResponse(
                status,
                message,
                index,
                value,
                memory.getCapacity(),
                memory.getStoredSize(),
                memory.getAllocatedBytes(),
                memory.getTotalWrites(),
                memory.getTotalReads(),
                memory.getMemoryUtilization()
        );
    }
}
