
package com.panama.integration;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

import java.util.concurrent.atomic.AtomicBoolean;

public final class ForeignMemoryOffHeapStore
        implements MemoryIntegration.OffHeapStore {

    private final int capacity;
    private final long allocatedBytes;

    private final Arena arena;
    private final MemorySegment memory;

    private final AtomicBoolean closed = new AtomicBoolean(false);

    public ForeignMemoryOffHeapStore(int capacity) {

        if (capacity <= 0) {
            throw new IllegalArgumentException(
                    "Memory capacity must be greater than zero."
            );
        }

        this.capacity = capacity;
        this.allocatedBytes =
                (long) capacity * Double.BYTES;

        this.arena = Arena.ofShared();

        this.memory = arena.allocate(
                allocatedBytes,
                Double.BYTES
        );

        memory.fill((byte) 0);
    }

    @Override
    public synchronized void writeDouble(int index, double value) {
        checkOpen();
        checkIndex(index);

        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(
                    "Stored value must be finite."
            );
        }

        long offset = (long) index * Double.BYTES;

        memory.set(
                ValueLayout.JAVA_DOUBLE,
                offset,
                value
        );
    }

    @Override
    public synchronized double readDouble(int index) {
        checkOpen();
        checkIndex(index);

        long offset = (long) index * Double.BYTES;

        return memory.get(
                ValueLayout.JAVA_DOUBLE,
                offset
        );
    }

    @Override
    public synchronized void clear() {
        checkOpen();
        memory.fill((byte) 0);
    }

    public int capacity() {
        return capacity;
    }

    public long allocatedBytes() {
        return allocatedBytes;
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= capacity) {
            throw new IndexOutOfBoundsException(
                    "Index " + index
                            + " is outside memory capacity "
                            + capacity
            );
        }
    }

    private void checkOpen() {
        if (closed.get()) {
            throw new IllegalStateException(
                    "Off-heap memory has already been closed."
            );
        }
    }

    @Override
    public synchronized void close() {
        if (closed.compareAndSet(false, true)) {
            arena.close();
        }
    }
}
