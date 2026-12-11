package com.uberswe.votifier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class StreakStoreTest {
    private final AtomicReference<LocalDate> day = new AtomicReference<>(LocalDate.of(2026, 12, 1));

    private StreakStore store(Path dir) throws Exception {
        return new StreakStore(dir, day::get);
    }

    @Test
    void consecutiveDaysBuildStreak(@TempDir Path dir) throws Exception {
        StreakStore s = store(dir);
        s.recordVote("Alice");
        day.set(day.get().plusDays(1));
        s.recordVote("Alice");
        day.set(day.get().plusDays(1));
        StreakStore.Result r = s.recordVote("Alice");
        assertTrue(r.advanced());
        assertEquals(3, r.state().effective(day.get()));
        assertEquals(List.of(1, 2, 3), r.state().getUnclaimed());
    }

    @Test
    void secondVoteSameDayDoesNotAdvance(@TempDir Path dir) throws Exception {
        StreakStore s = store(dir);
        s.recordVote("Alice");
        StreakStore.Result r = s.recordVote("alice");
        assertFalse(r.advanced());
        assertEquals(1, r.state().effective(day.get()));
        assertEquals(2, r.state().getTotalVotes());
        assertEquals(1, r.state().getUnclaimed().size());
    }

    @Test
    void skippedDayBreaksStreakButKeepsUnclaimed(@TempDir Path dir) throws Exception {
        StreakStore s = store(dir);
        s.recordVote("Alice");
        day.set(day.get().plusDays(1));
        s.recordVote("Alice");
        day.set(day.get().plusDays(2));
        assertEquals(0, s.get("Alice").effective(day.get()));
        StreakStore.Result r = s.recordVote("Alice");
        assertEquals(1, r.state().effective(day.get()));
        assertEquals(2, r.state().getBest());
        assertEquals(List.of(1, 2, 1), r.state().getUnclaimed());
    }

    @Test
    void streakStaysAliveUntilEndOfNextDay(@TempDir Path dir) throws Exception {
        StreakStore s = store(dir);
        s.recordVote("Alice");
        day.set(day.get().plusDays(1));
        assertEquals(1, s.get("Alice").effective(day.get()));
        assertFalse(s.get("Alice").votedToday(day.get()));
    }

    @Test
    void claimClearsAndRestoreGivesBack(@TempDir Path dir) throws Exception {
        StreakStore s = store(dir);
        s.recordVote("Alice");
        List<Integer> days = s.claimAll("Alice");
        assertEquals(List.of(1), days);
        assertTrue(s.claimAll("Alice").isEmpty());
        s.restoreUnclaimed("Alice", days);
        assertEquals(List.of(1), s.get("Alice").getUnclaimed());
    }

    @Test
    void votesAreSavedImmediately(@TempDir Path dir) throws Exception {
        store(dir).recordVote("Alice");
        assertTrue(Files.exists(dir.resolve("streaks.json")));
        assertEquals(1, store(dir).get("Alice").effective(day.get()));
    }

    @Test
    void adminSetAndReset(@TempDir Path dir) throws Exception {
        StreakStore s = store(dir);
        s.set("Bob", 7);
        assertEquals(7, s.get("Bob").effective(day.get()));
        assertTrue(s.reset("Bob"));
        assertEquals(0, s.get("Bob").effective(day.get()));
        assertFalse(s.reset("Bob"));
    }

    @Test
    void voteStorageRecordsStreakEvenWithoutCallback(@TempDir Path dir) throws Exception {
        VoteStorage storage = new VoteStorage(VotifierConfig.load(dir));
        StreakStore s = store(dir);
        storage.setStreakStore(s);
        storage.addVote(new Vote("Svc", "Alice", "127.0.0.1", "now"));
        assertEquals(1, s.get("Alice").effective(day.get()));
    }
}
