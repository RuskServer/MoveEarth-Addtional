package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.VehicleCoreBlockEntity;
import com.ruskserver.moveearth_addtional.compat.vehicle.*;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.provenance.*;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Paid construction with durable payment/output checkpoints and conservative interruption handling. */
public final class ShipyardConstruction {
    private record Quote(long token,UUID design,int revision,BlockPos bench,String dimension,long cost,int expires) { }
    private static final Map<ServerPlayer,Quote> QUOTES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Task> TASKS=new WeakHashMap<>();
    private record Task(ServerLevel level, UUID job, UUID nation, ShipBlueprint design,
                        BlockPos bench, BlockPos origin, CompoundTag receipt) { }
    private ShipyardConstruction() { }
    public static void action(ServerPlayer p,ShipyardPackets.Request request){
        var store=ShipyardStore.get(p.server);var d=store.design(request.design());
        if(d==null||!d.nation().equals(ShipyardService.nation(p))||!d.buildable()){ShipyardService.notice(p,"not_buildable");return;}
        if(d.hasExcludedParts(store.palette())){ShipyardService.notice(p,"palette_excluded_design");return;}
        var result=ShipyardService.inspect(p.serverLevel(),request.bench());
        if(!result.ready()||!ShipyardService.ownsBounds(p,result.bounds())||d.width()>result.bounds().width()||d.height()>result.bounds().height()||d.depth()>result.bounds().depth()){
            ShipyardService.notice(p,"invalid_structure");return;}
        if(!NationSavedData.get(p.server).can(p.getUUID(),S2Permission.MANAGE_TREASURY)){ShipyardService.notice(p,"treasury_permission");return;}
        if(request.action()==ShipyardPackets.Action.QUOTE){
            long token=new java.security.SecureRandom().nextLong();Quote q=new Quote(token,d.id(),d.revision(),request.bench(),p.level().dimension().location().toString(),d.cost(),p.server.getTickCount()+600);
            QUOTES.put(p,q);var tag=ShipyardService.view(p,request.bench(),true);tag.putLong("Quote",token);tag.putUUID("QuotedDesign",d.id());tag.putLong("QuotedCost",q.cost());tag.putBoolean("ConstructionEnabled",ShipyardConfig.PAID_CONSTRUCTION.get());
            PacketDistributor.sendToPlayer(p,new ShipyardPackets.State(tag));return;
        }
        if(!ShipyardConfig.PAID_CONSTRUCTION.get()){ShipyardService.notice(p,"construction_disabled");return;}
        Quote q=QUOTES.remove(p);
        if(q==null||q.token()!=request.quote()||!q.design().equals(d.id())||q.revision()!=d.revision()||!q.bench().equals(request.bench())||!q.dimension().equals(p.level().dimension().location().toString())||q.cost()!=d.cost()||p.server.getTickCount()>q.expires()){
            ShipyardService.notice(p,"quote_expired");return;}
        if(TASKS.containsKey(p)){ShipyardService.notice(p,"busy");return;}
        // An interrupted job cannot be auto-refunded or replaced by a retry.
        var jobs=store.section("Jobs");
        for(String key:jobs.getAllKeys()){var j=jobs.getCompound(key);if(j.hasUUID("Nation")&&d.nation().equals(j.getUUID("Nation"))&&!ShipyardJobPolicy.terminal(j.getString("Stage"),j.getBoolean("Completed"))){ShipyardService.notice(p,"review_required");return;}}
        if(jobs.size()>=1024){
            var history=new ArrayList<ShipyardJobPolicy.Entry>();
            for(String key:jobs.getAllKeys()){var j=jobs.getCompound(key);history.add(new ShipyardJobPolicy.Entry(key,j.getString("Stage"),j.getBoolean("Completed"),j.getLong("CreatedAt")));}
            var prune=ShipyardJobPolicy.makeRoom(history,1024);
            if(prune.isEmpty()){ShipyardService.notice(p,"limit");return;}
            for(String key:prune)store.remove("Jobs",key);
        }
        var b=result.bounds();BlockPos o=new BlockPos(b.min().x()+1+(b.width()-d.width())/2,b.min().y(),b.min().z()+1+(b.depth()-d.depth())/2);
        var obstruction=spaceProblem(p.serverLevel(),d,o);
        if(obstruction!=null){p.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.warning(obstruction));return;}
        if(TASKS.values().stream().anyMatch(t->t.level==p.serverLevel()&&box(t.design,t.origin).intersects(box(d,o)))){p.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.warning(spaceMessage("build_overlap")));return;}
        // The density limiter already sends its specific translated refusal to the actor.
        if(LunarBodyDensityLimit.review(p.serverLevel(),o,p)!=null)return;
        UUID job=UUID.randomUUID();CompoundTag receipt=new CompoundTag();receipt.putUUID("Nation",d.nation());receipt.putUUID("Actor",p.getUUID());receipt.putUUID("Design",d.id());receipt.putInt("Revision",d.revision());receipt.putLong("Cost",q.cost());receipt.putString("Dimension",q.dimension());receipt.putLong("Origin",o.asLong());receipt.put("Blueprint",ShipyardStore.encode(d));receipt.putString("Stage","PREPARED");receipt.putLong("CreatedAt",System.currentTimeMillis());
        store.put("Jobs",job.toString(),receipt);
        var ledger=EconomyLedgerSavedData.get(p.server);
        var paid=ledger.transfer(job,EconomyLedgerSavedData.Account.nation(d.nation()),null,q.cost(),"shipyard_build",job);
        if(paid!=EconomyLedgerSavedData.Result.APPLIED){receipt.putBoolean("Completed",true);receipt.putString("Stage","NOT_PAID");receipt.remove("Blueprint");store.put("Jobs",job.toString(),receipt);ShipyardService.notice(p,"insufficient_funds");return;}
        // Persist before any paid output exists. Unknown failures keep the journal for operator review.
        persistLedger(p);
        receipt.putString("Stage","PAID");store.put("Jobs",job.toString(),receipt);
        TASKS.put(p,new Task(p.serverLevel(),job,d.nation(),d,request.bench(),o,receipt));ShipyardService.notice(p,"building");
    }
    public static void disconnect(ServerPlayer p){
        QUOTES.remove(p);Task task=TASKS.remove(p);
        if(task!=null){task.receipt.putString("Stage","NEEDS_REVIEW");ShipyardStore.get(p.server).put("Jobs",task.job.toString(),task.receipt);}
    }
    public static void clear(){QUOTES.clear();TASKS.clear();}
    private static AABB box(ShipBlueprint d,BlockPos o){return new AABB(o.getX(),o.getY(),o.getZ(),o.getX()+d.width(),o.getY()+d.height(),o.getZ()+d.depth());}
    /** Older clients retain a readable reason even without the new language keys. */
    private static net.minecraft.network.chat.Component spaceMessage(String key,Object...args){
        String fallback=switch(key){
            case "space_unloaded" -> "建造範囲のチャンクが読み込まれていません（%s, %s, %s）。範囲に近づいて再度お試しください。";
            case "space_block" -> "建造範囲に「%s」があります（%s, %s, %s）。空間を空けてください。";
            case "space_entity" -> "建造範囲に「%s」がいます（%s, %s, %s）。プレイヤー・動物・落ちているアイテム等を範囲外へ移動してください。";
            case "space_cannon" -> "建造する砲が範囲外の砲へ接続する可能性があります。建造位置に隣接する砲を移動してください。";
            case "space_body" -> "建造範囲と物理体が重なっています（物理体の範囲の端: %s, %s, %s）。船体を範囲外へ移動してください。";
            case "build_overlap" -> "この範囲では別の建造が進行中です。完了までお待ちください。";
            default -> key;
        };
        return net.minecraft.network.chat.Component.translatableWithFallback("shipyard.moveearth_addtional."+key,fallback,args);
    }
    private static net.minecraft.network.chat.Component spaceProblem(ServerLevel level,ShipBlueprint design,BlockPos origin){
        var bounds=box(design,origin);
        for(BlockPos pos:BlockPos.betweenClosed(origin,origin.offset(design.width()-1,design.height()-1,design.depth()-1))){
            if(!level.hasChunkAt(pos))return spaceMessage("space_unloaded",pos.getX(),pos.getY(),pos.getZ());
            var state=level.getBlockState(pos);
            if(!state.isAir())return spaceMessage("space_block",state.getBlock().getName(),pos.getX(),pos.getY(),pos.getZ());
        }
        var entities=level.getEntities(null,bounds);
        if(!entities.isEmpty()){
            var entity=entities.getFirst();var pos=entity.blockPosition();
            return spaceMessage("space_entity",entity.getName(),pos.getX(),pos.getY(),pos.getZ());
        }
        var hull = VehicleSpace.overlappingHull(level, bounds);
        if (hull.isPresent()) {
            var area = hull.get();
            return spaceMessage("space_body", (int) Math.floor(area.minX), (int) Math.floor(area.minY),
                    (int) Math.floor(area.minZ));
        }
        return null;
    }
    private static void persistLedger(ServerPlayer p){
        var ledger=EconomyLedgerSavedData.get(p.server);CompoundTag root=new CompoundTag();root.put("data",ledger.save(new CompoundTag(),p.registryAccess()));
        net.minecraft.nbt.NbtUtils.addCurrentDataVersion(root);
        // Drain older queued ledger snapshots before a synchronous paid transition.
        net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
        try{net.neoforged.neoforge.common.IOUtilities.writeNbtCompressed(root,p.server.getWorldPath(LevelResource.ROOT).resolve("data/moveearth_economy_ledger.dat"));ledger.setDirty(false);}
        catch(java.io.IOException e){throw new IllegalStateException("Failed to persist shipyard payment",e);}
    }
    public static void tick(ServerPlayer p){
        Task task=TASKS.get(p);if(task==null)return;
        try(var scope=ActionContext.push(new ActionSource(p.getUUID(),task.nation,ActionSource.Kind.ATTRIBUTED))){
            if(!p.isAlive()||!task.nation.equals(ShipyardService.nation(p))||p.serverLevel()!=task.level||!ShipyardService.access(p,task.bench))throw new IllegalStateException("Builder access changed");
            var structure=ShipyardService.inspect(task.level,task.bench);
            if(!ShipyardConfig.PAID_CONSTRUCTION.get()||!structure.ready()||!ShipyardService.ownsBounds(p,structure.bounds())
                    ||task.origin.getX()<=structure.bounds().min().x()||task.origin.getZ()<=structure.bounds().min().z()
                    ||task.origin.getY()<structure.bounds().min().y()
                    ||task.origin.getX()+task.design.width()>structure.bounds().max().x()
                    ||task.origin.getZ()+task.design.depth()>structure.bounds().max().z()
                    ||task.origin.getY()+task.design.height()>structure.bounds().max().y())throw new IllegalStateException("Shipyard changed");
            var obstruction = spaceProblem(task.level, task.design, task.origin);
            if (obstruction != null) throw new IllegalStateException(obstruction.getString());
            var store = ShipyardStore.get(p.server);
            task.receipt.putUUID("Vehicle", task.job);
            task.receipt.putUUID("Body", task.job);
            task.receipt.putString("Stage", "ASSEMBLING");
            store.put("Jobs", task.job.toString(), task.receipt);

            launch(task.level, task.job, task.design, task.origin, p.getUUID());
            task.receipt.putString("Stage", "SPAWNED");
            store.put("Jobs", task.job.toString(), task.receipt);
            if (!p.server.saveEverything(false, true, true)) {
                throw new IllegalStateException("Could not save the constructed Lunar ship");
            }
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();

            // Keep the recovery blueprint and incomplete flag until the terminal write succeeds.
            var completed=task.receipt.copy();completed.putBoolean("Completed",true);completed.putString("Stage","COMPLETED");completed.remove("Blueprint");
            ShipyardStore.get(p.server).put("Jobs",task.job.toString(),completed);
            TASKS.remove(p);
        }catch(RuntimeException failure){TASKS.remove(p);task.receipt.putBoolean("Completed",false);task.receipt.putString("Stage","NEEDS_REVIEW");
            try{ShipyardStore.get(p.server).put("Jobs",task.job.toString(),task.receipt);}catch(RuntimeException journalFailure){failure.addSuppressed(journalFailure);}
            Moveearth_addtional.LOGGER.error("Shipyard job {} requires review; no automatic refund or replacement",task.job,failure);
            notifySafely(p,"review_required");return;
        }
        // Notification failures must not rewrite a committed build as an uncertain transaction.
        notifySafely(p,"completed");
    }
    static UUID launch(ServerLevel level, UUID job, ShipBlueprint design, BlockPos origin, UUID builder) {
        var states = design.blocks();
        var coreLocal = states.entrySet().stream().filter(entry -> entry.getValue().is(ModBlocks.VEHICLE_CORE.get()))
                .map(Map.Entry::getKey).findFirst().orElseThrow();
        var vehicleData = VehicleSavedData.get(level.getServer());
        if (vehicleData.vehicle(job).isPresent()) throw new IllegalStateException("Shipyard job already issued a vehicle");

        LunarShips.create(level, job, ShipTransform.at(Vec3.atLowerCornerOf(origin)), states);
        var coreBacking = LunarShips.backingBlock(level, job, coreLocal).orElseThrow();
        if (!(level.getBlockEntity(coreBacking) instanceof VehicleCoreBlockEntity core)) {
            throw new IllegalStateException("The Lunar hull has no vehicle core");
        }
        var record = vehicleData.restore(job, design.nation(), builder, level.dimension().location(), coreBacking, job);
        core.bind(record);
        var backingOrigin = LunarShips.backingBlock(level, job, BlockPos.ZERO).orElseThrow();
        for (BlockPos local : states.keySet()) {
            var backing = backingOrigin.offset(local);
            ShipyardBlockAdapters.connected(level, backing);
            ShipyardBlockAdapters.built(level, backing, builder);
        }
        return job;
    }

    private static void notifySafely(ServerPlayer p,String message){
        try{ShipyardService.notice(p,message);}catch(RuntimeException failure){Moveearth_addtional.LOGGER.warn("Could not deliver shipyard notification to {}",p.getUUID(),failure);}
    }
}
