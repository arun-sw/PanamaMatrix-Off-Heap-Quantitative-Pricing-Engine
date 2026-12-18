package com.panamamatrix.vector;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.ByteOrder;
import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;

/** Operates on caller-owned native segments; never closes or retains them. */
public final class OffHeapVectorEngine {
    private static final VectorSpecies<Float> S=FloatVector.SPECIES_256;
    private OffHeapVectorEngine(){}
    private static void check(MemorySegment a,MemorySegment b,MemorySegment out,long n){if(n<0)throw new IllegalArgumentException("Element count must be non-negative");long bytes=Math.multiplyExact(n,Float.BYTES);if(a==null||b==null||out==null)throw new IllegalArgumentException("Segments must not be null");if(a.byteSize()<bytes||b.byteSize()<bytes||out.byteSize()<bytes)throw new IllegalArgumentException("Segment is smaller than requested element count");}
    public static void add(MemorySegment a,MemorySegment b,MemorySegment out,long n){binary(a,b,out,n,0);} public static void multiply(MemorySegment a,MemorySegment b,MemorySegment out,long n){binary(a,b,out,n,1);}
    private static void binary(MemorySegment a,MemorySegment b,MemorySegment out,long n,int op){check(a,b,out,n);long i=0,lim=n-n%S.length();for(;i<lim;i+=S.length()){long p=i*Float.BYTES;FloatVector x=FloatVector.fromMemorySegment(S,a,p,ByteOrder.nativeOrder()),y=FloatVector.fromMemorySegment(S,b,p,ByteOrder.nativeOrder());(op==0?x.add(y):x.mul(y)).intoMemorySegment(out,p,ByteOrder.nativeOrder());}for(;i<n;i++){long p=i*Float.BYTES;float x=a.getAtIndex(ValueLayout.JAVA_FLOAT,i),y=b.getAtIndex(ValueLayout.JAVA_FLOAT,i);out.setAtIndex(ValueLayout.JAVA_FLOAT,i,op==0?x+y:x*y);}}
    public static void scale(MemorySegment a,MemorySegment out,long n,float factor){if(n<0)throw new IllegalArgumentException("Element count must be non-negative");long bytes=Math.multiplyExact(n,Float.BYTES);if(a==null||out==null||a.byteSize()<bytes||out.byteSize()<bytes)throw new IllegalArgumentException("Invalid or undersized segment");long i=0,lim=n-n%S.length();FloatVector f=FloatVector.broadcast(S,factor);for(;i<lim;i+=S.length()){long p=i*Float.BYTES;FloatVector.fromMemorySegment(S,a,p,ByteOrder.nativeOrder()).mul(f).intoMemorySegment(out,p,ByteOrder.nativeOrder());}for(;i<n;i++)out.setAtIndex(ValueLayout.JAVA_FLOAT,i,a.getAtIndex(ValueLayout.JAVA_FLOAT,i)*factor);}

    /** Reads the first n floats from each caller-owned, float-aligned segment. */
    public static float dot(MemorySegment left, MemorySegment right, long n) {
        if (n < 0 || left == null || right == null
                || n > left.byteSize() / Float.BYTES || n > right.byteSize() / Float.BYTES) {
            throw new IllegalArgumentException("Invalid count or undersized input segment");
        }

        FloatVector sum = FloatVector.zero(S);
        long vectorEnd = n - n % S.length();
        long i = 0;
        for (; i < vectorEnd; i += S.length()) {
            long offset = i * Float.BYTES;
            FloatVector a = FloatVector.fromMemorySegment(S, left, offset, ByteOrder.nativeOrder());
            FloatVector b = FloatVector.fromMemorySegment(S, right, offset, ByteOrder.nativeOrder());
            sum = sum.add(a.mul(b));
        }
        float result = sum.reduceLanes(VectorOperators.ADD);
        for (; i < n; i++) {
            result += left.getAtIndex(ValueLayout.JAVA_FLOAT, i)
                    * right.getAtIndex(ValueLayout.JAVA_FLOAT, i);
        }
        return result;
    }
}
