
package com.panama.dto;

public record MemoryResponse(

        String status,

        String message,

        int index,

        double value,

        int capacity,

        int storedSize,

        long allocatedBytes,

        long totalWrites,

        long totalReads,

        double utilization

) {
}

