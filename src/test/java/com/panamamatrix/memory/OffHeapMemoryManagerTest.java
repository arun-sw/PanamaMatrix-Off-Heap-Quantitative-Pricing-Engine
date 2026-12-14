package com.panamamatrix.memory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class OffHeapMemoryManagerTest {

    @Test
    void shouldAllocateNativeMemoryDynamicallyAndTrackUsage() {
        try (OffHeapMemoryManager manager = new OffHeapMemoryManager()) {
            assertFalse(manager.isClosed());
            assertEquals(0L, manager.getTotalAllocatedBytes());
            assertEquals(0, manager.getAllocationCount());

            MemorySegment seg1 = manager.allocate(64L);
            assertNotNull(seg1);
            assertEquals(64L, seg1.byteSize());
            assertEquals(0L, seg1.address() % OffHeapMemoryManager.DEFAULT_ALIGNMENT);

            MemorySegment seg2 = manager.allocateDoubles(16L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
            assertEquals(128L, seg2.byteSize());
            assertEquals(0L, seg2.address() % OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);

            MemorySegment seg3 = manager.allocateInts(10L);
            assertEquals(40L, seg3.byteSize());

            MemorySegment seg4 = manager.allocateLongs(5L);
            assertEquals(40L, seg4.byteSize());

            assertEquals(272L, manager.getTotalAllocatedBytes());
            assertEquals(4, manager.getAllocationCount());
        }
    }

    @Test
    void shouldRejectInvalidAllocationSizesAndAlignments() {
        try (OffHeapMemoryManager manager = new OffHeapMemoryManager()) {
            assertThrows(IllegalArgumentException.class, () -> manager.allocate(0L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocate(-64L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocate(64L, 0L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocate(64L, -8L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocate(64L, 3L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocate(64L, 12L));

            assertThrows(IllegalArgumentException.class, () -> manager.allocateDoubles(0L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocateDoubles(4L, 4L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocateDoubles(Long.MAX_VALUE / 4L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocateInts(-1L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocateLongs(Long.MAX_VALUE / 2L));
        }

        assertThrows(IllegalArgumentException.class, () -> new OffHeapMemoryManager(0L));
        assertThrows(IllegalArgumentException.class, () -> new OffHeapMemoryManager(64L, 6L));
        assertThrows(NullPointerException.class, () -> new OffHeapMemoryManager((OffHeapMemoryManager.AllocationScope) null));
    }

    @Test
    void shouldWriteAndReadPrimitiveTypesAcrossMultipleOffsets() {
        try (OffHeapMemoryManager manager = new OffHeapMemoryManager(64L)) {
            // Interleave double (8B), int (4B), long (8B) at naturally aligned offsets
            manager.writeDouble(0L, 152.75);
            manager.writeDouble(8L, -0.000125);
            manager.writeInt(16L, 500_000);
            manager.writeInt(20L, Integer.MIN_VALUE);
            manager.writeLong(24L, 9_876_543_210_123L);
            manager.writeDouble(32L, Double.POSITIVE_INFINITY);
            manager.writeDouble(40L, Double.NaN);
            manager.writeLong(48L, Long.MAX_VALUE);
            manager.writeInt(56L, Integer.MAX_VALUE);

            assertEquals(152.75, manager.readDouble(0L));
            assertEquals(-0.000125, manager.readDouble(8L));
            assertEquals(500_000, manager.readInt(16L));
            assertEquals(Integer.MIN_VALUE, manager.readInt(20L));
            assertEquals(9_876_543_210_123L, manager.readLong(24L));
            assertEquals(Double.POSITIVE_INFINITY, manager.readDouble(32L));
            assertTrue(Double.isNaN(manager.readDouble(40L)));
            assertEquals(Long.MAX_VALUE, manager.readLong(48L));
            assertEquals(Integer.MAX_VALUE, manager.readInt(56L));
        }
    }

    @Test
    void shouldUpdateValuesInPlaceWithoutCorruptingNeighboringOffsets() {
        try (OffHeapMemoryManager manager = new OffHeapMemoryManager(32L)) {
            manager.writeDouble(0L, 100.0);
            manager.writeDouble(8L, 0.25);
            manager.writeInt(16L, 10_000);
            manager.writeLong(24L, 42L);

            manager.updateDouble(8L, 0.35);
            manager.updateInt(16L, 250_000);
            manager.updateLong(24L, 99L);

            assertEquals(100.0, manager.readDouble(0L));
            assertEquals(0.35, manager.readDouble(8L));
            assertEquals(250_000, manager.readInt(16L));
            assertEquals(99L, manager.readLong(24L));
        }
    }

    @Test
    void shouldSupportIndexedAccessorsAndBulkDoubleTransfers() {
        try (OffHeapMemoryManager manager = OffHeapMemoryManager.confined()) {
            MemorySegment doubles = manager.allocateDoubles(6L);
            manager.writeDoubleAtIndex(doubles, 0L, 10.5);
            manager.writeDoubleAtIndex(doubles, 5L, 60.5);
            assertEquals(10.5, manager.readDoubleAtIndex(doubles, 0L));
            assertEquals(60.5, manager.readDoubleAtIndex(doubles, 5L));

            double[] batch = {101.1, 102.2, 103.3, 104.4};
            manager.writeDoubles(doubles, ValueLayout.JAVA_DOUBLE.byteSize(), batch);
            double[] readBack = new double[4];
            manager.readDoubles(doubles, ValueLayout.JAVA_DOUBLE.byteSize(), readBack);
            assertArrayEquals(batch, readBack);
            assertEquals(10.5, manager.readDoubleAtIndex(doubles, 0L));
            assertEquals(60.5, manager.readDoubleAtIndex(doubles, 5L));

            MemorySegment ints = manager.allocateInts(3L);
            manager.writeIntAtIndex(ints, 2L, 777);
            assertEquals(777, manager.readIntAtIndex(ints, 2L));

            MemorySegment longs = manager.allocateLongs(3L);
            manager.writeLongAtIndex(longs, 1L, 123_456_789_012L);
            assertEquals(123_456_789_012L, manager.readLongAtIndex(longs, 1L));
        }
    }

    @Test
    void shouldSupportZeroCopySlicingAndPrimaryReallocation() {
        try (OffHeapMemoryManager manager = new OffHeapMemoryManager(32L)) {
            manager.writeDouble(0L, 111.25);
            manager.writeDouble(8L, 222.50);
            manager.writeInt(16L, 42);

            MemorySegment slice = manager.slice(8L, 16L);
            assertEquals(16L, slice.byteSize());
            assertEquals(222.50, manager.readDouble(slice, 0L));
            assertEquals(42, manager.readInt(slice, 8L));

            manager.updateDouble(slice, 0L, 333.75);
            assertEquals(333.75, manager.readDouble(8L));

            MemorySegment grown = manager.reallocatePrimary(64L, true);
            assertEquals(64L, grown.byteSize());
            assertEquals(111.25, manager.readDouble(0L));
            assertEquals(333.75, manager.readDouble(8L));
            assertEquals(42, manager.readInt(16L));

            manager.writeDouble(56L, 999.0);
            assertEquals(999.0, manager.readDouble(56L));

            manager.zeroMemory();
            assertEquals(0.0, manager.readDouble(0L));
            assertEquals(0.0, manager.readDouble(56L));
        }
    }

    @Test
    void shouldRejectInvalidNegativeOutOfBoundsAndMisalignedOffsets() {
        try (OffHeapMemoryManager manager = new OffHeapMemoryManager(24L)) {
            // Negative offsets
            assertThrows(IndexOutOfBoundsException.class, () -> manager.writeDouble(-8L, 1.0));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.readInt(-4L));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.readLong(-8L));
            assertThrows(IndexOutOfBoundsException.class,
                    () -> manager.readDoubleAtIndex(manager.getPrimarySegment(), -1L));

            // Out-of-bounds offsets (boundary overflow)
            assertThrows(IndexOutOfBoundsException.class, () -> manager.writeDouble(24L, 1.0));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.writeDouble(20L, 1.0));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.readLong(20L));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.writeInt(24L, 1));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.slice(16L, 16L));

            // Misaligned offsets
            assertThrows(IllegalArgumentException.class, () -> manager.writeDouble(4L, 1.0));
            assertThrows(IllegalArgumentException.class, () -> manager.readLong(4L));
            assertThrows(IllegalArgumentException.class, () -> manager.writeInt(2L, 10));

            // Null / foreign segment rejection
            assertThrows(NullPointerException.class, () -> manager.writeDouble(null, 0L, 1.0));
            try (OffHeapMemoryManager other = new OffHeapMemoryManager(16L)) {
                MemorySegment foreignSegment = other.getPrimarySegment();
                assertThrows(IllegalArgumentException.class, () -> manager.readDouble(foreignSegment, 0L));
            }
        }
    }

    @Test
    void shouldRejectPrimaryOperationsWhenNoSegmentAllocated() {
        try (OffHeapMemoryManager manager = new OffHeapMemoryManager()) {
            assertThrows(IllegalStateException.class, manager::getPrimarySegment);
            assertThrows(IllegalStateException.class, () -> manager.writeDouble(0L, 1.0));
            assertThrows(IllegalStateException.class, () -> manager.readInt(0L));
        }
    }

    @Test
    void shouldReleaseMemorySafelyAndRejectAccessAfterClosing() {
        OffHeapMemoryManager manager = new OffHeapMemoryManager(32L);
        MemorySegment segment = manager.getPrimarySegment();
        manager.writeDouble(0L, 42.5);
        assertEquals(42.5, manager.readDouble(0L));
        assertFalse(manager.isClosed());

        manager.close();
        assertTrue(manager.isClosed());
        assertFalse(segment.scope().isAlive());

        // Idempotent close must not throw
        assertDoesNotThrow(manager::close);

        // All operations after close must throw IllegalStateException
        assertThrows(IllegalStateException.class, () -> manager.allocate(16L));
        assertThrows(IllegalStateException.class, () -> manager.allocateDoubles(4L));
        assertThrows(IllegalStateException.class, () -> manager.writeDouble(0L, 1.0));
        assertThrows(IllegalStateException.class, () -> manager.readDouble(0L));
        assertThrows(IllegalStateException.class, () -> manager.updateDouble(0L, 2.0));
        assertThrows(IllegalStateException.class, () -> manager.writeInt(0L, 1));
        assertThrows(IllegalStateException.class, () -> manager.readInt(0L));
        assertThrows(IllegalStateException.class, () -> manager.updateInt(0L, 2));
        assertThrows(IllegalStateException.class, () -> manager.writeLong(0L, 1L));
        assertThrows(IllegalStateException.class, () -> manager.readLong(0L));
        assertThrows(IllegalStateException.class, () -> manager.updateLong(0L, 2L));
        assertThrows(IllegalStateException.class, () -> manager.readDouble(segment, 0L));
        assertThrows(IllegalStateException.class, () -> manager.slice(0L, 8L));
        assertThrows(IllegalStateException.class, manager::getPrimarySegment);
        assertThrows(IllegalStateException.class, manager::zeroMemory);
        assertThrows(IllegalStateException.class, () -> manager.reallocatePrimary(64L, false));
    }

    @Test
    void shouldSupportSharedArenaAcrossThreads() throws Exception {
        int workerCount = 4;
        try (OffHeapMemoryManager manager = OffHeapMemoryManager.shared(workerCount * Double.BYTES);
                ExecutorService executor = Executors.newFixedThreadPool(workerCount)) {

            MemorySegment sharedSegment = manager.getPrimarySegment();
            CountDownLatch startGate = new CountDownLatch(1);
            Future<?>[] futures = new Future<?>[workerCount];

            for (int i = 0; i < workerCount; i++) {
                final int index = i;
                futures[i] = executor.submit(() -> {
                    startGate.await();
                    manager.writeDoubleAtIndex(sharedSegment, index, (index + 1) * 111.5);
                    return null;
                });
            }

            startGate.countDown();
            for (Future<?> future : futures) {
                future.get();
            }

            for (int i = 0; i < workerCount; i++) {
                assertEquals((i + 1) * 111.5, manager.readDoubleAtIndex(sharedSegment, i));
            }
        }
    }

    @Test
    void shouldAlignOffsetsCorrectly() {
        assertEquals(0L, OffHeapMemoryManager.alignUp(0L, 8L));
        assertEquals(8L, OffHeapMemoryManager.alignUp(1L, 8L));
        assertEquals(48L, OffHeapMemoryManager.alignUp(44L, 8L));
        assertEquals(64L, OffHeapMemoryManager.alignUp(48L, 64L));
        assertThrows(IllegalArgumentException.class, () -> OffHeapMemoryManager.alignUp(-1L, 8L));
        assertThrows(IllegalArgumentException.class, () -> OffHeapMemoryManager.alignUp(8L, 6L));
    }

    @Test
    void shouldSupportRecordAllocationsBulkIntLongTransfersAndSegmentCopy() {
        try (OffHeapMemoryManager manager = OffHeapMemoryManager.confined()) {
            MemorySegment records = manager.allocateRecords(4L, 24L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
            assertEquals(96L, records.byteSize());
            assertEquals(0L, records.address() % OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);

            long offset = OffHeapMemoryManager.recordByteOffset(2L, 24L, 8L);
            assertEquals(56L, offset);
            manager.writeDouble(records, offset, 314.15);
            assertEquals(314.15, manager.readDouble(records, 56L));

            assertThrows(IndexOutOfBoundsException.class,
                    () -> OffHeapMemoryManager.recordByteOffset(-1L, 24L, 0L));
            assertThrows(IllegalArgumentException.class,
                    () -> OffHeapMemoryManager.recordByteOffset(1L, 24L, 24L));

            MemorySegment intSeg = manager.allocateInts(4L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
            int[] intSrc = {10, 20, 30, 40};
            manager.writeInts(intSeg, 0L, intSrc);
            int[] intDst = new int[4];
            manager.readInts(intSeg, 0L, intDst);
            assertArrayEquals(intSrc, intDst);

            MemorySegment longSeg = manager.allocateLongs(3L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
            long[] longSrc = {1_000_000_000_001L, 2_000_000_000_002L, 3_000_000_000_003L};
            manager.writeLongs(longSeg, 0L, longSrc);
            long[] longDst = new long[3];
            manager.readLongs(longSeg, 0L, longDst);
            assertArrayEquals(longSrc, longDst);

            MemorySegment longCopy = manager.allocateLongs(3L);
            manager.copySegment(longSeg, 0L, longCopy, 0L, 24L);
            long[] copied = new long[3];
            manager.readLongs(longCopy, 0L, copied);
            assertArrayEquals(longSrc, copied);
        }
    }

    @Test
    void shouldAllocateReadWriteAndUpdateFloatValues() {
        try (OffHeapMemoryManager manager = new OffHeapMemoryManager(32L)) {
            manager.writeFloat(0L, 185.25f);
            manager.writeFloat(4L, -0.00125f);
            manager.writeFloat(8L, Float.POSITIVE_INFINITY);
            manager.writeFloat(12L, Float.NaN);
            manager.writeFloat(16L, Float.MAX_VALUE);

            assertEquals(185.25f, manager.readFloat(0L));
            assertEquals(-0.00125f, manager.readFloat(4L));
            assertEquals(Float.POSITIVE_INFINITY, manager.readFloat(8L));
            assertTrue(Float.isNaN(manager.readFloat(12L)));
            assertEquals(Float.MAX_VALUE, manager.readFloat(16L));

            manager.updateFloat(4L, 0.265f);
            assertEquals(185.25f, manager.readFloat(0L));
            assertEquals(0.265f, manager.readFloat(4L));
            assertEquals(Float.POSITIVE_INFINITY, manager.readFloat(8L));
        }

        try (OffHeapMemoryManager manager = OffHeapMemoryManager.confined()) {
            MemorySegment floats = manager.allocateFloats(6L, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
            assertEquals(24L, floats.byteSize());
            assertEquals(0L, floats.address() % OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
            assertEquals(24L, manager.getTotalAllocatedBytes());

            manager.writeFloatAtIndex(floats, 0L, 12.5f);
            manager.writeFloatAtIndex(floats, 5L, 99.75f);
            assertEquals(12.5f, manager.readFloatAtIndex(floats, 0L));
            assertEquals(99.75f, manager.readFloatAtIndex(floats, 5L));

            manager.updateFloat(floats, ValueLayout.JAVA_FLOAT.byteSize() * 5L, 105.5f);
            assertEquals(105.5f, manager.readFloatAtIndex(floats, 5L));

            float[] batch = {1.25f, 2.5f, 3.75f, 5.0f};
            manager.writeFloats(floats, ValueLayout.JAVA_FLOAT.byteSize(), batch);
            float[] readBack = new float[4];
            manager.readFloats(floats, ValueLayout.JAVA_FLOAT.byteSize(), readBack);
            assertArrayEquals(batch, readBack);
            assertEquals(12.5f, manager.readFloatAtIndex(floats, 0L));
            assertEquals(105.5f, manager.readFloatAtIndex(floats, 5L));

            float[] partialRead = new float[5];
            manager.writeFloats(floats, 8L, batch, 1, 2);
            manager.readFloats(floats, 8L, partialRead, 2, 2);
            assertEquals(2.5f, partialRead[2]);
            assertEquals(3.75f, partialRead[3]);
            assertDoesNotThrow(() -> manager.writeFloats(floats, 0L, batch, 0, 0));
            assertDoesNotThrow(() -> manager.readFloats(floats, 0L, partialRead, 0, 0));
        }
    }

    @Test
    void shouldValidateFloatBoundariesInvalidAccessAndLifecycle() {
        try (OffHeapMemoryManager manager = OffHeapMemoryManager.confined()) {
            assertThrows(IllegalArgumentException.class, () -> manager.allocateFloats(0L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocateFloats(-4L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocateFloats(4L, 2L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocateFloats(4L, 6L));
            assertThrows(IllegalArgumentException.class, () -> manager.allocateFloats(Long.MAX_VALUE / 2L));

            MemorySegment floats = manager.allocateFloats(4L);

            // Out-of-bounds and negative offsets
            assertThrows(IndexOutOfBoundsException.class, () -> manager.writeFloat(floats, -4L, 1.0f));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.readFloat(floats, 16L));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.writeFloat(floats, 14L, 1.0f));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.readFloatAtIndex(floats, -1L));
            assertThrows(IndexOutOfBoundsException.class, () -> manager.writeFloatAtIndex(floats, 4L, 1.0f));

            // Misaligned offsets for 4-byte JAVA_FLOAT
            assertThrows(IllegalArgumentException.class, () -> manager.writeFloat(floats, 2L, 1.0f));
            assertThrows(IllegalArgumentException.class, () -> manager.readFloat(floats, 1L));
            assertThrows(IllegalArgumentException.class,
                    () -> manager.writeFloats(floats, 2L, new float[] {1.0f, 2.0f}));

            // Null and invalid array range
            assertThrows(NullPointerException.class, () -> manager.writeFloats(floats, 0L, null));
            assertThrows(NullPointerException.class, () -> manager.readFloats(floats, 0L, null));
            assertThrows(IndexOutOfBoundsException.class,
                    () -> manager.writeFloats(floats, 0L, new float[] {1.0f}, 0, 2));
            assertThrows(IndexOutOfBoundsException.class,
                    () -> manager.writeFloats(floats, 0L, new float[] {1.0f, 2.0f, 3.0f, 4.0f, 5.0f}));

            // Foreign segment rejection
            try (OffHeapMemoryManager other = OffHeapMemoryManager.confined()) {
                MemorySegment foreign = other.allocateFloats(2L);
                assertThrows(IllegalArgumentException.class, () -> manager.readFloat(foreign, 0L));
            }
        }

        OffHeapMemoryManager closedManager = OffHeapMemoryManager.confined(16L);
        MemorySegment segment = closedManager.getPrimarySegment();
        closedManager.writeFloat(0L, 7.5f);
        assertEquals(7.5f, closedManager.readFloat(0L));
        closedManager.close();

        assertThrows(IllegalStateException.class, () -> closedManager.allocateFloats(4L));
        assertThrows(IllegalStateException.class, () -> closedManager.writeFloat(0L, 1.0f));
        assertThrows(IllegalStateException.class, () -> closedManager.readFloat(0L));
        assertThrows(IllegalStateException.class, () -> closedManager.updateFloat(0L, 2.0f));
        assertThrows(IllegalStateException.class, () -> closedManager.writeFloatAtIndex(segment, 0L, 1.0f));
        assertThrows(IllegalStateException.class, () -> closedManager.readFloatAtIndex(segment, 0L));
        assertThrows(IllegalStateException.class,
                () -> closedManager.writeFloats(segment, 0L, new float[] {1.0f}));
        assertThrows(IllegalStateException.class,
                () -> closedManager.readFloats(segment, 0L, new float[1]));
    }
}
