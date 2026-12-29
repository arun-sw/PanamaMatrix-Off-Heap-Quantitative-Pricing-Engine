
package com.panama.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record MemoryWriteRequest(

        @NotNull(message = "Memory index is required")
        @PositiveOrZero(message = "Memory index cannot be negative")
        Integer index,

        @NotNull(message = "Financial value is required")
        Double value

) {
}

