package com.uberswe.votifier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Local streak database (config/votifier/streaks.json). Every vote is written to disk
 * immediately, so an offline player's streak never depends on them logging in.
 * Players are keyed by lower-case username, like the pending votes.
 */
public class StreakStore {
    private static final int MAX_UNCLAIMED = 366;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class Data {
        Map<String, PlayerStreak> players = new LinkedHashMap<>();
    }

    private final Path file;
    private final Supplier<LocalDate> today;
    private Data data = new Data();

    public StreakStore(Path configDir, Supplier<LocalDate> today) throws IOException {
        this.file = configDir.resolve("streaks.json");
        this.today = today;
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                Data loaded = GSON.fromJson(reader, Data.class);
                if (loaded != null && loaded.players != null) {
                    data = loaded;
                }
            }
        }
    }

    /** Counts a vote. Returns the player's state afterwards; {@code advanced} tells whether it was the day's first vote. */
    public synchronized Result recordVote(String username) {
        PlayerStreak p = data.players.computeIfAbsent(key(username), k -> new PlayerStreak());
        p.name = username;
        p.totalVotes++;
        LocalDate now = today.get();
        long since = p.daysSince(now);
        boolean advanced = false;
        if (p.lastVoteDate == null || since > 1) {
            p.current = 1;
            advanced = true;
        } else if (since == 1) {
            p.current++;
            advanced = true;
        }
        if (advanced) {
            p.lastVoteDate = now.toString();
            p.best = Math.max(p.best, p.current);
            if (p.unclaimed == null) {
                p.unclaimed = new ArrayList<>();
            }
            if (p.unclaimed.size() < MAX_UNCLAIMED) {
                p.unclaimed.add(p.current);
            }
        }
        save();
        return new Result(p.copy(), advanced);
    }

    /** Removes and returns the streak days whose rewards the player has earned but not claimed. */
    public synchronized List<Integer> claimAll(String username) {
        PlayerStreak p = data.players.get(key(username));
        if (p == null || p.unclaimed == null || p.unclaimed.isEmpty()) {
            return List.of();
        }
        List<Integer> days = new ArrayList<>(p.unclaimed);
        p.unclaimed.clear();
        save();
        return days;
    }

    /** Gives back days that could not be granted (for example a failed claim). */
    public synchronized void restoreUnclaimed(String username, List<Integer> days) {
        PlayerStreak p = data.players.computeIfAbsent(key(username), k -> new PlayerStreak());
        p.unclaimed.addAll(0, days);
        save();
    }

    /** Snapshot of a player's state; an empty state for players who never voted. */
    public synchronized PlayerStreak get(String username) {
        PlayerStreak p = data.players.get(key(username));
        if (p == null) {
            PlayerStreak empty = new PlayerStreak();
            empty.name = username;
            return empty;
        }
        return p.copy();
    }

    /** Admin: set the streak to a number of days as of today. */
    public synchronized void set(String username, int days) {
        PlayerStreak p = data.players.computeIfAbsent(key(username), k -> new PlayerStreak());
        p.name = username;
        p.current = Math.max(0, days);
        p.best = Math.max(p.best, p.current);
        p.lastVoteDate = p.current == 0 ? null : today.get().toString();
        save();
    }

    /** Admin: delete everything stored for a player. Returns whether there was anything. */
    public synchronized boolean reset(String username) {
        boolean existed = data.players.remove(key(username)) != null;
        if (existed) {
            save();
        }
        return existed;
    }

    private static String key(String username) {
        return username.toLowerCase();
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling("streaks.json.tmp");
            try (Writer writer = Files.newBufferedWriter(tmp)) {
                GSON.toJson(data, writer);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Constants.LOG.error("Failed to save streaks", e);
        }
    }

    public record Result(PlayerStreak state, boolean advanced) {
    }
}
