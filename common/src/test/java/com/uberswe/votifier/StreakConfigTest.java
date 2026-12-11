package com.uberswe.votifier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StreakConfigTest {
    @Test
    void legacyCommandListMigratesToWhenPlayerOnline(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("config.json"),
                "{\"port\": 9000, \"token\": \"abc\", \"commands\": [\"give {player} apple\"]}");
        VotifierConfig c = VotifierConfig.load(dir);
        assertEquals(9000, c.getPort());
        assertEquals(List.of("give {player} apple"), c.getVoteCommands().getWhenPlayerOnline());
        assertTrue(c.getVoteCommands().getInstant().isEmpty());
        var root = com.google.gson.JsonParser.parseString(Files.readString(dir.resolve("config.json"))).getAsJsonObject();
        assertFalse(root.has("commands"));
        assertTrue(root.getAsJsonObject("vote_commands").has("when_player_online"));
    }

    @Test
    void defaultsAreWrittenAndReloaded(@TempDir Path dir) throws Exception {
        VotifierConfig.load(dir);
        VotifierConfig c = VotifierConfig.load(dir);
        assertTrue(c.getStreak().isEnabled());
        assertEquals(1, c.getVoteCommands().getWhenPlayerOnline().size());
    }

    @Test
    void rewardsForDayCombineDailyAndSpecial() {
        StreakSettings s = new StreakSettings();
        assertEquals(1, s.rewardsForDay(4).size());
        assertEquals(2, s.rewardsForDay(5).size());
        assertEquals(2, s.rewardsForDay(10).size());
        assertTrue(s.hasSpecial(15));
        assertFalse(s.hasSpecial(16));
        assertEquals("Streak bonus", s.headlineForDay(5).getName());
    }
}
