package com.ruskserver.moveearth_addtional.client.block;

/** World-space lanes. A pair differs on every axis, including the axis
 * shared by two perpendicular runs. Neighbours need no layout negotiation. */
final class BundleLayout {
    static final float RADIUS=1.5f/16;
    static final float COLLAR=1.84f/16;
    private BundleLayout() {}

    static float offset(int bit,int axis) {
        float distance=switch(bit) {
            case 8 -> -4f;
            case 2 -> 0f;
            case 1 -> 4f;
            default -> throw new IllegalArgumentException();
        };
        return (axis==0 ? distance : -distance)/16;
    }
}
