package com.ruskserver.moveearth_addtional.jobs;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.BitSet;
import net.minecraft.server.level.ServerPlayer;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-authoritative job selection and experience. */
public final class JobProgressSavedData extends SavedData {
    public static final int MAX_ACTIVE_JOBS = 2;
    private static final int DATA_VERSION = 6;
    private static final double XP_EPSILON = 1.0E-9D;
    private final Map<UUID, PlayerJobs> players = new HashMap<>();

    private final SkillSharing sharing=new SkillSharing();
    private long lastRevision=Long.MIN_VALUE;
    private boolean changed=true;
    private final Map<UUID,int[]> headcounts=new HashMap<>();
    private int checkedAt=Integer.MIN_VALUE;

    void refresh(MinecraftServer server) {
        int tick=server.getTickCount();
        if(!changed && tick==checkedAt) return;
        checkedAt=tick;
        var nations=NationSavedData.get(server);
        if(!changed && lastRevision==nations.revision()) return;
        changed=false;
        lastRevision=nations.revision();
        headcounts.clear();
        players.forEach((id,jobs)->nations.nationIdFor(id).ifPresent(nation->{
            int[] counts=headcounts.computeIfAbsent(nation,k->new int[SkillCatalog.JOBS.size()]);
            for(var job:jobs.activeJobs) {
                int index=SkillCatalog.JOBS.indexOf(job);
                if(index>=0) counts[index]++;
            }
            sharing.member(nation,picks(id));
        }));
        long now=OpenTimeService.now(server);
        if(sharing.reconcile(now,nation->{
            UUID owner=nations.nation(nation).map(NationSavedData.Nation::ownerId).orElse(null);
            var industry=sharing.get(nation,Administration.INDUSTRY);
            return Administration.effective(personal(owner,Administration.INDUSTRY),
                    industry==null?0:industry.current(now),20);
        })) setDirty();
    }

    Soldier soldier(UUID id) {
        var book=soldierBook(id);
        return book==null ? Soldier.NONE : book.soldier();
    }
    int activeTrack(UUID id) {
        var book=soldierBook(id);
        return book==null ? 0 : book.track();
    }
    int activeRole(UUID id) {
        var book=soldierBook(id);
        return book==null ? -1 : book.activeRole();
    }
    private SkillBook soldierBook(UUID id) {
        var jobs=players.get(id);
        var key=SkillCatalog.job(SkillCatalog.SOLDIER);
        if(jobs==null || !jobs.activeJobs.contains(key)) return null;
        var progress=jobs.progress.get(key);
        return progress==null ? null : progress.book;
    }

    BitSet picks(UUID id) {
        BitSet bits=new BitSet();
        PlayerJobs p=players.get(id);
        if(p!=null) for(var job:p.activeJobs) {
            Progress progress=p.progress.get(job);
            if(progress!=null) progress.book.collect(bits);
        }
        return bits;
    }
    public boolean learned(UUID id,int node) { return picks(id).get(node); }

    double personal(UUID id,int branch) {
        return id==null?0:SkillCatalog.magnitude(branch,picks(id));
    }
    public double shared(MinecraftServer server,UUID nation,int branch) {
        if(nation==null) return 0;
        refresh(server);
        var c=sharing.get(nation,branch);
        return c==null?0:c.current(OpenTimeService.now(server));
    }

    CompoundTag skills(ServerPlayer player,int action,long expected) {
        UUID id=player.getUUID();
        PlayerJobs jobs=player(id);
        var server=player.server;
        UUID nation=NationSavedData.get(server).nationIdFor(id).orElse(null);
        boolean steam=TechnologyProgress.steamUnlocked(server,nation);
        int index=SkillCatalog.actionJob(action);
        if(index>=0 && expected==jobs.revision && !player.isSpectator()) {
            var job=SkillCatalog.job(index);
            Progress progress=jobs.progress.get(job);
            if(jobs.activeJobs.contains(job) && progress!=null && JobDefinitions.INSTANCE.get(job).isPresent()) {
                if(action>=SkillCatalog.RESET_BASE || progress.book.learn(index,progress.level,action,steam)) {
                    if(action>=SkillCatalog.RESET_BASE) {
                        jobs.progress.put(job,new Progress());
                        JobProgressBossBar.remove(id);
                    }
                    jobs.revision++;
                    changed=true;
                    setDirty();
                }
            }
        }
        refresh(server);
        var out=new CompoundTag();
        out.putBoolean("Steam",steam);
        out.putIntArray("Counts",headcounts.getOrDefault(nation,new int[SkillCatalog.JOBS.size()]));
        out.putLong("Revision",jobs.revision);
        out.putIntArray("Picks",picks(id).stream().toArray());
        for(int i=0;i<SkillCatalog.JOBS.size();i++) {
            var job=SkillCatalog.job(i);
            var p=jobs.progress.get(job);
            if(jobs.activeJobs.contains(job) && p!=null) {
                out.putInt("Level"+i,p.level);
                if(i==SkillCatalog.SOLDIER) out.putInt("SoldierTrack",p.book.track());
                if (p.book.specialization() >= 0) out.putInt("Specialty"+i,p.book.specialization());
                out.putInt("Next"+i,p.book.next()+1);
            }
        }
        long now=OpenTimeService.now(server);
        for(int i=0;i<SkillCatalog.BRANCH_COUNT;i++) {
            var c=sharing.get(nation,i);
            if(c==null) continue;
            out.putDouble("Current"+i,c.current(now));
            out.putDouble("Goal"+i,c.target());
            out.putInt("Time"+i,c.remaining(now));
        }
        return out;
    }

    public JoinResult join(UUID playerId, ResourceLocation jobId) {
        reconcileActiveJobs(playerId, JobDefinitions.INSTANCE.ids());
        PlayerJobs jobs = player(playerId);
        if (jobs.activeJobs.contains(jobId)) {
            return JoinResult.ALREADY_ACTIVE;
        }
        if (jobs.activeJobs.size() >= MAX_ACTIVE_JOBS) {
            return JoinResult.LIMIT_REACHED;
        }
        jobs.activeJobs.add(jobId);
        Progress p=jobs.progress.computeIfAbsent(jobId, ignored -> new Progress());
        if(p.book.away()) {
            p.level=p.book.resume(p.level);
            p.xpInLevel=0;
        }
        jobs.revision++;
        changed=true;
        setDirty();
        return JoinResult.JOINED;
    }

    public boolean leave(UUID playerId, ResourceLocation jobId) {
        boolean removed = player(playerId).activeJobs.remove(jobId);
        if (removed) {
            PlayerJobs jobs=player(playerId);
            jobs.progress.computeIfAbsent(jobId,k->new Progress()).book.leave();
            jobs.revision++;
            changed=true;
            setDirty();
        }
        return removed;
    }

    public boolean isActive(UUID playerId, ResourceLocation jobId) {
        PlayerJobs jobs = players.get(playerId);
        return jobs != null && jobs.activeJobs.contains(jobId);
    }

    /**
     * Removes selections whose definitions no longer exist while retaining their progress in case the
     * definition is restored later. An empty definition set is treated as a failed reload and is not
     * allowed to erase every player's selections.
     */
    public boolean reconcileActiveJobs(UUID playerId, Set<ResourceLocation> validJobIds) {
        PlayerJobs jobs = players.get(playerId);
        if (jobs == null) {
            return false;
        }
        boolean changed = JobSelectionRules.removeMissing(jobs.activeJobs, validJobIds);
        if (changed) {
            this.changed=true;
            jobs.revision++;
            setDirty();
        }
        return changed;
    }

    public AwardResult award(UUID playerId, JobDefinition definition, double amount, long gameTime) {
        PlayerJobs jobs = player(playerId);
        if (!jobs.activeJobs.contains(definition.id()) || !Double.isFinite(amount) || amount <= 0) {
            return AwardResult.NONE;
        }
        return awardInternal(jobs, definition, amount, gameTime);
    }

    public AwardResult awardAdmin(UUID playerId, JobDefinition definition, double amount, long gameTime) {
        if (!Double.isFinite(amount) || amount <= 0) {
            return AwardResult.NONE;
        }
        return awardInternal(player(playerId), definition, amount, gameTime);
    }

    private AwardResult awardInternal(PlayerJobs jobs, JobDefinition definition, double amount, long gameTime) {
        Progress progress = jobs.progress.computeIfAbsent(definition.id(), ignored -> new Progress());
        int oldLevel = progress.level;
        double remaining = amount;
        while (progress.level < definition.maxLevel()) {
            double threshold = definition.xpNeededForNextLevel(progress.level);
            if (progress.xpInLevel + XP_EPSILON >= threshold) {
                progress.xpInLevel = Math.max(0.0D, progress.xpInLevel - threshold);
                progress.level++;
                continue;
            }
            if (remaining <= XP_EPSILON) {
                break;
            }
            double needed = threshold - progress.xpInLevel;
            double applied = Math.min(remaining, needed);
            progress.xpInLevel += applied;
            remaining -= applied;
        }
        if (progress.level >= definition.maxLevel()) {
            progress.xpInLevel = 0.0D;
        }
        double updatedTotalXp = progress.totalXp + amount;
        progress.totalXp = Double.isFinite(updatedTotalXp) ? updatedTotalXp : Double.MAX_VALUE;
        setDirty();
        return new AwardResult(amount, oldLevel, progress.level);
    }

    public void reset(UUID playerId) {
        changed=true;
        players.remove(playerId);
        setDirty();
    }

    public PlayerSnapshot snapshot(UUID playerId) {
        PlayerJobs jobs = player(playerId);
        Map<ResourceLocation, ProgressSnapshot> progress = new HashMap<>();
        jobs.progress.forEach((id, value) -> progress.put(id,
                new ProgressSnapshot(value.level, value.xpInLevel, value.totalXp)));
        return new PlayerSnapshot(Set.copyOf(jobs.activeJobs), Map.copyOf(progress));
    }

    public void rememberName(UUID playerId, String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        String boundedName = name.length() > 16 ? name.substring(0, 16) : name;
        PlayerJobs jobs = player(playerId);
        if (!boundedName.equals(jobs.lastKnownName)) {
            jobs.lastKnownName = boundedName;
            setDirty();
        }
    }

    public List<LeaderboardEntry> leaderboard(ResourceLocation jobId, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return players.entrySet().stream()
                .filter(entry -> entry.getValue().progress.containsKey(jobId))
                .map(entry -> {
                    Progress progress = entry.getValue().progress.get(jobId);
                    String name = entry.getValue().lastKnownName;
                    if (name.isBlank()) {
                        name = entry.getKey().toString().substring(0, 8);
                    }
                    return new LeaderboardEntry(entry.getKey(), name, progress.level,
                            progress.xpInLevel, progress.totalXp);
                })
                .filter(entry -> entry.level() > 1 || entry.totalXp() > XP_EPSILON)
                .sorted((left, right) -> JobLeaderboardOrder.compare(
                        left.level(), left.xpInLevel(), left.totalXp(), left.playerName(), left.playerId(),
                        right.level(), right.xpInLevel(), right.totalXp(), right.playerName(), right.playerId()))
                .limit(Math.min(limit, 100))
                .toList();
    }

    private PlayerJobs player(UUID playerId) {
        return players.computeIfAbsent(playerId, ignored -> new PlayerJobs());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        sharing.save(tag);
        tag.putInt("Version", DATA_VERSION);
        CompoundTag playerTags = new CompoundTag();
        players.forEach((playerId, jobs) -> playerTags.put(playerId.toString(), jobs.save()));
        tag.put("Players", playerTags);
        return tag;
    }

    public static JobProgressSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        JobProgressSavedData data = new JobProgressSavedData();
        data.sharing.load(tag);
        CompoundTag playerTags = tag.getCompound("Players");
        for (String key : playerTags.getAllKeys()) {
            try {
                data.players.put(UUID.fromString(key), PlayerJobs.load(playerTags.getCompound(key)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }

    public static JobProgressSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(JobProgressSavedData::new, JobProgressSavedData::load, null),
                "moveearth_jobs");
    }

    public enum JoinResult {
        JOINED,
        ALREADY_ACTIVE,
        LIMIT_REACHED
    }

    public record AwardResult(double awardedXp, int oldLevel, int newLevel) {
        public static final AwardResult NONE = new AwardResult(0, 0, 0);

        public boolean leveledUp() {
            return newLevel > oldLevel;
        }
    }

    public record ProgressSnapshot(int level, double xpInLevel, double totalXp) {
    }

    public record PlayerSnapshot(Set<ResourceLocation> activeJobs,
                                 Map<ResourceLocation, ProgressSnapshot> progress) {
        public ProgressSnapshot progress(ResourceLocation id) {
            return progress.getOrDefault(id, new ProgressSnapshot(1, 0, 0));
        }
    }

    public record LeaderboardEntry(UUID playerId, String playerName, int level,
                                   double xpInLevel, double totalXp) {
    }

    private static final class PlayerJobs {
        private long revision;
        private String lastKnownName = "";
        private final Set<ResourceLocation> activeJobs = new LinkedHashSet<>();
        private final Map<ResourceLocation, Progress> progress = new HashMap<>();

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("LastKnownName", lastKnownName);
            ListTag active = new ListTag();
            activeJobs.forEach(id -> active.add(StringTag.valueOf(id.toString())));
            tag.put("Active", active);

            CompoundTag progressTag = new CompoundTag();
            progress.forEach((id, value) -> progressTag.put(id.toString(), value.save()));
            tag.put("Progress", progressTag);
            return tag;
        }

        private static PlayerJobs load(CompoundTag tag) {
            PlayerJobs jobs = new PlayerJobs();
            String loadedName = tag.getString("LastKnownName");
            jobs.lastKnownName = loadedName.length() > 16 ? loadedName.substring(0, 16) : loadedName;
            ListTag active = tag.getList("Active", Tag.TAG_STRING);
            for (int i = 0; i < active.size() && jobs.activeJobs.size() < MAX_ACTIVE_JOBS; i++) {
                ResourceLocation id = ResourceLocation.tryParse(active.getString(i));
                if (id != null) {
                    jobs.activeJobs.add(id);
                }
            }
            CompoundTag progressTag = tag.getCompound("Progress");
            for (String key : progressTag.getAllKeys()) {
                ResourceLocation id = ResourceLocation.tryParse(key);
                if (id != null) {
                    Progress p=Progress.load(progressTag.getCompound(key));
                    p.book.load(progressTag.getCompound(key),SkillCatalog.JOBS.indexOf(id));
                    jobs.progress.put(id,p);
                }
            }
            return jobs;
        }
    }

    private static final class Progress {
        private final SkillBook book=new SkillBook();
        private int level = 1;
        private double xpInLevel;
        private double totalXp;

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            book.save(tag);
            tag.putInt("Level", level);
            tag.putDouble("Xp", xpInLevel);
            tag.putDouble("TotalXp", totalXp);
            return tag;
        }

        private static Progress load(CompoundTag tag) {
            Progress progress = new Progress();
            progress.level = Math.max(1, tag.getInt("Level"));
            progress.xpInLevel = Math.max(0.0D, tag.getDouble("Xp"));
            progress.totalXp = Math.max(progress.xpInLevel, tag.getDouble("TotalXp"));
            return progress;
        }
    }
}
