package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.s2.governance.DeploymentRegister;
import com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle;
import com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle.DefenseSupply;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.industry.MachineTracking;
import com.ruskserver.moveearth_addtional.industry.TurretPower;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.UUID;

public final class TurretDisplayEntity extends BlockEntity implements MachineTracking.Tracked {
    private UUID owner, nation;
    private UUID deployment=UUID.randomUUID();
    private long installed;
    public boolean matchesDeployment(UUID id,UUID country){return deployment.equals(id)&&country.equals(nation);}
    @Override public void onLoad(){
        super.onLoad();
        if(level instanceof ServerLevel world&&nation!=null){
            DeploymentRegister.track(world,worldPosition,deployment,nation,installed);
            if(installed==0)setChanged();
        }
    }
    private CannonDesign design;
    private ItemStack mounted = ItemStack.EMPTY, rounds = ItemStack.EMPTY;
    private final TurretPower supply = new TurretPower();
    private final TurretCombat combat = new TurretCombat();
    private int charge;
    private long readyAt;
    private float heading, elevation;
    public float elevation() { return elevation; }

    public TurretDisplayEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TURRET_DISPLAY.get(), pos, state);
    }

    void setOwner(UUID id) {
        owner = id;
        if (level instanceof ServerLevel world)
            nation = NationSavedData.get(world.getServer()).nationIdFor(id).orElse(null);
        if(level instanceof ServerLevel world){
            installed=world.getGameTime();
            DeploymentRegister.track(world,worldPosition,deployment,nation,installed);
        }
        MachineTracking.recordPlacement(this, id);
        setChanged();
    }

    boolean canEdit(ServerPlayer player) {
        return player.hasPermissions(2) || player.getUUID().equals(owner);
    }

    public CannonDesign design() { return design; }
    public float heading() { return heading; }
    private boolean steam() { return getBlockState().is(ModBlocks.STEAM_TURRET.get()); }
    private int cost() { return steam() ? 40 : 160; }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    private void message(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(MoveEarthMessage.info(Component.translatable("turret.moveearth_addtional." + key, args)), true);
    }

    ItemStack contents() { return rounds.copy(); }

    boolean accepts(ItemStack stack) {
        return !mounted.isEmpty() && design != null && design.acceptsRound(stack)
                && (rounds.isEmpty() || ItemStack.isSameItemSameComponents(rounds, stack));
    }

    int insert(ItemStack stack, boolean simulate, ServerPlayer player) {
        int moved = Math.clamp(stack.getMaxStackSize() - rounds.getCount(), 0, stack.getCount());
        if (!simulate && moved > 0) {
            rounds = stack.copyWithCount(rounds.getCount() + moved);
            if (player == null) MachineTracking.automatedInput(this);
            else MachineTracking.playerInput(this, player);
            setChanged();
        }
        return moved;
    }

    void interact(ServerPlayer player, ItemStack held) {
        if (held.isEmpty()) {
            if (!player.isShiftKeyDown()) {
                message(player, (mounted.isEmpty() ? "empty_" : "") + (steam() ? "steam" : "electric"),
                        rounds.getCount(), charge, cost() * 8);
                return;
            }
            var old = mounted;
            var spare = rounds;
            mounted = rounds = ItemStack.EMPTY;
            design = null;
            combat.reset();
            heading = elevation = 0;
            sync();
            if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
            if (!spare.isEmpty()) player.getInventory().placeItemBackInInventory(spare);
            return;
        }
        if (held.is(ModItems.CHAIN_GUN_ROUND.get())) {
            if (!accepts(held)) {
                message(player, "mismatch");
                return;
            }
            held.shrink(insert(held, false, player));
            message(player, steam() ? "steam" : "electric", rounds.getCount(), charge, cost() * 8);
            return;
        }
        if (!mounted.isEmpty()) {
            message(player, "occupied");
            return;
        }
        var candidate = CannonDesign.fromItem(held);
        if (candidate == null) {
            message(player, "invalid");
            return;
        }
        if (held.is(ModItems.SHIP_CHAIN_GUN.get())) {
            if (candidate.length() > 8 || candidate.chamber() > 3) {
                message(player, "size");
                return;
            }
            mounted = held.split(1);
            if (nation == null && player.getUUID().equals(owner)){
                nation = NationSavedData.get(player.getServer()).nationIdFor(owner).orElse(null);
                if(level instanceof ServerLevel world)DeploymentRegister.track(world,worldPosition,deployment,nation,installed);
            }
            MachineTracking.playerInput(this, player);
            message(player, "mounted");
        } else message(player, "preview");
        design = candidate;
        sync();
    }

    void releaseContents() {
        if (!(level instanceof ServerLevel world)) return;
        Block.popResource(world, worldPosition, mounted);
        Block.popResource(world, worldPosition, rounds);
        mounted = rounds = ItemStack.EMPTY;
    }

    void tick() {
        if (!(level instanceof ServerLevel world)) return;
        if(DeploymentRegister.frozen(world,worldPosition))return;
        long now = world.getGameTime();
        if (Math.floorMod(now + worldPosition.asLong(), 5) != 0) return;
        if (!FlightUnits.intactTurret(world, worldPosition, getBlockState())) {
            combat.reset();
            return;
        }
        var defense = IslandSiegeBattle.defenseSupply(world, worldPosition, nation, installed);
        if (defense == DefenseSupply.STOPPED) {
            combat.reset();
            return;
        }
        boolean emergency = defense == DefenseSupply.EMERGENCY;
        var facing = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (!emergency && Math.floorMod(now + worldPosition.asLong(), 20) == 0 && charge < cost() * 8) {
            int received = supply.draw(world, worldPosition, facing.getOpposite(), steam(), cost() * 8 - charge);
            if (received > 0) {
                charge += received;
                setChanged();
            }
        }
        if (mounted.isEmpty() || design == null || owner == null) return;
        var actor = world.getServer().getPlayerList().getPlayer(owner);
        if (!emergency && (rounds.isEmpty() || charge < cost())
                || actor == null || actor.serverLevel() != world || !actor.isAlive() || actor.isSpectator()) {
            combat.reset();
            if (heading != 0 || elevation != 0) {
                heading = elevation = 0;
                sync();
            }
            return;
        }
        var result = combat.step(world, worldPosition, facing, actor, nation, design,
                emergency ? ItemStack.EMPTY : rounds, now >= readyAt);
        if (result.fired()) {
            if (!emergency) {
                rounds.shrink(1);
                charge -= cost();
            }
            readyAt = emergency ? now + Math.max(1, design.interval() * 2 / 3) : design.nextShotAt(now);
            setChanged();
        }
        if (Math.abs(heading - result.heading()) > .5f || Math.abs(elevation - result.elevation()) > .25f) {
            elevation = result.elevation();
            heading = result.heading();
            sync();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID("Deployment",deployment);
        tag.putLong("Installed",installed);
        if (owner != null) tag.putUUID("Owner", owner);
        if (nation != null) tag.putUUID("Nation", nation);
        if (design != null) tag.put(CannonDesign.KEY, design.save());
        if (!mounted.isEmpty()) tag.put("Mounted", mounted.save(registries));
        if (!rounds.isEmpty()) tag.put("Rounds", rounds.save(registries));
        tag.putInt("Charge", charge);
        tag.putLong("ReadyAt", readyAt);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if(tag.hasUUID("Deployment"))deployment=tag.getUUID("Deployment");
        installed=tag.getLong("Installed");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        nation = tag.hasUUID("Nation") ? tag.getUUID("Nation") : null;
        mounted = ItemStack.parseOptional(registries, tag.getCompound("Mounted"));
        rounds = ItemStack.parseOptional(registries, tag.getCompound("Rounds"));
        design = mounted.isEmpty() ? CannonDesign.read(tag.getCompound(CannonDesign.KEY)) : CannonDesign.fromItem(mounted);
        charge = Math.clamp(tag.getInt("Charge"), 0, cost() * 8);
        readyAt = tag.getLong("ReadyAt");
        heading = tag.getFloat("Heading");
        elevation = tag.getFloat("Elevation");
        combat.reset();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.put(CannonDesign.KEY, design == null ? new CompoundTag() : design.save());
        tag.putFloat("Heading", heading);
        tag.putFloat("Elevation", elevation);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
