package com.ruskserver.moveearth_addtional.industry;

/** Inputs are grouped by purpose, then by physical row. Empty rows retain their network slots. */
record MachineLanes(int rows, int inputsPerRow) {
    MachineLanes {
        if (rows < 1 || inputsPerRow < 0) throw new IllegalArgumentException("Invalid machine layout");
    }

    int inputs() { return rows * inputsPerRow; }

    int inputSlot(int row, int input) {
        return java.util.Objects.checkIndex(input, inputsPerRow) * rows + java.util.Objects.checkIndex(row, rows);
    }

    int buttonRow(int button) {
        return button < 0 || button / 4 >= rows ? -1 : button / 4;
    }
}
