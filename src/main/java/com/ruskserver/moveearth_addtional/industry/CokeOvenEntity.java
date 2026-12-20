package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import static com.ruskserver.moveearth_addtional.industry.api.MachineActivity.Result.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static com.ruskserver.moveearth_addtional.industry.CokeOvenBlock.*;

public final class CokeOvenEntity extends BlockEntity implements MachineTracking.Tracked, MenuProvider, ClockHost {
    final ProductionClock clock=new ProductionClock();
    @Override public ProductionClock productionClock() { return clock; }
    public static final int BATCH_TICKS = 300;
    public static final int COAL_PER_BATCH = 8;
    public static final int CHARCOAL_PER_BATCH = 2;
    public static final int COKE_PER_BATCH = 8;
    public static final int STEEL_BATCH_TICKS = 5 * 60 * 20;
    public static final int IRON_PER_BATCH = 12;
    public static final int COKE_PER_STEEL_BATCH = 8;
    public static final int STEEL_PER_BATCH = 4;
    static final int COAL = 0, CHARCOAL = 1, OUTPUT = 2, SLOTS = 3;

    private final SimpleContainer inventory = new SimpleContainer(SLOTS);
    private int progress;

    public CokeOvenEntity(BlockPos pos, BlockState state) {
        super(StoneAge.OVEN.get(), pos, state);
        inventory.addListener(container -> setChanged());
    }

    SimpleContainer inventory() { return inventory; }
    int progress() { return progress; }

    private float previousShutter,shutter;
    public float shutter(float partial){return previousShutter+(shutter-previousShutter)*partial;}
    public boolean hasShutter(){return blastFurnace() && getBlockState().getValue(PART)==DOOR;}
    void moveShutter(){
        if (!hasShutter()) return;
        previousShutter=shutter;
        shutter=Math.clamp(shutter+(burning()?.1f:-.1f),0f,1f);
    }
    public boolean burning(){return getBlockState().getValue(GLOW);}
    public boolean blastFurnace() { return ((CokeOvenBlock) getBlockState().getBlock()).blastFurnace; }

    private int batchTicks() { return duration(blastFurnace()); }

    static int duration(boolean blast) { return blast ? STEEL_BATCH_TICKS : BATCH_TICKS; }

    static boolean accepts(boolean blast, int slot, ItemStack stack) {
        return slot == COAL ? stack.is(blast ? Items.IRON_INGOT : Items.COAL)
                : slot == CHARCOAL && stack.is(blast ? StoneAge.COKE.get() : Items.CHARCOAL);
    }

    @Override public Component getDisplayName() {
        return StoneAge.text(blastFurnace() ? "blast_furnace.title" : "oven.title");
    }

    @Override public CokeOvenMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new CokeOvenMenu(id, playerInventory, this, blastFurnace());
    }

    boolean canUse(Player player) {
        return level != null && !isRemoved() && getBlockState().getValue(PART) == DOOR
                && MachineAccess.inReach(player, level, worldPosition)
                && (!(player instanceof ServerPlayer server) || MachineAccess.permitted(server, worldPosition));
    }

    boolean tryForm(ServerPlayer player) {
        Direction front = front(getBlockState());
        if (!loaded(front) || !complete(front, player)) return false;
        if (getBlockState().getValue(PART) != DOOR) MachineTracking.playerInput(this, player);
        updateFormation(front, progress > 0 && canCook());
        TechnologyProgress.record(player, blastFurnace() ? "blast_formed" : "coke_formed");
        return true;
    }

    private boolean loaded(Direction front) {
        for (int part = 1; part <= 27; part++) {
            if (!level.hasChunkAt(offset(worldPosition, front, part, 1))) return false;
        }
        return true;
    }

    static Block requiredBlock(boolean blast, int part) {
        return blast
                    ? (part == DOOR ? EarlyElectricalAge.FIREBOX.get()
                            : part == CHIMNEY ? EarlyElectricalAge.CHARGE.get() : EarlyElectricalAge.CASING.get())
                    : (part == DOOR ? StoneAge.FIREBOX.get()
                            : part == CHIMNEY ? StoneAge.EXHAUST.get() : StoneAge.CASING.get());
    }

    private boolean complete(Direction front, ServerPlayer player) {
        for (int part = 1; part <= 27; part++) {
            BlockPos pos = offset(worldPosition, front, part, 1);
            BlockState state = level.getBlockState(pos);
            if (part == CENTER) {
                if (!state.isAir()) return false;
                continue;
            }
            Block required = requiredBlock(blastFurnace(), part);
            if (!state.is(required)) return false;
            if (player != null && (!level.mayInteract(player, pos) || !MachineAccess.permitted(player, pos))) return false;
            int assigned = state.getValue(PART);
            if (assigned != UNFORMED && (assigned != part || front(state) != front)) {
                BlockPos otherDoor = offset(pos, front(state), assigned, -1);
                if (player == null || !level.hasChunkAt(otherDoor)
                        || level.getBlockEntity(otherDoor) instanceof CokeOvenEntity) return false;
            }
        }
        return true;
    }

    private void updateFormation(Direction front, boolean burning) {
        for (int part = 1; part <= 27; part++) {
            if (part == CENTER) continue;
            BlockPos pos = offset(worldPosition, front, part, 1);
            BlockState old = level.getBlockState(pos);
            boolean glow = burning && frontGlow(part);
            BlockState next = old.setValue(PART, part).setValue(GLOW, glow)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, front);
            if (old != next) level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
    }

    static void clearFormation(Level level, BlockPos door, Direction front, BlockPos except, boolean blast) {
        for (int part = 1; part <= 27; part++) {
            if (part == CENTER) continue;
            BlockPos pos = offset(door, front, part, 1);
            if (pos.equals(except) || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof CokeOvenBlock oven && oven.blastFurnace == blast
                    && state.getValue(PART) == part && front(state) == front) {
                level.setBlock(pos, state.setValue(PART, UNFORMED).setValue(GLOW, false), Block.UPDATE_CLIENTS);
            }
        }
    }

    void tick() {
        BlockState state = getBlockState();
        if (state.getValue(PART) != DOOR) return;
        Direction front = front(state);
        if (!loaded(front)) return;
        if ((progress >= batchTicks() - 3 || level.getGameTime() % 20 == 0) && !complete(front, null)) {
            clearFormation(level, worldPosition, front, null, blastFurnace());
            return;
        }
        boolean burning = canCook();
        if (!burning)ProcessingCycle.tickClock(this, false);
        if (burning) {
            String operation = blastFurnace() ? "blast_furnace" : "coke_oven";
            clock.select(operation);
            progress += ProcessingCycle.advance(this, operation, blastFurnace() ? 36 : 34,
                    progress, batchTicks(), Integer.MAX_VALUE, null);
            ProcessingCycle.tickClock(this, true);
            if (progress >= batchTicks()) {
                inventory.removeItem(COAL, inputCount(COAL));
                int amount=inputCount(CHARCOAL);
                if(blastFurnace()) {
                    double saved=amount*MachineTracking.effect(this,37)/100;
                    if(saved>0) amount-=(int)(saved+level.random.nextDouble());
                }
                inventory.removeItem(CHARCOAL, amount);
                ItemStack output = inventory.getItem(OUTPUT);
                inventory.setItem(OUTPUT, new ItemStack(result(), output.getCount() + resultCount()));
                progress = 0;
                MachineTracking.finish(this, COMPLETED);
            }
            setChanged();
        } else if (progress > 0) {
            progress = 0;
            MachineTracking.finish(this, CANCELLED);
            setChanged();
        }
        if (state.getValue(GLOW) != burning) {
            for (int part = 1; part <= DOOR + 1; part++) {
                if (!frontGlow(part)) continue;
                BlockPos pos = offset(worldPosition, front, part, 1);
                BlockState tile = level.getBlockState(pos);
                if (tile.getBlock() instanceof CokeOvenBlock oven && oven.blastFurnace == blastFurnace()
                        && tile.getValue(PART) == part
                        && front(tile) == front) {
                    level.setBlock(pos, tile.setValue(GLOW, burning), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private int inputCount(int slot) {
        if (blastFurnace()) return slot == COAL ? IRON_PER_BATCH : COKE_PER_STEEL_BATCH;
        return slot == COAL ? COAL_PER_BATCH : CHARCOAL_PER_BATCH;
    }

    private Item result() { return blastFurnace() ? EarlyElectricalAge.STEEL.get() : StoneAge.COKE.get(); }

    private int resultCount() { return blastFurnace() ? STEEL_PER_BATCH : COKE_PER_BATCH; }

    private boolean canCook() {
        ItemStack first = inventory.getItem(COAL), second = inventory.getItem(CHARCOAL);
        ItemStack output = inventory.getItem(OUTPUT);
        return accepts(blastFurnace(), COAL, first) && first.getCount() >= inputCount(COAL)
                && accepts(blastFurnace(), CHARCOAL, second) && second.getCount() >= inputCount(CHARCOAL)
                && (output.isEmpty() || output.is(result()) && output.getCount() + resultCount() <= output.getMaxStackSize());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        clock.load(tag);
        // Slot indices matter even with empty input slots.
        NonNullList<ItemStack> slots = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, slots, registries);
        for (int slot = 0; slot < SLOTS; slot++) inventory.setItem(slot, slots.get(slot));
        progress = Math.clamp(tag.getInt("Progress"), 0, batchTicks() - 1);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        clock.save(tag);
        NonNullList<ItemStack> slots = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int slot = 0; slot < SLOTS; slot++) slots.set(slot, inventory.getItem(slot));
        ContainerHelper.saveAllItems(tag, slots, registries);
        tag.putInt("Progress", progress);
    }
}
