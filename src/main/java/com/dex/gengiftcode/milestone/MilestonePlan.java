package com.dex.gengiftcode.milestone;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which milestone runs (no server needed, tested): the first of the list that is not done. A milestone whose code ran
 * out of uses or expired becomes done and the next one takes its place, even when more players than its target are
 * already online (milestones never run at the same time). A milestone whose code does not exist is passed over without
 * being marked done (it runs once the code is created).
 */
public final class MilestonePlan {

    private MilestonePlan() {
    }

    /**
     * @param current    index in the list, -1 = none left
     * @param newlyDone  ids that just ended (to save as done)
     */
    public record Result(int current, List<String> newlyDone) {
    }

    public static Result plan(List<Milestone> list, Set<String> done, Predicate<Milestone> missing,
                              Predicate<Milestone> ended) {
        List<String> newly = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            Milestone m = list.get(i);
            if (done.contains(m.id())) continue;
            if (missing.test(m)) continue;
            if (ended.test(m)) {
                newly.add(m.id());
                continue;
            }
            return new Result(i, newly);
        }
        return new Result(-1, newly);
    }
}
