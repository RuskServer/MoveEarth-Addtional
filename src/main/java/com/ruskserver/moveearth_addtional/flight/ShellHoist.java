package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** One physical shell per stage. No ticket or delayed callback owns a second copy. */
public final class ShellHoist extends BlockEntity {
    boolean detonating;
    private ItemStack cargo = ItemStack.EMPTY;
    private long start, retry;
    private int duration;
    public ShellHoist(BlockPos pos,BlockState state) { super(ModBlockEntities.SHELL_HOIST.get(),pos,state); }
    static int travelTicks(int caliber) { return (caliber*2+4)/5; }
    private AmmunitionDesign display;
    public ItemStack cargo() { return cargo; }
    public AmmunitionDesign displayDesign() {
        if (display != null || cargo.isEmpty()) return display;
        var profile = AmmunitionDesign.fromRounds(cargo);
        int key = CannonDesign.ammoKey(cargo);
        return display = profile != null ? profile : AmmunitionDesign.decode(key/4096,key%4096,0,0);
    }
    public float progress(float partial) {
        return duration<=0 ? 0 : Math.clamp((level.getGameTime()-start+partial)/duration,0f,1f);
    }
    ItemStack release() {
        var item=cargo;
        display=null;
        cargo=ItemStack.EMPTY;
        return item;
    }
    private void begin(ItemStack shell,long now) {
        display=null;
        cargo=shell;
        duration=travelTicks(AmmoStore.caliber(shell));
        start=now;
        retry=0;
        changed();
    }
    private void changed() {
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    private Direction flow() { return ShellHoistBlock.flow(getBlockState()); }
    private BlockEntity downstream() {
        var p=worldPosition.relative(flow());
        return level.hasChunkAt(p)?level.getBlockEntity(p):null;
    }
    private boolean aligned(ShellHoist next) {
        return flow()==next.flow();
    }
    private BlockEntity destination() {
        ShellHoist part=this;
        for(int i=0;i<level.getHeight();i++) {
            var output=part.downstream();
            if(!(output instanceof ShellHoist next)) return output;
            if(!part.aligned(next)) return null;
            part=next;
        }
        return null;
    }
    // Walk upstream only through aligned, loaded stages. The same path powers HUD and arena supply.
    static AmmoStore supply(net.minecraft.world.level.Level level, BlockPos outlet, Direction expected) {
        if (!level.hasChunkAt(outlet) || !(level.getBlockEntity(outlet) instanceof ShellHoist lift) || lift.flow()!=expected) return null;
        var p = outlet;
        for (int i=0; i<level.getHeight(); i++) {
            p = p.relative(expected.getOpposite());
            if (level.isOutsideBuildHeight(p) || !level.hasChunkAt(p)) break;
            var part = level.getBlockEntity(p);
            if (part instanceof AmmoStore store && !store.ready) return store;
            if (!(part instanceof ShellHoist other) || !lift.aligned(other)) break;
        }
        return null;
    }

    private long arenaDelivery;
    private void arenaTick(long now) {
        if (now < arenaDelivery || now < retry) return;
        retry = now + 4;
        if (!(downstream() instanceof AmmoStore rack) || !rack.ready || supply(level,worldPosition,flow())==null) {
            arenaDelivery = 0;
            return;
        }
        var cells = rack.group();
        if (arenaDelivery != 0) {
            for (var cell : cells) if (cell.arenaStock.refill()) break;
            arenaDelivery = 0;
        }
        for (var cell : cells) {
            int caliber = cell.arenaStock.missingCaliber();
            if (caliber > 0) {
                arenaDelivery = now + travelTicks(caliber);
                break;
            }
        }
    }

    void tick() {
        long now=level.getGameTime();
        if (AirTdm.arena(level)) { arenaTick(now); return; }
        if(now<retry || !cargo.isEmpty() && now-start<duration) return;
        if(!cargo.isEmpty()) {
            var output=downstream();
            if(output instanceof ShellHoist next && aligned(next) && next.cargo.isEmpty()) next.begin(release(),now);
            else if(output instanceof AmmoStore store && store.ready && store.putOne(cargo)) release();
            else if(output instanceof ChainGunMagazine gun && gun.load(cargo)==1) release();
            else { retry=now+(output instanceof ShellHoist ? 1 : 4); return; }
            changed();
        }
        retry=now+5;
        var input=AmmoStore.at(level,worldPosition.relative(flow().getOpposite()));
        if(input==null || input.ready) return;
        var end=destination();
        if(!(end instanceof AmmoStore store && store.ready) && !(end instanceof ChainGunMagazine)) return;
        var shell=AmmoStore.take(input.group(), stack -> AmmoStore.caliber(stack)>0
                && (!(end instanceof ChainGunMagazine gun) || gun.accepts(stack)));
        if(!shell.isEmpty()) begin(shell,now);
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        if(!cargo.isEmpty()) {
            tag.put("Shell",cargo.save(registries));
            tag.putLong("Start",start);
        }
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        display=null;
        cargo=ItemStack.parseOptional(registries,tag.getCompound("Shell"));
        start=tag.getLong("Start");
        duration=travelTicks(AmmoStore.caliber(cargo));
        retry=0;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // Lunar skips empty update tags. Explicitly clear the previous shell on remote ships.
        var tag=saveWithoutMetadata(registries);
        if (cargo.isEmpty()) tag.putBoolean("Empty",true);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
