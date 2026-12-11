package com.uberswe.votifier;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * The two command categories run for every vote.
 * <ul>
 *   <li>{@code instant}: runs the moment the vote arrives, whether the player is online or not.</li>
 *   <li>{@code when_player_online}: waits until the player is online (runs at once if they already are).</li>
 * </ul>
 */
public class VoteCommands {
    private List<String> instant = new ArrayList<>();
    @SerializedName("when_player_online")
    private List<String> whenPlayerOnline = new ArrayList<>(List.of("say {player} voted on createmodservers.com!"));

    public List<String> getInstant() {
        return instant == null ? new ArrayList<>() : instant;
    }

    public List<String> getWhenPlayerOnline() {
        return whenPlayerOnline == null ? new ArrayList<>() : whenPlayerOnline;
    }

    void setWhenPlayerOnline(List<String> commands) {
        this.whenPlayerOnline = new ArrayList<>(commands);
    }
}
