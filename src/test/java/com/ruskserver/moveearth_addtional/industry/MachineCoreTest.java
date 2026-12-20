package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MachineCoreTest {
    @Test void buttonsAndInterleavedSlotsReferToSameRow() {
        var layout = new MachineLanes(3, 3);
        assertEquals(9, layout.inputs());
        for (int row = 0; row < 3; row++) {
            for (int input = 0; input < 3; input++)
                assertEquals(input * 3 + row, layout.inputSlot(row, input));
            for (int limit = 0; limit < 4; limit++)
                assertEquals(row, layout.buttonRow(row * 4 + limit));
        }
        assertEquals(-1, layout.buttonRow(-1));
        assertEquals(-1, layout.buttonRow(12));
        assertEquals(2, new MachineLanes(1, 3).inputSlot(0, 2));
        assertThrows(IndexOutOfBoundsException.class, () -> layout.inputSlot(3, 0));
    }

    @Test void simulatedAndRejectedTransfersKeepOriginalOperator() {
        assertFalse(MachineTransfer.accepted(10, 0, true));
        assertFalse(MachineTransfer.accepted(10, 10, false));
        assertTrue(MachineTransfer.accepted(10, 9, false));
        assertTrue(MachineTransfer.accepted(10, 0, false));
    }

    @Test void starvationDoesNotAccumulateBoost() {
        var clock = new ProductionClock();
        var drive = new MachineDrive();
        drive.boost = 3;
        drive.carry = 2;
        assertEquals(0, ProcessingCycle.work(clock, 1, 400, 0, drive));
        assertEquals(0, ProcessingCycle.work(clock, 1, 0, 400, drive));
        assertEquals(2, drive.carry);
    }

    @Test void compareLegacyStepsAndCostsThroughSaveAndReload() {
        for (boolean boosted : new boolean[]{false, true}) {
            var old = new ProductionClock();
            var current = new ProductionClock();
            old.select("ore");
            current.select("ore");
            var shaft = new MachineDrive();
            var reference = new MachineDrive();
            shaft.boost = reference.boost = 5;
            for (int tick = 1; tick <= 9000; tick++) {
                int budget = tick % 9 + 1;
                int left = tick % 23 + 1;
                int ordinary = budget > 1 && left > 1 && tick % 3 == 0 ? 2 : 1;
                int units = ordinary;
                if (boosted) units += reference.extraSteps(Math.min(budget - units, left - units));
                int expected = old.advance(units, Math.min(budget, left));
                int actual = ProcessingCycle.work(current, ordinary, left, budget, boosted ? shaft : null);
                assertEquals(expected, actual);
                assertEquals(old.pay(expected * 7), current.pay(actual * 7));
                old.worked(true);
                current.worked(true);
                if (tick % 997 == 0) {
                    var saved = new CompoundTag();
                    current.save(saved);
                    current = new ProductionClock();
                    current.load(saved);
                }
                assertEquals(old.display(), current.display());
            }
        }
    }
}
