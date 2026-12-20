package com.ruskserver.moveearth_addtional.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunarshipCommandTest {
    @Test void exportNamesAcceptPlainIdentifiers() {
        assertTrue(LunarshipCommand.validExportName("alpha"));
        assertTrue(LunarshipCommand.validExportName("my-ship_01"));
        assertTrue(LunarshipCommand.validExportName("A.b-c_d"));
    }

    @Test void exportNamesRejectTraversalAndBlankNames() {
        assertFalse(LunarshipCommand.validExportName(""));
        assertFalse(LunarshipCommand.validExportName("../secret"));
        assertFalse(LunarshipCommand.validExportName("a/b"));
        assertFalse(LunarshipCommand.validExportName("a..b"));
        assertFalse(LunarshipCommand.validExportName("name with spaces"));
        assertFalse(LunarshipCommand.validExportName("x".repeat(65)));
    }
}
