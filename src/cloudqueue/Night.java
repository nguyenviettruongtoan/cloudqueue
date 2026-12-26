package cloudqueue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

record Night(int slots, int zones, int start, int pStart, int pClear, int pCloud,
             List<Job> jobs) {
    record Job(String id, int zone, int open, int close, int visits, int priority) {}

    Night {
        jobs = List.copyOf(jobs);
        if (slots < 1 || slots > 15 || zones < 1 || zones > 5 ||
            start < 0 || start >= zones || jobs.isEmpty() || jobs.size() > 9) {
            throw new IllegalArgumentException("expected 1..15 slots, 1..5 zones and 1..9 jobs");
        }
        for (int p : new int[]{pStart, pClear, pCloud}) {
            if (p < 0 || p > 10) {
                throw new IllegalArgumentException("weather probabilities are integer tenths");
            }
        }
        var ids = new HashSet<String>();
        for (Job job : jobs) {
            if (!job.id().matches("[A-Za-z0-9_-]{1,24}") || !ids.add(job.id()) ||
                job.zone() < 0 || job.zone() >= zones ||
                job.open() < 0 || job.open() >= job.close() || job.close() > slots ||
                job.visits() < 1 || job.visits() > 3 ||
                job.priority() < 1 || job.priority() > 100) {
                throw new IllegalArgumentException("invalid job: " + job.id());
            }
        }
    }

    int chanceClear(boolean previousClear) {
        return previousClear ? pClear : pCloud;
    }

    static Night read(Path path) throws IOException {
        if (Files.size(path) > 4096) {
            throw new IllegalArgumentException("night file exceeds 4 KiB");
        }
        var rows = new ArrayList<String[]>();
        for (String line : Files.readAllLines(path)) {
            String clean = line.split("#", 2)[0].strip();
            if (!clean.isEmpty()) {
                String[] fields = clean.split("\\s+");
                if (fields.length != 6) {
                    throw new IllegalArgumentException("each input row must have six fields");
                }
                rows.add(fields);
            }
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("missing night header");
        }
        int[] h = java.util.Arrays.stream(rows.get(0)).mapToInt(Integer::parseInt).toArray();
        var jobs = new ArrayList<Job>();
        for (String[] r : rows.subList(1, rows.size())) {
            jobs.add(new Job(r[0], Integer.parseInt(r[1]), Integer.parseInt(r[2]),
                       Integer.parseInt(r[3]), Integer.parseInt(r[4]), Integer.parseInt(r[5])));
        }
        return new Night(h[0], h[1], h[2], h[3], h[4], h[5], jobs);
    }
}
