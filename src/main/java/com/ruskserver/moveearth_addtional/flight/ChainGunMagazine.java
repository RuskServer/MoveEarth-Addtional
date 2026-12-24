package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ChainGunMagazine extends BlockEntity {
    private int legacyReserve;
    boolean arenaRackRequired; // Losing a fitted rack must not unlock unlimited direct fire.
    private int rounds;
    final FlightArmament.Recoil recoil = new FlightArmament.Recoil();
    private CannonDesign design;
    private AmmunitionDesign roundProfile;
    private int placedLength;
    private long nextShot;
    private long nextFeedCheck;

    public CannonDesign design() { return design; }
    public int placedLength() { return placedLength; }

    void configure(CannonDesign design) {
        this.design = design;
        placedLength = design == null ? 0 : design.length();
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        saveDesign(tag);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    int capacity() { return 1; }

    ItemStack reclaim() {
        if (legacyReserve == 0) return ItemStack.EMPTY;
        var result = ammunition().copyWithCount(legacyReserve);
        legacyReserve = 0;
        if (rounds == 0) roundProfile = null;
        setChanged();
        return result;
    }

    boolean accepts(ItemStack stack) {
        return design != null && design.acceptsRound(stack);
    }

    ItemStack ammunition() {
        int total = rounds + legacyReserve;
        if (design == null || total == 0) return ItemStack.EMPTY;
        if (roundProfile != null) return roundProfile.rounds(total);
        var result = new ItemStack(ModItems.CHAIN_GUN_ROUND.get(), total);
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putInt("CannonAmmo", design.ammoKey()));
        result.set(DataComponents.CUSTOM_NAME, Component.translatable("cannon.moveearth_addtional.round",
                design.caliber(), design.casing()));
        return result;
    }

    boolean ready(long now) { return now >= nextShot && now >= nextFeedCheck; }

    void emptyFeed(long now) { nextFeedCheck = now + 4; }
    void fired(long now) {
        nextShot = design.nextShotAt(now);
        // The magazine has no comparator output. Persist rounds and cooldown without probing neighbor blocks.
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    public ChainGunMagazine(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHAIN_GUN.get(), pos, state);
    }

    int rounds() {
        return rounds;
    }

    boolean canMix(ItemStack stack) {
        return rounds + legacyReserve == 0 || java.util.Objects.equals(roundProfile, AmmunitionDesign.fromRounds(stack));
    }

    int load(ItemStack stack) {
        if (!accepts(stack) || !canMix(stack)) return 0;
        int accepted = Math.min(capacity() - rounds, stack.getCount());
        if (accepted > 0) {
            roundProfile = AmmunitionDesign.fromRounds(stack);
            rounds += accepted;
            nextFeedCheck = 0;
            setChanged();
        }
        return accepted;
    }

    AmmunitionDesign.Kind loadedKind() { return AmmunitionDesign.kindOf(roundProfile); }

    AmmunitionDesign.Kind consume() {
        if (rounds == 0) return null;
        var kind = AmmunitionDesign.kindOf(roundProfile);
        rounds--;
        if (legacyReserve == 0 && rounds == 0) roundProfile = null;
        return kind;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        design = CannonDesign.read(tag.getCompound(CannonDesign.KEY));
        placedLength = design == null ? 0 : design.placedLength(tag.getInt("PlacedLength"));
        int old = Math.clamp(tag.getInt("Rounds"), 0, 64);
        rounds = Math.min(old, capacity());
        legacyReserve = Math.clamp(tag.getInt("LegacyReserve"), 0, 63) + old - rounds;
        roundProfile = rounds + legacyReserve == 0 || design == null ? null : AmmunitionDesign.read(tag.getCompound("RoundProfile"));
        if (roundProfile != null && (roundProfile.caliber() != design.caliber() || roundProfile.casing() != design.casing()))
            roundProfile = null;
        nextShot = tag.getLong("NextShot");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Rounds", rounds);
        if (legacyReserve > 0) tag.putInt("LegacyReserve", legacyReserve);
        if (roundProfile != null) tag.put("RoundProfile", roundProfile.save());
        tag.putLong("NextShot", nextShot);
        saveDesign(tag);
    }

    private void saveDesign(CompoundTag tag) {
        if (design == null) return;
        tag.put(CannonDesign.KEY, design.save());
        tag.putInt("PlacedLength", placedLength);
    }
}
