package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AircraftControlsTest {
    @Test void oldSavesAndEveryConfigurationRoundTrip() {
        assertEquals(CockpitSettings.DEFAULT, CockpitSettings.decode(0));
        assertEquals(CockpitSettings.DEFAULT, CockpitSettings.decode(-1));
        for (int i=0;i<512;i++) assertEquals(i, CockpitSettings.decode(i).encode());
    }

    @Test void throttleHoldsAndNoHoverOrReverse() {
        var controls = new AircraftControls();
        for (int i=0;i<80;i++) controls.updateThrottle(1,true);
        controls.updateThrottle(0,true);
        assertEquals(100, controls.throttle());
        var jets = List.of(new FlightAllocator.Jet(new Vector3d(),new Vector3d(0,0,1),100),
                new FlightAllocator.Jet(new Vector3d(),new Vector3d(0,1,0),100),
                new FlightAllocator.Jet(new Vector3d(),new Vector3d(0,0,-1),100));
        Vec3 front = new Vec3(0,0,1);
        assertArrayEquals(new double[]{48,0,0}, controls.outputs(jets,front,false),1e-6);
        assertArrayEquals(new double[3],controls.outputs(jets,front,true),1e-6);
        controls.updateThrottle(-1,true);
        assertEquals(98,controls.throttle());
        controls.updateThrottle(0,false);
        assertEquals(0,controls.throttle());
    }

    @Test void bankTracksTurnAndCentersIndependentlyOfManualRoll() {
        var controls = new AircraftControls();
        var settings = CockpitSettings.decode(1);
        assertTrue(controls.bank(0,45,settings)>0);
        assertEquals(0,controls.bank(0,0,settings));
        double bank=controls.bank(-1,0,settings);
        assertEquals(bank,controls.bank(0,0,settings));
        assertTrue(controls.bank(0,0,CockpitSettings.decode(3))>bank);
    }

    @Test void reducedAuthorityAtLowSpeedAndHighIncidence() {
        assertEquals(0,AircraftControls.authority(-10,0));
        assertEquals(.25,AircraftControls.authority(6,0));
        assertEquals(1,AircraftControls.authority(14,0));
        assertEquals(0,AircraftControls.authority(14,AircraftControls.incidence(14,-14)));
    }
}
