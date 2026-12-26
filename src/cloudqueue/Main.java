package cloudqueue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

public final class Main {
    record Method(String name, ToIntFunction<Dynamics.State> policy) {}

    static List<Method> methods(Dynamics model, Planner optimum) {
        Night n = model.night;
        var independent = new Night(n.slots(), n.zones(), n.start(), 5, 5, 5, n.jobs());
        return List.of(new Method("weather-aware", optimum),
                       new Method("clear-future", new Planner(model, true)),
                       new Method("dispatch", new Dispatch(model)),
                       new Method("iid-50", new Planner(new Dynamics(independent), false)));
    }

    static void analyze(Night night, String sky) {
        var model = new Dynamics(night);
        var optimum = new Planner(model, false);
        long result = optimum.expectedNumerator();
        long scale = Planner.scale(night.slots());
        System.out.printf(Locale.ROOT, "%nCLOUDQUEUE   %d slots / %d targets / %d zones%n",
                          night.slots(), night.jobs().size(), night.zones());
        System.out.println("Expected completion rewards across all weather histories");
        System.out.println();
        System.out.printf("%-16s %13s %13s %16s%n", "Policy", "Reward", "P(no reward)", "Partial visits");
        for (Method method : methods(model, optimum)) {
            Replay.Totals totals = Replay.aggregate(model, method.policy());
            if (totals.probability() != scale ||
                (method.policy() == optimum && totals.reward() != result)) {
                throw new IllegalStateException("replay and Bellman expectation disagree");
            }
            System.out.printf(Locale.ROOT, "%-16s %13.3f %12.1f%% %16.3f%n",
                              method.name(), (double) totals.reward() / scale,
                              100.0 * totals.zero() / scale, (double) totals.unfinished() / scale);
        }
        System.out.printf("%nOptimal expectation: %d / %d  (%d policy states)%n",
                          result, scale, optimum.states());
        if (sky != null) {
            System.out.printf("%nWEATHER-AWARE REPLAY   %s%n%n", sky);
            System.out.printf("%4s  %-5s  %4s  %-32s  %6s%n", "Slot", "Sky", "Zone", "Action", "Reward");
            int reward = Replay.run(model, optimum, sky, (state, action, step) ->
                System.out.printf("%4d  %-5s  %4d  %-32s  %6d%n",
                                  state.slot(), state.clear() ? "clear" : "cloud",
                                  state.zone(), model.name(action), step.reward()));
            System.out.printf("%nTrace reward: %d%n", reward);
        }
    }

    public static void main(String[] args) {
        if (args.length != 1 && args.length != 2) {
            System.err.println("Usage: java -cp build cloudqueue.Main NIGHT.txt [WEATHER]");
            System.exit(2);
        }
        try {
            Night night = Night.read(Path.of(args[0]));
            String sky = args.length == 2 ? args[1] : null;
            if (sky != null && (sky.length() != night.slots() || !sky.matches("[CX]+"))) {
                throw new IllegalArgumentException("weather trace needs one C or X per slot");
            }
            analyze(night, sky);
        } catch (IOException | IllegalArgumentException error) {
            System.err.println("cloudqueue: " + error.getMessage());
            System.exit(2);
        }
    }
}
