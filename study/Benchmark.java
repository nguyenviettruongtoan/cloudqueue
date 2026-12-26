package cloudqueue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;

public final class Benchmark {
    private record Profile(String name, int initialClear, int afterClear, int afterCloud) {}

    private static final Profile[] WEATHER = {
        new Profile("independent", 5, 5, 5),
        new Profile("persistent", 5, 8, 2),
        new Profile("clearing", 5, 9, 4),
        new Profile("clear", 10, 10, 10)
    };

    private static Night make(String workload, int seed, Profile profile) {
        var rng = new Random(seed);
        var jobs = new ArrayList<Night.Job>();
        boolean clustered = workload.equals("clustered");
        int slots = 10 + rng.nextInt(3);
        int zones = clustered ? 2 : 5;
        for (int j = 0; j < 6; j++) {
            int open = j < 3 ? rng.nextInt(3) : 2 + rng.nextInt(5);
            int visits = 1 + rng.nextInt(3);
            int close = Math.min(slots, open + visits + 1 + rng.nextInt(5));
            jobs.add(new Night.Job("j" + j, rng.nextInt(zones), open, close,
                                   visits, 4 + rng.nextInt(28)));
        }
        return new Night(slots, zones, 0, profile.initialClear(), profile.afterClear(),
                         profile.afterCloud(), jobs);
    }

    private static void row(String workload, int seed, Profile profile) {
        Night n = make(workload, seed, profile);
        var model = new Dynamics(n);
        var optimum = new Planner(model, false);
        long expected = optimum.expectedNumerator();
        for (Main.Method m : Main.methods(model, optimum)) {
            Replay.Totals results = Replay.aggregate(model, m.policy());
            if (results.probability() != Planner.scale(n.slots()) ||
                results.reward() > expected ||
                (m.policy() == optimum && results.reward() != expected)) {
                throw new AssertionError("inconsistent finite-horizon optimum");
            }
            System.out.printf("%s,%d,%s,%d,%s,%d,%d,%d,%d%n",
                workload, seed, profile.name(), n.slots(), m.name(), results.probability(),
                results.reward(), results.zero(), results.unfinished());
        }
    }

    private static void time() {
        System.out.println("workload,seed,weather,slots,states,min_ns,median_ns,max_ns");
        for (String workload : new String[]{"clustered", "distributed"}) {
            for (int seed = 100; seed < 106; seed++) {
                Night n = make(workload, seed, WEATHER[1]);
                var durations = new long[9];
                int states = 0;
                for (int iteration = -3; iteration < durations.length; iteration++) {
                    long start = System.nanoTime();
                    var planner = new Planner(new Dynamics(n), false);
                    planner.expectedNumerator();
                    long elapsed = System.nanoTime() - start;
                    states = planner.states();
                    if (iteration >= 0) durations[iteration] = elapsed;
                }
                Arrays.sort(durations);
                System.out.printf("%s,%d,persistent,%d,%d,%d,%d,%d%n", workload, seed,
                                  n.slots(), states, durations[0], durations[4], durations[8]);
            }
        }
    }

    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("timing")) {
            time();
            return;
        }
        if (args.length > 1 || (args.length == 1 && !args[0].equals("development"))) {
            throw new IllegalArgumentException("expected development, timing or no argument");
        }
        int start = args.length == 1 ? 10 : 100;
        int count = args.length == 1 ? 6 : 24;
        System.out.println("workload,seed,weather,slots,policy,denominator,reward,zero,unfinished");
        for (String workload : new String[]{"clustered", "distributed"}) {
            for (int seed = start; seed < start + count; seed++) {
                for (Profile profile : WEATHER) row(workload, seed, profile);
            }
        }
    }
}
