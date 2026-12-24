package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;

/** Arena-only, never creates stacks, saved cargo or drops. One counter per physical rack. */
final class ReadyStock {
    private int spent;
    private int bore;
    private int row;
    private int rows = 1;

    void layout(int index, int count) {
        row = index;
        rows = count;
    }

    int capacity(int caliber, int casing) {
        var size = BulkInventory.shellSize(caliber, casing);
        int local = row % 3;
        if (local % size.height() != 0 || local + size.height() > 3 || row + size.height() > rows) return 0;
        return (AmmoStore.RACKS / size.width()) * 64;
    }

    int remaining(int caliber, int casing) { return Math.max(0, capacity(caliber, casing) - spent); }
    int missingCaliber() { return spent > 0 ? bore : 0; }

    boolean fire(int caliber, int casing) {
        if (remaining(caliber, casing) == 0) return false;
        bore = Math.max(bore, caliber);
        spent++;
        return true;
    }

    boolean refill() {
        if (spent == 0) return false;
        if (--spent == 0) bore = 0;
        return true;
    }
}
