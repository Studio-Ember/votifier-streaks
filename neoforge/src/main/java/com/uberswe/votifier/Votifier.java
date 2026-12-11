package com.uberswe.votifier;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

@Mod(Constants.MOD_ID)
public class Votifier {
    /** Config directory name; kept from the original mod so existing keys and tokens carry over. */
    private static final String CONFIG_DIR_NAME = "votifier";

    private VotifierServer votifierServer;
    private MinecraftServer mcServer;
    private StreakStore streakStore;
    private VotifierConfig config;

    public Votifier() {
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        mcServer = event.getServer();
        try {
            Path configDir = FMLPaths.CONFIGDIR.get().resolve(CONFIG_DIR_NAME);
            config = VotifierConfig.load(configDir);
            RSAKeyManager keyManager = new RSAKeyManager();
            keyManager.load(configDir);
            VoteStorage voteStorage = new VoteStorage(config);
            streakStore = new StreakStore(configDir, () -> config.getStreak().today());
            voteStorage.setStreakStore(streakStore);

            Constants.LOG.info("Votifier public key (paste this into your server list website):");
            Constants.LOG.info(keyManager.getPublicKeyBase64());
            Constants.LOG.info("Votifier v2 token: {}", config.getToken());

            votifierServer = new VotifierServer(config, keyManager, voteStorage);
            voteStorage.setVoteCallback(this::onVoteReceived);
            votifierServer.start();
        } catch (Exception e) {
            Constants.LOG.error("Failed to start Votifier", e);
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        if (votifierServer != null) {
            votifierServer.stop();
        }
        mcServer = null;
    }

    @SubscribeEvent
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (votifierServer == null) return;
        MinecraftServer server = event.getEntity().getServer();
        if (server == null || !(event.getEntity() instanceof ServerPlayer player)) return;

        String playerName = player.getGameProfile().getName();
        processWhenOnline(server, playerName);

        if (streakStore != null && config.getStreak().isEnabled() && config.getStreak().isNotify()) {
            LocalDate today = config.getStreak().today();
            PlayerStreak state = streakStore.get(playerName);
            int unclaimed = state.getUnclaimed().size();
            if (unclaimed > 0) {
                tell(player, "You have " + unclaimed + " vote streak reward(s) waiting. Use /votestreak to claim.", ChatFormatting.GREEN);
            } else if (state.effective(today) > 0 && !state.votedToday(today)) {
                tell(player, "Your " + state.effective(today) + "-day vote streak ends tonight. Vote to keep it!", ChatFormatting.YELLOW);
            }
        }
    }

    /** Called on the thread that received the vote, after the streak was saved. */
    private void onVoteReceived(Vote vote) {
        MinecraftServer server = mcServer;
        if (server == null) return;
        server.execute(() -> {
            String name = vote.getUsername();
            // Category 1: instant, whether the player is online or not.
            CommandRunner.run(server, config.getVoteCommands().getInstant(), name, streakPlaceholders(name));

            ServerPlayer player = server.getPlayerList().getPlayerByName(name);
            if (player != null) {
                processWhenOnline(server, name);
                if (config.getStreak().isEnabled() && config.getStreak().isNotify()) {
                    PlayerStreak state = streakStore.get(name);
                    tell(player, "Vote streak: day " + state.effective(config.getStreak().today())
                            + ". Use /votestreak to claim your rewards.", ChatFormatting.GOLD);
                }
            }
        });
    }

    /** Category 2: commands that wait for the player to be online. */
    private void processWhenOnline(MinecraftServer server, String playerName) {
        List<Vote> votes = votifierServer.getVoteStorage().getAndRemoveVotes(playerName);
        if (!votes.isEmpty()) {
            Constants.LOG.info("Processing {} pending vote(s) for {}", votes.size(), playerName);
            for (Vote vote : votes) {
                CommandRunner.run(server, config.getVoteCommands().getWhenPlayerOnline(), playerName,
                        streakPlaceholders(playerName));
            }
        }
    }

    private String[] streakPlaceholders(String playerName) {
        int streak = streakStore == null ? 0 : streakStore.get(playerName).effective(config.getStreak().today());
        return new String[]{"{streak}", Integer.toString(streak)};
    }

    /** Grants all earned, unclaimed streak rewards of the player. Server thread only. */
    void claimRewards(ServerPlayer player) {
        String name = player.getGameProfile().getName();
        List<Integer> days = streakStore.claimAll(name);
        if (days.isEmpty()) {
            tell(player, "You have no streak rewards to claim.", ChatFormatting.RED);
            return;
        }
        try {
            for (int day : days) {
                for (RewardDef reward : config.getStreak().rewardsForDay(day)) {
                    CommandRunner.run(mcServer, reward.getCommands(), name,
                            "{streak}", Integer.toString(day), "{day}", Integer.toString(day));
                }
            }
            tell(player, "Claimed " + days.size() + " streak reward(s)!", ChatFormatting.GREEN);
        } catch (RuntimeException e) {
            Constants.LOG.error("Reward command failed for {}", name, e);
            streakStore.restoreUnclaimed(name, days);
            tell(player, "Something went wrong claiming your rewards. Try again or ask an admin.", ChatFormatting.RED);
        }
    }

    private static void tell(ServerPlayer player, String message, ChatFormatting colour) {
        player.sendSystemMessage(Component.literal(message).withStyle(colour));
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        for (String root : new String[]{"votestreak", "streak"}) {
            LiteralArgumentBuilder<CommandSourceStack> cmd = Commands.literal(root)
                    .executes(ctx -> {
                        ServerPlayer p = requirePlayer(ctx.getSource());
                        if (p == null) return 0;
                        StreakMenu.open(p, streakStore, config, this);
                        return 1;
                    })
                    .then(Commands.literal("claim").executes(ctx -> {
                        ServerPlayer p = requirePlayer(ctx.getSource());
                        if (p == null) return 0;
                        claimRewards(p);
                        return 1;
                    }))
                    .then(Commands.literal("admin").requires(s -> s.hasPermission(2))
                            .then(Commands.literal("info")
                                    .then(Commands.argument("player", StringArgumentType.word()).executes(ctx -> {
                                        String name = StringArgumentType.getString(ctx, "player");
                                        PlayerStreak s = streakStore.get(name);
                                        LocalDate today = config.getStreak().today();
                                        ctx.getSource().sendSuccess(() -> Component.literal(name + ": streak "
                                                + s.effective(today) + " (stored " + s.getLastVoteDate() + "), best " + s.getBest()
                                                + ", votes " + s.getTotalVotes() + ", unclaimed " + s.getUnclaimed()), false);
                                        return 1;
                                    })))
                            .then(Commands.literal("set")
                                    .then(Commands.argument("player", StringArgumentType.word())
                                            .then(Commands.argument("days", IntegerArgumentType.integer(0, 3650)).executes(ctx -> {
                                                String name = StringArgumentType.getString(ctx, "player");
                                                int days = IntegerArgumentType.getInteger(ctx, "days");
                                                streakStore.set(name, days);
                                                ctx.getSource().sendSuccess(() -> Component.literal("Set streak of " + name + " to " + days), true);
                                                return 1;
                                            }))))
                            .then(Commands.literal("reset")
                                    .then(Commands.argument("player", StringArgumentType.word()).executes(ctx -> {
                                        String name = StringArgumentType.getString(ctx, "player");
                                        boolean existed = streakStore.reset(name);
                                        ctx.getSource().sendSuccess(() -> Component.literal(existed
                                                ? "Reset streak data of " + name : "No streak data for " + name), true);
                                        return 1;
                                    }))));
            d.register(cmd);
        }
    }

    private ServerPlayer requirePlayer(CommandSourceStack source) {
        if (streakStore == null || !config.getStreak().isEnabled()) {
            source.sendFailure(Component.literal("Vote streaks are disabled."));
            return null;
        }
        if (source.getEntity() instanceof ServerPlayer p) {
            return p;
        }
        source.sendFailure(Component.literal("Only players can use this command."));
        return null;
    }
}
