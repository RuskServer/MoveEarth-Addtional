package com.ruskserver.moveearth_addtional.terrainlod;

/**
 * One sampled terrain cell. Pure value type packed into a single long for caches and packets.
 * Bit layout: 63..48 height (short), 47 water flag, 46..39 red, 38..31 green, 30..23 blue, 0 present.
 */
public record TerrainCell(short height, boolean water, byte r, byte g, byte b) {
    /** Blocks per cell edge. Fixed so server and client always agree. */
    public static final int CELL = 4;

    public long pack() {
        long v = ((long) height & 0xFFFFL) << 48;
        if (water) v |= 1L << 47;
        v |= (long) (r & 0xFF) << 39;
        v |= (long) (g & 0xFF) << 31;
        v |= (long) (b & 0xFF) << 23;
        return v | 1L;
    }

    /** Convenience factory for callers that hold colors as ints. */
    public static long pack(short height, boolean water, int r, int g, int b) {
        return new TerrainCell(height, water, (byte) r, (byte) g, (byte) b).pack();
    }

    public static TerrainCell unpack(long packed) {
        short height = (short) ((packed >>> 48) & 0xFFFFL);
        boolean water = ((packed >>> 47) & 1L) != 0;
        byte r = (byte) ((packed >>> 39) & 0xFFL);
        byte g = (byte) ((packed >>> 31) & 0xFFL);
        byte b = (byte) ((packed >>> 23) & 0xFFL);
        return new TerrainCell(height, water, r, g, b);
    }

    // The former padding stores depth (12 bits), underside map colour (6) and coverage (4).
    public static long island(int top,int bottom,int color,int rock,int columns,boolean water) {
        int depth=Math.clamp(top-bottom,1,4095);
        return pack((short)top,water,color>>16,color>>8,color & ~7) | ((long)depth<<11)
                | ((rock&63L)<<5) | ((Math.clamp(columns,1,16)-1L)<<1);
    }
    // Keep the wire size at 64 bits. Only hanging streams trade the low three red/green
    // bits for a six-bit length. Blue bit 0 marks lava, bits 1-2 identify the stream.
    public static long fluids(long cell, boolean lava, int stream, int length) {
        long v=(cell & ~(7L<<23)) | ((lava?1L:0L)<<23);
        if(stream==0 || length<=0) return v;
        int units=Math.clamp(Math.round(length/6f),1,63);
        return (v & ~((7L<<39)|(7L<<31))) | ((long)stream<<24)
                | ((long)(units>>3)<<39) | ((long)(units&7)<<31);
    }
    public static boolean lava(long cell) { return depth(cell)>0 && (cell&(1L<<23))!=0; }
    public static int stream(long cell) { return depth(cell)==0?0:(int)(cell>>>24)&3; }
    public static int streamLength(long cell) {
        return stream(cell)==0?0:6*((int)(cell>>>36)&56 | (int)(cell>>>31)&7);
    }

    public static int depth(long v) { return (int)(v>>>11)&4095; }
    public static int rock(long v) { return (int)(v>>>5)&63; }
    public static int columns(long v) { return !present(v)?0:depth(v)==0?16:1+((int)(v>>>1)&15); }

    public static boolean present(long packed) {
        return (packed & 1L) != 0;
    }
}
