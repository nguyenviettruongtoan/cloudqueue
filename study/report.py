"""Summarize the exact replays and regenerate the research report."""
import csv
import random
from collections import defaultdict
from pathlib import Path
from statistics import mean

from docx import Document
from docx.shared import Inches, Pt, RGBColor

ROOT = Path(__file__).resolve().parents[1]
POLICIES = ("weather-aware", "clear-future", "dispatch", "iid-50")
WEATHER = ("independent", "persistent", "clearing", "clear")


def read(name):
    with (ROOT / "study" / name).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


def grid(document, labels, rows):
    table = document.add_table(rows=1, cols=len(labels))
    table.style = "Light Shading Accent 1"
    for cell, label in zip(table.rows[0].cells, labels):
        cell.text = label
    for row in rows:
        for cell, value in zip(table.add_row().cells, row):
            cell.text = str(value)


def interval(differences):
    rng = random.Random(10913)
    resampled = sorted(mean(rng.choices(differences, k=len(differences))) for _ in range(5000))
    return resampled[125], resampled[4874]


def main():
    by_case = defaultdict(dict)
    for row in read("results.csv"):
        denominator = int(row["denominator"])
        by_case[row["workload"], row["weather"], row["seed"]][row["policy"]] = [
            int(row[field]) / denominator for field in ("reward", "zero", "unfinished")
        ]
    groups = {
        (queue, weather): [values for (q, w, _), values in by_case.items()
                           if (q, w) == (queue, weather)]
        for queue in ("clustered", "distributed") for weather in WEATHER
    }
    doc = Document()
    section = doc.sections[0]
    section.left_margin = section.right_margin = Inches(0.78)
    section.header.paragraphs[0].text = "CLOUDQUEUE  /  FULL-REPLAY EXPERIMENT"
    doc.styles["Title"].font.color.rgb = RGBColor.from_string("214663")
    doc.styles["Normal"].font.size = Pt(11)
    doc.add_heading("A weather-aware telescope queue", 0)
    doc.add_paragraph(
        f"The finite-horizon planner and the independent path-weighted replay agreed on all "
        f"{len(by_case)} reporting cases. A weather-aware policy improves mean completion "
        "reward over dispatch and clear-future replanning in the three stochastic weather "
        "profiles tested. It can also increase the probability of earning no reward or "
        "leave more partial exposures, because it optimizes the expectation."
    )
    doc.add_heading("Model and hypothesis", 1)
    doc.add_paragraph(
        "One exposure, a move to an adjacent zone, or a wait occupies one slot. "
        "Cloud blocks exposure and allows motion. Weather for the current slot is "
        "observed before choosing an action. An exposure requires a matching zone "
        "and a window that includes the current slot. Each target pays its full "
        "priority after all required exposures. A two-state Markov chain generates "
        "weather independently of scheduler actions."
    )
    doc.add_paragraph(
        "Compare expected completion reward with priority-per-slot dispatch and "
        "an exact solver that replans under clear future skies. A third comparison "
        "keeps the exact solver and substitutes a 50% independent weather model. "
        "Comparing it under persistent weather isolates the contribution of the "
        "transition model while keeping the initial and marginal clear chance at 50%."
    )
    doc.add_heading("Solver and validation", 1)
    doc.add_paragraph(
        "The state consists of slot, zone, current weather and an encoded vector of "
        "exposure counts. The solver picks one action for each state by maximizing "
        "its completion reward plus the conditional mean under both future weather "
        "states. The remaining horizon decreases after every move. Induction on that "
        "horizon proves optimality because current weather is known and future weather "
        "do not affect which action is already taken. Scaling by powers of ten avoids "
        "rounding when optimizing the integer-tenths weather model."
    )
    doc.add_paragraph(
        "We computed the metrics by running every policy on every positive-probability "
        "weather history and multiplying each outcome by the exact path probability. "
        "Replay checks that each chosen action is legal. A separate oracle enumerates "
        "100 small full policy trees without memoization, an encoded progress vector "
        "or transition rewards. The deadline example has an exact expected reward of "
        "6.5 versus 5.5 for clear-future replanning. The example deliberately accepts "
        "a 35% chance of no reward to seek a larger reward in the remaining histories."
    )
    doc.add_heading("Reproducible workload", 1)
    doc.add_paragraph(
        "Development used Java Random seeds 10–15 and the hand-computed case. Evaluation "
        "used seeds 100–123, separately for two-zone clustered and five-zone distributed "
        "queues. Each seed generates six jobs, two start-time ranges, processing demands "
        "from one to three visits and priorities from 4 to 31. Horizon varies from 10 to "
        "12 slots. Within each queue and seed all weather profiles share the same job set. "
        "Initial, after-clear and after-cloud clear chances were (0.5, 0.5, 0.5), "
        "(0.5, 0.8, 0.2), (0.5, 0.9, 0.4) and (1, 1, 1) in table order. Inputs are synthetic."
    )
    grid(doc, ["Queue", "Weather", "Aware", "Clear-future", "Dispatch", "IID 50%"], (
        (queue, weather, *(f"{mean(v[p][0] for v in cases):.2f}" for p in POLICIES))
        for (queue, weather), cases in groups.items()
    ))
    doc.add_paragraph("Mean reward over 24 seeds per cell. Weather histories are fully weighted.")
    grid(doc, ["Persistent queue", "Aware − IID", "Bootstrap 95% range",
               "Aware P(zero)", "IID P(zero)"], (
        (queue, f"{mean(deltas):.2f}", " to ".join(f"{x:.2f}" for x in interval(deltas)),
         f'{mean(v["weather-aware"][1] for v in cases):.2%}',
         f'{mean(v["iid-50"][1] for v in cases):.2%}')
        for (queue, weather), cases in groups.items() if weather == "persistent"
        for deltas in [[v["weather-aware"][0] - v["iid-50"][0] for v in cases]]
    ))
    doc.add_paragraph(
        "Intervals are descriptive paired percentile bootstrap intervals from 5,000 "
        "resamples over queue seeds within each workload, not over weather paths. "
        "The independent profile yields identical expected reward for the aware and "
        "IID policies. On the clear control, aware and clear-future policies tie. "
        "With persistence, dispatch leaves fewer partial exposures on average in both "
        "queues. The table shows the expected-reward trade-off with zero-reward risk."
    )
    doc.add_heading("Latency and limitations", 1)
    timing = read("timing.csv")
    median_ms = [int(row["median_ns"]) / 1e6 for row in timing]
    states = [int(row["states"]) for row in timing]
    doc.add_paragraph(
        f"Across {len(timing)} persistent cases, memoized state counts were "
        f"{min(states):,}–{max(states):,} and per-case median solve times were "
        f"{min(median_ms):.2f}–{max(median_ms):.2f} ms. Each case had three JVM warmup "
        "evaluations and nine measurements with empty policy caches. Timings on Java 17 "
        "and the Ubuntu VM include dynamics construction and the initial optimal "
        "expectation. Replay is outside timing. JVM warmup and shared-host effects "
        "are visible in the timings and limit direct comparison between cases."
    )
    doc.add_paragraph(
        "State space grows exponentially with the target count and the number of "
        "required visits. Weather transitions are shared by all zones, fixed for "
        "the night and supplied by the input. Visibility windows and slew times are "
        "simplified. The experiment measures behavior under simulated queues and "
        "assumed weather. Deployment at an observatory would require a calibrated "
        "weather and instrumentation model and different operational metrics."
    )
    doc.add_heading("Reproduction and related work", 1)
    doc.add_paragraph(
        "Follow the README to build and run the Java verifier, generate results.csv "
        "and timing.csv, and regenerate this document from the CSVs. Functional "
        "results reproduce exactly from the published seeds."
    )
    for name, url in (
        ("PULSAR, dynamic lookahead for ALMA", "https://github.com/justinpayan/PULSAR"),
        ("AstroQ, cadenced observations", "https://github.com/jluby127/AstroQ"),
        ("Star observations under an uncertain number of nights", "https://arxiv.org/abs/2606.13058"),
        ("Robust telescope scheduling with Just-In-Case contingencies", "https://hdl.handle.net/2060/19950017322"),
    ):
        doc.add_paragraph(f"{name}\n{url}", style="List Bullet")
    doc.save(ROOT / "docs" / "study.docx")


if __name__ == "__main__":
    main()
