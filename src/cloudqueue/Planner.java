package cloudqueue;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

final class Planner implements ToIntFunction<Dynamics.State> {
    private record Decision(long numerator, int action) {}

    private final Dynamics model;
    private final boolean assumeClearFuture;
    private final Map<Dynamics.State, Decision> cache = new HashMap<>();

    Planner(Dynamics model, boolean assumeClearFuture) {
        this.model = model;
        this.assumeClearFuture = assumeClearFuture;
    }

    static long scale(int powers) {
        long result = 1;
        for (int i = 0; i < powers; i++) result *= 10;
        return result;
    }

    long expectedNumerator() {
        int p = model.night.pStart();
        return (p == 0 ? 0 : p * solve(model.initial(true)).numerator()) +
               (p == 10 ? 0 : (10 - p) * solve(model.initial(false)).numerator());
    }

    int states() {
        return cache.size();
    }

    @Override
    public int applyAsInt(Dynamics.State state) {
        return solve(state).action();
    }

    private Decision solve(Dynamics.State state) {
        Decision known = cache.get(state);
        if (known != null) return known;

        int remaining = model.night.slots() - state.slot() - 1;
        long scale = scale(remaining);
        int p = assumeClearFuture ? 10 : model.night.chanceClear(state.clear());
        long best = -1;
        int choice = Dynamics.WAIT;
        for (int action : model.actions(state)) {
            Dynamics.Step step = model.apply(state, action);
            long value = step.reward() * scale;
            if (remaining > 0) {
                if (p > 0) value += p * solve(step.next(state, true)).numerator();
                if (p < 10) value += (10 - p) * solve(step.next(state, false)).numerator();
            }
            if (value > best) {
                best = value;
                choice = action;
            }
        }
        Decision result = new Decision(best, choice);
        cache.put(state, result);
        return result;
    }
}
