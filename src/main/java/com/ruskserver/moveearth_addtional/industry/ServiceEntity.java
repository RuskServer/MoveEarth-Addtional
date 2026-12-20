package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoutingPackets.Umbilical;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.UUID;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.network.PacketDistributor;

final class ServiceEntity extends BlockEntity {
    private static final int REACH=24, STEAM_LIMIT=8000;
    private static final WeakHashMap<ServerPlayer,WeakReference<ServiceEntity>> HELD=new WeakHashMap<>();
    private final UtilitySupply supply=new UtilitySupply();
    private ConduitNetwork.Route<SteamNetwork.Port> steamPath;
    private int steam;
    final FluidTank tank=new FluidTank(8000) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    final EnergyStorage battery=new EnergyStorage(32000) {
        @Override public int receiveEnergy(int n,boolean simulate) {
            int amount=super.receiveEnergy(Math.max(0,n),simulate);
            if(!simulate && amount>0) setChanged();
            return amount;
        }
        @Override public int extractEnergy(int n,boolean simulate) {
            int amount=super.extractEnergy(Math.max(0,n),simulate);
            if(!simulate && amount>0) setChanged();
            return amount;
        }
    };
    // Connections are sessions, never persistent coordinates into a recycled hull slot.
    private ServiceEntity peer;
    private UUID carrier, operator;
    private boolean open;
    ServiceEntity(BlockPos p,BlockState state) { super(Utilities.ENTITY.get(),p,state); }
    ServiceBlock device() { return (ServiceBlock)getBlockState().getBlock(); }
    boolean back(Direction face) { return face==null || face==front().getOpposite(); }
    private Direction front() { return getBlockState().getValue(ServiceBlock.FRONT); }
    private Vec3 point() {
        var p=worldPosition.getCenter();
        return LunarShips.projectBacking(level,p).orElse(p);
    }
    private boolean authorized(ServerLevel world,UUID user) {
        var nation=NationSavedData.get(world.getServer()).nationIdFor(user).orElse(null);
        var vehicle=LunarShips.shipAtBacking(world,worldPosition)
                .flatMap(id->VehicleSavedData.get(world.getServer()).onBody(world.dimension().location(),id));
        if(vehicle.isPresent() && !vehicle.get().nationId().equals(nation)) return false;
        return ConduitNetwork.of(world).ownerAt(BlockPos.containing(point())).map(owner->owner.equals(nation)).orElse(true);
    }
    boolean allowed(ServerPlayer player) {
        return !isRemoved() && player.level()==level && !player.isSpectator() && player.getAbilities().mayBuild
                && level.mayInteract(player,BlockPos.containing(point())) && authorized(player.serverLevel(),player.getUUID());
    }

    void tell(ServerPlayer user,String key,Object... args) {
        user.displayClientMessage(MoveEarthMessage.info(Component.translatable("utility.moveearth_addtional."+key,args)),true);
    }

    void use(ServerPlayer user) {
        if(user.isShiftKeyDown()) {
            if(peer!=null || carrier!=null) { disconnect(); tell(user,"release"); }
            else if(device().power) tell(user,"energy",battery.getEnergyStored());
            else tell(user,"level",tank.isEmpty()?Component.literal("—"):tank.getFluid().getHoverName(),tank.getFluidAmount(),steam);
            return;
        }
        if(peer!=null) {
            var reel=device().reel?this:peer;
            if(!peer.allowed(user)) { tell(user,"denied"); return; }
            reel.operator=user.getUUID();
            reel.open=!reel.open;
            tell(user,reel.open?"open":"closed");
            return;
        }
        var held=HELD.get(user);
        var reel=held==null?null:held.get();
        if(device().reel) {
            if(carrier!=null && !user.getUUID().equals(carrier)) { tell(user,"busy"); return; }
            if(reel!=null && user.getUUID().equals(reel.carrier)) reel.disconnect();
            if(reel==this) { tell(user,"release"); return; }
            carrier=user.getUUID();
            HELD.put(user,new WeakReference<>(this));
            tell(user,"carry",REACH);
            return;
        }
        if(reel==null || !user.getUUID().equals(reel.carrier)) { tell(user,"first"); return; }
        if(!reel.allowed(user) || reel.device().power!=device().power || !inRange(reel.point(),point())) {
            tell(user,"mismatch"); return;
        }
        HELD.remove(user);
        reel.carrier=null;
        reel.operator=user.getUUID();
        reel.peer=this;
        peer=reel;
        reel.open=false;
        tell(user,"linked");
    }

    private static boolean inRange(Vec3 a,Vec3 b) { return a.distanceToSqr(b)<=REACH*REACH; }
    private void disconnect() {
        if(peer!=null) { peer.peer=null; peer.open=false; peer=null; }
        if(carrier!=null && level instanceof ServerLevel world) {
            var user=world.getPlayerByUUID(carrier);
            if(user!=null && HELD.get(user)!=null && HELD.get(user).get()==this) HELD.remove(user);
        }
        carrier=null;
        open=false;
    }
    @Override public void setRemoved() { disconnect(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { disconnect(); super.onChunkUnloaded(); }

    void tick() {
        if(!(level instanceof ServerLevel world) || (world.getGameTime()+worldPosition.asLong())%5!=0) return;
        if(!device().reel) {
            if(getBlockState().getValue(ServiceBlock.INTAKE)) fill(world);
            return;
        }
        if(carrier==null && peer==null) return;
        var player=carrier==null?null:world.getPlayerByUUID(carrier);
        var start=point();
        if(carrier!=null && (!(player instanceof ServerPlayer user) || !user.isAlive() || !allowed(user)
                || !inRange(start,user.position()))) { disconnect(); return; }
        if(peer!=null) {
            if(operator==null || peer.isRemoved() || peer.level!=level || peer.peer!=this || !world.hasChunkAt(peer.worldPosition)
                    || world.getBlockEntity(peer.worldPosition)!=peer || !inRange(start,peer.point())
                    || !authorized(world,operator) || !peer.authorized(world,operator)) {
                disconnect(); return;
            }
            if(open) transfer(world);
        }
        var packet=new Umbilical(worldPosition,front(),peer==null?worldPosition:peer.worldPosition,
                peer==null?front():peer.front(),player==null?-1:player.getId(),device().power,open);
        for(var observer:world.players()) if(observer.distanceToSqr(start)<96*96 && observer.connection.hasChannel(Umbilical.TYPE))
            PacketDistributor.sendToPlayer(observer,packet);
    }

    private void fill(ServerLevel world) {
        if(device().power) {
            int room=battery.receiveEnergy(640,true);
            if(room>0) battery.receiveEnergy(supply.energy(world,worldPosition,room),false);
        } else if(tank.getFluidAmount()<tank.getCapacity()) supply.liquid(world,worldPosition,tank);
    }

    private void transfer(ServerLevel world) {
        if(device().power || !getBlockState().getValue(ServiceBlock.INTAKE)) fill(world);
        if(device().power) {
            int amount=peer.battery.receiveEnergy(battery.extractEnergy(640,true),true);
            peer.battery.receiveEnergy(battery.extractEnergy(amount,false),false);
        } else if(getBlockState().getValue(ServiceBlock.INTAKE)) {
            int space=STEAM_LIMIT-peer.steam;
            if(space<=0) return;
            steamPath=SteamNetwork.findRoute(world,worldPosition,steamPath);
            int supplied=SteamNetwork.drawSteam(world,steamPath,Math.min(400,space));
            if(supplied>0) { peer.steam+=supplied; peer.setChanged(); }
        } else UtilitySupply.move(tank,peer.tank);
    }

    int drainSteam(int demand) {
        int amount=Math.min(steam,Math.max(demand,0));
        if(amount>0) { steam-=amount; setChanged(); }
        return amount;
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        tag.putInt("Steam",steam);
        tag.put("Battery",battery.serializeNBT(lookup));
        tag.put("Fluid",tank.writeToNBT(lookup,new CompoundTag()));
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.loadAdditional(tag,lookup);
        steam=Math.clamp(tag.getInt("Steam"),0,STEAM_LIMIT);
        if(tag.contains("Battery")) battery.deserializeNBT(lookup,tag.get("Battery"));
        tank.readFromNBT(lookup,tag.getCompound("Fluid"));
    }
}
