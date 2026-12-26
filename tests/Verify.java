package cloudqueue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class Verify {
    private static void equal(long got, long expected) {
        if (got != expected) throw new AssertionError(got + " versus " + expected);
    }

    // Independent, unmemoized policy-tree oracle. Track visits as an array
    // and add all completed targets at the leaves, rather than paying on transition.
    private static long brute(Night n, int slot, int zone, int[] visits, int clearWeight) {
        if (slot == n.slots()) {
            int score = 0;
            for (int i = 0; i < visits.length; i++) {
                Night.Job job = n.jobs().get(i);
                if (visits[i] == job.visits()) score += job.priority();
            }
            return score;
        }
        return clearWeight * branch(n, slot, zone, visits, true) +
               (10 - clearWeight) * branch(n, slot, zone, visits, false);
    }

    private static long branch(Night n, int slot, int zone, int[] visits, boolean clear) {
        int p = clear ? n.pClear() : n.pCloud();
        long best = 0;
        for (int z = Math.max(0, zone - 1); z <= Math.min(n.zones() - 1, zone + 1); z++) {
            best = Math.max(best, brute(n, slot + 1, z, visits, p));
        }
        if (clear) {
            for (int i = 0; i < visits.length; i++) {
                Night.Job job = n.jobs().get(i);
                if (job.zone() != zone || slot < job.open() ||
                    slot >= job.close() || visits[i] == job.visits()) continue;
                visits[i]++;
                best = Math.max(best, brute(n, slot + 1, zone, visits, p));
                visits[i]--;
            }
        }
        return best;
    }

    private static void deadline() throws Exception {
        var model = new Dynamics(Night.read(Path.of("examples/deadline.txt")));
        var optimum = new Planner(model, false);
        var optimistic = new Planner(model, true);
        equal(optimum.expectedNumerator(), 6500);
        equal(optimum.applyAsInt(model.initial(true)), 0);
        equal(optimistic.applyAsInt(model.initial(true)), 1);
        equal(Replay.aggregate(model, optimistic).reward(), 5500);
        equal(Replay.run(model, optimum, "CXC", null), 10);
        equal(Replay.run(model, optimum, "CXX", null), 0);
        try {
            Replay.run(model, optimum, "XXXC", null);
            throw new AssertionError("accepted long sky trace");
        } catch (IllegalArgumentException expected) {
            // correct
        }
    }

    private static void motionAndOverflow() {
        var jobs = List.of(new Night.Job("a", 2, 1, 4, 2, 100));
        var night = new Night(4, 3, 0, 0, 10, 10, jobs);
        var model = new Dynamics(night);
        var optimum = new Planner(model, false);
        equal(optimum.applyAsInt(model.initial(false)), Dynamics.RIGHT);
        equal(Replay.run(model, optimum, "XCCC", null), 100);
        var many = new ArrayList<Night.Job>();
        for (int i = 0; i < 9; i++) many.add(new Night.Job("j" + i, 0, 0, 9, 1, 100));
        var full = new Dynamics(new Night(15, 1, 0, 10, 10, 10, many));
        equal(new Planner(full, false).expectedNumerator(), 900_000_000_000_000_000L);
        var cloudy = new Dynamics(new Night(4, 3, 0, 0, 0, 0, jobs));
        equal(new Planner(cloudy, false).expectedNumerator(), 0);
    }

    private static void oracle() {
        Random rng = new Random(65953);
        for (int trial = 0; trial < 100; trial++) {
            int slots = 1 + rng.nextInt(4);
            int zones = 1 + rng.nextInt(3);
            int count = 1 + rng.nextInt(3);
            var jobs = new ArrayList<Night.Job>();
            for (int j = 0; j < count; j++) {
                int open = rng.nextInt(slots);
                int close = open + 1 + rng.nextInt(slots - open);
                jobs.add(new Night.Job("j" + j, rng.nextInt(zones), open, close,
                                     1 + rng.nextInt(3), 1 + rng.nextInt(20)));
            }
            var n = new Night(slots, zones, rng.nextInt(zones), rng.nextInt(11),
                              rng.nextInt(11), rng.nextInt(11), jobs);
            var model = new Dynamics(n);
            var planner = new Planner(model, false);
            long expected = brute(n, 0, n.start(), new int[count], n.pStart());
            equal(planner.expectedNumerator(), expected);
            var replay = Replay.aggregate(model, planner);
            equal(replay.reward(), expected);
            equal(replay.probability(), Planner.scale(slots));
        }
    }

    public static void main(String[] args) throws Exception {
        deadline();
        motionAndOverflow();
        oracle();
        System.out.println("PASS: deadline trade-off, cloud-time motion, numeric limits and 100 tree-oracle cases");
    }
}
