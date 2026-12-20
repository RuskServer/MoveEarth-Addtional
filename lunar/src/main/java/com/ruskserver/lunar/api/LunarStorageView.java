package com.ruskserver.lunar.api;

import net.minecraft.world.Container;

/** A menu-facing view of persistent storage mounted on a Lunar ship. */
public interface LunarStorageView extends Container {
    Container storage();
}
