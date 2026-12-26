package cloudqueue;

import java.util.function.ToIntFunction;

/** One-job dispatch by priority per optimistic remaining slot, ties by input order. */
final class Dispatch implements ToIntFunction<Dynamics.State> {
    private final Dynamics model;

    Dispatch(Dynamics model) {
        this.model = model;
    }

    @Override
    public int applyAsInt(Dynamics.State state) {
        int action = Dynamics.WAIT;
        int bestGain = 0;
        int bestTime = 1;
        for (int j = 0; j < model.night.jobs().size(); j++) {
            Night.Job job = model.night.jobs().get(j);
            int visits = job.visits() - model.visits(state, j);
            int travel = Math.abs(state.zone() - job.zone());
            int arrival = Math.max(job.open(), state.slot() + travel);
            if (!state.clear()) arrival = Math.max(arrival, state.slot() + 1);
            int finish = arrival + visits;
            if (visits == 0 || finish > job.close()) continue;
            int time = finish - state.slot();
            if (job.priority() * bestTime <= bestGain * time) continue;
            bestTime = time;
            bestGain = job.priority();
            if (travel > 0) {
                action = state.zone() < job.zone() ? Dynamics.RIGHT : Dynamics.LEFT;
            } else {
                action = arrival == state.slot() ? j : Dynamics.WAIT;
            }
        }
        return action;
    }
}
