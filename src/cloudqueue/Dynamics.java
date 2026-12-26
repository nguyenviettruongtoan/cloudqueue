package cloudqueue;

import java.util.ArrayList;
import java.util.List;

final class Dynamics {
    static final int WAIT = -1, LEFT = -2, RIGHT = -3;
    record State(int slot, int zone, int progress, boolean clear) {}
    record Step(int zone, int progress, int reward) {
        State next(State origin, boolean clear) {
            return new State(origin.slot() + 1, zone, progress, clear);
        }
    }

    final Night night;
    private final int[] stride;
    private final int[] radix;

    Dynamics(Night night) {
        this.night = night;
        stride = new int[night.jobs().size()];
        radix = new int[stride.length];
        int nextStride = 1;
        for (int j = 0; j < stride.length; j++) {
            stride[j] = nextStride;
            radix[j] = night.jobs().get(j).visits() + 1;
            nextStride *= radix[j];
        }
    }

    int visits(State state, int job) {
        return state.progress() / stride[job] % radix[job];
    }

    State initial(boolean clear) {
        return new State(0, night.start(), 0, clear);
    }

    List<Integer> actions(State state) {
        var actions = new ArrayList<Integer>(stride.length + 3);
        if (state.clear()) {
            for (int j = 0; j < stride.length; j++) {
                Night.Job job = night.jobs().get(j);
                if (state.zone() == job.zone() && state.slot() >= job.open() &&
                    state.slot() < job.close() && visits(state, j) < job.visits()) {
                    actions.add(j);
                }
            }
        }
        if (state.zone() > 0) actions.add(LEFT);
        if (state.zone() + 1 < night.zones()) actions.add(RIGHT);
        actions.add(WAIT);
        return actions;
    }

    Step apply(State state, int action) {
        return switch (action) {
            case WAIT -> new Step(state.zone(), state.progress(), 0);
            case LEFT -> new Step(state.zone() - 1, state.progress(), 0);
            case RIGHT -> new Step(state.zone() + 1, state.progress(), 0);
            default -> {
                Night.Job job = night.jobs().get(action);
                int reward = visits(state, action) + 1 == job.visits() ? job.priority() : 0;
                yield new Step(state.zone(), state.progress() + stride[action], reward);
            }
        };
    }

    String name(int action) {
        return switch (action) {
            case WAIT -> "wait";
            case LEFT -> "slew left";
            case RIGHT -> "slew right";
            default -> "expose " + night.jobs().get(action).id();
        };
    }
}
