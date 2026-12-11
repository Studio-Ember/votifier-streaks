package com.uberswe.votifier;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Persistent streak state of one player (stored in streaks.json). */
public class PlayerStreak {
    String name;
    int current;
    int best;
    int totalVotes;
    /** ISO date (yyyy-MM-dd) of the last day that counted towards the streak. */
    String lastVoteDate;
    /** Streak days whose rewards were earned but not yet claimed. */
    List<Integer> unclaimed = new ArrayList<>();

    public String getName() {
        return name;
    }

    public int getBest() {
        return best;
    }

    public int getTotalVotes() {
        return totalVotes;
    }

    public String getLastVoteDate() {
        return lastVoteDate;
    }

    public List<Integer> getUnclaimed() {
        return unclaimed == null ? new ArrayList<>() : new ArrayList<>(unclaimed);
    }

    /** Days since the last counted vote, or -1 when the player never voted. */
    public long daysSince(LocalDate today) {
        if (lastVoteDate == null) {
            return -1;
        }
        return ChronoUnit.DAYS.between(LocalDate.parse(lastVoteDate), today);
    }

    /** The streak as it stands today: 0 once a whole day was skipped. */
    public int effective(LocalDate today) {
        if (lastVoteDate == null) {
            return 0;
        }
        return daysSince(today) > 1 ? 0 : current;
    }

    public boolean votedToday(LocalDate today) {
        return lastVoteDate != null && daysSince(today) <= 0;
    }

    PlayerStreak copy() {
        PlayerStreak c = new PlayerStreak();
        c.name = name;
        c.current = current;
        c.best = best;
        c.totalVotes = totalVotes;
        c.lastVoteDate = lastVoteDate;
        c.unclaimed = new ArrayList<>(getUnclaimed());
        return c;
    }
}
