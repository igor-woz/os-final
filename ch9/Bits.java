package ch9;

/** Bit helpers for address translation. Addresses are long so 32-bit values never look negative. */
public final class Bits {

    private Bits() {
    }

    public static long mask(int n) {
        return (1L << n) - 1;
    }

    public static long pageOf(long addr, int offsetBits) {
        return addr >>> offsetBits;
    }

    public static long offsetOf(long addr, int offsetBits) {
        return addr & mask(offsetBits);
    }

    public static long join(long frame, long offset, int offsetBits) {
        return (frame << offsetBits) | offset;
    }

    public static String bin(long x, int bits) {
        if (bits <= 0) return "";
        String s = Long.toBinaryString(x);
        if (s.length() > bits) s = s.substring(s.length() - bits);
        return "0".repeat(bits - s.length()) + s;
    }

    /** log2 of a power of two; throws otherwise. */
    public static int log2(long x) {
        if (x <= 0 || Long.bitCount(x) != 1) throw new IllegalArgumentException(x + " is not a power of 2");
        return Long.numberOfTrailingZeros(x);
    }

    /** Accepts decimal ("13") or hex ("0x1F"). */
    public static long parse(String s) {
        s = s.trim().toLowerCase();
        if (s.startsWith("0x")) return Long.parseLong(s.substring(2), 16);
        return Long.parseLong(s);
    }

    public static long[] parseList(String s) {
        String[] parts = s.trim().split("[,\\s]+");
        long[] out = new long[parts.length];
        for (int i = 0; i < parts.length; i++) out[i] = parse(parts[i]);
        return out;
    }
}
