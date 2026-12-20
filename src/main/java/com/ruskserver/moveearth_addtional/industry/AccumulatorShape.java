package com.ruskserver.moveearth_addtional.industry;

/** Coordinates are measured from the front lower corner along across, up, inward. */
record AccumulatorShape(int width, int length) {
    static final int MAX_WIDTH = 4, MAX_LENGTH = 16;
    static final int LIMIT = MAX_WIDTH * MAX_WIDTH * MAX_LENGTH;
    static final AccumulatorShape SINGLE = new AccumulatorShape(1, 1);

    static AccumulatorShape fit(int w, int h, int depth, int count) {
        if (w != h || w < 1 || w > MAX_WIDTH || depth < 1 || depth > MAX_LENGTH
                || count != w * h * depth) return SINGLE;
        return new AccumulatorShape(w, depth);
    }

    boolean port(int x, int y, int depth) {
        return depth == length - 1 && Math.abs(2*x + 1 - width) <= 1 && Math.abs(2*y + 1 - width) <= 1;
    }

    int capacity() { return width * width * length * 1600; }
}
