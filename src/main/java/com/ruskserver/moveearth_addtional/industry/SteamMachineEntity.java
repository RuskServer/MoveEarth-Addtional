package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import static com.ruskserver.moveearth_addtional.industry.api.MachineActivity.Result.*;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

public final class SteamMachineEntity extends BlockEntity implements MachineTracking.Tracked, MenuProvider, ClockHost, DriveHost {
    final ProductionClock clock=new ProductionClock();
    @Override public ProductionClock productionClock() { return kind() == SteamAge.Kind.BOILER ? null : clock; }
    public static final int STEAM_PER_WATER = 10;
    public static final int STEAM_CAPACITY = 8000, WATER_CAPACITY = 4000, SLOTS = 6;
    private final SimpleContainer inventory = new SimpleContainer(SLOTS);
    private final IItemHandler automation = new InvWrapper(inventory) {
        @Override public ItemStack getStackInSlot(int slot) { return super.getStackInSlot(slot).copy(); }

        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot >= 0 && slot < 3 && accepts(slot,stack);
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) return stack;
            return MachineTransfer.afterInsert(SteamMachineEntity.this, stack.getCount(),
                    super.insertItem(slot, stack, simulate), simulate);
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= 3 && slot < SLOTS ? super.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
    };
    private final UtilitySupply waterSupply=new UtilitySupply();
    final DirectFeed feed=new DirectFeed();
    final MachineDrive drive = new MachineDrive();
    @Override public MachineDrive drive() { return drive; }
    @Override public int productionTier() { return clock.tier(); }
    private int steam, water, fuel, progress, duration;
    private String recipeId = "";
    private int status;
    private ConduitNetwork.Route<SteamNetwork.Port> steamRoute;

    public SteamMachineEntity(BlockPos pos, BlockState state) {
        super(SteamAge.ENTITY.get(), pos, state);
        inventory.addListener(container -> setChanged());
    }
    public SteamComplex complex(){return ComplexAssembly.type(getBlockState());}
    boolean readyForAssembly(){return progress==0 && inventory.isEmpty() && !getBlockState().getValue(BlockStateProperties.LIT);}
    private long assemblyEnd;
    private boolean dismantling;

    boolean transitioning(){return assemblyEnd!=0;}
    public AssemblyMotion motion(float partial){
        return transitioning() && level!=null
                ? AssemblyMotion.sample(AssemblyMotion.TICKS+(level.getGameTime()-assemblyEnd)+partial,dismantling)
                : null;
    }
    void startAssembly(boolean reverse){
        dismantling=reverse;
        assemblyEnd=level.getGameTime()+AssemblyMotion.TICKS;
        syncAssembly();
        WorkshopAudio.transition(this,"release",.42f);
        WorkshopAudio.transition(this,reverse?"unbuild":"field");
    }
    private void syncAssembly(){
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
    }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket(){
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries){
        var tag=new CompoundTag();
        tag.putLong("AssemblyEnd",assemblyEnd);
        tag.putBoolean("Dismantling",dismantling);
        return tag;
    }
    @Override public void handleUpdateTag(CompoundTag tag,HolderLookup.Provider registries){
        assemblyEnd=tag.getLong("AssemblyEnd");
        dismantling=tag.getBoolean("Dismantling");
    }
    void leaveAssembly(){
        assemblyEnd=0;
        dismantling=false;
        feed.clear();
        if(progress>0)MachineTracking.finish(this,CANCELLED);
        progress=duration=status=drive.batchRisk=0;
        recipeId="";
        setChanged();
    }
    boolean accepts(int slot,ItemStack stack){
        if(transitioning())return false;
        var t=complex();
        return t!=null?t.accepts(slot,stack):!ComplexAssembly.formed(getBlockState()) && SteamProcessing.accepts(kind(),slot,stack);
    }
    SimpleContainer inventory() { return inventory; }
    IItemHandler automation() { return automation; }
    public SteamAge.Kind kind() { return ((SteamMachineBlock) getBlockState().getBlock()).kind; }
    @Override public Component getDisplayName() { return complex()==null?getBlockState().getBlock().getName():complex().title(); }
    @Override public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        if(!ComplexAssembly.formed(getBlockState()) && level instanceof ServerLevel world) {
            var front=getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            drive.inspect(world,worldPosition,front);
            if(kind()==SteamAge.Kind.CRUSHER && (drive.electric || drive.accelerated || drive.cooled || drive.recovery || drive.batchRisk>0 || drive.heat>0)
                    || CrusherMenu.next(this,front.getClockWise(),player)!=null
                    || CrusherMenu.next(this,front.getCounterClockWise(),player)!=null)
                return new CrusherMenu(id,playerInventory,this);
        }
        return new SteamMachineMenu(id,playerInventory,this);
    }
    boolean canUse(Player player) {
        return !transitioning() && level != null && (!ComplexAssembly.formed(getBlockState()) || complex()!=null) && !isRemoved() && level.getBlockEntity(worldPosition) == this
                && MachineAccess.inReach(player, level, worldPosition)
                && (!(player instanceof ServerPlayer server) || MachineAccess.permitted(server, worldPosition));
    }
    int data(int index) {
        return switch (index) { case 0 -> kind().ordinal(); case 1 -> progress; case 2 -> duration;
            case 3 -> steam; case 4 -> water; case 5 -> fuel; case 6 -> status;
            case 7 -> drive.flags(); case 8 -> drive.speed()*25; case 9 -> drive.heatPercent();
            case 10 -> drive.risk(); case 11 -> drive.energy; case 12 -> drive.drives;
            case 13 -> drive.failureTicks; case 17 -> drive.layoutFlags();case 15 -> drive.survey.temperature();case 16 -> drive.survey.packed();
            case 14 -> complex()==null?0:complex().ordinal()+1; default -> 0; };
    }
    private boolean refreshInlets;
    void tick() {
        if (!(level instanceof ServerLevel world)) return;
        if(ComplexAssembly.formed(getBlockState())){
            var t=complex();
            if(t==null){ProcessingCycle.tickClock(this, false);return;}
            var front=getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            boolean inspect=(world.getGameTime()+worldPosition.asLong())%20==0;
            // Block removal normally dissolves the structure immediately. Recheck after chunk reload
            // and before committing output without scanning every frame on every processing tick.
            if(!ComplexAssembly.loaded(world,worldPosition,front,t)){
                ProcessingCycle.tickClock(this, false);
                status=0;
                if(getBlockState().getValue(BlockStateProperties.LIT))
                    world.setBlock(worldPosition,getBlockState().setValue(BlockStateProperties.LIT,false),Block.UPDATE_CLIENTS);
                return;
            }
            if(refreshInlets){
                ComplexAssembly.refreshPipeArms(world,worldPosition,front,t);
                refreshInlets=false;
            }
            if((inspect || transitioning() && world.getGameTime()>=assemblyEnd || duration==0 && progress>0 || progress>0 && progress+8>=duration)
                    && !ComplexAssembly.valid(world,worldPosition,front,t)){
                ComplexAssembly.dissolve(world,worldPosition,getBlockState());
                return;
            }
            if(transitioning()){
                ProcessingCycle.tickClock(this, false);
                if(assemblyEnd-world.getGameTime()==AssemblyMotion.TICKS/2)
                    WorkshopAudio.transition(this,dismantling?"restore":"rebuild");
                if(world.getGameTime()<assemblyEnd)return;
                WorkshopAudio.transition(this,"engage");
                WorkshopAudio.transition(this,"vent",.55f);
                if(dismantling){
                    ComplexAssembly.dissolve(world,worldPosition,getBlockState());
                    return;
                }
                assemblyEnd=0;
                syncAssembly();
            }
        }
        if (!inventory.getItem(0).isEmpty() || fuel>0 || drive.heat>0 || ((world.getGameTime()+worldPosition.asLong())&15)==0)
            drive.inspect(world,worldPosition,getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
        feed.tick(world,this);
        fillWater();
        if ((kind()==SteamAge.Kind.WASHER || kind()==SteamAge.Kind.BOILER) && water<WATER_CAPACITY
                && (world.getGameTime()+worldPosition.asLong())%10==0) {
            int limit=Math.min(500,WATER_CAPACITY-water);
            var inlet=supplyPort(world,UtilityLines.WATER);
            int added=inlet==null?0:waterSupply.water(world,inlet,limit);
            if(added>0) { water+=added; setChanged(); }
        }
        boolean active;
        if (kind() == SteamAge.Kind.BOILER) active = boil(world);
        else {
            active=process(world);
            if(!active)ProcessingCycle.tickClock(this, false);
        }
        drive.thermalTick(world,this,active);
        if (active) ProcessingCycle.tickClock(this, true);
        if (getBlockState().getValue(BlockStateProperties.LIT) != active)
            level.setBlock(worldPosition, getBlockState().setValue(BlockStateProperties.LIT, active), Block.UPDATE_CLIENTS);
    }
    private void fillWater() {
        int slot = kind() == SteamAge.Kind.BOILER ? 1 : 2;
        if (kind() != SteamAge.Kind.BOILER && kind() != SteamAge.Kind.WASHER) return;
        ItemStack bucket = inventory.getItem(slot), empty = inventory.getItem(4);
        if (!bucket.is(Items.WATER_BUCKET) || water + 1000 > WATER_CAPACITY
                || !empty.isEmpty() && (!empty.is(Items.BUCKET) || empty.getCount() >= empty.getMaxStackSize())) return;
        bucket.shrink(1);
        inventory.setItem(4, new ItemStack(Items.BUCKET, empty.getCount() + 1));
        water += 1000;
        setChanged();
    }
    private boolean boil(ServerLevel world) {
        if(drive.paused && drive.accelerated) { status=7; return false; }
        duration = 0;
        if (steam + STEAM_PER_WATER > STEAM_CAPACITY) { status = 5; return false; }
        if (water == 0) { status = 3; return false; }
        if (fuel == 0) {
            fuel = SteamProcessing.fuelTicks(inventory.getItem(0));
            if (fuel == 0) { status = 4; return false; }
            MachineTracking.processing(this, "steam_boiler_fuel", true, false);
            TechnologyProgress.recordMachine(this, "boil");
            inventory.getItem(0).shrink(1);
        } else {
            MachineTracking.processing(this, "steam_boiler_fuel", true, true);
        }
        int room=Math.min(water,(STEAM_CAPACITY-steam)/STEAM_PER_WATER);
        int steps=drive.boilSteps(room,fuel);
        fuel-=drive.burn(steps,fuel);
        water-=steps;
        int delivered=drive.delivered(world,steps);
        steam+=delivered*STEAM_PER_WATER;
        status = 1;
        if (fuel == 0) MachineTracking.finish(this, COMPLETED);
        setChanged();
        return true;
    }
    private boolean process(ServerLevel world) {
        var t=complex();
        SteamProcessing.Process recipe=null;
        net.minecraft.world.item.Item bonus=null;
        if(t==null){
            for(var candidate:SteamProcessing.recipes())if(candidate.kind()==kind() && candidate.matches(inventory)){
                recipe=candidate; break;
            }
        }else{
            for(var batch:SteamComplex.recipes())if(batch.type()==t && batch.process().matches(inventory)){
                recipe=batch.process(); bonus=batch.bonus(); break;
            }
        }
        if (recipe == null) {
            if (progress != 0 || !recipeId.isEmpty()) {
                progress = 0;
                recipeId = "";
                drive.batchRisk=0;
                MachineTracking.finish(this, CANCELLED);
                setChanged();
            }
            duration = 0;
            status = 0;
            return false;
        }
        if (!recipeId.equals(recipe.id())) {
            progress = 0;
            recipeId = recipe.id();
            drive.batchRisk=0;
            MachineTracking.finish(this, CANCELLED);
            setChanged();
        }
        clock.select(recipe.id());
        duration = recipe.ticks();
        ItemStack output = inventory.getItem(3);
        if (!output.isEmpty() && (!ItemStack.isSameItemSameComponents(output, recipe.output())
                || output.getCount() + recipe.count() > output.getMaxStackSize())) { status = 5; return false; }
        var extra=inventory.getItem(5);
        if(bonus!=null && !extra.isEmpty() && (!ItemStack.isSameItemSameComponents(extra,bonus.getDefaultInstance())
                || extra.getCount()>=extra.getMaxStackSize())){status=5;return false;}
        if (water < recipe.water()) { status = 3; return false; }
        // Only draw steam for a runnable batch. Idle machines leave pressure available to their neighbors.
        boolean motor=drive.electric;
        boolean fast=drive.accelerated;
        if(fast && drive.paused) { status=7; return false; }
        int cost=MachineDrive.processingCost(recipe.steamPerTick(),motor);
        if (fast) cost=drive.cost(cost);
        int demand=Math.ceilDiv(cost*ProductionClock.power(clock.tier()),100);
        if(motor) {
            if(drive.energy<demand*25 && (world.getGameTime()+worldPosition.asLong())%5==0) {
                drive.charge(world);
                setChanged();
            }
        } else if (steam<=demand*(fast?80:20) && (world.getGameTime()+worldPosition.asLong())%(fast && clock.tier()>0?10:20)==0) {
            receiveSteam(world, Math.min(STEAM_CAPACITY,demand*SteamProcessing.STEAM_BUFFER_TICKS*(fast?3:1)));
        }
        int available=motor?drive.energy:steam;
        int budget=clock.budget(available,cost);
        if (budget<1) { status=motor?6:2; return false; }
        int speed=switch(kind()) {
            case CRUSHER -> 29;
            case COMPRESSOR -> 31;
            case MIXER -> 38;
            case ALLOY_SMELTER -> 39;
            default -> -1;
        };
        int steps = ProcessingCycle.advance(this, recipe.id(), speed, progress, duration, budget,
                fast ? drive : null);
        double saving=kind()==SteamAge.Kind.ALLOY_SMELTER?0:MachineTracking.effect(this,32);
        int used=clock.pay(MachineTracking.discounted((progress+steps)*cost,saving)-MachineTracking.discounted(progress*cost,saving));
        if(motor) drive.energy-=used; else steam-=used;
        progress+=steps;
        status = 1;
        if (progress >= duration) {
            for (int slot = 0; slot < recipe.inputs().size(); slot++) inventory.getItem(slot).shrink(recipe.inputs().get(slot).count());
            // Inputs are spent on either outcome. Only a successful batch changes the output slot.
            boolean failed=drive.risk()>0 && drive.fails(world.random.nextInt(100));
            if(!failed) inventory.setItem(3, new ItemStack(recipe.result(), output.getCount() + recipe.count()));
            if(!failed && bonus!=null)inventory.setItem(5,new ItemStack(bonus,extra.getCount()+1));
            drive.batchRisk=0;
            drive.failureTicks=failed?60:0;
            water -= MachineTracking.discounted(recipe.water(),MachineTracking.effect(this,30));
            progress = 0;
            MachineTracking.finish(this, failed ? FAILED : COMPLETED);
        }
        setChanged();
        return true;
    }
    private BlockPos supplyPort(ServerLevel world,int line) {
        return ComplexAssembly.supplyPort(world,worldPosition,getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING),complex(),line);
    }
    private void receiveSteam(ServerLevel world, int target) {
        var inlet=supplyPort(world,UtilityLines.STEAM);
        if(inlet==null)return;
        steamRoute = SteamNetwork.findRoute(world,inlet,steamRoute);
        int received = SteamNetwork.drawSteam(world, steamRoute, Math.max(0, target - steam));
        if (received > 0) {
            if (steam == 0) TechnologyProgress.recordMachine(this, "steam_delivery");
            steam += received;
            setChanged();
        }
    }

    int drawBoilerSteam(int demand, int reserve) {
        if (kind() != SteamAge.Kind.BOILER) return 0;
        int taken = Math.min(demand, Math.max(0, steam - reserve));
        if (taken > 0) {
            steam -= taken;
            setChanged();
        }
        return taken;
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        refreshInlets=complex()!=null;
        if(tag.contains("AssemblyEnd")){
            handleUpdateTag(tag,registries);
            if(!tag.contains("AssemblySave"))return;
        }else assemblyEnd=0;
        var slots = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, slots, registries);
        for (int i = 0; i < SLOTS; i++) inventory.setItem(i, slots.get(i));
        feed.load(tag);
        drive.load(tag);
        clock.load(tag);
        steam = Math.clamp(tag.getInt("Steam"), 0, STEAM_CAPACITY);
        water = Math.clamp(tag.getInt("Water"), 0, WATER_CAPACITY);
        fuel = Math.clamp(tag.getInt("Fuel"), 0, 3200);
        recipeId = tag.getString("Process");
        int maximum = (recipeId.startsWith("complex_") ? SteamComplex.recipes().stream().map(SteamComplex.Batch::process) : SteamProcessing.recipes().stream()).filter(recipe -> recipe.id().equals(recipeId))
                .mapToInt(recipe -> recipe.ticks() - 1).findFirst().orElse(0);
        progress = Math.clamp(tag.getInt("Progress"), 0, maximum);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if(transitioning()){
            tag.merge(getUpdateTag(registries));
            tag.putBoolean("AssemblySave",true);
        }
        clock.save(tag);
        var slots = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < SLOTS; i++) slots.set(i, inventory.getItem(i));
        ContainerHelper.saveAllItems(tag, slots, registries);
        feed.save(tag);
        drive.save(tag);
        tag.putInt("Steam", steam); tag.putInt("Water", water); tag.putInt("Fuel", fuel);
        tag.putInt("Progress", progress); tag.putString("Process", recipeId);
    }
}
