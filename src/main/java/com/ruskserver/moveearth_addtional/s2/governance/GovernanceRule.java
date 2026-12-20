package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Bounded, loop-free clauses. Different clauses are ORed; conditions within a clause are ANDed. */
public record GovernanceRule(Trigger trigger, Subject subject, Victim victim, Target target, Scope scope, Action action,int limit,Filter filter) {
    public record Filter(UUID player,String role,String name){
        public Filter {
            if((player==null)==role.isEmpty()||role.length()>64||name.isBlank()||name.length()>64)
                throw new IllegalArgumentException("Invalid actor");
        }
        public boolean matches(UUID id,String roleId){
            return player==null?role.equals(roleId):player.equals(id);
        }
        public boolean valid(com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.Nation nation){
            if(player!=null){
                var member=nation.members().get(player);
                return member!=null&&member.lastKnownName().equals(name);
            }
            var value=nation.roles().get(role);
            return value!=null&&value.displayName().equals(name);
        }
        public net.minecraft.nbt.CompoundTag save(){
            var tag=new net.minecraft.nbt.CompoundTag();
            if(player!=null)tag.putUUID("Player",player);
            tag.putString("Role",role);tag.putString("Name",name);return tag;
        }
        public static Filter read(net.minecraft.nbt.CompoundTag tag){
            return new Filter(tag.hasUUID("Player")?tag.getUUID("Player"):null,tag.getString("Role"),tag.getString("Name"));
        }
    }
    public GovernanceRule(Trigger trigger,Subject subject,Victim victim,Target target,Scope scope,Action action,int limit){
        this(trigger,subject,victim,target,scope,action,limit,null);
    }
    public enum Trigger { ATTACK, PLACE, BREAK, ENTER, USE, DEPLOY }
    public enum Subject { HOST, PARTNER, BOTH }
    public enum Victim { ANY, COUNTERPARTY, HOST, PARTNER }
    public enum Target { ALL, PLAYER, BLOCK, VEHICLE, RAIL, EQUIPMENT, STORAGE, TURRET, VEHICLE_CORE }
    public enum Scope { EVERYWHERE, HOST_LAND, DISTRICT }
    public enum Action { DENY, ALLOW_RAIL, PERMIT, LIMIT }
    public static boolean accepts(Trigger event,Target type){
        return switch(event){
            case ENTER -> type==Target.PLAYER;
            case USE -> type==Target.EQUIPMENT||type==Target.STORAGE;
            case DEPLOY -> type==Target.TURRET||type==Target.VEHICLE_CORE;
            case ATTACK -> type==Target.ALL||type==Target.PLAYER||type==Target.VEHICLE||type==Target.BLOCK||type==Target.RAIL;
            case PLACE,BREAK -> type==Target.ALL||type==Target.BLOCK||type==Target.RAIL;
        };
    }
    public static boolean permits(Trigger event,Target type,Scope area,Action effect){
        return switch(effect){
            case DENY -> true;
            case ALLOW_RAIL -> (event==Trigger.PLACE||event==Trigger.BREAK)&&type==Target.RAIL&&area==Scope.DISTRICT;
            case PERMIT -> area==Scope.DISTRICT&&event!=null&&event!=Trigger.ATTACK&&event!=Trigger.DEPLOY&&type!=null&&type!=Target.ALL;
            case LIMIT -> event==Trigger.DEPLOY;
        };
    }
    public GovernanceRule(Trigger trigger, Subject subject, Victim victim, Target target, Scope scope, Action action){
        this(trigger,subject,victim,target,scope,action,action==Action.LIMIT?1:0);
    }
    public static final int MAX_RULES=8;
    public GovernanceRule {
        Objects.requireNonNull(trigger);Objects.requireNonNull(subject);Objects.requireNonNull(victim);
        Objects.requireNonNull(target);Objects.requireNonNull(scope);Objects.requireNonNull(action);
        if(filter!=null&&(subject==Subject.BOTH||trigger==Trigger.DEPLOY))
            throw new IllegalArgumentException("Individual filters require a single party and a personal action");
        if(!accepts(trigger,target)||trigger!=Trigger.ATTACK&&victim!=Victim.ANY||!permits(trigger,target,scope,action)
                ||(action==Action.LIMIT?limit<1||limit>999:limit!=0))
            throw new IllegalArgumentException("Incompatible governance rule");
    }
    public boolean actorMatches(UUID host,UUID guest,UUID actor){
        return actor!=null&&switch(subject){case HOST->actor.equals(host);case PARTNER->actor.equals(guest);case BOTH->actor.equals(host)||actor.equals(guest);};
    }
    public boolean matches(UUID host,UUID guest,UUID actor,UUID victimNation,Target actual,
                           boolean hostLand,boolean district){
        if(!actorMatches(host,guest,actor))return false;
        if(scope==Scope.HOST_LAND&&!hostLand||scope==Scope.DISTRICT&&(!hostLand||!district))return false;
        if(target!=Target.ALL&&target!=actual&&!(target==Target.BLOCK&&actual==Target.RAIL))return false;
        return switch(victim){case ANY->true;case HOST->host.equals(victimNation);case PARTNER->guest!=null&&guest.equals(victimNation);
            case COUNTERPARTY->host.equals(actor)?guest!=null&&guest.equals(victimNation):host.equals(victimNation);};
    }
    public boolean fullNonAggression(){
        return trigger==Trigger.ATTACK&&subject==Subject.BOTH&&victim==Victim.COUNTERPARTY
                &&target==Target.ALL&&scope==Scope.EVERYWHERE&&action==Action.DENY;
    }
    public static List<GovernanceRule> defaults(GovernancePolicy.Kind kind,boolean restrictHost){
        if(kind==GovernancePolicy.Kind.NON_AGGRESSION)return List.of(new GovernanceRule(Trigger.ATTACK,Subject.BOTH,Victim.COUNTERPARTY,Target.ALL,Scope.EVERYWHERE,Action.DENY));
        if(kind!=GovernancePolicy.Kind.RAILWAY)return List.of();
        var rules=new java.util.ArrayList<GovernanceRule>();
        for(var trigger:List.of(Trigger.PLACE,Trigger.BREAK)){
            rules.add(new GovernanceRule(trigger,Subject.PARTNER,Victim.ANY,Target.RAIL,Scope.DISTRICT,Action.ALLOW_RAIL));
            if(restrictHost)rules.add(new GovernanceRule(trigger,Subject.HOST,Victim.ANY,Target.RAIL,Scope.DISTRICT,Action.DENY));
        }
        return List.copyOf(rules);
    }
}
