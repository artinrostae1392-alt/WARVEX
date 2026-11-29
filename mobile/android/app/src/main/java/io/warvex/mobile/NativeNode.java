package io.warvex.mobile;

public final class NativeNode {
    static {
        System.loadLibrary("warvex-node");
    }

    private NativeNode() {}

    public static native int startNode(String rootPath, String cachePath);
}
