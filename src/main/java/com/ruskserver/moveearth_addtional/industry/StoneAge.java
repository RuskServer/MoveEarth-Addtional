package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StoneAge {
    private static final String PREFIX = "industry.moveearth_addtional.";
    public static final int GRAVEL_PER_WASH = 16;

    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Moveearth_addtional.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<CokeOvenMenu>> MENU = MENUS.register("coke_oven",
            () -> new MenuType<>(CokeOvenMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<CokeOvenMenu>> BLAST_FURNACE_MENU =
            MENUS.register("primitive_blast_furnace", () -> new MenuType<>(
                    (id, inventory) -> new CokeOvenMenu(id, inventory, null, true), FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<Item, AxeItem> FLINT_HATCHET = ModItems.ITEMS.register("flint_hatchet",
            () -> new AxeItem(Tiers.WOOD, new Item.Properties()
                    .attributes(AxeItem.createAttributes(Tiers.WOOD, 6.0F, -3.2F))));
    private static final DeferredHolder<Item, Item> HAMMER = ModItems.ITEMS.register("stone_hammer",
            () -> new StoneHammer(new Item.Properties().durability(96)));
    private static final DeferredHolder<Item, Item> PAN = ModItems.ITEMS.register("wooden_washing_pan",
            () -> new WashingPan(new Item.Properties().stacksTo(1)));
    private static final DeferredHolder<Item, Item> COPPER_DUST = material("copper_dust");
    static final DeferredHolder<Item, Item> TIN_DUST = material("tin_dust");
    private static final DeferredHolder<Item, Item> BRONZE_DUST = material("bronze_dust");
    public static final DeferredHolder<Item, Item> BRONZE = material("bronze_ingot");
    private static final DeferredHolder<Item, Item> UNFIRED_BRICK = material("unfired_firebrick");
    private static final DeferredHolder<Item, Item> BRICK = material("firebrick");
    private static final DeferredHolder<Item, Item> PIPE = material("exhaust_pipe");
    public static final DeferredHolder<Item, Item> COKE = material("coke");

    static final DeferredHolder<Block, CokeOvenBlock> CASING =
            ovenBlock("coke_oven_casing", CokeOvenBlock.Kind.CASING);
    static final DeferredHolder<Block, CokeOvenBlock> FIREBOX =
            ovenBlock("coke_oven_firebox", CokeOvenBlock.Kind.FIREBOX);
    static final DeferredHolder<Block, CokeOvenBlock> EXHAUST =
            ovenBlock("coke_oven_exhaust", CokeOvenBlock.Kind.EXHAUST);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CokeOvenEntity>> OVEN =
            ModBlockEntities.BLOCK_ENTITIES.register("coke_oven",
                    () -> BlockEntityType.Builder.of(CokeOvenEntity::new, FIREBOX.get(), EarlyElectricalAge.FIREBOX.get()).build(null));
    private static final DeferredHolder<Item, BlockItem> CASING_ITEM = blockItem(CASING);
    private static final DeferredHolder<Item, BlockItem> FIREBOX_ITEM = blockItem(FIREBOX);
    private static final DeferredHolder<Item, BlockItem> EXHAUST_ITEM = blockItem(EXHAUST);

    private StoneAge() {}

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }

    public static void creativeItems(Consumer<Item> output) {
        for (var item : List.of(FLINT_HATCHET, HAMMER, PAN, COPPER_DUST, TIN_DUST, BRONZE_DUST, BRONZE,
                UNFIRED_BRICK, BRICK, PIPE, COKE, CASING_ITEM, FIREBOX_ITEM, EXHAUST_ITEM)) {
            output.accept(item.get());
        }
    }

    public static MutableComponent text(String key, Object... args) {
        return Component.translatable(PREFIX + key, args);
    }

    private static DeferredHolder<Item, Item> material(String name) {
        return ModItems.ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    private static DeferredHolder<Block, CokeOvenBlock> ovenBlock(
            String name, CokeOvenBlock.Kind kind) {
        return ModBlocks.BLOCKS.register(name, () -> {
            var properties = BlockBehaviour.Properties.of().strength(3.5f, 6f).requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(CokeOvenBlock.PART) == CokeOvenBlock.DOOR
                            && state.getValue(CokeOvenBlock.GLOW) ? 10 : 0);
            return kind == CokeOvenBlock.Kind.FIREBOX
                    ? new CokeOvenBlock.Firebox(properties) : new CokeOvenBlock(properties, kind);
        });
    }

    private static DeferredHolder<Item, BlockItem> blockItem(DeferredHolder<Block, CokeOvenBlock> block) {
        return ModItems.ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static final class StoneHammer extends Item {
        StoneHammer(Properties properties) { super(properties); }
        @Override public boolean hasCraftingRemainingItem(ItemStack stack) { return true; }
        @Override public ItemStack getCraftingRemainingItem(ItemStack stack) {
            if(net.neoforged.neoforge.common.CommonHooks.getCraftingPlayer() instanceof ServerPlayer player
                    && SkillEffects.roll(player,27)) return stack.copyWithCount(1);
            int nextDamage = stack.getDamageValue() + 1;
            if (nextDamage >= stack.getMaxDamage()) return ItemStack.EMPTY;
            ItemStack remainder = stack.copyWithCount(1);
            remainder.setDamageValue(nextDamage);
            return remainder;
        }
    }

    private static final class WashingPan extends Item {
        WashingPan(Properties properties) { super(properties); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack pan = player.getItemInHand(hand);
            var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(pan);
            var water = level.getFluidState(hit.getBlockPos());
            if (!water.is(FluidTags.WATER) || !water.isSource()) return InteractionResultHolder.pass(pan);
            if (!(player instanceof ServerPlayer server)) return InteractionResultHolder.sidedSuccess(pan, true);
            var other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            int required=Math.max(1,(int)Math.round(GRAVEL_PER_WASH*(1-SkillEffects.action(server,28)/100)));
            ItemStack gravel = player.getItemInHand(other);
            if (!gravel.is(Items.GRAVEL) || gravel.getCount() < required) {
                server.sendSystemMessage(MoveEarthMessage.error(text("wash.gravel", required)));
                return InteractionResultHolder.fail(pan);
            }
            ItemStack tin = new ItemStack(TIN_DUST.get());
            if (!player.isCreative() && gravel.getCount() == required) {
                player.setItemInHand(other, tin);
            } else {
                if (!player.getInventory().add(tin)) {
                    server.sendSystemMessage(MoveEarthMessage.error(text("wash.full")));
                    return InteractionResultHolder.fail(pan);
                }
                if (!player.isCreative()) gravel.shrink(required);
            }
            TechnologyProgress.record(server, "wash_gravel");
            SkillEffects.award(server,4,6,"砂利洗浄");
            level.playSound(null, hit.getBlockPos(), net.minecraft.sounds.SoundEvents.PLAYER_SPLASH,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.55f, 1.2f);
            return InteractionResultHolder.sidedSuccess(pan, false);
        }
    }
}
