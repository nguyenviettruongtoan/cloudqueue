package cloudqueue;

import java.util.function.ToIntFunction;

final class Replay {
    record Totals(long probability, long reward, long zero, long unfinished) {}

    interface Visitor {
        void tick(Dynamics.State state, int action, Dynamics.Step result);
    }

    static int run(Dynamics model, ToIntFunction<Dynamics.State> policy,
                   String sky, Visitor visitor) {
        if (sky.length() != model.night.slots() || !sky.matches("[CX]+")) {
            throw new IllegalArgumentException("weather trace needs one C or X per slot");
        }
        Dynamics.State state = model.initial(sky.charAt(0) == 'C');
        int reward = 0;
        for (int t = 0; t < sky.length(); t++) {
            int action = policy.applyAsInt(state);
            if (!model.actions(state).contains(action)) {
                throw new IllegalStateException("policy chose an infeasible action at slot " + t);
            }
            Dynamics.Step step = model.apply(state, action);
            if (visitor != null) visitor.tick(state, action, step);
            reward += step.reward();
            state = step.next(state, t + 1 < sky.length() && sky.charAt(t + 1) == 'C');
        }
        return reward;
    }

    /** Enumerates complete weather histories independently of the Bellman recurrence. */
    static Totals aggregate(Dynamics model, ToIntFunction<Dynamics.State> policy) {
        long probability = 0, reward = 0, zero = 0, unfinished = 0;
        Night night = model.night;
        char[] sky = new char[night.slots()];
        for (int mask = 0; mask < 1 << sky.length; mask++) {
            long mass = 1;
            int p = night.pStart();
            for (int t = 0; t < sky.length; t++) {
                boolean clear = (mask & (1 << t)) != 0;
                sky[t] = clear ? 'C' : 'X';
                mass *= clear ? p : 10 - p;
                p = night.chanceClear(clear);
            }
            if (mass == 0) continue;
            int[] exposures = {0};
            int earned = run(model, policy, new String(sky), (state, action, step) -> {
                if (action >= 0) {
                    exposures[0]++;
                    if (step.reward() > 0) exposures[0] -= night.jobs().get(action).visits();
                }
            });
            probability += mass;
            reward += mass * earned;
            if (earned == 0) zero += mass;
            unfinished += mass * exposures[0];
        }
        return new Totals(probability, reward, zero, unfinished);
    }
}
