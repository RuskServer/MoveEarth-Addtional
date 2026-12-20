package com.ruskserver.moveearth_addtional.jobs;

import java.util.ArrayList;
import net.minecraft.resources.ResourceLocation;
import java.util.List;

/** Persisted IDs, append only. Shared by server validation and client layout. */
public final class SkillCatalog {
    // Keep the historical registry IDs so worlds, income records and leaderboards survive.
    public static final List<ResourceLocation> JOBS = java.util.stream.Stream.of(
            "miner","gunsmith","farmer","lumberjack","crafter","hunter","soldier","bureaucrat")
            .map(id -> ResourceLocation.fromNamespaceAndPath("moveearth_addtional",id)).toList();
    public static final int SOLDIER = JOBS.indexOf(ResourceLocation.parse("moveearth_addtional:soldier"));
    public static final int BUREAUCRAT = JOBS.indexOf(ResourceLocation.parse("moveearth_addtional:bureaucrat"));
    public static final int PER_JOB = 20;
    public static final int RESET_BASE = 10000;

    public enum Scope { SELF, NATION, ADMINISTRATION, EXPORT, ACTION, MACHINE, RECIPE }
    record Branch(int key, Scope scope, int... steps) {}
    public record Node(int id, int branch, Scope scope, int value, int parent, boolean major, double x, double y) {
        public int job() { return id>=160 && id<172 ? SOLDIER : id / PER_JOB; }
        public boolean stone() { return job() == BUREAUCRAT || job() == SOLDIER || id % PER_JOB < 6; }
    }

    private static final Branch[] BRANCHES = {
        new Branch(0, Scope.ACTION, 5, 5, 10),
        new Branch(1, Scope.ACTION, -5, -5, -5),
        new Branch(2, Scope.NATION, 2, 3, 3, 4),
        new Branch(3, Scope.NATION, 5, 5, 10),
        new Branch(4, Scope.EXPORT, 5, 5, 5, 5),
        new Branch(5, Scope.SELF, 0, 0, 0),
        new Branch(6, Scope.SELF, 5, 5, 5),
        new Branch(7, Scope.SELF, 5, 5, 5),
        new Branch(8, Scope.SELF, 5, 5, 5),
        new Branch(9, Scope.MACHINE, 5, 5, 10, 10),
        new Branch(10, Scope.MACHINE, 5, 5, 5),
        new Branch(11, Scope.MACHINE, 5, 5, 5),
        new Branch(12, Scope.RECIPE, 0),
        new Branch(13, Scope.ACTION, 3, 3, 4),
        new Branch(14, Scope.ACTION, -5, -5, -10),
        new Branch(15, Scope.ACTION, 3, 3, 4),
        new Branch(16, Scope.ACTION, -3, -3, -4),
        new Branch(17, Scope.MACHINE, 5, 5, 10),
        new Branch(18, Scope.MACHINE, -5, -5, -5),
        new Branch(19, Scope.RECIPE, 0, 0),
        new Branch(20, Scope.ACTION, -5, -5, -10),
        new Branch(21, Scope.MACHINE, -5, -5, -5),
        new Branch(22, Scope.ACTION, -2, -3, -5),
        new Branch(23, Scope.ACTION, 5, 5, 10),
        new Branch(24, Scope.ACTION, -5, -5, -5, -5),
        new Branch(25, Scope.ACTION, -3, -3, -4),
        new Branch(26, Scope.SELF, 0),
        new Branch(27, Scope.ACTION, -5, -5, -10),
        new Branch(28, Scope.ACTION, -5, -5, -10),
        new Branch(29, Scope.MACHINE, 5, 5, 10),
        new Branch(30, Scope.MACHINE, -5, -5, -10),
        new Branch(31, Scope.MACHINE, 5, 5, 10),
        new Branch(32, Scope.MACHINE, -3, -3, -4),
        new Branch(33, Scope.MACHINE, 3, 5),
        new Branch(34, Scope.MACHINE, 5, 5, 10),
        new Branch(35, Scope.MACHINE, -5, -5, -5),
        new Branch(36, Scope.MACHINE, 5, 5, 10),
        new Branch(37, Scope.MACHINE, -5, -10),
        new Branch(38, Scope.MACHINE, 5, 5, 5),
        new Branch(39, Scope.MACHINE, 5, 5, 10),
        new Branch(40, Scope.RECIPE, 0, 0, 0)
    };
    private static final int COMMON = BRANCHES.length;
    public static final int BRANCH_COUNT = COMMON + 5 + 5;
    public static final List<Node> NODES = layout();


    private static List<Node> layout() {
        List<Node> result = new ArrayList<>();
        int branch = 0;
        for (int job = 0; job < JOBS.size(); job++) {
            int base = result.size();
            if (job == SOLDIER || job == BUREAUCRAT) {
                appendSpecializations(result, job);
                continue;
            }
            int outer = job == 0 ? 4 : 5;
            for (int arm = 0; arm < outer + 2; arm++) {
                Branch group = BRANCHES[branch++];
                boolean inner = arm < 2;
                double angle = inner ? (arm == 0 ? -14 : 14) : -21 + (arm - 2) * 42.0 / (outer - 1);
                int parent = inner ? -1 : base + (angle <= 0 ? 2 : 5);
                int length = group.steps.length;
                for (int k = 0; k < length; k++) {
                    double phase = k / (double) Math.max(1, length - 1);
                    double radius = inner ? 139 + 54 * k : 315 + phase * Math.min(166, 74 * (length - 1));
                    double bend = Math.sin(phase * Math.PI) * (inner ? -1.8 : arm % 2 == 0 ? -2 : 2);
                    double a = Math.toRadians(-90 + 360.0 / JOBS.size() * job + angle * .79 + bend);
                    int id = result.size();
                    result.add(new Node(id, group.key, group.scope, group.steps[k], parent, k == length - 1,
                            radius * Math.cos(a), radius * Math.sin(a)));
                    parent = id;
                }
            }
            if (result.size() != base + PER_JOB) throw new IllegalStateException("Invalid job tree " + job);
        }
        // Keep all existing save IDs. The opposite forks follow the original eight jobs.
        for(int path=1;path<=4;path++) {
            int parent=SOLDIER*PER_JOB+4*path;
            for(int step=1;step<=3;step++) {
                int id=result.size();
                double a=Math.toRadians(180+(path-2.5)*11+2.75);
                int radius=330+49*step;
                result.add(new Node(id,COMMON+path,Scope.SELF,0,parent,step==3,
                        radius*Math.cos(a),radius*Math.sin(a)));
                parent=id;
            }
        }
        return List.copyOf(result);
    }

    // Soldier: one common path followed by four exclusive specialties. Administration: five independent paths.
    private static void appendSpecializations(List<Node> result, int job) {
        boolean soldier = job == SOLDIER;
        for (int path = 0; path < 5; path++) {
            boolean common = soldier && path == 0;
            int parent = soldier && !common ? job * PER_JOB + 3 : -1;
            double angle = common ? 0 : soldier ? (path - 2.5) * 11 : (path - 2) * 8.5;
            double a = Math.toRadians(-90 + 360.0 * job / JOBS.size() + angle);
            for (int step = 0; step < 4; step++) {
                if(soldier && !common && step==1) a-=Math.toRadians(2.75);
                int radius = common ? 126 + 49 * step : soldier ? 330 + 49 * step : 316 + 54 * step;
                int id = result.size();
                result.add(new Node(id, COMMON + (soldier ? 0 : 5) + path, soldier ? Scope.SELF : Scope.ADMINISTRATION,
                        soldier ? (common ? 5 : 0) : Administration.step(path,step), parent, step == 3, radius * Math.cos(a), radius * Math.sin(a)));
                parent = id;
            }
        }
    }

    public static boolean conflicts(Node node, int previous) {
        return previous >= 0 && node.job() == SOLDIER && node.branch() != COMMON && previous != node.branch();
    }
    public static int specialization(Node node) {
        return node.job() == SOLDIER && node.branch() != COMMON ? node.branch() : -1;
    }
    static int actionJob(int action) {
        if (action >= 0 && action < NODES.size()) return NODES.get(action).job();
        if (action >= RESET_BASE && action < RESET_BASE + JOBS.size()) return action - RESET_BASE;
        return -1;
    }

    public static ResourceLocation job(int index) { return JOBS.get(index); }
    public static int budget(int level) { return level <= 0 ? 0 : Math.min(8,1+(level-1)/7); }
    // Signed depth, zero at the role itself. Opposite signs are mutually exclusive.
    public static int track(Node n) {
        if(specialization(n)<0) return 0;
        return n.id()>=160 ? -1-(n.id()-160)%3 : (n.id()-SOLDIER*PER_JOB)%4;
    }
    public static boolean available(Node n) {
        return switch(n.branch) {
            case 12,19,40 -> false;
            default -> true;
        };
    }
    public static int magnitude(int branch, java.util.BitSet bits) {
        int sum = 0;
        for (int id=bits.nextSetBit(0);id>=0;id=bits.nextSetBit(id+1)) {
            Node n=NODES.get(id);
            if(n.branch==branch) sum+=Math.abs(n.value);
        }
        return sum;
    }
}
