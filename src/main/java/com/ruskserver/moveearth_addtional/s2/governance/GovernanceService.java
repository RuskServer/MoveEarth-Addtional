package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.economy.TreatyTradeBook;
import com.ruskserver.moveearth_addtional.jobs.Administration;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;

/** Every nation approves the same frozen text. Existing law stays active until the replacement executes. */
@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class GovernanceService {
    public static final long VOTING_TICKS = 4L * 60 * 60 * 20;
    public static final long DEPARTURE_TICKS = 4L * 60 * 60 * 20;
    private GovernanceService() { }

    public static String act(ServerPlayer actor, GovernancePackets.Action action, UUID id, CompoundTag input) {
        if (!actor.isAlive() || actor.isSpectator()
                || actor instanceof net.neoforged.neoforge.common.util.FakePlayer
                || actor.level().dimension().equals(ShipyardService.DESIGN)
                || actor.level().dimension().equals(PvpMatchManager.ARENA)) return "unavailable";
        var nations=NationSavedData.get(actor.server);
        var nation=nations.nationFor(actor.getUUID()).orElse(null);
        if(nation==null)return "member";
        var data=GovernanceSavedData.get(actor.server);
        long now=OpenTimeService.now(actor.server);
        if(action==GovernancePackets.Action.OFFICE)return LeadershipService.edit(actor,nation,data,id,input,now);
        if(action==GovernancePackets.Action.PROPOSE)return propose(actor,id,input,data,nation,now,null);
        var proposal=data.find(id);
        if(proposal==null||!proposal.terms.parties().contains(nation.id()))return "missing";
        advance(actor.server,data,proposal,now);
        switch(action) {
            case AID -> {
                if(!representative(actor,nation,data.government(nation.id())))return "representative";
                return PactService.join(actor.server,proposal,nation.id(),input);
            }
            case YES, NO -> {
                var approval=proposal.approvals.get(nation.id());
                if(proposal.terms.kind()==Kind.GOVERNMENT && ReformService.locked(actor.server,nation.id()))return "siege";
                if(proposal.state!=State.VOTING||approval.ratified)return "closed";
                if(proposal.delegated){
                    if(!representative(actor,nation,data.government(nation.id())))return "representative";
                    if(action==GovernancePackets.Action.NO){proposal.state=State.REJECTED;inform(actor.server,proposal,"rejected");}
                    else approval.ratified=true;
                    data.changed();advance(actor.server,data,proposal,now);return "voted";
                }
                if(!GovernancePolicy.canVote(approval.government,actor.getUUID(),nation.ownerId(),approval.electorate))
                    return "vote_permission";
                approval.votes.put(actor.getUUID(),action==GovernancePackets.Action.YES);
                data.changed();
                advance(actor.server,data,proposal,now);
                return "voted";
            }
            case EXECUTE -> {
                if(proposal.terms.kind()==Kind.OFFICE_TIMING||proposal.terms.kind()==Kind.GOVERNMENT||proposal.state!=State.APPROVED)return "not_approved";
                if(!representative(actor,nation,proposal.approvals.get(nation.id()).government))return "representative";
                if(proposal.replaces!=null){
                    var prior=data.find(proposal.replaces);
                    if(prior==null||!prior.active()||proposal.operation==Operation.AMEND&&prior.exiting())return "conflict";
                }
                if(proposal.terms.parties().stream().anyMatch(party->SiegeSavedData.get(actor.server).isNationLocked(party)))
                    return "siege";
                String invalid=proposal.operation==Operation.REPEAL?null:validate(actor.server,proposal.terms);
                if(invalid!=null)return invalid;
                if(data.proposals().stream().filter(Proposal::active)
                        .filter(p->p.terms.host().equals(nation.id())).count()>=96
                        && proposal.operation==Operation.ENACT)return "limit";
                if (proposal.operation!=Operation.REPEAL && proposal.terms.guest()!=null) {
                    for (UUID party:proposal.terms.parties()) {
                        if(proposal.replaces!=null&&data.find(proposal.replaces).terms.parties().contains(party))continue;
                        if (Administration.treaties(data,party)>=Administration.limits(actor.server,party).treaties())
                            return "treaty_limit";
                    }
                }
                if(proposal.terms.kind()==Kind.GOVERNMENT&&proposal.operation==Operation.REPEAL)return "invalid";
                if(proposal.operation!=Operation.REPEAL&&proposal.terms.pact().bounty()!=null
                        &&!EconomyLedgerSavedData.get(actor.server).rewards.start(proposal,proposal.replaces==null?null:data.find(proposal.replaces),now))return "funds";
                if(proposal.operation!=Operation.REPEAL&&proposal.terms.economy().trade()!=null){
                    String error=EconomyLedgerSavedData.get(actor.server).contracts.start(actor.server,proposal,now);
                    if(error!=null)return error;
                }
                if(proposal.replaces!=null){
                    var prior=data.find(proposal.replaces);
                    if(proposal.operation!=Operation.REPEAL&&proposal.terms.pact().defense())prior.aid.forEach((siegeId,members)->proposal.aid.put(siegeId,new HashSet<>(members)));
                    prior.state=proposal.operation==Operation.REPEAL?State.REPEALED:State.SUPERSEDED;
                }
                proposal.state=proposal.operation==Operation.REPEAL?State.REPEALED:State.ACTIVE;
                proposal.effectiveAt=now;

                data.changed();
                DeploymentRegister.get(actor.server).refresh(actor.server);
                inform(actor.server,proposal,"enacted");
                return "enacted";
            }
            case BUYOUT -> {
                if(!proposal.active()||proposal.terms.guest()==null)return "closed";
                if(!representative(actor,nation,data.government(nation.id()))||
                        !nations.can(actor.getUUID(),S2Permission.MANAGE_TREASURY))return "representative";
                var other=nation.id().equals(proposal.terms.host())?proposal.terms.guest():proposal.terms.host();
                if(!EconomyLedgerSavedData.get(actor.server).contracts.exit(id,nation.id(),other,proposal.terms.economy().fee()))return "funds";
                PactService.leave(actor.server,data,proposal,nation.id(),now,true);return "bought_out";
            }
            case LEAVE -> {
                if(!proposal.active()||proposal.terms.guest()==null)return "closed";
                if(!representative(actor,nation,data.government(nation.id())))return "representative";
                if(proposal.notices.containsKey(nation.id())||proposal.leaving!=null)return "departure_pending";
                if(!proposal.terms.pact().extra().isEmpty()||!proposal.notices.isEmpty()){
                    proposal.notices.put(nation.id(),proposal.terms.economy().departure(proposal.effectiveAt,now));
                    data.changed();inform(actor.server,proposal,"member_notice");return "departure";
                }
                proposal.leaving=nation.id();proposal.departureAt=proposal.terms.economy().departure(proposal.effectiveAt,now);
                data.changed();inform(actor.server,proposal,"departure");
                return "departure";
            }
            default -> { return "invalid"; }
        }
    }

    private static boolean representative(ServerPlayer player,NationSavedData.Nation nation,Government mode){
        return mode==Government.MONARCHY?player.getUUID().equals(nation.ownerId())
                :NationSavedData.get(player.server).can(player.getUUID(),S2Permission.MANAGE_DIPLOMACY);
    }

    static String propose(ServerPlayer actor,UUID proposalId,CompoundTag input,GovernanceSavedData data,
                                  NationSavedData.Nation nation,long now,GovernmentTransition change){
        var nations=NationSavedData.get(actor.server);
        var duplicate=data.find(proposalId);
        if(duplicate!=null&&!duplicate.author.equals(actor.getUUID()))return "invalid";
        Terms terms;
        Operation operation;
        UUID replaces=input.hasUUID("Replaces")?input.getUUID("Replaces"):null;
        try {terms=GovernanceSavedData.terms(input);operation=Operation.valueOf(input.getString("Operation"));}
        catch(IllegalArgumentException invalid){return "invalid";}
        if(!nations.can(actor.getUUID(),S2Permission.MANAGE_DIPLOMACY)){
            if(!citizenProposal(data.government(nation.id()),terms.kind(),operation,nation.id(),terms.host())
                    || !nation.members().containsKey(actor.getUUID()) || replaces!=null || change!=null || terms.guest()!=null
                    || !TreatyPact.NONE.equals(terms.pact()) || !TreatyEconomy.DEFAULT.equals(terms.economy()))
                return "representative";
        }
        if(terms.kind()==Kind.OFFICE_TIMING)return "invalid";
        if(duplicate!=null)return duplicate.operation==operation&&Objects.equals(duplicate.replaces,replaces)
                &&duplicate.terms.equals(terms)?"proposed":"proposal_changed";
        if(!terms.parties().contains(nation.id()))return "invalid";
        if(operation!=Operation.REPEAL&&terms.kind()!=Kind.GOVERNMENT&&terms.rules().isEmpty()&&terms.economy().trade()==null
                &&!terms.pact().defense()&&!terms.pact().federation()&&terms.pact().bounty()==null)return "rules_required";
        if(terms.kind()==Kind.GOVERNMENT) {
            if(change==null||operation==Operation.REPEAL||terms.government()==data.government(nation.id()))return "invalid";
            if(data.proposals().stream().anyMatch(p->p.terms.kind()==Kind.GOVERNMENT
                    && p.terms.host().equals(nation.id()) && (p.pending() || p.active()&&operation==Operation.ENACT)))return "conflict";
        }
        if(terms.title().length()>64||terms.title().isBlank()||terms.text().length()>2048
                ||terms.title().codePoints().anyMatch(Character::isISOControl))return "invalid";
        if(data.proposals().stream().filter(Proposal::pending)
                .filter(p->p.terms.parties().contains(nation.id())).count()>=MAX_OPEN)return "limit";
        if(operation!=Operation.ENACT){
            var prior=data.find(replaces);
            if(prior==null||!prior.active()||operation==Operation.AMEND&&prior.exiting()||prior.terms.kind()!=terms.kind()
                    ||!terms.parties().containsAll(prior.terms.parties())||!prior.terms.parties().contains(nation.id())||!Objects.equals(prior.terms.guest(),terms.guest())||!prior.terms.host().equals(terms.host()))return "conflict";
            if(data.proposals().stream().anyMatch(p->p.pending()&&Objects.equals(p.replaces,replaces)))return "conflict";
            if(operation==Operation.REPEAL)terms=prior.terms;
        }else if(replaces!=null)return "invalid";
        String invalid=operation==Operation.REPEAL?null:validate(actor.server,terms);
        if(invalid!=null)return invalid;
        var approvals=new LinkedHashMap<UUID,Approval>();
        for(UUID party:terms.parties()){
            var participant=nations.nation(party).orElse(null);
            if(participant==null)return "missing";
            approvals.put(party,new Approval(data.government(party),participant.members().keySet()));
        }
        var proposal=new Proposal(proposalId,actor.getUUID(),replaces,operation,terms,now,now+VOTING_TICKS,approvals);
        if(operation==Operation.AMEND){
            var prior=data.find(replaces);
            proposal.delegated=prior.terms.pact().allows(prior.terms,terms);
        }
        proposal.change=change;
        proposal.authorName=actor.getScoreboardName();
        data.add(proposal);inform(actor.server,proposal,"proposed");
        return "proposed";
    }

    private static String validate(MinecraftServer server,Terms terms){
        var nations=NationSavedData.get(server);
        boolean treaty=terms.kind()==Kind.NON_AGGRESSION||terms.kind()==Kind.RAILWAY||terms.kind()==Kind.TREATY;
        if(terms.host()==null||nations.nation(terms.host()).isEmpty())return "missing";
        if(treaty!=(terms.guest()!=null)||terms.host().equals(terms.guest())
                ||terms.guest()!=null&&nations.nation(terms.guest()).isEmpty())return "invalid";
        if(terms.parties().stream().anyMatch(id->nations.nation(id).isEmpty())||!PactService.validTarget(nations,terms))return "invalid";
        if(!terms.pact().extra().isEmpty()&&terms.rules().stream().anyMatch(r->r.filter()!=null&&r.subject()==GovernanceRule.Subject.PARTNER))return "rule_authority";
        String tradeError=TreatyTradeBook.validate(server,terms);
        if(tradeError!=null)return tradeError;
        if(terms.kind()==Kind.GOVERNMENT&&!terms.rules().isEmpty())return "invalid";
        for(var rule:terms.rules())if(!treaty&&(rule.subject()!=GovernanceRule.Subject.HOST
                ||rule.victim()==GovernanceRule.Victim.COUNTERPARTY||rule.victim()==GovernanceRule.Victim.PARTNER))return "rule_authority";
        for(var rule:terms.rules())if(rule.filter()!=null){
            var country=rule.subject()==GovernanceRule.Subject.HOST?terms.host():terms.guest();
            if(country==null||nations.nation(country).filter(rule.filter()::valid).isEmpty())return "rule_authority";
        }
        boolean district=terms.rules().stream().anyMatch(r->r.scope()==GovernanceRule.Scope.DISTRICT);
        if(!district)return terms.district().isEmpty()?null:"invalid";
        var dimension=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,terms.dimension());
        var level=server.getLevel(dimension);
        if(level==null||terms.district().isEmpty()||terms.district().size()>MAX_DISTRICT
                ||dimension.equals(ShipyardService.DESIGN)||dimension.equals(PvpMatchManager.ARENA))return "district";
        var territories=TerritorySavedData.get(server);
        for(long packed:terms.district()){
            var chunk=new ChunkPos(packed);var pos=chunk.getMiddleBlockPosition(64);
            if(!level.getWorldBorder().isWithinBounds(chunk)
                    ||!territories.controlsChunk(server,terms.host(),terms.dimension(),pos)
                    ||com.ruskserver.moveearth_addtional.plant.PlantService.at(level,pos)!=null
                    ||com.ruskserver.moveearth_addtional.warehouse.WarehouseSites.get(server)
                        .conflictsClaim(terms.dimension(),new com.ruskserver.moveearth_addtional.s2.territory.TerritoryPreviewArea(chunk.x,chunk.z,0)))return "district";
        }
        return null;
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        if(server.getTickCount()%20!=0)return;
        var data=GovernanceSavedData.get(server);
        long now=OpenTimeService.now(server);
        LeadershipService.tick(server,data,now);
        for(var proposal:List.copyOf(data.proposals()))advance(server,data,proposal,now);
        EconomyLedgerSavedData.get(server).rewards.tick(data,now);
        EconomyLedgerSavedData.get(server).contracts.tick(server,data,now);
    }

    private static void advance(MinecraftServer server,GovernanceSavedData data,Proposal p,long now){
        var nations=NationSavedData.get(server);
        if(p.active()&&p.terms.guest()!=null){
            if(!p.aid.isEmpty()&&p.aid.keySet().removeIf(id->SiegeSavedData.get(server).activeById(id).isEmpty()))data.changed();
            for(var member:p.terms.parties())if(nations.nation(member).isEmpty()||p.notices.getOrDefault(member,Long.MAX_VALUE)<=now){
                var successor=PactService.leave(server,data,p,member,now,false);
                if(successor!=null)advance(server,data,successor,now);
                return;
            }
        }
        if((p.pending()||p.active())&&p.terms.parties().stream().anyMatch(id->nations.nation(id).isEmpty())){
            p.state=State.REPEALED;data.changed();return;
        }
        if(p.active()&&p.leaving!=null&&now>=p.departureAt){p.state=State.REPEALED;p.effectiveAt=now;data.changed();inform(server,p,"ended");}
        if(p.terms.kind()==Kind.GOVERNMENT&&p.pending()){
            ReformService.advance(server,data,p,now);
        }
        if(p.terms.guest()!=null&&p.pending()&&p.replaces!=null&&(data.find(p.replaces)==null||!data.find(p.replaces).active())){
            p.state=State.EXPIRED;data.changed();return;
        }
        if(p.state!=State.VOTING)return;
        if(now>=p.deadline){p.state=State.EXPIRED;data.changed();inform(server,p,"expired");return;}
        for(var row:p.approvals.entrySet()){
            var approval=row.getValue();if(approval.ratified||p.delegated)continue;
            var nation=nations.nation(row.getKey()).orElseThrow();
            if(GovernancePolicy.rejected(approval.government,nation.ownerId(),approval.electorate,nation.members().keySet(),approval.votes)){
                p.state=State.REJECTED;data.changed();inform(server,p,"rejected");return;
            }
            if(GovernancePolicy.approved(approval.government,nation.ownerId(),approval.electorate,nation.members().keySet(),approval.votes)){
                approval.ratified=true;data.changed();
            }
        }
        if(p.approvals.values().stream().allMatch(a->a.ratified)){
            p.state=State.APPROVED;data.changed();
            if(p.terms.kind()==Kind.GOVERNMENT) ReformService.advance(server,data,p,now);
            else if(p.terms.kind()==Kind.OFFICE_TIMING){
                OfficeTimingService.enact(data,p,now);
                inform(server,p,"enacted");
            }else inform(server,p,"approved");
        }
    }

    static void inform(MinecraftServer server,Proposal proposal,String key){
        for(var player:server.getPlayerList().getPlayers()){
            UUID nation=NationSavedData.get(server).nationIdFor(player.getUUID()).orElse(null);
            if(nation!=null&&proposal.terms.parties().contains(nation))
                player.sendSystemMessage(MoveEarthMessage.info(text("notice_"+key,ReformService.title(proposal))));
        }
    }

    public static Component text(String key,Object...args){
        return Component.translatable("governance.moveearth_addtional."+key,args);
    }

    private static ListTag filters(NationSavedData.Nation nation){
        var list=new ListTag();
        for(var role:nation.roles().values())if(!role.displayName().isBlank()&&role.displayName().length()<=64&&role.id().length()<=64)
            list.add(new GovernanceRule.Filter(null,role.id(),role.displayName()).save());
        for(var member:nation.members().values())if(!member.lastKnownName().isBlank()&&member.lastKnownName().length()<=64)
            list.add(new GovernanceRule.Filter(member.id(),"",member.lastKnownName()).save());
        return list;
    }
    public static CompoundTag view(ServerPlayer actor,int requestedPage,int requestedCountries){return view(actor,requestedPage,requestedCountries,-1);}
    public static CompoundTag view(ServerPlayer actor,int requestedPage,int requestedCountries,int requestedFilter){
        return view(actor,requestedPage,requestedCountries,requestedFilter,-1);
    }
    public static CompoundTag view(ServerPlayer actor,int requestedPage,int requestedCountries,int requestedFilter,int requestedCategory) {
        var tag=new CompoundTag();var nations=NationSavedData.get(actor.server);
        var nation=nations.nationFor(actor.getUUID()).orElse(null);
        if(nation==null)return tag;
        var data=GovernanceSavedData.get(actor.server);
        tag.putUUID("Nation",nation.id());tag.putUUID("Player",actor.getUUID());tag.putUUID("Leader",nation.ownerId());
        tag.putString("Government",data.government(nation.id()).name());tag.putString("Name",nation.name());
        tag.putBoolean("Propose",nations.can(actor.getUUID(),S2Permission.MANAGE_DIPLOMACY));
        tag.putBoolean("ProposeLaw",tag.getBoolean("Propose")||data.government(nation.id())==Government.DEMOCRACY);
        tag.putBoolean("Represent",representative(actor,nation,data.government(nation.id())));
        tag.putLong("Now",OpenTimeService.now(actor.server));tag.putLong("VotingTicks",VOTING_TICKS);
        if(requestedCategory==2){
            ReformService.view(tag,actor,data,nation,tag.getLong("Now"));
            LeadershipService.view(tag,data,nation,actor.getUUID(),tag.getLong("Now"));
            return tag;
        }
        var relevant=data.proposals().stream().filter(p->p.terms.parties().contains(nation.id()))
                .sorted(Comparator.<Proposal>comparingInt(p->p.pending()?0:p.active()?1:2)
                        .thenComparing(Comparator.comparingLong((Proposal p)->p.created).reversed())).toList();
        tag.putInt("DomesticCount",(int)relevant.stream().filter(p->GovernanceCatalog.Tab.DOMESTIC.includes(p.terms.kind())).count());
        tag.putInt("TreatyCount",(int)relevant.stream().filter(p->GovernanceCatalog.Tab.TREATIES.includes(p.terms.kind())).count());
        int category=Math.max(-1,Math.min(1,requestedCategory));tag.putInt("Category",category);
        if(category>=0)relevant=relevant.stream().filter(p->GovernanceCatalog.Tab.values()[category].includes(p.terms.kind())).toList();
        tag.putInt("InboxCount",(int)relevant.stream().filter(Proposal::pending).count());
        tag.putInt("LiveCount",(int)relevant.stream().filter(Proposal::active).count());
        tag.putInt("HistoryCount",(int)relevant.stream().filter(p->!p.pending()&&!p.active()).count());
        int filter=Math.max(-1,Math.min(2,requestedFilter));tag.putInt("Filter",filter);
        relevant=relevant.stream().filter(p->filter<0||filter==0&&p.pending()||filter==1&&p.active()||filter==2&&!p.pending()&&!p.active()).toList();
        int pages=Math.max(1,(relevant.size()+11)/12);
        int page=Math.max(0,Math.min(requestedPage,pages-1));
        tag.putInt("Page",page);tag.putInt("Pages",pages);
        var rows=new ListTag();
        for(var p:relevant.stream().skip(page*12L).limit(12).toList()){
            var row=encode(p);row.remove("Approvals");row.remove("Transition");row.putBoolean("ReformTitle",p.change!=null);
            if(p.active()&&p.terms.guest()!=null&&p.terms.host().equals(nation.id())&&tag.getBoolean("Propose"))
                nations.nation(p.terms.guest()).ifPresent(guest->row.put("PartnerFilters",filters(guest)));
            if(p.active())DeploymentRegister.get(actor.server).view(actor,p,row);
            row.putString("HostName",nations.nation(p.terms.host()).map(NationSavedData.Nation::name).orElse("?"));
            if(p.terms.guest()!=null)row.putString("GuestName",nations.nation(p.terms.guest()).map(NationSavedData.Nation::name).orElse("?"));
            PactService.view(actor.server,p,nation.id(),row);
            var bounty=p.terms.pact().bounty();
            if(bounty!=null&&p.active()&&tag.getBoolean("Propose"))nations.nation(bounty.target()).ifPresent(target->{
                row.putString("TargetName",target.name());
                var players=filters(target);
                players.removeIf(entry->!((CompoundTag)entry).hasUUID("Player"));
                row.put("TargetPlayers",players);
            });
            if(p.leaving!=null)row.putString("LeavingName",nations.nation(p.leaving).map(NationSavedData.Nation::name).orElse("?"));
            if(!representative(actor,nation,data.government(nation.id())))
                for(var call:row.getList("Calls",10))((CompoundTag)call).putBoolean("Join",false);
            var approvals=new ListTag();
            for(var entry:p.approvals.entrySet()){
                var a=entry.getValue();var item=new CompoundTag();
                item.putUUID("Nation",entry.getKey());
                item.putString("Name",nations.nation(entry.getKey()).map(NationSavedData.Nation::name).orElse("?"));
                item.putString("Government",a.government.name());item.putBoolean("Ratified",a.ratified);
                var current=nations.nation(entry.getKey()).map(n->n.members().keySet()).orElse(Set.of());
                item.putInt("Total",a.government==Government.MONARCHY?1:a.electorate.size());
                item.putInt("Yes",(int)a.votes.entrySet().stream().filter(v->current.contains(v.getKey())&&v.getValue())
                        .filter(v->a.government!=Government.MONARCHY||v.getKey().equals(nations.nation(entry.getKey()).orElseThrow().ownerId())).count());
                item.putInt("No",(int)a.votes.entrySet().stream().filter(v->current.contains(v.getKey())&&!v.getValue())
                        .filter(v->a.government!=Government.MONARCHY||v.getKey().equals(nations.nation(entry.getKey()).orElseThrow().ownerId())).count());
                if(p.delegated){item.putInt("Total",1);item.putInt("Yes",a.ratified?1:0);}
                if(p.notices.containsKey(entry.getKey()))item.putLong("Notice",p.notices.get(entry.getKey()));
                approvals.add(item);
            }
            row.put("Approvals",approvals);
            var format=java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm 'JST'").withZone(com.ruskserver.moveearth_addtional.ServerSchedule.ZONE);
            row.putString("DeadlineEstimate",format.format(java.time.Instant.ofEpochMilli(estimatedDeadline(System.currentTimeMillis(),p.deadline-OpenTimeService.now(actor.server),actor.server.isDedicatedServer()))));
            if(p.leaving!=null)row.putString("DepartureEstimate",format.format(java.time.Instant.ofEpochMilli(estimatedDeadline(System.currentTimeMillis(),p.departureAt-OpenTimeService.now(actor.server),actor.server.isDedicatedServer()))));
            var own=p.approvals.get(nation.id());
            row.putString("YourVote",own.votes.containsKey(actor.getUUID())?(own.votes.get(actor.getUUID())?"yes":"no"):"none");
            row.putBoolean("CanVote",p.state==State.VOTING&&!own.ratified
                    &&(p.delegated?representative(actor,nation,data.government(nation.id())):canVote(own.government,actor.getUUID(),nation.ownerId(),own.electorate)));
            row.putBoolean("Execute",p.terms.kind()!=Kind.GOVERNMENT&&p.state==State.APPROVED&&representative(actor,nation,own.government));
            if(!p.delegated&&p.operation==Operation.AMEND&&p.pending()&&p.terms.economy().trade()!=null&&p.replaces!=null){
                var before=data.find(p.replaces);
                if(before!=null&&before.terms.economy().trade()!=null&&!before.terms.economy().trade().equals(p.terms.economy().trade()))
                    row.putBoolean("AdditionalOrder",true);
            }
            if(p.terms.economy().trade()!=null)EconomyLedgerSavedData.get(actor.server).contracts.detail(p.id,row);
            row.putBoolean("CanPay",p.active()&&p.terms.guest()!=null&&representative(actor,nation,data.government(nation.id()))
                    &&nations.can(actor.getUUID(),S2Permission.MANAGE_TREASURY));
            row.putBoolean("CanLeave",!p.notices.containsKey(nation.id())&&p.active()&&p.terms.guest()!=null&&p.leaving==null
                    &&representative(actor,nation,data.government(nation.id())));
            rows.add(row);
        }
        tag.put("Proposals",rows);
        if(tag.getBoolean("ProposeLaw"))tag.put("Filters",filters(nation));
        var countries=new ListTag();
        var all=nations.nations().values().stream().filter(n->!n.id().equals(nation.id()))
                .sorted(Comparator.comparing(NationSavedData.Nation::name).thenComparing(NationSavedData.Nation::id)).toList();
        int countryPages=Math.max(1,(all.size()+11)/12);
        int countryPage=Math.max(0,Math.min(requestedCountries,countryPages-1));
        tag.putInt("CountryPage",countryPage);tag.putInt("CountryPages",countryPages);
        for(var country:all.stream().skip(countryPage*12L).limit(12).toList()){
            var item=new CompoundTag();item.putUUID("Id",country.id());item.putString("Name",country.name());
            if(tag.getBoolean("Propose"))item.put("Filters",filters(country));
            countries.add(item);
        }
        tag.put("Countries",countries);
        return tag;
    }
}
