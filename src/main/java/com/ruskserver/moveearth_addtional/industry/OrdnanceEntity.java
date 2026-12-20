package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import static com.ruskserver.moveearth_addtional.industry.api.MachineActivity.Result.*;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.item.ModItems;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

public final class OrdnanceEntity extends BlockEntity implements MachineTracking.Tracked, MenuProvider, ClockHost {
    final ProductionClock clock=new ProductionClock();
    @Override public ProductionClock productionClock() { return clock; }
    // Keep legacy output at index 3 so existing finished products remain accessible.
    static final int BLUEPRINT = 0, OUTPUT = 3, FIRST_MATERIAL = 1, SECOND_MATERIAL = 2, THIRD_MATERIAL = 4, SLOTS = 5;
    static final int INCOMPLETE = 0, NO_BLUEPRINT = 1, TOO_LONG = 2, NO_INPUTS = 3,
            OUTPUT_FULL = 4, NO_STEAM = 5, RUNNING = 6;
    static final int ASSEMBLY_CODE = 10, ASSEMBLY_POS = 11, DATA_COUNT = 15;
    public static final int STEAM_CAPACITY = 160;
    public static final int PRESS_CYCLE_TICKS = 60;
    private static final int PRESS_RELEASE_TICK = 27;
    public static final int CANNON_SUCCESS_DENOMINATOR = 2;
    private static final int TICKS_PER_SECOND = 20;
    private static final int CANNON_BASE_TICKS = 360 * TICKS_PER_SECOND;
    private static final int CANNON_PER_BARREL_BLOCK_TICKS = 144 * TICKS_PER_SECOND;
    private static final int AMMUNITION_BATCH_TICKS = 216 * TICKS_PER_SECOND;
    private final SimpleContainer inventory = new SimpleContainer(SLOTS);
    private final IItemHandler input = new MaterialInput();
    private OrdnanceAssembly.Layout layout;
    private OrdnanceAssembly.Problem assemblyProblem;
    private Direction visualFront;
    private BlockPos rearIntake;
    private Direction rearIntakeFace;
    private LongSet visualParts = LongSets.emptySet();
    private LongSet workspace = LongSets.emptySet();
    private ConduitNetwork.Route<SteamNetwork.Port> route, rearRoute;
    private String designKey="";
    private int displaySpeed=100;
    private ItemStack jobBlueprint = ItemStack.EMPTY;
    private Job job;
    private int steam, progress, status, duration;
    private boolean lastAttemptFailed;
    private int displayLength, displayProgress, displayDuration;
    private boolean displayRunning;
    private long lastDisplayUpdate;
    private CannonDesign displayDesign;

    OrdnanceEntity(BlockPos pos, BlockState state) {
        super(SteamOrdnance.ENTITY.get(), pos, state);
        inventory.addListener(container -> {
            setChanged();
            if (level instanceof ServerLevel) syncDisplay();
        });
    }

    public boolean forge() { return ((OrdnanceBlock) getBlockState().getBlock()).forge(); }

    public Direction front() { return getBlockState().getValue(HorizontalDirectionalBlock.FACING); }

    SimpleContainer inventory() { return inventory; }

    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    @Override public OrdnanceMenu createMenu(int id, Inventory inventory, Player player) {
        return new OrdnanceMenu(id, inventory, this);
    }

    boolean canUse(Player player) {
        if (level == null || player.level() != level || isRemoved() || level.getBlockEntity(worldPosition) != this) return false;
        var eye = player.getEyePosition();
        if (level instanceof ServerLevel world) eye = LunarShips.toBacking(world, worldPosition, eye).orElse(eye);
        return interactionBounds().distanceToSqr(eye) <= 64
                && (!(player instanceof ServerPlayer server) || level.mayInteract(player, worldPosition)
                && MachineAccess.permitted(server, worldPosition));
    }

    void checkAssembly() {
        if (!(level instanceof ServerLevel world)) return;
        var previous = layout;
        var front = front();
        var inspection = OrdnanceAssembly.inspect(world, worldPosition, front, forge());
        layout = inspection.layout();
        if (previous == null && layout != null) {
            TechnologyProgress.recordMachine(this, forge() ? "forge_formed" : "press_formed");
        }
        assemblyProblem = inspection.problem();
        if (!java.util.Objects.equals(previous, layout) || visualFront != front) {
            var nextParts = new LongOpenHashSet();
            var nextWorkspace = new LongOpenHashSet();
            if (layout != null) {
                for (int x = 0; x < layout.length(); x++) for (int z = 0; z < layout.depth(); z++) {
                    nextParts.add(OrdnanceAssembly.cell(worldPosition, front, x, 0, z).asLong());
                    var layer = z == layout.depth() - 1 ? nextParts : nextWorkspace;
                    for (int y = 1; y < layout.height(); y++)
                        layer.add(OrdnanceAssembly.cell(worldPosition, front, x, y, z).asLong());
                }
            }
            setFootprint(world, nextParts, nextWorkspace);
            setRearIntake(world, layout == null ? null : OrdnanceAssembly.cell(worldPosition, front,
                    OrdnanceAssembly.steamColumn(forge()), 0, OrdnanceAssembly.rear(forge())), front.getOpposite());
            visualFront = front;
            route = null;
            rearRoute = null;
            syncDisplay();
        }
    }

    private void setRearIntake(ServerLevel world, BlockPos pos, Direction face) {
        if (java.util.Objects.equals(rearIntake, pos) && rearIntakeFace == face) return;
        if (rearIntake != null) MachinePartVisibility.updateSteamFace(world, rearIntake, rearIntakeFace, false);
        rearIntake = pos;
        rearIntakeFace = face;
        if (pos != null) MachinePartVisibility.updateSteamFace(world, pos, face, true);
    }

    private void setFootprint(ServerLevel world, LongSet parts, LongSet interior) {
        var previousParts = visualParts;
        MachinePartVisibility.update(world, previousParts, parts);
        OrdnanceAccess.updateWorkspace(world, workspace, interior);
        OrdnanceAccess.track(world, worldPosition, !parts.isEmpty());
        visualParts = parts;
        workspace = interior;
        AssemblyUpdates.changed(world, previousParts, parts);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide() && displayLength > 0)
            OrdnanceAccess.track(level, worldPosition, true);
    }

    @Override public void setRemoved() {
        if (level instanceof ServerLevel world && !visualParts.isEmpty()) {
            layout = null;
            setFootprint(world, LongSets.emptySet(), LongSets.emptySet());
            setRearIntake(world, null, null);
            visualFront = null;
        } else if (level != null && level.isClientSide()) {
            OrdnanceAccess.track(level, worldPosition, false);
        }
        super.setRemoved();
    }

    public AABB interactionBounds() {
        int length = level != null && level.isClientSide() ? displayLength : layout == null ? 0 : layout.length();
        if (length <= 0) return new AABB(worldPosition);
        int rear = OrdnanceAssembly.rear(forge());
        return new AABB(worldPosition).minmax(new AABB(
                OrdnanceAssembly.cell(worldPosition, front(), length - 1, rear, rear)));
    }

    boolean ownsPart(BlockPos pos) {
        return !isRemoved() && visualParts.contains(pos.asLong());
    }

    public boolean showsMechanism() {
        return getBlockState().getValue(MachinePartVisibility.FORMED);
    }

    boolean hasLayout() { return layout != null; }

    IItemHandler materialInput() { return input; }

    static int stockSlot(int port) {
        return switch (port) {
            case 0 -> FIRST_MATERIAL;
            case 1 -> SECOND_MATERIAL;
            case 2 -> THIRD_MATERIAL;
            default -> throw new IllegalArgumentException("Invalid material inlet " + port);
        };
    }

    static int portForSlot(int slot) {
        return switch (slot) {
            case FIRST_MATERIAL -> 0;
            case SECOND_MATERIAL -> 1;
            case THIRD_MATERIAL -> 2;
            default -> -1;
        };
    }

    private final class MaterialInput implements IItemHandler {
        private final InvWrapper slots = new InvWrapper(inventory);

        private int stockFor(ItemStack stack) {
            for (int i = 0; i < SteamOrdnance.materialPorts(forge()); i++) {
                if (stack.is(SteamOrdnance.material(forge(), i))) return stockSlot(i);
            }
            return -1;
        }

        @Override public int getSlots() { return 2; }
        @Override public ItemStack getStackInSlot(int slot) {
            return slot == 1 ? inventory.getItem(OUTPUT).copy() : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return inventory.getMaxStackSize(); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && stockFor(stack) >= 0; }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || !hasLayout() || isRemoved() || !(level instanceof ServerLevel) || stack.isEmpty()) return stack;
            int stock = stockFor(stack);
            if (stock < 0) return stack;
            return MachineTransfer.afterInsert(OrdnanceEntity.this, stack.getCount(),
                    slots.insertItem(stock, stack, simulate), simulate);
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == 1 && hasLayout() && !isRemoved() ? slots.extractItem(OUTPUT, amount, simulate) : ItemStack.EMPTY;
        }
    }

    public static ItemStack materialIcon(boolean forge, int port) {
        return new ItemStack(SteamOrdnance.material(forge, port));
    }

    static boolean acceptsBlueprint(boolean forge, ItemStack stack) {
        return stack.is(forge ? ModItems.CANNON_BLUEPRINT.get() : ModItems.AMMUNITION_BLUEPRINT.get());
    }

    void tick() {
        if (!(level instanceof ServerLevel world)) return;
        long time = world.getGameTime();
        if ((time + worldPosition.asLong()) % 20 == 0 || duration > 0 && progress >= duration - 3) checkAssembly();
        var blueprint = inventory.getItem(BLUEPRINT);
        if (!ItemStack.isSameItemSameComponents(jobBlueprint, blueprint)) {
            MachineTracking.finish(this, CANCELLED);
            jobBlueprint = blueprint.copy();
            job = Job.read(blueprint, forge());
            designKey=job==null?"":job.key();
            progress = 0;
            setChanged();
        }
        duration = job == null ? 0 : job.ticks();
        if(job!=null)clock.select(designKey);
        int beforeStatus = status;
        status = statusFor(job);
        if ((status == NO_STEAM || status == RUNNING) && steam < STEAM_CAPACITY
                && (time + worldPosition.asLong()) % (clock.tier()>0?10:20) == 0) {
            route = SteamNetwork.findRoute(world, worldPosition, route);
            steam += SteamNetwork.drawSteam(world, route, STEAM_CAPACITY - steam);
            if (steam < STEAM_CAPACITY && rearIntake != null && world.hasChunkAt(rearIntake)
                    && OrdnanceSteamIntake.accepts(OrdnanceSteamIntake.mask(world.getBlockState(rearIntake)), rearIntakeFace)) {
                rearRoute = SteamNetwork.findRoute(world, rearIntake, rearRoute);
                steam += SteamNetwork.drawSteam(world, rearRoute, STEAM_CAPACITY - steam);
            }
            status = statusFor(job);
        }
        if(status!=RUNNING)ProcessingCycle.tickClock(this, false);
        if (status == RUNNING) {
            int budget = clock.budget(steam, job.steamPerTick());
            int work = ProcessingCycle.advance(this, forge() ? "steam_cannon" : "steam_ammunition",
                    forge() ? 10 : 11, progress, duration, budget, null);
            steam-=clock.pay(work*job.steamPerTick());
            ProcessingCycle.tickClock(this, true);
            int untilRelease=Math.floorMod(PRESS_RELEASE_TICK-1-progress,PRESS_CYCLE_TICKS)+1;
            progress+=work;
            if (forge() ? progress == duration : work >= untilRelease) {
                var exhaust = OrdnanceAssembly.cell(worldPosition, front(), forge() ? 0 : 2, 1, 0).getCenter();
                if (!forge()) {
                    exhaust = exhaust.relative(front().getClockWise(), .36)
                            .relative(front().getOpposite(), .21).add(0, .06, 0);
                } else {
                    exhaust = exhaust.add(0, .25, 0);
                }
                var position = LunarShips.projectBacking(world, exhaust).orElse(exhaust);
                world.sendParticles(ParticleTypes.CLOUD, position.x, position.y, position.z, 5,.10,.09,.10,.035);
            }
            if (progress >= duration) {
                finish(job, world);
                status = statusFor(job);
                MachineTracking.finish(this, lastAttemptFailed ? FAILED : COMPLETED);
                syncDisplay();
            }
            setChanged();
        }
        if (status != beforeStatus || status == RUNNING && time % 5 == 0) syncDisplay();
    }

    private int statusFor(Job job) {
        if (layout == null) return INCOMPLETE;
        if (job == null) return NO_BLUEPRINT;
        if (job.cannon() != null && job.cannon().barrel() > layout.bays()) return TOO_LONG;
        for (int port = 0; port < SteamOrdnance.materialPorts(forge()); port++) {
            var stack = inventory.getItem(stockSlot(port));
            if (stack.getCount() < job.cost().required(port) || !stack.is(SteamOrdnance.material(forge(), port))) return NO_INPUTS;
        }
        var output = inventory.getItem(OUTPUT);
        if (!output.isEmpty() && (!job.matches(output) || output.getCount() + job.outputCount() > output.getMaxStackSize()))
            return OUTPUT_FULL;
        return steam >= clock.cost(job.steamPerTick()) ? RUNNING : NO_STEAM;
    }

    private void finish(Job job, ServerLevel world) {
        lastAttemptFailed = job.cannon() != null && world.getRandom().nextDouble() >= 1.0/CANNON_SUCCESS_DENOMINATOR+MachineTracking.effect(this,9)/100;
        for (int port = 0; port < SteamOrdnance.materialPorts(forge()); port++)
            inventory.removeItem(stockSlot(port), job.cost().required(port));
        progress = 0;
        if (lastAttemptFailed) return;

        var product = job.product();
        product.grow(inventory.getItem(OUTPUT).getCount());
        inventory.setItem(OUTPUT, product);
    }

    int data(int index) {
        return switch (index) {
            case 0 -> forge() ? 1 : 0;
            // Menu data slots travel as signed shorts. The world renderer keeps full tick precision.
            case 1 -> progress / TICKS_PER_SECOND;
            case 2 -> duration / TICKS_PER_SECOND;
            case 3 -> steam;
            case 4 -> status;
            case 5 -> layout == null ? 0 : layout.bays();
            case 6 -> lastAttemptFailed ? 1 : 0;
            case 7, 8, 9 -> job == null ? 0 : job.cost().required(index - 7);
            case ASSEMBLY_CODE -> assemblyProblem == null ? 0 : 1 + assemblyProblem.issue().ordinal();
            default -> {
                if (assemblyProblem == null || index < ASSEMBLY_POS || index >= DATA_COUNT) yield 0;
                yield (short) (assemblyProblem.pos().asLong() >>> ((index - ASSEMBLY_POS) * Short.SIZE));
            }
        };
    }

    public record Job(CannonDesign cannon, AmmunitionDesign ammunition, SteamOrdnance.ProductionMaterials cost, int ticks, int steamPerTick) {
        public static Job read(ItemStack blueprint, boolean forge) {
            if (forge) {
                if (!blueprint.is(ModItems.CANNON_BLUEPRINT.get())) return null;
                var design = CannonDesign.fromItem(blueprint);
                if (design == null || !design.manufacturable()) return null;
                var cost = SteamOrdnance.cannonMaterials(design);
                return new Job(design, null, cost,
                        CANNON_BASE_TICKS + design.barrel() * CANNON_PER_BARREL_BLOCK_TICKS, 6);
            }
            var design = AmmunitionDesign.fromBlueprint(blueprint);
            return design == null ? null : new Job(null, design, SteamOrdnance.ammunitionMaterials(design),
                    AMMUNITION_BATCH_TICKS, 4);
        }

        String key(){return cannon==null?ammunition.toString():cannon.toString();}

        int outputCount() { return cannon != null ? 1 : SteamOrdnance.ammunitionBatchSize(ammunition); }

        boolean matches(ItemStack stack) { return ammunition != null && ammunition.equals(AmmunitionDesign.fromRounds(stack)); }

        public ItemStack product() {
            if (ammunition != null) return ammunition.rounds(outputCount());
            var stack = new ItemStack(ModItems.SHIP_CHAIN_GUN.get());
            cannon.applyTo(stack);
            return stack;
        }
    }

    private void syncDisplay() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putInt("Length", layout == null ? 0 : layout.length());
        var blueprint = inventory.getItem(BLUEPRINT);
        var output = inventory.getItem(OUTPUT);
        boolean completed = forge() && progress == 0 && output.is(ModItems.SHIP_CHAIN_GUN.get());
        tag.putInt("Progress", completed ? 1 : progress);
        tag.putInt("Duration", completed ? 1 : duration);
        tag.putInt("ClockSpeed",ProductionClock.speed(clock.tier()));
        tag.putBoolean("Running", !completed && status == RUNNING);
        if (completed) tag.put("Blueprint", output.save(registries));
        else if (forge() && blueprint.is(ModItems.CANNON_BLUEPRINT.get()))
            tag.put("Blueprint", blueprint.copyWithCount(1).save(registries));
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        displayLength = tag.getInt("Length");
        if (level != null && level.isClientSide()) OrdnanceAccess.track(level, worldPosition, displayLength > 0);
        displayProgress = tag.getInt("Progress");
        displayDuration = tag.getInt("Duration");
        displaySpeed=tag.getInt("ClockSpeed");
        displayRunning = tag.getBoolean("Running");
        displayDesign = CannonDesign.fromItem(ItemStack.parseOptional(registries, tag.getCompound("Blueprint")));
        lastDisplayUpdate = level == null ? 0 : level.getGameTime();
    }

    public int rearSteamColumn() { return OrdnanceAssembly.steamColumn(forge()); }

    public int rearSteamDepth() { return OrdnanceAssembly.rear(forge()); }

    public boolean running(){return displayRunning;}
    public int displayLength() { return displayLength; }
    public CannonDesign displayDesign() { return displayDesign; }
    public float displayFraction(float partial) {
        if (displayDuration <= 0 || displayLength == 0) return 0;
        return displayTicks(partial) / displayDuration;
    }

    public float displayPressFrame(float partial) {
        return 1 + (displayTicks(partial) % PRESS_CYCLE_TICKS) * 72 / PRESS_CYCLE_TICKS;
    }

    private float displayTicks(float partial) {
        float elapsed = displayRunning && level != null ? Math.clamp(level.getGameTime() - lastDisplayUpdate + partial, 0, 5) : 0;
        return Math.clamp(displayProgress + elapsed*displaySpeed/100f, 0, displayDuration);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Length")) {
            handleUpdateTag(tag, registries);
            return;
        }
        var items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        for (int i = 0; i < SLOTS; i++) inventory.setItem(i, items.get(i));
        jobBlueprint = ItemStack.parseOptional(registries, tag.getCompound("Job"));
        steam = Math.clamp(tag.getInt("Steam"), 0, STEAM_CAPACITY);
        job = Job.read(jobBlueprint, forge());
        designKey=job==null?"":job.key();
        clock.load(tag);
        lastAttemptFailed = tag.getBoolean("LastAttemptFailed");
        progress = 0;
        if (job != null) {
            int savedDuration = tag.getInt("JobDuration");
            if (savedDuration <= 0) savedDuration = forge() ? 240 + job.cannon().barrel() * 32 : 120;
            int savedProgress = Math.clamp(tag.getInt("Progress"), 0, savedDuration - 1);
            progress = (int) ((long) savedProgress * job.ticks() / savedDuration);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        clock.save(tag);
        var items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < SLOTS; i++) items.set(i, inventory.getItem(i));
        ContainerHelper.saveAllItems(tag, items, registries);
        if (!jobBlueprint.isEmpty()) tag.put("Job", jobBlueprint.save(registries));
        tag.putInt("Steam", steam);
        tag.putInt("Progress", progress);
        if (job != null) tag.putInt("JobDuration", job.ticks());
        if (lastAttemptFailed) tag.putBoolean("LastAttemptFailed", true);
    }
}
