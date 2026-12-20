package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractFurnaceBlockEntity.class)
abstract class SkillFurnaceMixin {
    @Shadow int litTime;
    @Shadow int cookingProgress;
    @Shadow int cookingTotalTime;
    @Unique private double moveearth$speed;
    @Unique private double moveearth$savings;

    // Only run when vanilla advances the recipe. Never accelerate an obstructed output.
    @Inject(method="serverTick",at=@At(value="FIELD",
            target="Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;cookingProgress:I",
            opcode=181,ordinal=0,shift=At.Shift.AFTER),require=0)
    private static void moveearth$work(Level level,BlockPos pos,BlockState state,AbstractFurnaceBlockEntity furnace,CallbackInfo ci) {
        if(!(level instanceof ServerLevel world)) return;
        var self=(SkillFurnaceMixin)(Object)furnace;
        if(self.cookingProgress==1) {
            var input=furnace.getItem(0);
            var actor=SkillEffects.takeActor(furnace,input);
            self.moveearth$speed=0;
            self.moveearth$savings=0;
            if(furnace instanceof SmokerBlockEntity) {
                self.moveearth$speed=SkillEffects.furnace(world,furnace,actor,17);
                self.moveearth$savings=SkillEffects.furnace(world,furnace,actor,18);
            } else if(furnace instanceof BlastFurnaceBlockEntity &&
                    BuiltInRegistries.ITEM.getKey(input.getItem()).toString().equals("moveearth_addtional:bronze_dust")) {
                self.moveearth$savings=SkillEffects.furnace(world,furnace,actor,35);
            } else if(input.is(Items.COBBLESTONE)||input.is(Items.STONE)||input.is(Items.COBBLED_DEEPSLATE)) {
                self.moveearth$savings=SkillEffects.furnace(world,furnace,actor,21);
            }
        }
        if(self.moveearth$speed>0 && self.cookingProgress<self.cookingTotalTime && world.random.nextDouble()*100<self.moveearth$speed)
            self.cookingProgress++;
        if(self.moveearth$savings>0 && self.cookingProgress>1 && world.random.nextDouble()*100<self.moveearth$savings)
            self.litTime++;
    }
}
