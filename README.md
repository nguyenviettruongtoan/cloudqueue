# CloudQueue

**An exact reference scheduler for one cloudy observing night.** Choose which targets to expose, when to slew and when to wait. Each target pays its priority only after all of its visits finish. Weather is revealed one slot at a time, so the scheduler must decide before it knows how the rest of the night will turn out.

![Actual terminal run comparing four policies and replaying one night](docs/terminal.png)

## Run

Requires a JDK 17 or newer. The planner, trace replay and tests use the Java standard library.

```sh
mkdir -p build
javac -Xlint:all -Werror -d build src/cloudqueue/*.java tests/Verify.java study/Benchmark.java
java -cp build cloudqueue.Verify
java -cp build cloudqueue.Main examples/twilight.txt CXCCXXCCXC
java -cp build cloudqueue.Main examples/deadline.txt CXC
```

The optional trace contains one `C` for clear or `X` for cloud per slot. CloudQueue first evaluates all policies across every weather history, then prints the optimized policy's actions on the supplied trace. For example, with `twilight.txt`:

```text
Policy                  Reward  P(no reward)   Partial visits
weather-aware           40.992         12.8%            0.159
clear-future            38.690         11.6%            0.269
dispatch                40.677         12.2%            0.132
iid-50                  40.711         12.2%            0.160
```

The fields are expected completed priority, probability that no target completes, and expected exposures spent on targets left incomplete at the end. Trace reward can differ from expected reward. Both example input files are synthetic.

### Input

```text
# slots zones start-zone initial-clear clear-after-clear clear-after-cloud
3 1 0 10 5 3
# target zone open close visits priority
deep 0 0 3 2 10
flash 0 0 1 1 3
```

Header probabilities are in integer tenths. Slots and zones are zero-indexed. Windows include the open slot and exclude the close slot. Blank lines and comments starting with `#` are accepted. Limits are 1–15 slots, 1–5 zones, 1–9 targets, 1–3 visits and 1–100 priority per target. IDs must be unique and use up to 24 letters, digits, underscores or hyphens. Moves, waits and exposures each occupy one slot. A move shifts one zone and can occur under cloud.

## Architecture

```text
Night input ──► validated job windows + Markov transitions
                             │
                      feasible actions
                      ↙                ↘
       exact Bellman policy        control policies
                      ↘                ↙
                 exhaustive weather replay ──► reward and risk metrics
                             └────────────────► chosen trace timeline
```

[Model, proof and complexity](docs/model.md) explains the mixed-radix progress state, scaled integer recurrence and exhaustive replay. The verifier uses an independent terminal-reward tree oracle on 100 generated small instances and exercises the integer bound, unfinished exposures and moving under cloud.

## Reproduce the study

```sh
java -Xmx256m -cp build cloudqueue.Benchmark development > build/development.csv
java -Xmx256m -cp build cloudqueue.Benchmark > study/results.csv
java -Xmx256m -cp build cloudqueue.Benchmark timing > study/timing.csv
python3 -m venv .venv
.venv/bin/python -m pip install python-docx==1.1.2
.venv/bin/python study/report.py
```

The 192 reporting cases use 24 unseen seeds for each combination of two queue types and four weather profiles. The same job sets recur across weather profiles. The exact policy's expected reward matched the replay calculation in every case. For persistent weather with a marginal 50% probability of clear slots, comparing with independent 50% planning isolates the effect of modelling persistence:

| Queue | Weather-aware | Independent 50% | Gain | No completed target, aware vs. independent |
|---|---:|---:|---:|---:|
| Clustered | 45.35 | 44.49 | +0.86 | 14.52% vs. 14.02% |
| Distributed | 35.25 | 34.62 | +0.62 | 18.32% vs. 17.94% |

The weather-aware policy tied exact clear-future replanning on the always-clear controls. It optimized expected reward, and dispatch left fewer partial exposures on average in both persistent queue types. Refer to the [case-level exact totals](study/results.csv), [timings](study/timing.csv), [Word report](docs/study.docx) and [selection record](docs/selection.md).

## Related work and scope

- [PULSAR](https://github.com/justinpayan/PULSAR) schedules dynamic observations at a much larger operational scale. CloudQueue provides a tractable one-night oracle with exact comparisons across all weather paths.
- [AstroQ](https://github.com/jluby127/AstroQ) represents cadence and visibility across many nights. CloudQueue models completion rewards in a single night with state-dependent weather.
- [Robust star-observation scheduling](https://arxiv.org/abs/2606.13058) optimizes regret against an uncertain number of clear nights. CloudQueue's uncertainty arrives one slot at a time and the policy adapts.
- [Just-In-Case telescope scheduling](https://hdl.handle.net/2060/19950017322) introduced contingent responses to predicted failures. CloudQueue enumerates the exact finite-horizon policy for a specific weather and action model.

This model uses supplied weather probabilities, coarse zone transitions and fixed windows. It omits pointing constraints, partial sky coverage, observations that span several slots, cadence limits and weather-dependent hardware restrictions. The state space grows exponentially in target count. The benchmarks evaluate the synthetic generator described in the report. The repository is MIT licensed.
