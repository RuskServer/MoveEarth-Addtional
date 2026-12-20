package com.ruskserver.moveearth_addtional.industry;

interface ClockHost {
    /** Null for non-processing variants such as boilers. */
    ProductionClock productionClock();
}
