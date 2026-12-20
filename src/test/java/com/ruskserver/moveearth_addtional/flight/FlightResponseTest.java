package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static com.ruskserver.moveearth_addtional.flight.FlightAllocator.*;
import static org.junit.jupiter.api.Assertions.*;

class FlightResponseTest {
    private static final Vector3d ZERO = new Vector3d();
    private static final Vector3d UP = new Vector3d(0, 1, 0);

    private static Jet lift(double x, double rating, Response size) {
        return new Jet(new Vector3d(x, 0, 0), UP, rating, size);
    }

    @Test void fullLiftImmediatelyButNoFreeClimbOrPowerAfterCutoff() {
        for (Response size : Response.values()) {
            var a = new FlightAllocator();
            var jets = List.of(lift(0, 6000, size));
            var output = a.fly(jets, ZERO, 5500, ZERO, ZERO);
            assertEquals(5500, output[0], 1);
            output = a.fly(jets, ZERO, 5500, new Vector3d(0, 5000, 0), ZERO);
            assertTrue(output[0] > 5500 && output[0] <= 6000);
            assertEquals(0, a.liftShortfall(), 1);
            output = a.fly(List.of(lift(0, 0, size)), ZERO, 5500, ZERO, ZERO);
            assertEquals(0, output[0]);
            assertEquals(5500, a.liftShortfall());
        }
    }

    @Test void mixedPressureAndLayoutChangesCannotTransferSpool() {
        var a = new FlightAllocator();
        var steam = lift(0, 720, Response.SMALL);
        var large = lift(0, 6000, Response.LARGE);
        var climb = new Vector3d(0, 2000, 0);
        var jets = List.of(steam, large);
        var out = a.fly(jets, ZERO, 6200, ZERO, ZERO);
        assertEquals(6200, out[0] + out[1], 2);
        out = a.fly(List.of(lift(0, 0, Response.SMALL), large), ZERO, 6200, climb, ZERO);
        assertEquals(0, out[0]);
        assertEquals(6000, out[1], 1);
        assertEquals(200, a.liftShortfall(), 1);
        for (int i = 0; i < 15; i++) a.fly(jets, ZERO, 3500, climb, ZERO);
        a.reset();
        out = a.fly(List.of(large, steam), ZERO, 3500, ZERO, ZERO);
        assertEquals(3500, out[0] + out[1], 2);
    }

    @Test void differentialThrustGeneratesTorqueWithoutLosingHover() {
        for (var size : Response.values()) {
            var a = new FlightAllocator();
            var jets = List.of(lift(-3, 1000, size), lift(3, 1000, size));
            for (int i = 0; i < 12; i++) a.fly(jets, ZERO, 1000, ZERO, ZERO);
            var out = a.fly(jets, ZERO, 1000, ZERO, new Vector3d(0, 0, 5000));
            assertEquals(1000, out[0] + out[1], 2);
            assertEquals(6000 * size.maneuverFraction / size.rampTicks, (out[1] - out[0]) * 3, 3);
        }
        assertEquals(1, FlightAttitude.turnGain(4));
        assertEquals(.25, FlightAttitude.turnGain(144));
    }

    // A single centered vertical jet minimizes 5²*(force-weight)² + .003*force².
    private static double expectedSupport(double weight) {
        return weight * 25 / 25.003;
    }

    @Test void largeMainEngineRampsOverTenTicksAndHoldsRatedLift() {
        for (boolean steam : new boolean[]{true,false}) {
            double rating = ThrusterBlock.Size.LARGE.maximumThrust(steam);
            double drive = steam ? 6912 : 9216;
            assertEquals(steam ? 21600 : 28800, rating);
            var a = new FlightAllocator();
            var jets = List.of(lift(0,rating,Response.LARGE),
                    new Jet(ZERO,new Vector3d(1,0,0),rating,Response.LARGE));
            for (int tick=1; tick<=12; tick++) {
                var out = a.fly(jets,ZERO,rating,new Vector3d(40000,0,0),ZERO);
                assertEquals(expectedSupport(rating),out[0],.01);
                assertEquals(drive*Math.min(1,tick/10.0),out[1],1);
            }
        }
    }

    @Test void matchedLoadingAccelerationAndBraking() {
        double lastVelocity = Double.POSITIVE_INFINITY;
        double lastDistance = 0;
        for (var size : Response.values()) {
            double rating = ThrusterBlock.Size.valueOf(size.name()).maximumThrust(false);
            double mass = rating * .80 / 9.8;
            var a = new FlightAllocator();
            var jets = List.of(lift(0, rating, size), new Jet(ZERO, new Vector3d(1, 0, 0), rating, size),
                    new Jet(ZERO, new Vector3d(-1, 0, 0), rating, size));
            double speed = 0, distance = 0, first = 0;
            for (int tick = 0; tick < 600; tick++) {
                double request = tick < 240 ? 13 : 0;
                double accel = Math.clamp((request - speed) * 1.25, -7, 7);
                var out = a.fly(jets, ZERO, mass * 9.8, new Vector3d(accel * mass, 0, 0), ZERO);
                assertEquals(expectedSupport(mass * 9.8), out[0], .01);
                speed += (out[1] - out[2]) / mass / 20;
                if (tick == 19) first = speed;
                if (tick == 239) assertEquals(13, speed, .05);
                if (tick >= 240) distance += speed / 20;
                if (tick == 599) {
                    assertEquals(0, speed, .01);
                    assertTrue(out[1] + out[2] < 1);
                }
            }
            System.out.printf("%s speed1=%.2f stopDistance=%.2f%n", size, first, distance);
            assertTrue(first < lastVelocity && distance > lastDistance);
            lastVelocity = first;
            lastDistance = distance;
        }
    }
}
