package com.panamamatrix.vector;

/** Straight-line baseline operations over single-precision arrays. */
public final class ScalarMathEngine {
    private ScalarMathEngine() {}
    private static void same(float[] a, float[] b) { if (a == null || b == null) throw new IllegalArgumentException("Arrays must not be null"); if (a.length != b.length) throw new IllegalArgumentException("Array lengths must match"); }
    private static float[] binary(float[] a, float[] b, int op) { same(a,b); float[] r=new float[a.length]; for(int i=0;i<a.length;i++) r[i]=switch(op){case 0->a[i]+b[i];case 1->a[i]-b[i];case 2->a[i]*b[i];default->a[i]/b[i];}; return r; }
    public static float[] add(float[] a,float[] b){return binary(a,b,0);} public static float[] subtract(float[] a,float[] b){return binary(a,b,1);} public static float[] multiply(float[] a,float[] b){return binary(a,b,2);} public static float[] divide(float[] a,float[] b){return binary(a,b,3);}
    public static float[] scale(float[] a,float factor){if(a==null)throw new IllegalArgumentException("Array must not be null");float[] r=new float[a.length];for(int i=0;i<a.length;i++)r[i]=a[i]*factor;return r;}
    public static float dot(float[] a,float[] b){same(a,b);float s=0;for(int i=0;i<a.length;i++)s+=a[i]*b[i];return s;}
}
