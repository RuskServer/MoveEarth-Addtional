package com.ruskserver.moveearth_addtional.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import com.ruskserver.moveearth_addtional.s2.combat.RealPlayers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Attribute actual ingredient deposits only, including shift-clicks and drag fills. */
@Mixin(AbstractContainerMenu.class)
abstract class SkillFurnaceMenuMixin {
    @WrapMethod(method="clicked")
    private void moveearth$deposit(int slot,int button,ClickType click,Player player,Operation<Void> original) {
        var actor=RealPlayers.real(player);
        if(actor==null || !((Object)this instanceof AbstractFurnaceMenu menu)
                || !(menu.getSlot(0).container instanceof AbstractFurnaceBlockEntity furnace)) {
            original.call(slot,button,click,player);
            return;
        }
        var before=furnace.getItem(0).copy();
        original.call(slot,button,click,player);
        var after=furnace.getItem(0);
        if(!after.isEmpty() && (after.getCount()>before.getCount() || !ItemStack.isSameItemSameComponents(after,before)))
            SkillEffects.deposit(furnace,actor,after);
    }
}
