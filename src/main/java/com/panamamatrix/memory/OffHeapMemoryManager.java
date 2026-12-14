package com.panamamatrix.memory;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.ByteOrder;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Manages off-heap native memory allocations and typed primitive access using the Java 25
 * Project Panama Foreign Function &amp; Memory (FFM) API ({@link Arena}, {@link MemorySegment},
 * and {@link ValueLayout}).
 *
 * <p>This class serves as the foundational memory layer for PanamaMatrix modules, including
 * Black-Scholes / Monte Carlo pricing engines and Vector API SIMD kernels. It supports:
 * <ul>
 *   <li>Deterministic native memory allocation and release via {@link AutoCloseable}.</li>
 *   <li>Confined (single-thread, zero-synchronization) and shared (multi-thread) arenas.</li>
 *   <li>Validated, naturally aligned read, write, and in-place update operations for
 *       {@code double}, {@code float}, {@code int}, and {@code long} values.</li>
 *   <li>Zero-copy {@link MemorySegment} access and slicing for direct Vector API consumption.</li>
 *   <li>Bulk primitive array transfers backed by {@link MemorySegment#copy}.</li>
 * </ul>
 *
 * <p>All primitive operations use {@link ByteOrder#nativeOrder()} layouts
 * ({@link ValueLayout#JAVA_DOUBLE}, {@link ValueLayout#JAVA_FLOAT}, {@link ValueLayout#JAVA_INT},
 * {@link ValueLayout#JAVA_LONG})
 * and enforce natural alignment and strict boundary checks prior to accessing native memory.
 *
 * <h2>Thread-Safety Guarantees</h2>
 * <ul>
 *   <li>{@link AllocationScope#CONFINED}: Single-thread ownership enforced at runtime by
 *       {@link Arena#ofConfined()}. Accessing or closing from another thread throws
 *       {@link java.lang.foreign.WrongThreadException}.</li>
 *   <li>{@link AllocationScope#SHARED}: Allocations, allocation accounting, and {@link #close()}
 *       are thread-safe. Concurrent reads and writes across threads are safe <em>only when
 *       operating on disjoint byte offsets or disjoint slices</em>; concurrent writes to
 *       overlapping offsets require external synchronization, as plain {@link MemorySegment}
 *       accesses are non-atomic.</li>
 * </ul>
 */
public final class OffHeapMemoryManager implements AutoCloseable {

    /**
     * Defines the thread-confinement model of the underlying {@link Arena}.
     */
    public enum AllocationScope {
        /**
         * Confined to the thread that created this manager; enforces single-thread ownership
         * at runtime with minimal overhead.
         */
        CONFINED,
        /**
         * Shared across threads; suitable for concurrent Monte Carlo workers and parallel
         * Vector API processing over disjoint memory offsets.
         */
        SHARED
    }

    /**
     * Default byte alignment applied when none is specified (8 bytes, matching 64-bit primitives).
     */
    public static final long DEFAULT_ALIGNMENT = ValueLayout.JAVA_DOUBLE.byteAlignment();

    /**
     * 64-byte alignment suitable for CPU cache lines and wide SIMD vector registers.
     */
    public static final long CACHE_LINE_ALIGNMENT = 64L;

    private final Arena arena;
    private final AllocationScope scope;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final Object closeLock = new Object();
    private final AtomicLong totalAllocatedBytes = new AtomicLong(0L);
    private final AtomicInteger allocationCount = new AtomicInteger(0);

    private volatile MemorySegment primarySegment;

    /**
     * Creates a confined {@code OffHeapMemoryManager} without an initial allocation.
     * Call {@link #allocate(long)} or a typed allocation helper before using primary-segment
     * convenience methods.
     */
    public OffHeapMemoryManager() {
        this(AllocationScope.CONFINED);
    }

    /**
     * Creates a confined {@code OffHeapMemoryManager} and immediately allocates a primary
     * native memory segment of {@code initialByteSize} bytes with {@link #DEFAULT_ALIGNMENT}.
     *
     * @param initialByteSize initial native allocation size in bytes; must be positive
     * @throws IllegalArgumentException if {@code initialByteSize <= 0}
     */
    public OffHeapMemoryManager(long initialByteSize) {
        this(AllocationScope.CONFINED, initialByteSize, DEFAULT_ALIGNMENT);
    }

    /**
     * Creates a confined {@code OffHeapMemoryManager} with an initial primary segment using
     * the specified byte size and alignment.
     *
     * @param initialByteSize initial native allocation size in bytes; must be positive
     * @param byteAlignment   alignment in bytes; must be a positive power of two
     * @throws IllegalArgumentException if {@code initialByteSize <= 0} or {@code byteAlignment}
     *                                  is not a positive power of two
     */
    public OffHeapMemoryManager(long initialByteSize, long byteAlignment) {
        this(AllocationScope.CONFINED, initialByteSize, byteAlignment);
    }

    /**
     * Creates an {@code OffHeapMemoryManager} with the specified {@link AllocationScope} and no
     * initial primary allocation.
     *
     * @param scope thread-confinement scope ({@link AllocationScope#CONFINED} or {@link AllocationScope#SHARED})
     * @throws NullPointerException if {@code scope} is {@code null}
     */
    public OffHeapMemoryManager(AllocationScope scope) {
        this.scope = Objects.requireNonNull(scope, "AllocationScope must not be null");
        this.arena = createArena(scope);
    }

    /**
     * Creates an {@code OffHeapMemoryManager} with the specified {@link AllocationScope} and an
     * initial primary segment.
     *
     * @param scope           thread-confinement scope
     * @param initialByteSize initial native allocation size in bytes; must be positive
     * @param byteAlignment   alignment in bytes; must be a positive power of two
     * @throws NullPointerException     if {@code scope} is {@code null}
     * @throws IllegalArgumentException if {@code initialByteSize <= 0} or {@code byteAlignment}
     *                                  is not a positive power of two
     */
    public OffHeapMemoryManager(AllocationScope scope, long initialByteSize, long byteAlignment) {
        this(scope);
        try {
            this.primarySegment = allocate(initialByteSize, byteAlignment);
        } catch (RuntimeException e) {
            this.arena.close();
            this.closed.set(true);
            throw e;
        }
    }

    /**
     * Creates a confined {@code OffHeapMemoryManager} with no initial allocation.
     *
     * @return a new confined memory manager
     */
    public static OffHeapMemoryManager confined() {
        return new OffHeapMemoryManager(AllocationScope.CONFINED);
    }

    /**
     * Creates a confined {@code OffHeapMemoryManager} with an initial primary allocation.
     *
     * @param initialByteSize initial native allocation size in bytes; must be positive
     * @return a new confined memory manager
     */
    public static OffHeapMemoryManager confined(long initialByteSize) {
        return new OffHeapMemoryManager(AllocationScope.CONFINED, initialByteSize, DEFAULT_ALIGNMENT);
    }

    /**
     * Creates a thread-shared {@code OffHeapMemoryManager} with no initial allocation.
     *
     * @return a new shared memory manager
     */
    public static OffHeapMemoryManager shared() {
        return new OffHeapMemoryManager(AllocationScope.SHARED);
    }

    /**
     * Creates a thread-shared {@code OffHeapMemoryManager} with an initial primary allocation.
     *
     * @param initialByteSize initial native allocation size in bytes; must be positive
     * @return a new shared memory manager
     */
    public static OffHeapMemoryManager shared(long initialByteSize) {
        return new OffHeapMemoryManager(AllocationScope.SHARED, initialByteSize, DEFAULT_ALIGNMENT);
    }

    /**
     * Allocates a zero-initialized native {@link MemorySegment} of {@code byteSize} bytes with
     * {@link #DEFAULT_ALIGNMENT}.
     *
     * <p>If no primary segment is currently assigned, the newly allocated segment becomes the
     * primary segment for single-argument convenience methods.
     *
     * @param byteSize number of bytes to allocate; must be positive
     * @return the newly allocated native {@link MemorySegment}
     * @throws IllegalArgumentException if {@code byteSize <= 0}
     * @throws IllegalStateException    if this manager has been closed
     */
    public MemorySegment allocate(long byteSize) {
        return allocate(byteSize, DEFAULT_ALIGNMENT);
    }

    /**
     * Allocates a zero-initialized native {@link MemorySegment} with explicit size and alignment.
     *
     * <p>If no primary segment is currently assigned, the newly allocated segment becomes the
     * primary segment for single-argument convenience methods.
     *
     * @param byteSize      number of bytes to allocate; must be positive
     * @param byteAlignment alignment in bytes; must be a positive power of two
     * @return the newly allocated native {@link MemorySegment}
     * @throws IllegalArgumentException if {@code byteSize <= 0} or {@code byteAlignment} is not
     *                                  a positive power of two
     * @throws IllegalStateException    if this manager has been closed
     */
    public MemorySegment allocate(long byteSize, long byteAlignment) {
        ensureOpen();
        validatePositiveSize(byteSize, "Allocation byte size");
        validateAlignment(byteAlignment);

        MemorySegment segment = arena.allocate(byteSize, byteAlignment);
        totalAllocatedBytes.addAndGet(byteSize);
        allocationCount.incrementAndGet();
        if (primarySegment == null) {
            primarySegment = segment;
        }
        return segment;
    }

    /**
     * Allocates a native segment sized to hold {@code elementCount} {@code double} values with
     * {@link ValueLayout#JAVA_DOUBLE} alignment.
     *
     * @param elementCount number of {@code double} elements; must be positive
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateDoubles(long elementCount) {
        return allocateDoubles(elementCount, ValueLayout.JAVA_DOUBLE.byteAlignment());
    }

    /**
     * Allocates a native segment sized to hold {@code elementCount} {@code double} values with
     * explicit byte alignment (for example, {@link #CACHE_LINE_ALIGNMENT} for SIMD Vector API).
     *
     * @param elementCount  number of {@code double} elements; must be positive
     * @param byteAlignment alignment in bytes; must be at least
     *                      {@link ValueLayout#JAVA_DOUBLE}'s alignment and a power of two
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateDoubles(long elementCount, long byteAlignment) {
        validatePositiveSize(elementCount, "Element count");
        validateMinimumAlignment(byteAlignment, ValueLayout.JAVA_DOUBLE);
        long byteSize = checkedMultiply(elementCount, ValueLayout.JAVA_DOUBLE.byteSize());
        return allocate(byteSize, byteAlignment);
    }

    /**
     * Allocates a native segment sized to hold {@code elementCount} {@code float} values with
     * {@link ValueLayout#JAVA_FLOAT} alignment.
     *
     * @param elementCount number of {@code float} elements; must be positive
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateFloats(long elementCount) {
        return allocateFloats(elementCount, ValueLayout.JAVA_FLOAT.byteAlignment());
    }

    /**
     * Allocates a native segment sized to hold {@code elementCount} {@code float} values with
     * explicit byte alignment (for example, {@link #CACHE_LINE_ALIGNMENT} for SIMD Vector API).
     *
     * @param elementCount  number of {@code float} elements; must be positive
     * @param byteAlignment alignment in bytes; must be at least
     *                      {@link ValueLayout#JAVA_FLOAT}'s alignment and a power of two
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateFloats(long elementCount, long byteAlignment) {
        validatePositiveSize(elementCount, "Element count");
        validateMinimumAlignment(byteAlignment, ValueLayout.JAVA_FLOAT);
        long byteSize = checkedMultiply(elementCount, ValueLayout.JAVA_FLOAT.byteSize());
        return allocate(byteSize, byteAlignment);
    }

    /**
     * Allocates a native segment sized to hold {@code elementCount} {@code int} values with
     * {@link ValueLayout#JAVA_INT} alignment.
     *
     * @param elementCount number of {@code int} elements; must be positive
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateInts(long elementCount) {
        return allocateInts(elementCount, ValueLayout.JAVA_INT.byteAlignment());
    }

    /**
     * Allocates a native segment sized to hold {@code elementCount} {@code int} values with
     * explicit byte alignment (for example, {@link #CACHE_LINE_ALIGNMENT} for SIMD Vector API).
     *
     * @param elementCount  number of {@code int} elements; must be positive
     * @param byteAlignment alignment in bytes; must be at least
     *                      {@link ValueLayout#JAVA_INT}'s alignment and a power of two
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateInts(long elementCount, long byteAlignment) {
        validatePositiveSize(elementCount, "Element count");
        validateMinimumAlignment(byteAlignment, ValueLayout.JAVA_INT);
        long byteSize = checkedMultiply(elementCount, ValueLayout.JAVA_INT.byteSize());
        return allocate(byteSize, byteAlignment);
    }

    /**
     * Allocates a native segment sized to hold {@code elementCount} {@code long} values with
     * {@link ValueLayout#JAVA_LONG} alignment.
     *
     * @param elementCount number of {@code long} elements; must be positive
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateLongs(long elementCount) {
        return allocateLongs(elementCount, ValueLayout.JAVA_LONG.byteAlignment());
    }

    /**
     * Allocates a native segment sized to hold {@code elementCount} {@code long} values with
     * explicit byte alignment.
     *
     * @param elementCount  number of {@code long} elements; must be positive
     * @param byteAlignment alignment in bytes; must be at least
     *                      {@link ValueLayout#JAVA_LONG}'s alignment and a power of two
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateLongs(long elementCount, long byteAlignment) {
        validatePositiveSize(elementCount, "Element count");
        validateMinimumAlignment(byteAlignment, ValueLayout.JAVA_LONG);
        long byteSize = checkedMultiply(elementCount, ValueLayout.JAVA_LONG.byteSize());
        return allocate(byteSize, byteAlignment);
    }

    /**
     * Allocates a native segment sized for {@code recordCount} fixed-stride records using
     * {@link #DEFAULT_ALIGNMENT}.
     *
     * @param recordCount       number of records; must be positive
     * @param recordStrideBytes size of each record in bytes; must be positive
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateRecords(long recordCount, long recordStrideBytes) {
        return allocateRecords(recordCount, recordStrideBytes, DEFAULT_ALIGNMENT);
    }

    /**
     * Allocates a native segment sized for {@code recordCount} fixed-stride records with the
     * specified alignment.
     *
     * @param recordCount       number of records; must be positive
     * @param recordStrideBytes size of each record in bytes; must be positive
     * @param byteAlignment     alignment in bytes; must be a positive power of two
     * @return the newly allocated {@link MemorySegment}
     */
    public MemorySegment allocateRecords(
            long recordCount, long recordStrideBytes, long byteAlignment) {
        validatePositiveSize(recordCount, "Record count");
        validatePositiveSize(recordStrideBytes, "Record stride");
        long totalBytes = checkedMultiply(recordCount, recordStrideBytes);
        return allocate(totalBytes, byteAlignment);
    }

    /**
     * Allocates a new primary segment of {@code newByteSize} bytes and assigns it as the active
     * primary segment. When {@code preserveContents} is {@code true} and an existing primary
     * segment is present, overlapping bytes ({@code min(oldSize, newByteSize)}) are copied into
     * the new segment.
     *
     * <p>Note that in Panama's {@link Arena} model, previously allocated segments remain valid
     * until {@link #close()} is invoked.
     *
     * @param newByteSize      byte size of the new primary segment; must be positive
     * @param preserveContents whether to copy existing primary segment contents
     * @return the new primary {@link MemorySegment}
     */
    public MemorySegment reallocatePrimary(long newByteSize, boolean preserveContents) {
        ensureOpen();
        validatePositiveSize(newByteSize, "New primary byte size");
        MemorySegment oldPrimary = this.primarySegment;
        MemorySegment newPrimary = allocate(newByteSize, DEFAULT_ALIGNMENT);
        if (preserveContents && oldPrimary != null) {
            long bytesToCopy = Math.min(oldPrimary.byteSize(), newByteSize);
            MemorySegment.copy(oldPrimary, 0L, newPrimary, 0L, bytesToCopy);
        }
        this.primarySegment = newPrimary;
        return newPrimary;
    }

    /**
     * Returns the current primary {@link MemorySegment} for direct zero-copy consumption by
     * downstream engines such as the Vector API.
     *
     * @return the primary {@link MemorySegment}
     * @throws IllegalStateException if this manager is closed or no segment has been allocated yet
     */
    public MemorySegment getPrimarySegment() {
        return requirePrimarySegment();
    }

    /**
     * Creates a zero-copy bounded view ({@link MemorySegment#asSlice(long, long)}) of the
     * primary segment.
     *
     * @param byteOffset starting offset within the primary segment
     * @param byteSize   length of the slice in bytes; must be positive
     * @return a bounded {@link MemorySegment} slice sharing the underlying arena lifetime
     */
    public MemorySegment slice(long byteOffset, long byteSize) {
        return slice(requirePrimarySegment(), byteOffset, byteSize);
    }

    /**
     * Creates a zero-copy bounded view ({@link MemorySegment#asSlice(long, long)}) of
     * {@code segment}.
     *
     * @param segment    parent segment owned by this manager
     * @param byteOffset starting byte offset within {@code segment}
     * @param byteSize   length of the slice in bytes; must be positive
     * @return a bounded {@link MemorySegment} slice sharing the underlying arena lifetime
     */
    public MemorySegment slice(MemorySegment segment, long byteOffset, long byteSize) {
        ensureSegmentAccessible(segment);
        validatePositiveSize(byteSize, "Slice byte size");
        validateBounds(segment, byteOffset, byteSize);
        return segment.asSlice(byteOffset, byteSize);
    }

    // -------------------------------------------------------------------------
    // Primary-segment primitive write / read / update operations
    // -------------------------------------------------------------------------

    /**
     * Writes a {@code double} at {@code byteOffset} in the primary segment.
     */
    public void writeDouble(long byteOffset, double value) {
        writeDouble(requirePrimarySegment(), byteOffset, value);
    }

    /**
     * Reads a {@code double} from {@code byteOffset} in the primary segment.
     */
    public double readDouble(long byteOffset) {
        return readDouble(requirePrimarySegment(), byteOffset);
    }

    /**
     * Updates an existing {@code double} value in-place at {@code byteOffset} in the primary segment.
     */
    public void updateDouble(long byteOffset, double newValue) {
        updateDouble(requirePrimarySegment(), byteOffset, newValue);
    }

    /**
     * Writes a {@code float} at {@code byteOffset} in the primary segment.
     */
    public void writeFloat(long byteOffset, float value) {
        writeFloat(requirePrimarySegment(), byteOffset, value);
    }

    /**
     * Reads a {@code float} from {@code byteOffset} in the primary segment.
     */
    public float readFloat(long byteOffset) {
        return readFloat(requirePrimarySegment(), byteOffset);
    }

    /**
     * Updates an existing {@code float} value in-place at {@code byteOffset} in the primary segment.
     */
    public void updateFloat(long byteOffset, float newValue) {
        updateFloat(requirePrimarySegment(), byteOffset, newValue);
    }

    /**
     * Writes an {@code int} at {@code byteOffset} in the primary segment.
     */
    public void writeInt(long byteOffset, int value) {
        writeInt(requirePrimarySegment(), byteOffset, value);
    }

    /**
     * Reads an {@code int} from {@code byteOffset} in the primary segment.
     */
    public int readInt(long byteOffset) {
        return readInt(requirePrimarySegment(), byteOffset);
    }

    /**
     * Updates an existing {@code int} value in-place at {@code byteOffset} in the primary segment.
     */
    public void updateInt(long byteOffset, int newValue) {
        updateInt(requirePrimarySegment(), byteOffset, newValue);
    }

    /**
     * Writes a {@code long} at {@code byteOffset} in the primary segment.
     */
    public void writeLong(long byteOffset, long value) {
        writeLong(requirePrimarySegment(), byteOffset, value);
    }

    /**
     * Reads a {@code long} from {@code byteOffset} in the primary segment.
     */
    public long readLong(long byteOffset) {
        return readLong(requirePrimarySegment(), byteOffset);
    }

    /**
     * Updates an existing {@code long} value in-place at {@code byteOffset} in the primary segment.
     */
    public void updateLong(long byteOffset, long newValue) {
        updateLong(requirePrimarySegment(), byteOffset, newValue);
    }

    // -------------------------------------------------------------------------
    // Segment-explicit primitive write / read / update operations
    // -------------------------------------------------------------------------

    /**
     * Writes a {@code double} at {@code byteOffset} in {@code segment}.
     */
    public void writeDouble(MemorySegment segment, long byteOffset, double value) {
        validateAccess(segment, byteOffset, ValueLayout.JAVA_DOUBLE);
        segment.set(ValueLayout.JAVA_DOUBLE, byteOffset, value);
    }

    /**
     * Reads a {@code double} from {@code byteOffset} in {@code segment}.
     */
    public double readDouble(MemorySegment segment, long byteOffset) {
        validateAccess(segment, byteOffset, ValueLayout.JAVA_DOUBLE);
        return segment.get(ValueLayout.JAVA_DOUBLE, byteOffset);
    }

    /**
     * Updates a {@code double} in-place at {@code byteOffset} in {@code segment}.
     */
    public void updateDouble(MemorySegment segment, long byteOffset, double newValue) {
        writeDouble(segment, byteOffset, newValue);
    }

    /**
     * Writes a {@code float} at {@code byteOffset} in {@code segment}.
     */
    public void writeFloat(MemorySegment segment, long byteOffset, float value) {
        validateAccess(segment, byteOffset, ValueLayout.JAVA_FLOAT);
        segment.set(ValueLayout.JAVA_FLOAT, byteOffset, value);
    }

    /**
     * Reads a {@code float} from {@code byteOffset} in {@code segment}.
     */
    public float readFloat(MemorySegment segment, long byteOffset) {
        validateAccess(segment, byteOffset, ValueLayout.JAVA_FLOAT);
        return segment.get(ValueLayout.JAVA_FLOAT, byteOffset);
    }

    /**
     * Updates a {@code float} in-place at {@code byteOffset} in {@code segment}.
     */
    public void updateFloat(MemorySegment segment, long byteOffset, float newValue) {
        writeFloat(segment, byteOffset, newValue);
    }

    /**
     * Writes an {@code int} at {@code byteOffset} in {@code segment}.
     */
    public void writeInt(MemorySegment segment, long byteOffset, int value) {
        validateAccess(segment, byteOffset, ValueLayout.JAVA_INT);
        segment.set(ValueLayout.JAVA_INT, byteOffset, value);
    }

    /**
     * Reads an {@code int} from {@code byteOffset} in {@code segment}.
     */
    public int readInt(MemorySegment segment, long byteOffset) {
        validateAccess(segment, byteOffset, ValueLayout.JAVA_INT);
        return segment.get(ValueLayout.JAVA_INT, byteOffset);
    }

    /**
     * Updates an {@code int} in-place at {@code byteOffset} in {@code segment}.
     */
    public void updateInt(MemorySegment segment, long byteOffset, int newValue) {
        writeInt(segment, byteOffset, newValue);
    }

    /**
     * Writes a {@code long} at {@code byteOffset} in {@code segment}.
     */
    public void writeLong(MemorySegment segment, long byteOffset, long value) {
        validateAccess(segment, byteOffset, ValueLayout.JAVA_LONG);
        segment.set(ValueLayout.JAVA_LONG, byteOffset, value);
    }

    /**
     * Reads a {@code long} from {@code byteOffset} in {@code segment}.
     */
    public long readLong(MemorySegment segment, long byteOffset) {
        validateAccess(segment, byteOffset, ValueLayout.JAVA_LONG);
        return segment.get(ValueLayout.JAVA_LONG, byteOffset);
    }

    /**
     * Updates a {@code long} in-place at {@code byteOffset} in {@code segment}.
     */
    public void updateLong(MemorySegment segment, long byteOffset, long newValue) {
        writeLong(segment, byteOffset, newValue);
    }

    // -------------------------------------------------------------------------
    // Element-indexed accessors (zero boxing, stride-based)
    // -------------------------------------------------------------------------

    /**
     * Writes a {@code double} at element {@code index} (byte offset {@code index * Double.BYTES}).
     */
    public void writeDoubleAtIndex(MemorySegment segment, long index, double value) {
        writeDouble(segment, indexToByteOffset(index, ValueLayout.JAVA_DOUBLE), value);
    }

    /**
     * Reads a {@code double} at element {@code index} (byte offset {@code index * Double.BYTES}).
     */
    public double readDoubleAtIndex(MemorySegment segment, long index) {
        return readDouble(segment, indexToByteOffset(index, ValueLayout.JAVA_DOUBLE));
    }

    /**
     * Writes a {@code float} at element {@code index} (byte offset {@code index * Float.BYTES}).
     */
    public void writeFloatAtIndex(MemorySegment segment, long index, float value) {
        writeFloat(segment, indexToByteOffset(index, ValueLayout.JAVA_FLOAT), value);
    }

    /**
     * Reads a {@code float} at element {@code index} (byte offset {@code index * Float.BYTES}).
     */
    public float readFloatAtIndex(MemorySegment segment, long index) {
        return readFloat(segment, indexToByteOffset(index, ValueLayout.JAVA_FLOAT));
    }

    /**
     * Writes an {@code int} at element {@code index} (byte offset {@code index * Integer.BYTES}).
     */
    public void writeIntAtIndex(MemorySegment segment, long index, int value) {
        writeInt(segment, indexToByteOffset(index, ValueLayout.JAVA_INT), value);
    }

    /**
     * Reads an {@code int} at element {@code index} (byte offset {@code index * Integer.BYTES}).
     */
    public int readIntAtIndex(MemorySegment segment, long index) {
        return readInt(segment, indexToByteOffset(index, ValueLayout.JAVA_INT));
    }

    /**
     * Writes a {@code long} at element {@code index} (byte offset {@code index * Long.BYTES}).
     */
    public void writeLongAtIndex(MemorySegment segment, long index, long value) {
        writeLong(segment, indexToByteOffset(index, ValueLayout.JAVA_LONG), value);
    }

    /**
     * Reads a {@code long} at element {@code index} (byte offset {@code index * Long.BYTES}).
     */
    public long readLongAtIndex(MemorySegment segment, long index) {
        return readLong(segment, indexToByteOffset(index, ValueLayout.JAVA_LONG));
    }

    // -------------------------------------------------------------------------
    // Bulk primitive transfers (backed by MemorySegment.copy)
    // -------------------------------------------------------------------------

    /**
     * Copies all elements of {@code source} into {@code segment} starting at {@code byteOffset}.
     */
    public void writeDoubles(MemorySegment segment, long byteOffset, double[] source) {
        Objects.requireNonNull(source, "Source array must not be null");
        writeDoubles(segment, byteOffset, source, 0, source.length);
    }

    /**
     * Copies {@code length} {@code double} values from {@code source[sourceIndex..]} into
     * {@code segment} starting at {@code byteOffset}.
     */
    public void writeDoubles(
            MemorySegment segment, long byteOffset, double[] source, int sourceIndex, int length) {
        Objects.requireNonNull(source, "Source array must not be null");
        validateArrayRange(source.length, sourceIndex, length);
        long byteLength = checkedMultiply(length, ValueLayout.JAVA_DOUBLE.byteSize());
        validateBulkAccess(segment, byteOffset, byteLength, ValueLayout.JAVA_DOUBLE);
        if (length > 0) {
            MemorySegment.copy(source, sourceIndex, segment, ValueLayout.JAVA_DOUBLE, byteOffset, length);
        }
    }

    /**
     * Copies {@code destination.length} {@code double} values from {@code segment} starting at
     * {@code byteOffset} into {@code destination}.
     */
    public void readDoubles(MemorySegment segment, long byteOffset, double[] destination) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        readDoubles(segment, byteOffset, destination, 0, destination.length);
    }

    /**
     * Copies {@code length} {@code double} values from {@code segment} starting at
     * {@code byteOffset} into {@code destination[destinationIndex..]}.
     */
    public void readDoubles(
            MemorySegment segment, long byteOffset, double[] destination, int destinationIndex, int length) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        validateArrayRange(destination.length, destinationIndex, length);
        long byteLength = checkedMultiply(length, ValueLayout.JAVA_DOUBLE.byteSize());
        validateBulkAccess(segment, byteOffset, byteLength, ValueLayout.JAVA_DOUBLE);
        if (length > 0) {
            MemorySegment.copy(segment, ValueLayout.JAVA_DOUBLE, byteOffset, destination, destinationIndex, length);
        }
    }

    /**
     * Copies all elements of {@code source} into {@code segment} starting at {@code byteOffset}.
     */
    public void writeFloats(MemorySegment segment, long byteOffset, float[] source) {
        Objects.requireNonNull(source, "Source array must not be null");
        writeFloats(segment, byteOffset, source, 0, source.length);
    }

    /**
     * Copies {@code length} {@code float} values from {@code source[sourceIndex..]} into
     * {@code segment} starting at {@code byteOffset}.
     */
    public void writeFloats(
            MemorySegment segment, long byteOffset, float[] source, int sourceIndex, int length) {
        Objects.requireNonNull(source, "Source array must not be null");
        validateArrayRange(source.length, sourceIndex, length);
        long byteLength = checkedMultiply(length, ValueLayout.JAVA_FLOAT.byteSize());
        validateBulkAccess(segment, byteOffset, byteLength, ValueLayout.JAVA_FLOAT);
        if (length > 0) {
            MemorySegment.copy(source, sourceIndex, segment, ValueLayout.JAVA_FLOAT, byteOffset, length);
        }
    }

    /**
     * Copies {@code destination.length} {@code float} values from {@code segment} starting at
     * {@code byteOffset} into {@code destination}.
     */
    public void readFloats(MemorySegment segment, long byteOffset, float[] destination) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        readFloats(segment, byteOffset, destination, 0, destination.length);
    }

    /**
     * Copies {@code length} {@code float} values from {@code segment} starting at
     * {@code byteOffset} into {@code destination[destinationIndex..]}.
     */
    public void readFloats(
            MemorySegment segment, long byteOffset, float[] destination, int destinationIndex, int length) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        validateArrayRange(destination.length, destinationIndex, length);
        long byteLength = checkedMultiply(length, ValueLayout.JAVA_FLOAT.byteSize());
        validateBulkAccess(segment, byteOffset, byteLength, ValueLayout.JAVA_FLOAT);
        if (length > 0) {
            MemorySegment.copy(segment, ValueLayout.JAVA_FLOAT, byteOffset, destination, destinationIndex, length);
        }
    }

    /**
     * Copies all elements of {@code source} into {@code segment} starting at {@code byteOffset}.
     */
    public void writeInts(MemorySegment segment, long byteOffset, int[] source) {
        Objects.requireNonNull(source, "Source array must not be null");
        writeInts(segment, byteOffset, source, 0, source.length);
    }

    /**
     * Copies {@code length} {@code int} values from {@code source[sourceIndex..]} into
     * {@code segment} starting at {@code byteOffset}.
     */
    public void writeInts(
            MemorySegment segment, long byteOffset, int[] source, int sourceIndex, int length) {
        Objects.requireNonNull(source, "Source array must not be null");
        validateArrayRange(source.length, sourceIndex, length);
        long byteLength = checkedMultiply(length, ValueLayout.JAVA_INT.byteSize());
        validateBulkAccess(segment, byteOffset, byteLength, ValueLayout.JAVA_INT);
        if (length > 0) {
            MemorySegment.copy(source, sourceIndex, segment, ValueLayout.JAVA_INT, byteOffset, length);
        }
    }

    /**
     * Copies {@code destination.length} {@code int} values from {@code segment} starting at
     * {@code byteOffset} into {@code destination}.
     */
    public void readInts(MemorySegment segment, long byteOffset, int[] destination) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        readInts(segment, byteOffset, destination, 0, destination.length);
    }

    /**
     * Copies {@code length} {@code int} values from {@code segment} starting at
     * {@code byteOffset} into {@code destination[destinationIndex..]}.
     */
    public void readInts(
            MemorySegment segment, long byteOffset, int[] destination, int destinationIndex, int length) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        validateArrayRange(destination.length, destinationIndex, length);
        long byteLength = checkedMultiply(length, ValueLayout.JAVA_INT.byteSize());
        validateBulkAccess(segment, byteOffset, byteLength, ValueLayout.JAVA_INT);
        if (length > 0) {
            MemorySegment.copy(segment, ValueLayout.JAVA_INT, byteOffset, destination, destinationIndex, length);
        }
    }

    /**
     * Copies all elements of {@code source} into {@code segment} starting at {@code byteOffset}.
     */
    public void writeLongs(MemorySegment segment, long byteOffset, long[] source) {
        Objects.requireNonNull(source, "Source array must not be null");
        writeLongs(segment, byteOffset, source, 0, source.length);
    }

    /**
     * Copies {@code length} {@code long} values from {@code source[sourceIndex..]} into
     * {@code segment} starting at {@code byteOffset}.
     */
    public void writeLongs(
            MemorySegment segment, long byteOffset, long[] source, int sourceIndex, int length) {
        Objects.requireNonNull(source, "Source array must not be null");
        validateArrayRange(source.length, sourceIndex, length);
        long byteLength = checkedMultiply(length, ValueLayout.JAVA_LONG.byteSize());
        validateBulkAccess(segment, byteOffset, byteLength, ValueLayout.JAVA_LONG);
        if (length > 0) {
            MemorySegment.copy(source, sourceIndex, segment, ValueLayout.JAVA_LONG, byteOffset, length);
        }
    }

    /**
     * Copies {@code destination.length} {@code long} values from {@code segment} starting at
     * {@code byteOffset} into {@code destination}.
     */
    public void readLongs(MemorySegment segment, long byteOffset, long[] destination) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        readLongs(segment, byteOffset, destination, 0, destination.length);
    }

    /**
     * Copies {@code length} {@code long} values from {@code segment} starting at
     * {@code byteOffset} into {@code destination[destinationIndex..]}.
     */
    public void readLongs(
            MemorySegment segment, long byteOffset, long[] destination, int destinationIndex, int length) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        validateArrayRange(destination.length, destinationIndex, length);
        long byteLength = checkedMultiply(length, ValueLayout.JAVA_LONG.byteSize());
        validateBulkAccess(segment, byteOffset, byteLength, ValueLayout.JAVA_LONG);
        if (length > 0) {
            MemorySegment.copy(segment, ValueLayout.JAVA_LONG, byteOffset, destination, destinationIndex, length);
        }
    }

    /**
     * Copies {@code byteLength} bytes between two segments owned by this manager.
     *
     * @param source            source segment owned by this manager
     * @param sourceOffset      starting byte offset in {@code source}
     * @param destination       destination segment owned by this manager
     * @param destinationOffset starting byte offset in {@code destination}
     * @param byteLength        number of bytes to copy; must be non-negative
     */
    public void copySegment(
            MemorySegment source,
            long sourceOffset,
            MemorySegment destination,
            long destinationOffset,
            long byteLength) {
        ensureSegmentAccessible(source);
        ensureSegmentAccessible(destination);
        if (byteLength < 0L) {
            throw new IllegalArgumentException("Copy byte length must be non-negative, got: " + byteLength);
        }
        validateBounds(source, sourceOffset, byteLength);
        validateBounds(destination, destinationOffset, byteLength);
        if (byteLength > 0L) {
            MemorySegment.copy(source, sourceOffset, destination, destinationOffset, byteLength);
        }
    }

    /**
     * Zeroes all bytes in the given {@code segment}.
     */
    public void zeroMemory(MemorySegment segment) {
        ensureSegmentAccessible(segment);
        segment.fill((byte) 0);
    }

    /**
     * Zeroes all bytes in the primary segment.
     */
    public void zeroMemory() {
        zeroMemory(requirePrimarySegment());
    }

    // -------------------------------------------------------------------------
    // Alignment, diagnostics, and lifecycle management
    // -------------------------------------------------------------------------

    /**
     * Aligns {@code byteOffset} upward to the next multiple of {@code alignment}.
     *
     * @param byteOffset non-negative byte offset
     * @param alignment  positive power-of-two alignment
     * @return the smallest multiple of {@code alignment} greater than or equal to {@code byteOffset}
     */
    public static long alignUp(long byteOffset, long alignment) {
        if (byteOffset < 0) {
            throw new IllegalArgumentException("Byte offset must be non-negative, got: " + byteOffset);
        }
        validateAlignment(alignment);
        long mask = alignment - 1L;
        if (byteOffset > Long.MAX_VALUE - mask) {
            throw new IllegalArgumentException("Aligned offset overflows long for offset: " + byteOffset);
        }
        return (byteOffset + mask) & ~mask;
    }

    /**
     * Computes the byte offset of a field within a fixed-stride record array with overflow
     * validation.
     *
     * @param recordIndex       zero-based record index; must be non-negative
     * @param recordStrideBytes byte size of each record; must be positive
     * @param fieldOffset       byte offset of the field inside a record; must be non-negative
     * @return computed byte offset {@code recordIndex * recordStrideBytes + fieldOffset}
     */
    public static long recordByteOffset(long recordIndex, long recordStrideBytes, long fieldOffset) {
        if (recordIndex < 0L) {
            throw new IndexOutOfBoundsException("Record index must be non-negative, got: " + recordIndex);
        }
        validatePositiveSize(recordStrideBytes, "Record stride");
        if (fieldOffset < 0L || fieldOffset >= recordStrideBytes) {
            throw new IllegalArgumentException(
                    "Field offset must be within [0, " + recordStrideBytes + "), got: " + fieldOffset);
        }
        long baseOffset = checkedMultiply(recordIndex, recordStrideBytes);
        try {
            return Math.addExact(baseOffset, fieldOffset);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Record byte offset overflows 64-bit integer: " + baseOffset + " + " + fieldOffset, e);
        }
    }

    /**
     * Returns the {@link AllocationScope} of this manager.
     */
    public AllocationScope getScope() {
        return scope;
    }

    /**
     * Returns the cumulative number of native bytes allocated by this manager.
     */
    public long getTotalAllocatedBytes() {
        return totalAllocatedBytes.get();
    }

    /**
     * Returns the total number of allocations performed by this manager.
     */
    public int getAllocationCount() {
        return allocationCount.get();
    }

    /**
     * Returns {@code true} if {@link #close()} has completed and native memory has been released.
     */
    public boolean isClosed() {
        return closed.get() || !arena.scope().isAlive();
    }

    /**
     * Releases all native memory owned by the underlying {@link Arena}.
     *
     * <p>This method is idempotent: subsequent calls after the manager has been closed have no
     * effect. For {@link AllocationScope#CONFINED} managers, this method must be invoked on the
     * owning thread as required by {@link Arena#ofConfined()}.
     */
    @Override
    public void close() {
        if (closed.get()) {
            return;
        }
        synchronized (closeLock) {
            if (closed.get()) {
                return;
            }
            arena.close();
            closed.set(true);
            primarySegment = null;
        }
    }

    // -------------------------------------------------------------------------
    // Internal validation helpers
    // -------------------------------------------------------------------------

    private static Arena createArena(AllocationScope scope) {
        return switch (scope) {
            case CONFINED -> Arena.ofConfined();
            case SHARED -> Arena.ofShared();
        };
    }

    private MemorySegment requirePrimarySegment() {
        ensureOpen();
        MemorySegment segment = this.primarySegment;
        if (segment == null) {
            throw new IllegalStateException(
                    "No primary MemorySegment allocated. Construct with an initial size or call allocate(...) first.");
        }
        ensureSegmentAccessible(segment);
        return segment;
    }

    private void ensureOpen() {
        if (closed.get() || !arena.scope().isAlive()) {
            throw new IllegalStateException(
                    "OffHeapMemoryManager is closed; native memory cannot be accessed or allocated.");
        }
    }

    private void ensureSegmentAccessible(MemorySegment segment) {
        ensureOpen();
        Objects.requireNonNull(segment, "MemorySegment must not be null");
        if (!segment.scope().isAlive()) {
            throw new IllegalStateException("Target MemorySegment scope is no longer alive.");
        }
        if (!segment.scope().equals(arena.scope())) {
            throw new IllegalArgumentException(
                    "Target MemorySegment was not allocated by this OffHeapMemoryManager.");
        }
    }

    private void validateAccess(MemorySegment segment, long byteOffset, ValueLayout layout) {
        ensureSegmentAccessible(segment);
        validateBounds(segment, byteOffset, layout.byteSize());
        validateOffsetAlignment(segment, byteOffset, layout);
    }

    private void validateBulkAccess(
            MemorySegment segment, long byteOffset, long byteLength, ValueLayout elementLayout) {
        ensureSegmentAccessible(segment);
        validateBounds(segment, byteOffset, byteLength);
        if (byteLength > 0) {
            validateOffsetAlignment(segment, byteOffset, elementLayout);
        }
    }

    private static void validateBounds(MemorySegment segment, long byteOffset, long requiredBytes) {
        long capacity = segment.byteSize();
        if (byteOffset < 0) {
            throw new IndexOutOfBoundsException(
                    "Negative memory offset: " + byteOffset + " (segment size: " + capacity + " bytes)");
        }
        if (requiredBytes > capacity || byteOffset > capacity - requiredBytes) {
            throw new IndexOutOfBoundsException(
                    "Memory access out of bounds: offset=" + byteOffset
                            + ", requiredBytes=" + requiredBytes
                            + ", segmentSize=" + capacity);
        }
    }

    private static void validateOffsetAlignment(MemorySegment segment, long byteOffset, ValueLayout layout) {
        long alignment = layout.byteAlignment();
        if ((byteOffset % alignment) != 0L || ((segment.address() + byteOffset) % alignment) != 0L) {
            throw new IllegalArgumentException(
                    "Misaligned memory access for " + layout
                            + ": offset=" + byteOffset
                            + ", address=0x" + Long.toHexString(segment.address() + byteOffset)
                            + ", requiredAlignment=" + alignment + " bytes");
        }
    }

    private static void validatePositiveSize(long value, String label) {
        if (value <= 0L) {
            throw new IllegalArgumentException(label + " must be positive, got: " + value);
        }
    }

    private static void validateAlignment(long byteAlignment) {
        if (byteAlignment <= 0L || (byteAlignment & (byteAlignment - 1L)) != 0L) {
            throw new IllegalArgumentException(
                    "Byte alignment must be a positive power of two, got: " + byteAlignment);
        }
    }

    private static void validateMinimumAlignment(long byteAlignment, ValueLayout layout) {
        if (byteAlignment < layout.byteAlignment()) {
            throw new IllegalArgumentException(
                    "Alignment for " + layout + " must be at least "
                            + layout.byteAlignment() + " bytes, got: " + byteAlignment);
        }
    }

    private static long indexToByteOffset(long index, ValueLayout layout) {
        if (index < 0L) {
            throw new IndexOutOfBoundsException("Element index must be non-negative, got: " + index);
        }
        return checkedMultiply(index, layout.byteSize());
    }

    private static long checkedMultiply(long a, long b) {
        try {
            return Math.multiplyExact(a, b);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Byte size calculation overflows 64-bit integer: " + a + " * " + b, e);
        }
    }

    private static void validateArrayRange(int arrayLength, int startIndex, int length) {
        if (startIndex < 0 || length < 0 || startIndex > arrayLength - length) {
            throw new IndexOutOfBoundsException(
                    "Invalid array range: arrayLength=" + arrayLength
                            + ", startIndex=" + startIndex
                            + ", length=" + length);
        }
    }
}
