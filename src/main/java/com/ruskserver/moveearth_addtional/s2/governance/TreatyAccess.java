package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.provenance.WorldMutationGuard;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import java.util.UUID;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

/** Evaluates only ratified immutable programs. Only district passage can override a broader refusal. */
@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class TreatyAccess {
    private TreatyAccess() { }
    private static final java.util.Map<ServerPlayer,Long> LAST_NOTICE=new java.util.WeakHashMap<>();
    public enum Decision { DEFAULT, ALLOW, DENY }
    public record Evaluation(Decision decision,String title,GovernanceSavedData.AppliedRule cause) {
        Evaluation(Decision decision,String title){this(decision,title,null);}
    }
    public static boolean rail(BlockState state){
        return state.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock;
    }
    private static boolean supported(ServerLevel level){
        return !level.dimension().equals(com.ruskserver.moveearth_addtional.pvp.PvpMatchManager.ARENA)
                &&!level.dimension().equals(com.ruskserver.moveearth_addtional.shipyard.ShipyardService.DESIGN);
    }
    static boolean wins(Trigger trigger,int previous,Scope scope,boolean deny){
        int rank=trigger==Trigger.ENTER&&scope==Scope.DISTRICT?2:0;
        return rank+(deny?1:0)>previous;
    }
    public static Evaluation evaluate(ServerLevel level,BlockPos pos,UUID actor,UUID victim,Trigger trigger,Target target,UUID player){
        if(actor==null||!supported(level))return new Evaluation(Decision.DEFAULT,"");
        var rules=GovernanceSavedData.get(level.getServer()).rulesFor(actor);
        if(rules.isEmpty())return new Evaluation(Decision.DEFAULT,"");
        var owner=TerritorySavedData.get(level.getServer()).controllingNation(level.getServer(),level.dimension().location(),pos).orElse(null);
        int priority=-1;
        Evaluation permission=new Evaluation(Decision.DEFAULT,"");
        for(var entry:rules){
            var r=entry.rule();if(r.trigger()!=trigger)continue;
            var t=entry.terms();
            boolean hostLand=t.host().equals(owner);
            boolean district=hostLand&&t.dimension().equals(level.dimension().location())&&t.district().contains(ChunkPos.asLong(pos));
            if(!t.matches(r,actor,victim,target,hostLand,district))continue;
            if(r.filter()!=null){
                if(player==null)continue;
                var country=NationSavedData.get(level.getServer()).nation(actor).orElse(null);
                var member=country==null?null:country.members().get(player);
                if(member==null||!r.filter().matches(player,member.roleId()))continue;
            }
            if(r.action()==Action.LIMIT)continue; // Quantity is checked against the deployment register.
            boolean deny=r.action()==Action.DENY;
            if(wins(trigger,priority,r.scope(),deny)){
                priority=(trigger==Trigger.ENTER&&r.scope()==Scope.DISTRICT?2:0)+(deny?1:0);
                permission=new Evaluation(deny?Decision.DENY:Decision.ALLOW,t.title(),entry);
            }
        }
        return permission;
    }
    public static Decision railEdit(ServerLevel level,BlockPos pos,UUID actor,BlockState before,BlockState after,UUID player){
        // Ordinary block-state changes (doors, switches, etc.) are not placement or replacement.
        if(before.equals(after)||before.is(after.getBlock())&&!rail(before))return Decision.DEFAULT;
        UUID owner=TerritorySavedData.get(level.getServer()).controllingNation(level.getServer(),level.dimension().location(),pos).orElse(null);
        Decision result=Decision.DEFAULT;
        boolean replace=!before.isAir()&&!before.is(after.getBlock());
        if(!before.isAir()&&!before.is(after.getBlock())){
            var broken=evaluate(level,pos,actor,owner,Trigger.BREAK,rail(before)?Target.RAIL:Target.BLOCK,player);
            if(broken.decision()==Decision.DENY)return Decision.DENY;
            result=broken.decision();
        }
        if(!after.isAir()){
            var placed=evaluate(level,pos,actor,owner,Trigger.PLACE,rail(after)?Target.RAIL:Target.BLOCK,player);
            if(placed.decision()==Decision.DENY)return Decision.DENY;
            if(replace&&result!=Decision.ALLOW)return Decision.DEFAULT;
            result=placed.decision();
        }
        if(result==Decision.ALLOW&&(protectedBlock(before)||protectedBlock(after)))return Decision.DEFAULT;
        return result;
    }
    public static Decision railEdit(ServerPlayer player,ServerLevel level,BlockPos pos,BlockState before,BlockState after){
        if(player.isCreative()||player.hasPermissions(2))return Decision.DEFAULT;
        return railEdit(level,pos,NationSavedData.get(level.getServer()).nationIdFor(player.getUUID()).orElse(null),before,after,player.getUUID());
    }
    public static boolean guestRailBreak(ServerPlayer player,ServerLevel level,BlockPos pos,BlockState state){
        return railEdit(player,level,pos,state,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState())==Decision.ALLOW;
    }
    private static boolean protectedBlock(BlockState state){
        return state.hasBlockEntity()||state.is(com.ruskserver.moveearth_addtional.s2.nation.NationStorageEvents.STORAGE_BLOCKS)
                ||state.getBlock() instanceof com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock
                ||state.getBlock() instanceof com.ruskserver.moveearth_addtional.block.TerritoryCoreBlock;
    }
    public static Decision use(ServerPlayer player,BlockPos pos,boolean storage){
        if(player.hasPermissions(2)||player.isCreative())return Decision.DEFAULT;
        UUID actor=NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        return evaluate(player.serverLevel(),pos,actor,null,Trigger.USE,storage?Target.STORAGE:Target.EQUIPMENT,player.getUUID()).decision();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interact(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
        if(!(event.getEntity() instanceof ServerPlayer player))return;
        var state=event.getLevel().getBlockState(event.getPos());
        boolean storage=state.is(com.ruskserver.moveearth_addtional.s2.nation.NationStorageEvents.STORAGE_BLOCKS);
        if(!storage&&!state.hasBlockEntity()&&!(state.getBlock() instanceof com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock)&&!state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)
                &&!state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED))return;
        if(use(player,event.getPos(),storage)==Decision.DENY){
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
            if(!player.isSecondaryUseActive()){event.setCanceled(true);event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);}
            deny(player);
        }
    }
    public static boolean blocksAttack(SiegeService.AttackAttribution attack,ServerLevel level,BlockPos pos){
        if(attack==null)return false;
        UUID victim=TerritorySavedData.get(level.getServer()).controllingNation(level.getServer(),level.dimension().location(),pos).orElse(null);
        return combatReason(attack,level,pos,victim,rail(level.getBlockState(pos))?Target.RAIL:Target.BLOCK)!=null;
    }
    public static net.minecraft.network.chat.Component combatReason(SiegeService.AttackAttribution attack,ServerLevel level,
            BlockPos pos,UUID victim,Target target){
        if(attack==null)return null;
        if(target==Target.VEHICLE)pos=VehicleSpace.worldPos(level,pos);
        var result=evaluate(level,pos,attack.nationId(),victim,Trigger.ATTACK,target,attack.actorId());
        return result.decision()==Decision.DENY?GovernanceService.text("rule_denied_named",result.title()):null;
    }
    public static boolean blocksMutation(ServerLevel level,BlockPos pos,BlockState replacement,
            com.ruskserver.moveearth_addtional.s2.provenance.ActionSource source,Object origin){
        if(!source.attributable()||replacement==null||GovernanceSavedData.get(level.getServer()).rulesFor(source.nation()).isEmpty())return false;
        var before=level.getBlockState(pos);
        var edit=railEdit(level,pos,source.nation(),before,replacement,source.actor());
        if(edit==Decision.DENY)return true;
        // Explicit repair permits are for the acting player, not shells or explosions carrying that nation.
        if(edit==Decision.ALLOW&&origin instanceof ServerPlayer)return false;
        if(before.isAir()||before.is(replacement.getBlock()))return false;
        return blocksAttack(new SiegeService.AttackAttribution(source.nation(),source.actor(),"law_engine"),level,pos);
    }
    public static void deny(ServerPlayer player){player.displayClientMessage(MoveEarthMessage.warning(GovernanceService.text("rule_denied")),true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void breakBlock(BlockEvent.BreakEvent event){
        if(event.getPlayer() instanceof ServerPlayer player&&event.getLevel() instanceof ServerLevel level
                &&railEdit(player,level,event.getPos(),event.getState(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState())==Decision.DENY){
            event.setCanceled(true);deny(player);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void damage(LivingIncomingDamageEvent event){
        if(!(event.getEntity() instanceof ServerPlayer victim)||!(victim.level() instanceof ServerLevel level))return;
        if(com.ruskserver.moveearth_addtional.pvp.PvpMatchManager.INSTANCE.isActive(victim))return;
        var direct=event.getSource().getDirectEntity();
        var source=WorldMutationGuard.fromEntity(direct!=null?direct:event.getSource().getEntity());
        if(source.kind()==com.ruskserver.moveearth_addtional.s2.provenance.ActionSource.Kind.UNKNOWN
                &&com.ruskserver.moveearth_addtional.s2.provenance.ActionContext.current()!=victim)
            source=WorldMutationGuard.source(com.ruskserver.moveearth_addtional.s2.provenance.ActionContext.current());
        if(!source.attributable())return;
        var defender=NationSavedData.get(level.getServer()).nationIdFor(victim.getUUID()).orElse(null);
        var pos=BlockPos.containing(VehicleSpace.worldPosition(victim));
        var rule=evaluate(level,pos,source.nation(),defender,Trigger.ATTACK,Target.PLAYER,source.actor());
        if(rule.decision()==Decision.DENY){
            event.setCanceled(true);
            var actor=source.actor()==null?null:level.getServer().getPlayerList().getPlayer(source.actor());
            if(actor!=null&&level.getGameTime()-LAST_NOTICE.getOrDefault(actor,Long.MIN_VALUE/2)>20){
                LAST_NOTICE.put(actor,level.getGameTime());actor.displayClientMessage(MoveEarthMessage.warning(GovernanceService.text("rule_denied_named",rule.title())),true);
            }
        }
    }
}
