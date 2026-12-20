package com.ruskserver.moveearth_addtional.industry;

interface DriveHost {
    MachineDrive drive();
    default int productionTier() { return 0; }
    default boolean recoveryReady(boolean active) { return drive().canRecover(); }
}
