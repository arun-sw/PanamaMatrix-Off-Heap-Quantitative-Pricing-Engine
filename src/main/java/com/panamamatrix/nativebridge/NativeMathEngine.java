package com.panamamatrix.nativebridge;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;

/** A reusable Java 25 FFM bridge. Calls and close are serialized on this instance. */
public final class NativeMathEngine implements AutoCloseable {
    private final Arena library;
    private final MethodHandle add;
    private final MethodHandle dot;
    private final MethodHandle scale;

    public NativeMathEngine(Path libraryPath) {
        if (libraryPath == null || !Files.isRegularFile(libraryPath)) {
            throw new IllegalArgumentException("Native library not found: " + libraryPath);
        }

        Arena arena = Arena.ofShared();
        try {
            var symbols = SymbolLookup.libraryLookup(libraryPath.toAbsolutePath(), arena);
            var linker = Linker.nativeLinker();
            add = bind(symbols, linker, "panama_add",
                    FunctionDescriptor.of(JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE));
            dot = bind(symbols, linker, "panama_dot_f32",
                    FunctionDescriptor.of(JAVA_FLOAT, ADDRESS, ADDRESS, JAVA_INT));
            scale = bind(symbols, linker, "panama_scale_f32",
                    FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, JAVA_INT, JAVA_FLOAT));
            library = arena;
        } catch (RuntimeException | Error failure) {
            arena.close();
            throw failure;
        }
    }

    private static MethodHandle bind(SymbolLookup lookup, Linker linker, String name,
                                     FunctionDescriptor signature) {
        return linker.downcallHandle(lookup.find(name).orElseThrow(
                () -> new IllegalArgumentException("Missing native symbol: " + name)), signature);
    }

    public synchronized double add(double left, double right) {
        checkOpen();
        try {
            return (double) add.invokeExact(left, right);
        } catch (Throwable failure) {
            throw callFailed("panama_add", failure);
        }
    }

    public synchronized float dot(float[] left, float[] right) {
        checkOpen();
        if (left == null || right == null || left.length != right.length) {
            throw new IllegalArgumentException("Expected non-null arrays of equal length");
        }
        int length = left.length;
        if (length == 0) return 0.0f;
        try (Arena arguments = Arena.ofConfined()) {
            MemorySegment a = arguments.allocateFrom(JAVA_FLOAT, left);
            MemorySegment b = arguments.allocateFrom(JAVA_FLOAT, right);
            return invokeDot(a, b, length);
        }
    }

    /**
     * Reads the first {@code length} native-order floats from each aligned native
     * segment without copying. The caller owns both segments and must keep them
     * alive and unmodified during the call.
     */
    public synchronized float dot(MemorySegment left, MemorySegment right, int length) {
        checkOpen();
        if (length < 0) throw new IllegalArgumentException("Element count must be non-negative");
        long bytes = (long) length * Float.BYTES;
        validateDotInput(left, bytes);
        validateDotInput(right, bytes);
        return length == 0 ? 0.0f : invokeDot(left, right, length);
    }

    private static void validateDotInput(MemorySegment segment, long bytes) {
        if (segment == null || !segment.isNative() || segment.byteSize() < bytes) {
            throw new IllegalArgumentException("Expected a native segment of sufficient size");
        }
        if (!segment.scope().isAlive()) throw new IllegalStateException("Input segment is closed");
        if (!segment.isAccessibleBy(Thread.currentThread())) {
            throw new IllegalArgumentException("Input segment is not accessible from this thread");
        }
        if (bytes > 0 && (segment.address() == 0
                || segment.address() % JAVA_FLOAT.byteAlignment() != 0)) {
            throw new IllegalArgumentException("Expected a non-null, float-aligned address");
        }
    }

    private float invokeDot(MemorySegment left, MemorySegment right, int length) {
        try {
            return (float) dot.invokeExact(left, right, length);
        } catch (Throwable failure) {
            throw callFailed("panama_dot_f32", failure);
        }
    }

    public synchronized float[] scale(float[] input, float factor) {
        checkOpen();
        if (input == null) throw new IllegalArgumentException("Input array is null");
        int length = input.length;
        if (length == 0) return new float[0];
        try (Arena arguments = Arena.ofConfined()) {
            MemorySegment a = arguments.allocateFrom(JAVA_FLOAT, input);
            MemorySegment output = arguments.allocate(JAVA_FLOAT, length);
            try {
                scale.invokeExact(a, output, length, factor);
            } catch (Throwable failure) {
                throw callFailed("panama_scale_f32", failure);
            }
            return output.toArray(JAVA_FLOAT);
        }
    }

    private void checkOpen() {
        if (!library.scope().isAlive()) throw new IllegalStateException("Native engine is closed");
    }

    private static IllegalStateException callFailed(String symbol, Throwable cause) {
        if (cause instanceof Error error) throw error;
        return new IllegalStateException("Native call failed: " + symbol, cause);
    }

    @Override
    public synchronized void close() {
        if (library.scope().isAlive()) library.close();
    }
}
