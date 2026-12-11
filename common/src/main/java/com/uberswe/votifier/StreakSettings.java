package com.uberswe.votifier;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** The {@code streak} section of config.json. */
public class StreakSettings {
    private boolean enabled = true;
    /** Zone that decides where one voting day ends and the next begins. */
    private String timezone = "Europe/Berlin";
    /** Tell players about their streak in chat when they vote or join. */
    private boolean notify = true;
    private RewardDef daily = new RewardDef("Daily reward", "minecraft:bread", 0, 0,
            List.of("give {player} minecraft:bread 8"));
    private List<RewardDef> special = new ArrayList<>(List.of(
            new RewardDef("Streak bonus", "minecraft:diamond", 0, 5,
                    List.of("give {player} minecraft:diamond 3"))));

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isNotify() {
        return notify;
    }

    public RewardDef getDaily() {
        return daily == null ? new RewardDef() : daily;
    }

    public List<RewardDef> getSpecial() {
        return special == null ? new ArrayList<>() : special;
    }

    public ZoneId zone() {
        try {
            return ZoneId.of(timezone);
        } catch (DateTimeException | NullPointerException e) {
            return ZoneId.systemDefault();
        }
    }

    public LocalDate today() {
        return LocalDate.now(zone());
    }

    /** All rewards earned by reaching the given streak day: the daily one first, then matching specials. */
    public List<RewardDef> rewardsForDay(int day) {
        List<RewardDef> result = new ArrayList<>();
        result.add(getDaily());
        for (RewardDef r : getSpecial()) {
            if (r.matches(day)) {
                result.add(r);
            }
        }
        return result;
    }

    /** The reward whose icon represents the day in the menu: the last matching special, else the daily one. */
    public RewardDef headlineForDay(int day) {
        List<RewardDef> all = rewardsForDay(day);
        return all.get(all.size() - 1);
    }

    public boolean hasSpecial(int day) {
        return rewardsForDay(day).size() > 1;
    }
}
