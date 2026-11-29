package com.wangzhenhua.pbvault;

/** pbvault 核心（libpbvault.so）。 */
public final class Vault {
    static { System.loadLibrary("pbvault"); }
    private Vault() {}

    /** 0 = 成功，负数 = 失败，原因见 lastError()。 */
    public static native int encrypt(String in, String out, String password, int memKiB, int iterations);
    public static native int decrypt(String in, String out, String password);

    /** 直接使用文件描述符，SAF 的 content:// 走这条。 */
    public static native int encryptFd(int inFd, int outFd, String password, long plainLen, int memKiB, int iters);
    public static native int decryptFd(int inFd, int outFd, String password);
    public static native long progress();
    public static native String lastError();
}
