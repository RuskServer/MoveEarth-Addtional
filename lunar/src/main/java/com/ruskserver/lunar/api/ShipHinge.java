package com.ruskserver.lunar.api;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/** Saved hinge definition. Each anchor and unit axis is in its respective ship's local frame. */
public record ShipHinge(UUID id, UUID firstShip, Vec3 firstAnchor, Vec3 firstAxis,
                        UUID secondShip, Vec3 secondAnchor, Vec3 secondAxis) {}
