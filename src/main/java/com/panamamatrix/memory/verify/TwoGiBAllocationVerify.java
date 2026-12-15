package com.panamamatrix.memory.verify;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

/**
 * Standalone verification program that allocates exactly 2 GiB (2,147,483,648 bytes) of native
 * off-heap memory using Java 25's {@link Arena} and {@link MemorySegment}, verifies beginning,
 * middle, and end offset reads/writes, closes the {@link Arena}, and confirms that post-close
 * access fails with {@link IllegalStateException}.
 *
 * <p>This class is intentionally placed outside the JUnit test suite so it does not execute
 * automatically during {@code mvn test} or {@code mvn verify}.
 */
public final class TwoGiBAllocationVerify {

    /**
     * Exact 2 GiB byte count: 2 * 1024 * 1024 * 1024 = 2,147,483,648 bytes.
     */
    public static final long TWO_GIB_BYTES = 2L * 1024L * 1024L * 1024L;

    private TwoGiBAllocationVerify() {
        // Standalone verification entry point
    }

    public static void main(String[] args) {
        System.out.println("=== PanamaMatrix 2 GiB Native Allocation Verification ===");

        boolean allPassed = true;
        Arena arena = null;
        MemorySegment segment = null;

        try {
            arena = Arena.ofConfined();
            segment = arena.allocate(TWO_GIB_BYTES, ValueLayout.JAVA_DOUBLE.byteAlignment());

            boolean sizeAndNativeOk =
                    segment.isNative() && segment.byteSize() == TWO_GIB_BYTES;
            allPassed &= reportStep(
                    "Allocate exactly 2 GiB (" + TWO_GIB_BYTES + " bytes)",
                    sizeAndNativeOk,
                    "actual byteSize=" + segment.byteSize() + ", isNative=" + segment.isNative());

            long beginOffset = 0L;
            long middleOffset = TWO_GIB_BYTES / 2L;
            long endOffset = TWO_GIB_BYTES - ValueLayout.JAVA_DOUBLE.byteSize();

            double beginExpected = 185.25;
            double middleExpected = 2945.875;
            double endExpected = 99999.125;

            segment.set(ValueLayout.JAVA_DOUBLE, beginOffset, beginExpected);
            double beginActual = segment.get(ValueLayout.JAVA_DOUBLE, beginOffset);
            allPassed &= reportStep(
                    "Read/write at beginning offset (" + beginOffset + ")",
                    Double.compare(beginExpected, beginActual) == 0,
                    "expected=" + beginExpected + ", actual=" + beginActual);

            segment.set(ValueLayout.JAVA_DOUBLE, middleOffset, middleExpected);
            double middleActual = segment.get(ValueLayout.JAVA_DOUBLE, middleOffset);
            allPassed &= reportStep(
                    "Read/write at middle offset (" + middleOffset + ")",
                    Double.compare(middleExpected, middleActual) == 0,
                    "expected=" + middleExpected + ", actual=" + middleActual);

            segment.set(ValueLayout.JAVA_DOUBLE, endOffset, endExpected);
            double endActual = segment.get(ValueLayout.JAVA_DOUBLE, endOffset);
            allPassed &= reportStep(
                    "Read/write at end offset (" + endOffset + ")",
                    Double.compare(endExpected, endActual) == 0,
                    "expected=" + endExpected + ", actual=" + endActual);

            // Re-verify all three offsets after all writes to detect aliasing/corruption
            boolean noAliasing =
                    Double.compare(segment.get(ValueLayout.JAVA_DOUBLE, beginOffset), beginExpected) == 0
                            && Double.compare(segment.get(ValueLayout.JAVA_DOUBLE, middleOffset), middleExpected) == 0
                            && Double.compare(segment.get(ValueLayout.JAVA_DOUBLE, endOffset), endExpected) == 0;
            allPassed &= reportStep(
                    "Re-verify beginning/middle/end integrity",
                    noAliasing,
                    "all three offsets intact");
        } catch (Throwable t) {
            allPassed &= reportStep(
                    "2 GiB native allocation & read/write",
                    false,
                    t.getClass().getSimpleName() + ": " + t.getMessage());
        } finally {
            if (arena != null) {
                try {
                    if (arena.scope().isAlive()) {
                        arena.close();
                    }
                    boolean scopeClosed = segment == null || !segment.scope().isAlive();
                    allPassed &= reportStep(
                            "Close Arena and release 2 GiB native memory",
                            scopeClosed,
                            "scopeAlive=" + (segment != null && segment.scope().isAlive()));
                } catch (Throwable closeError) {
                    allPassed &= reportStep(
                            "Close Arena and release 2 GiB native memory",
                            false,
                            closeError.getClass().getSimpleName() + ": " + closeError.getMessage());
                }
            }
        }

        if (segment != null) {
            boolean failedAfterClose = false;
            String detail;
            try {
                segment.get(ValueLayout.JAVA_DOUBLE, 0L);
                detail = "Unexpectedly succeeded reading closed segment";
            } catch (IllegalStateException expected) {
                failedAfterClose = true;
                detail = "Threw IllegalStateException as expected (" + expected.getMessage() + ")";
            } catch (Throwable unexpected) {
                detail = "Unexpected exception " + unexpected.getClass().getSimpleName()
                        + ": " + unexpected.getMessage();
            }
            allPassed &= reportStep(
                    "Verify access after Arena closure fails",
                    failedAfterClose,
                    detail);
        } else {
            allPassed &= reportStep(
                    "Verify access after Arena closure fails",
                    false,
                    "Segment was not allocated");
        }

        System.out.println("Overall 2 GiB verification result: " + (allPassed ? "PASS" : "FAIL"));
        if (!allPassed) {
            System.exit(1);
        }
    }

    private static boolean reportStep(String stepName, boolean passed, String details) {
        System.out.printf("[%s] %s -> %s%n", passed ? "PASS" : "FAIL", stepName, details);
        return passed;
    }
}
