package com.uberswe.votifier;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Server-side chest menu showing the vote streak. It is a vanilla 9x6 chest to the client,
 * so players need no mod. Every click is cancelled; only the claim and page buttons act.
 */
public class StreakMenu extends ChestMenu {
    private static final int ROWS = 6;
    private static final int DAY_START = 9;
    private static final int DAYS_PER_PAGE = 27;
    private static final int SLOT_INFO = 4;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_CLAIM = 49;
    private static final int SLOT_NEXT = 53;

    private final StreakStore store;
    private final VotifierConfig config;
    private final ServerPlayer owner;
    private final Container container;
    private final Votifier mod;
    private int page;

    private StreakMenu(int id, Inventory inv, SimpleContainer container, ServerPlayer owner,
                       StreakStore store, VotifierConfig config, Votifier mod) {
        super(MenuType.GENERIC_9x6, id, inv, container, ROWS);
        this.container = container;
        this.owner = owner;
        this.store = store;
        this.config = config;
        this.mod = mod;
        LocalDate today = config.getStreak().today();
        int streak = store.get(owner.getGameProfile().getName()).effective(today);
        this.page = Math.max(0, (Math.max(streak, 1) - 1) / DAYS_PER_PAGE);
        refresh();
    }

    public static void open(ServerPlayer player, StreakStore store, VotifierConfig config, Votifier mod) {
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new StreakMenu(id, inv, new SimpleContainer(ROWS * 9), player, store, config, mod),
                Component.literal("Vote Streak")));
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (clickType == ClickType.PICKUP && slotId >= 0 && slotId < ROWS * 9) {
            if (slotId == SLOT_CLAIM) {
                mod.claimRewards(owner);
                refresh();
            } else if (slotId == SLOT_PREV && page > 0) {
                page--;
                refresh();
            } else if (slotId == SLOT_NEXT) {
                page++;
                refresh();
            }
        }
        // Nothing may be moved: put everything back the way the server sees it.
        sendAllDataToRemote();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    private void refresh() {
        StreakSettings settings = config.getStreak();
        LocalDate today = settings.today();
        PlayerStreak state = store.get(owner.getGameProfile().getName());
        int streak = state.effective(today);
        List<Integer> unclaimed = state.getUnclaimed();

        for (int i = 0; i < ROWS * 9; i++) {
            container.setItem(i, named(Items.BLACK_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY));
        }

        // Info
        ItemStack info = new ItemStack(Items.NETHER_STAR);
        info.set(DataComponents.CUSTOM_NAME, text("Vote streak: " + streak + (streak == 1 ? " day" : " days"), ChatFormatting.GOLD));
        List<Component> infoLore = new ArrayList<>();
        infoLore.add(text("Best streak: " + state.getBest(), ChatFormatting.YELLOW));
        infoLore.add(text("Total votes: " + state.getTotalVotes(), ChatFormatting.YELLOW));
        infoLore.add(text("", ChatFormatting.GRAY));
        if (state.votedToday(today)) {
            infoLore.add(text("You voted today. Come back tomorrow!", ChatFormatting.GREEN));
        } else if (streak > 0) {
            infoLore.add(text("Vote today to keep your streak!", ChatFormatting.RED));
        } else {
            infoLore.add(text("Vote to start a streak.", ChatFormatting.GRAY));
        }
        info.set(DataComponents.LORE, new ItemLore(infoLore));
        container.setItem(SLOT_INFO, info);

        // Day grid
        int first = page * DAYS_PER_PAGE + 1;
        for (int i = 0; i < DAYS_PER_PAGE; i++) {
            int day = first + i;
            container.setItem(DAY_START + i, dayItem(settings, day, streak, unclaimed));
        }

        // Controls
        if (page > 0) {
            container.setItem(SLOT_PREV, named(Items.ARROW, "Previous days", ChatFormatting.AQUA));
        }
        container.setItem(SLOT_NEXT, named(Items.ARROW, "Next days", ChatFormatting.AQUA));

        ItemStack claim;
        if (unclaimed.isEmpty()) {
            claim = named(Items.BARRIER, "Nothing to claim", ChatFormatting.RED);
        } else {
            claim = named(Items.CHEST, "Claim " + unclaimed.size() + (unclaimed.size() == 1 ? " reward" : " rewards"), ChatFormatting.GREEN);
            claim.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            claim.set(DataComponents.LORE, new ItemLore(List.of(text("Click to claim everything you earned.", ChatFormatting.GRAY))));
        }
        container.setItem(SLOT_CLAIM, claim);
        broadcastChanges();
    }

    private ItemStack dayItem(StreakSettings settings, int day, int streak, List<Integer> unclaimed) {
        RewardDef headline = settings.headlineForDay(day);
        boolean special = settings.hasSpecial(day);
        boolean ready = unclaimed.contains(day);
        boolean reached = day <= streak;
        boolean next = day == streak + 1;

        ItemStack stack;
        List<Component> lore = new ArrayList<>();
        if (reached && !ready) {
            stack = new ItemStack(Items.LIME_STAINED_GLASS_PANE);
            stack.set(DataComponents.CUSTOM_NAME, text("Day " + day + " - claimed", ChatFormatting.GREEN));
        } else {
            stack = new ItemStack(iconOf(headline.getIcon(), special ? Items.ENDER_CHEST : Items.PAPER));
            ChatFormatting colour = ready ? ChatFormatting.GREEN : (special ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY);
            stack.set(DataComponents.CUSTOM_NAME, text("Day " + day + " - " + headline.getName(), colour));
            if (ready) {
                stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                lore.add(text("Ready! Use the chest below to claim.", ChatFormatting.GREEN));
            } else if (next) {
                lore.add(text("Next: vote to unlock this day.", ChatFormatting.YELLOW));
            } else {
                lore.add(text("Locked. Keep your streak going.", ChatFormatting.DARK_GRAY));
            }
            if (special) {
                lore.add(text("Special reward day!", ChatFormatting.LIGHT_PURPLE));
            }
        }
        stack.setCount(Math.max(1, Math.min(64, day)));
        if (!lore.isEmpty()) {
            stack.set(DataComponents.LORE, new ItemLore(lore));
        }
        return stack;
    }

    private static net.minecraft.world.item.Item iconOf(String id, net.minecraft.world.item.Item fallback) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) {
            return fallback;
        }
        Optional<net.minecraft.world.item.Item> item = BuiltInRegistries.ITEM.getOptional(rl);
        return item.orElse(fallback);
    }

    private static ItemStack named(net.minecraft.world.item.Item item, String name, ChatFormatting colour) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, text(name, colour));
        return stack;
    }

    private static Component text(String s, ChatFormatting colour) {
        return Component.literal(s).withStyle(style -> style.withItalic(false).withColor(colour));
    }
}
