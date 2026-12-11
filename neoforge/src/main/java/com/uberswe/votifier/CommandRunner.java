package com.uberswe.votifier;

import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.regex.Pattern;

/** Runs configured commands as the server console, replacing placeholders. */
final class CommandRunner {
    // Java names are 3-16 of [A-Za-z0-9_]; Bedrock/Floodgate prefixes add '.' and similar.
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_.\\-]{1,32}");

    private CommandRunner() {
    }

    static boolean isSafeName(String name) {
        return name != null && SAFE_NAME.matcher(name).matches();
    }

    /** Must be called on the server thread. {@code extras} are alternating placeholder/value pairs, e.g. "{streak}", "3". */
    static void run(MinecraftServer server, List<String> commands, String player, String... extras) {
        if (!isSafeName(player)) {
            Constants.LOG.warn("Not running commands for suspicious player name '{}'", player);
            return;
        }
        for (String command : commands) {
            String cmd = command.replace("{player}", player);
            for (int i = 0; i + 1 < extras.length; i += 2) {
                cmd = cmd.replace(extras[i], extras[i + 1]);
            }
            if (cmd.startsWith("/")) {
                cmd = cmd.substring(1);
            }
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd);
        }
    }
}
