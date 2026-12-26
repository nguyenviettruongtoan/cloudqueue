# Finite-horizon policy

At the beginning of slot `t`, the planner has seen weather `w_t`. A state contains `t`, the current zone, weather, and per-target completed exposure counts. Legal actions occupy one whole slot. Exposure requires a clear slot, matching zone, a half-open visibility window, and an unfinished target. Slewing changes the zone by one and is allowed even under cloud. Waiting is always possible. There is no benefit for an unfinished target. Reward is paid on the action that completes it, so previous rewards are irrelevant to future choices.

Let V(t, s) be expected future reward conditional on the revealed state. For each immediately feasible action, add its completion reward to the probability-weighted mean of the clear and cloudy successor values. Both successor states use the position and exposure counts *after the same action*. Choose the maximum of those action values. The last slot has no future term. Since the next observation is unknown when the action is taken, averaging future branches inside the action evaluation enforces nonanticipativity. Conditioning on the current weather suffices under the specified Markov chain. Inducting backwards over slots proves optimality for the model.

The cache stores `10^(H-t-1) V_t(s)` as a long. Transition chances are integer tenths, making the scaled recurrence an exact integer sum and comparisons exact. The initial mixture is scaled by `10^H`. Nine targets at 100 points each and 15 slots bound all numerators by `900 × 10^15 < 2^63`. A mixed-radix index encodes progress, with radix `d_j+1` for a target requiring `d_j` exposures. Ties use the fixed enumeration order (exposures in input order, move left, move right, wait).

The state count is at most two weather conditions × H slots × Z zones × the product of the job radices. Each cached state checks all targets and at most two weather branches per action. Replay enumerates up to 2^H weather histories, weights each by its Markov path probability and gives the selector only the current state. All reported policies follow the same model for execution. Replayed reward agrees exactly with the Bellman value for the optimal policy, and a separate test oracle enumerates small policy trees using unencoded visit arrays and terminal rewards.

## Comparisons

- **Clear-future** uses the same dynamic program and observes the current sky, then optimistically assumes every remaining slot will be clear. It replans at every real slot.
- **Dispatch** chooses the target with the highest ratio of priority to optimistic remaining slots (including travel, waiting for the window and remaining exposures), then moves or observes toward it. When now cloudy, it can move immediately and the earliest exposure is the next slot.
- **IID 50%** uses the full dynamic program after replacing both transition probabilities with 0.5. Its policy agrees with the exact solver on the independent 50% control. Comparison with persistent 50% isolates weather persistence under equal marginals.

All four optimize or rank actions using information available at decision time. The primary comparison is expected completion reward. Probability of zero reward and expected abandoned exposures describe other behavior under each policy, which need not be optimized by the same actions.
