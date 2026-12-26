# Selection record

Equal-weight scores from 1 to 5, assigned before implementation.

| Candidate | Distinct research question | Practical value | Difficulty | Reproducibility | Total |
|---|---:|---:|---:|---:|---:|
| One-night exact policy for correlated cloud, repositioning and completion rewards | 4 | 4 | 5 | 5 | 18 |
| Slew-aware optimal clear-night route | 1 | 4 | 4 | 4 | 13 |
| Robust semester allocation under lost nights | 1 | 5 | 5 | 3 | 14 |

[Traveling Telescope](https://iopscience.iop.org/article/10.3847/1538-3881/ad0dfb) already models and optimizes time-dependent slews on a deterministic route. [AstroQ](https://github.com/jluby127/AstroQ) already supports cadence requirements over many nights. [Scheduling of Star Observations under Uncertain Conditions](https://arxiv.org/html/2606.13058) studies min-max regret with an uncertain number of usable nights. The PULSAR [repository and implementation](https://github.com/justinpayan/PULSAR) provide dynamic lookahead and global scheduling for ALMA. [Just-In-Case scheduling](https://hdl.handle.net/2060/19950017322) proposed contingent telescope schedules decades ago.

The testable contribution is a small-instance reference planner for a narrower, intra-night model. It gives the exact nonanticipative expected completion reward under a specified two-state weather chain, with windows, accumulated exposures and moves on a discrete axis. It can price the gap between weather-aware planning and independently audited dispatch and clear-future replanning on the same histories. Its small scope permits exhaustive weather-path aggregation and integer arithmetic.

The early gate is a hand-checkable deadline case in which the exact policy makes a different first decision from clear-future replanning and earns higher expected reward. Freeze policies and use disjoint seeded case sets after the gate. Use two types of queue pressure, independent and persistent weather, and an always-clear control. Workloads are synthetic, with all seeds and assumptions specified. No weather model is fitted and no observing log is needed.
