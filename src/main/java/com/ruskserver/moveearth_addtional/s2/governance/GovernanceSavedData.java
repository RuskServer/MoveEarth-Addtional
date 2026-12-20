package com.ruskserver.moveearth_addtional.s2.governance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;

/** Immutable proposal text and territory selections, with independently ratified national decisions. */
public final class GovernanceSavedData extends SavedData {
    public static final int MAX_DISTRICT = 1024;
    public static final int MAX_OPEN = 32;
    public record Terms(Kind kind, String title, String text, UUID host, UUID guest,
                        ResourceLocation dimension, Set<Long> district, boolean hostRestricted,
                        Government government, List<GovernanceRule> rules,TreatyEconomy economy,TreatyPact pact) {
        public Terms(Kind kind,String title,String text,UUID host,UUID guest,ResourceLocation dimension,
                     Set<Long> district,boolean hostRestricted,Government government,List<GovernanceRule> rules,TreatyEconomy economy){
            this(kind,title,text,host,guest,dimension,district,hostRestricted,government,rules,economy,TreatyPact.NONE);
        }
        public Terms(Kind kind,String title,String text,UUID host,UUID guest,ResourceLocation dimension,
                     Set<Long> district,boolean hostRestricted,Government government,List<GovernanceRule> rules){
            this(kind,title,text,host,guest,dimension,district,hostRestricted,government,rules,TreatyEconomy.DEFAULT);
        }
        public Terms(Kind kind,String title,String text,UUID host,UUID guest,ResourceLocation dimension,
                     Set<Long> district,boolean hostRestricted,Government government){
            this(kind,title,text,host,guest,dimension,district,hostRestricted,government,GovernanceRule.defaults(kind,hostRestricted));
        }
        public Terms {
            if(economy==null||guest==null&&!TreatyEconomy.DEFAULT.equals(economy))
                throw new IllegalArgumentException("Economic terms require a treaty");
            var trade=economy.trade();
            if(guest==null&&!pact.equals(TreatyPact.NONE)||pact.extra().contains(host)
                    ||guest!=null&&pact.extra().contains(guest)
                    ||trade!=null&&(!pact.extra().isEmpty()||pact.bounty()!=null)
                    ||pact.delegated()&&(trade==null||!trade.repeat()||trade.days()<pact.minDays()||trade.days()>pact.maxDays()))
                throw new IllegalArgumentException("Incompatible treaty clauses");
            rules=List.copyOf(rules);
            if(rules.size()>GovernanceRule.MAX_RULES)throw new IllegalArgumentException("Too many clauses");
            Objects.requireNonNull(kind);Objects.requireNonNull(host);Objects.requireNonNull(dimension);Objects.requireNonNull(government);
            if(host.equals(guest)||title.isBlank()||title.length()>64||text.length()>2048
                    ||district.size()>MAX_DISTRICT)throw new IllegalArgumentException("Invalid governance terms");
            district = Set.copyOf(district);
        }
        public Set<UUID> parties() {
            if(guest==null)return Set.of(host);
            var members=new LinkedHashSet<UUID>();members.add(host);members.add(guest);members.addAll(pact.extra());
            return Collections.unmodifiableSet(members);
        }
        public boolean acts(GovernanceRule r,UUID actor){
            return r.actorMatches(host,guest,actor)||actor!=null&&pact.extra().contains(actor)&&r.subject()!=GovernanceRule.Subject.HOST;
        }
        public boolean matches(GovernanceRule r,UUID actor,UUID victim,GovernanceRule.Target target,boolean land,boolean area){
            if(pact.extra().isEmpty())return r.matches(host,guest,actor,victim,target,land,area);
            if(!acts(r,actor))return false;
            boolean peer=victim!=null&&parties().contains(victim);
            if(r.victim()==GovernanceRule.Victim.COUNTERPARTY&&(!peer||actor.equals(victim)))return false;
            UUID mapped=r.victim()==GovernanceRule.Victim.COUNTERPARTY?(actor.equals(host)?guest:host):
                    peer&&!victim.equals(host)?guest:victim;
            return r.matches(host,guest,actor.equals(host)?host:guest,mapped,target,land,area);
        }
    }
    public static final class Approval {
        public final Government government;
        public final Set<UUID> electorate;
        public final Map<UUID, Boolean> votes = new LinkedHashMap<>();
        public boolean ratified;
        Approval(Government government, Set<UUID> electorate) {
            this.government = government;
            this.electorate = Set.copyOf(electorate);
        }
    }
    public static final class Proposal {
        public final UUID id, author, replaces;
        public String authorName="";
        public final Operation operation;
        public final Terms terms;
        public final long created, deadline;
        public final Map<UUID, Approval> approvals;
        public State state = State.VOTING;
        GovernmentTransition change;
        OfficeTiming timing;
        public long effectiveAt;
        public UUID leaving;
        public boolean paidExit,delegated;
        public final Map<UUID,Set<UUID>> aid=new LinkedHashMap<>();
        public final Map<UUID,Long> notices=new LinkedHashMap<>();
        public boolean exiting(){return leaving!=null||!notices.isEmpty();}
        public long departureAt;
        Proposal(UUID id, UUID author, UUID replaces, Operation operation, Terms terms, long created,
                 long deadline, Map<UUID, Approval> approvals) {
            this.id=id; this.author=author; this.replaces=replaces; this.operation=operation; this.terms=terms;
            this.created=created; this.deadline=deadline; this.approvals=new LinkedHashMap<>(approvals);
        }
        public boolean active() { return state == State.ACTIVE; }
        public boolean pending() { return state == State.VOTING || state == State.APPROVED || state == State.TRANSITION; }
    }

    final Map<UUID, LeadershipTerm> terms = new LinkedHashMap<>();

    public void found(UUID nation, boolean democracy) {
        governments.putIfAbsent(nation, democracy ? Government.DEMOCRACY : Government.MONARCHY);
        changed();
    }

    private final Map<UUID, Government> governments = new LinkedHashMap<>();
    private final Map<UUID, Proposal> proposals = new LinkedHashMap<>();
    private long revision;
    public static GovernanceSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(GovernanceSavedData::new, GovernanceSavedData::load, null), "moveearth_governance");
    }
    public Government government(UUID nation) { return governments.getOrDefault(nation, Government.MONARCHY); }
    public long revision() { return revision; }
    public Collection<Proposal> proposals() { return Collections.unmodifiableCollection(proposals.values()); }
    public Proposal find(UUID id) { return proposals.get(id); }
    void add(Proposal proposal) { proposals.put(proposal.id,proposal); changed(); }
    void government(UUID nation, Government government) { governments.put(nation,government); terms.remove(nation); changed(); }
    void changed() { revision++; setDirty(); }

    private long indexRevision = Long.MIN_VALUE;
    private final Map<UUID, Map<UUID,String>> nonAggression = new HashMap<>();
    private final Map<ResourceLocation, Map<Long, List<Terms>>> railways = new HashMap<>();
    public record AppliedRule(Terms terms,GovernanceRule rule) { }
    private final Map<UUID,List<AppliedRule>> byActor=new HashMap<>();
    public List<AppliedRule> rulesFor(UUID actor){
        if(actor==null)return List.of();
        ensureIndex();return byActor.getOrDefault(actor,List.of());
    }
    private boolean entryRule;
    boolean hasEntryRule(){ensureIndex();return entryRule;}
    private boolean vehicleBorder;
    boolean hasVehicleBorder(){ensureIndex();return vehicleBorder;}
    private void ensureIndex() {
        if(indexRevision==revision)return;
        entryRule=false;
        vehicleBorder=false;
        nonAggression.clear();railways.clear();byActor.clear();
        for(var p:proposals.values())if(p.active()){
            var t=p.terms;
            if(t.rules.stream().anyMatch(r->r.trigger()==GovernanceRule.Trigger.ENTER))entryRule=true;
            if(t.rules.stream().anyMatch(r->r.trigger()==GovernanceRule.Trigger.DEPLOY&&r.target()==GovernanceRule.Target.VEHICLE_CORE
                    &&r.scope()!=GovernanceRule.Scope.EVERYWHERE))vehicleBorder=true;
            if(t.guest!=null&&t.rules.stream().anyMatch(GovernanceRule::fullNonAggression)){
                for(UUID a:t.parties())for(UUID b:t.parties())if(!a.equals(b))
                    nonAggression.computeIfAbsent(a,k->new HashMap<>()).putIfAbsent(b,t.title);
            }
            for(var rule:t.rules)for(UUID party:t.parties())if(t.acts(rule,party))
                byActor.computeIfAbsent(party,k->new ArrayList<>()).add(new AppliedRule(t,rule));
            if(!t.district.isEmpty())for(long chunk:t.district)
                railways.computeIfAbsent(t.dimension,k->new HashMap<>())
                        .computeIfAbsent(chunk,k->new ArrayList<>()).add(t);
        }
        indexRevision=revision;
    }
    public boolean nonAggression(UUID first, UUID second) {
        if(first==null||second==null||first.equals(second))return false;
        return nonAggressionTitle(first,second)!=null;
    }
    public boolean hasNonAggression(UUID nation){
        if(nation==null)return false;
        ensureIndex();return nonAggression.containsKey(nation);
    }
    public String nonAggressionTitle(UUID first,UUID second){
        if(first==null||second==null||first.equals(second))return null;
        ensureIndex();return nonAggression.getOrDefault(first,Map.of()).get(second);
    }
    public List<Terms> railways(ResourceLocation dimension,long chunk) {
        ensureIndex();return railways.getOrDefault(dimension,Map.of()).getOrDefault(chunk,List.of());
    }

    public static CompoundTag encode(Proposal proposal) {
        var tag=encode(proposal.terms);
        tag.putUUID("Id",proposal.id); tag.putUUID("Author",proposal.author); tag.putString("AuthorName",proposal.authorName);
        if(proposal.replaces!=null)tag.putUUID("Replaces",proposal.replaces);
        tag.putString("Operation",proposal.operation.name()); tag.putString("State",proposal.state.name());
        tag.putLong("Created",proposal.created); tag.putLong("Deadline",proposal.deadline);
        tag.putLong("EffectiveAt",proposal.effectiveAt);
        if(proposal.timing!=null)tag.put("OfficeTiming",proposal.timing.save());
        if(proposal.change!=null)tag.put("Transition",proposal.change.save());
        var aid=new CompoundTag();proposal.aid.forEach((id,allies)->aid.put(id.toString(),uuids(allies)));tag.put("Aid",aid);
        tag.putBoolean("Delegated",proposal.delegated);
        var notices=new CompoundTag();proposal.notices.forEach((id,time)->notices.putLong(id.toString(),time));tag.put("Notices",notices);
        if(proposal.paidExit)tag.putBoolean("PaidExit",true);
        if(proposal.leaving!=null)tag.putUUID("Leaving",proposal.leaving);
        tag.putLong("DepartureAt",proposal.departureAt);
        var approvals=new ListTag();
        proposal.approvals.forEach((nation,approval)->{
            var row=new CompoundTag();row.putUUID("Nation",nation);row.putString("Government",approval.government.name());
            row.put("Electorate",uuids(approval.electorate));row.putBoolean("Ratified",approval.ratified);
            var votes=new CompoundTag();approval.votes.forEach((id,yes)->votes.putBoolean(id.toString(),yes));
            row.put("Votes",votes);approvals.add(row);
        });
        tag.put("Approvals",approvals);
        return tag;
    }
    public static CompoundTag encode(Terms terms) {
        var tag=new CompoundTag();tag.putString("Kind",terms.kind.name());
        if(terms.guest!=null)tag.put("Pact",terms.pact.save());
        if(terms.guest!=null)tag.put("Economy",terms.economy.save());
        tag.putString("Title",terms.title);tag.putString("Text",terms.text);tag.putUUID("Host",terms.host);
        if(terms.guest!=null)tag.putUUID("Guest",terms.guest);
        tag.putString("Dimension",terms.dimension.toString());
        tag.putLongArray("District",terms.district.stream().mapToLong(Long::longValue).sorted().toArray());
        tag.putBoolean("HostRestricted",terms.hostRestricted);tag.putString("Government",terms.government.name());
        tag.putInt("RulesSchema",1);var rules=new ListTag();
        for(var rule:terms.rules){
            var row=new CompoundTag();row.putString("Trigger",rule.trigger().name());row.putString("Subject",rule.subject().name());
            row.putString("Victim",rule.victim().name());row.putString("Target",rule.target().name());
            row.putString("Scope",rule.scope().name());row.putString("Action",rule.action().name());if(rule.limit()>0)row.putInt("Limit",rule.limit());
            if(rule.filter()!=null)row.put("Filter",rule.filter().save());
            rules.add(row);
        }
        tag.put("Rules",rules);
        return tag;
    }
    public static Terms terms(CompoundTag tag) {
        long[] district=tag.getLongArray("District");
        if(district.length>MAX_DISTRICT)throw new IllegalArgumentException("District too large");
        var chunks=new LinkedHashSet<Long>();Arrays.stream(district).forEach(chunks::add);
        var kind=Kind.valueOf(tag.getString("Kind"));
        var rules=new ArrayList<GovernanceRule>();
        if(tag.contains("RulesSchema")){
            if(tag.getInt("RulesSchema")!=1)throw new IllegalArgumentException("Unsupported rule schema");
            var saved=tag.getList("Rules",Tag.TAG_COMPOUND);
            if(saved.size()>GovernanceRule.MAX_RULES)throw new IllegalArgumentException("Too many clauses");
            for(int i=0;i<saved.size();i++){
                var row=saved.getCompound(i);
                rules.add(new GovernanceRule(GovernanceRule.Trigger.valueOf(row.getString("Trigger")),
                        GovernanceRule.Subject.valueOf(row.getString("Subject")),GovernanceRule.Victim.valueOf(row.getString("Victim")),
                        GovernanceRule.Target.valueOf(row.getString("Target")),GovernanceRule.Scope.valueOf(row.getString("Scope")),
                        GovernanceRule.Action.valueOf(row.getString("Action")),row.getInt("Limit"),
                        row.contains("Filter")?GovernanceRule.Filter.read(row.getCompound("Filter")):null));
            }
        }else rules.addAll(GovernanceRule.defaults(kind,tag.getBoolean("HostRestricted")));
        return new Terms(kind,tag.getString("Title"),tag.getString("Text"),
                tag.getUUID("Host"),tag.hasUUID("Guest")?tag.getUUID("Guest"):null,
                ResourceLocation.parse(tag.getString("Dimension")),chunks,tag.getBoolean("HostRestricted"),
                Government.valueOf(tag.getString("Government")),rules,TreatyEconomy.read(tag),TreatyPact.read(tag));
    }
    private static ListTag uuids(Collection<UUID> values) {
        var tags=new ListTag();values.forEach(id->tags.add(StringTag.valueOf(id.toString())));return tags;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        var modes=new CompoundTag();governments.forEach((id,mode)->modes.putString(id.toString(),mode.name()));
        tag.put("Governments",modes);
        var offices = new CompoundTag();
        terms.forEach((id,term) -> offices.put(id.toString(),term.save()));
        tag.put("Offices",offices);
        var rows=new ListTag();proposals.values().forEach(p->rows.add(encode(p)));
        tag.put("Proposals",rows);tag.putLong("Revision",revision);
        return tag;
    }
    static GovernanceSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        var data=new GovernanceSavedData();var modes=tag.getCompound("Governments");
        for(String key:modes.getAllKeys())try{
            data.governments.put(UUID.fromString(key),Government.valueOf(modes.getString(key)));
        }catch(IllegalArgumentException ignored){ }
        var offices = tag.getCompound("Offices");
        for (String id : offices.getAllKeys()) {
            try {
                data.terms.put(UUID.fromString(id),LeadershipTerm.load(offices.getCompound(id)));
            } catch (IllegalArgumentException e) {
                com.ruskserver.moveearth_addtional.Moveearth_addtional.LOGGER.warn("Invalid office {}",id,e);
            }
        }
        var rows=tag.getList("Proposals",Tag.TAG_COMPOUND);
        for(int i=0;i<rows.size();i++)try{
            var row=rows.getCompound(i);var approvals=new LinkedHashMap<UUID,Approval>();
            var saved=row.getList("Approvals",Tag.TAG_COMPOUND);
            for(int j=0;j<saved.size();j++){
                var item=saved.getCompound(j);var electorate=new LinkedHashSet<UUID>();
                var voters=item.getList("Electorate",Tag.TAG_STRING);
                for(int k=0;k<voters.size();k++)electorate.add(UUID.fromString(voters.getString(k)));
                var approval=new Approval(Government.valueOf(item.getString("Government")),electorate);
                approval.ratified=item.getBoolean("Ratified");
                var votes=item.getCompound("Votes");
                for(String id:votes.getAllKeys())approval.votes.put(UUID.fromString(id),votes.getBoolean(id));
                approvals.put(item.getUUID("Nation"),approval);
            }
            var proposal=new Proposal(row.getUUID("Id"),row.getUUID("Author"),
                    row.hasUUID("Replaces")?row.getUUID("Replaces"):null,Operation.valueOf(row.getString("Operation")),
                    terms(row),row.getLong("Created"),row.getLong("Deadline"),approvals);
            proposal.authorName=row.getString("AuthorName");
            if(proposal.terms.kind()==Kind.OFFICE_TIMING)proposal.timing=OfficeTiming.read(row.getCompound("OfficeTiming"));
            if(row.contains("Transition"))proposal.change=GovernmentTransition.load(row.getCompound("Transition"));
            proposal.state=State.valueOf(row.getString("State"));proposal.effectiveAt=row.getLong("EffectiveAt");
            var aid=row.getCompound("Aid");
            for(String key:aid.getAllKeys()){
                var nations=new HashSet<UUID>();
                for(var value:aid.getList(key,Tag.TAG_STRING))nations.add(UUID.fromString(value.getAsString()));
                proposal.aid.put(UUID.fromString(key),nations);
            }
            proposal.delegated=row.getBoolean("Delegated");
            var notices=row.getCompound("Notices");
            for(String key:notices.getAllKeys())proposal.notices.put(UUID.fromString(key),notices.getLong(key));
            proposal.paidExit=row.getBoolean("PaidExit");
            proposal.leaving=row.hasUUID("Leaving")?row.getUUID("Leaving"):null;
            proposal.departureAt=row.getLong("DepartureAt");
            if(!proposal.approvals.keySet().equals(proposal.terms.parties()))
                throw new IllegalArgumentException("Missing party approval");
            data.proposals.put(proposal.id,proposal);
        }catch(IllegalArgumentException invalid){
            com.ruskserver.moveearth_addtional.Moveearth_addtional.LOGGER.warn("Skipped invalid governance record {}",i,invalid);
        }
        data.revision=tag.getLong("Revision");
        return data;
    }
}
