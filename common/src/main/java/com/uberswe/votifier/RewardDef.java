package com.uberswe.votifier;

import java.util.ArrayList;
import java.util.List;

/**
 * One reward shown in the streak menu and granted by running its commands.
 * {@code day} (exact streak day) and {@code every} (every n-th day) are only
 * used by special rewards; the daily reward ignores them.
 */
public class RewardDef {
    private String name = "Daily reward";
    private String icon = "minecraft:bread";
    private int day = 0;
    private int every = 0;
    private List<String> commands = new ArrayList<>();

    public RewardDef() {
    }

    public RewardDef(String name, String icon, int day, int every, List<String> commands) {
        this.name = name;
        this.icon = icon;
        this.day = day;
        this.every = every;
        this.commands = new ArrayList<>(commands);
    }

    public String getName() {
        return name == null ? "Reward" : name;
    }

    public String getIcon() {
        return icon == null ? "minecraft:paper" : icon;
    }

    public int getDay() {
        return day;
    }

    public int getEvery() {
        return every;
    }

    public List<String> getCommands() {
        return commands == null ? new ArrayList<>() : commands;
    }

    /** True when this special reward is due on the given streak day. */
    public boolean matches(int streakDay) {
        if (day > 0 && streakDay == day) {
            return true;
        }
        return every > 0 && streakDay % every == 0;
    }
}
