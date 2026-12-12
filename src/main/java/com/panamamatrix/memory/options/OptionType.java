package com.panamamatrix.memory.options;

/**
 * Option contract style stored numerically off-heap as an integer code.
 */
public enum OptionType {
    CALL(0),
    PUT(1);

    private final int code;

    OptionType(int code) {
        this.code = code;
    }

    /**
     * Returns the integer representation stored in native memory.
     */
    public int code() {
        return code;
    }

    /**
     * Converts a stored integer code back into an {@link OptionType}.
     *
     * @param code {@code 0} for {@link #CALL} or {@code 1} for {@link #PUT}
     * @throws IllegalArgumentException if {@code code} is not a recognized option type
     */
    public static OptionType fromCode(int code) {
        return switch (code) {
            case 0 -> CALL;
            case 1 -> PUT;
            default -> throw new IllegalArgumentException("Unknown OptionType code: " + code);
        };
    }
}
