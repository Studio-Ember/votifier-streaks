package com.uberswe.votifier;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class VoteStorage {
    private final VotifierConfig config;
    private final Map<String, List<Vote>> pendingVotes;
    private volatile Consumer<Vote> voteCallback;
    private volatile StreakStore streakStore;

    public VoteStorage(VotifierConfig config) {
        this.config = config;
        this.pendingVotes = config.getPendingVotes();
    }

    public void setVoteCallback(Consumer<Vote> callback) {
        this.voteCallback = callback;
    }

    public void setStreakStore(StreakStore store) {
        this.streakStore = store;
    }

    public synchronized void addVote(Vote vote) {
        // The streak is written first and on this thread, so it is saved even if nobody is online.
        StreakStore streaks = streakStore;
        if (streaks != null) {
            streaks.recordVote(vote.getUsername());
        }
        pendingVotes.computeIfAbsent(vote.getUsername().toLowerCase(), k -> new ArrayList<>()).add(vote);
        save();
        Consumer<Vote> cb = voteCallback;
        if (cb != null) {
            cb.accept(vote);
        }
    }

    public synchronized List<Vote> getAndRemoveVotes(String playerName) {
        List<Vote> votes = pendingVotes.remove(playerName.toLowerCase());
        if (votes != null) {
            save();
        }
        return votes != null ? votes : Collections.emptyList();
    }

    private void save() {
        try {
            config.save();
        } catch (IOException e) {
            Constants.LOG.error("Failed to save config", e);
        }
    }
}
