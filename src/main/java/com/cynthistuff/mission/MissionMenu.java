package com.cynthistuff.mission;

import com.cynthistuff.CynthiStuff;
import com.cynthistuff.data.PlayerData;
import com.cynthistuff.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Menu tipo cofre: diarias arriba, generales abajo con paginas. */
public final class MissionMenu implements Listener {

    private static final int SIZE = 54;
    private static final int[] DAILY_SLOTS = {11, 13, 15};
    private static final int GENERAL_START = 27;
    private static final int PER_PAGE = 18;
    private static final int PREVIOUS = 45;
    private static final int INFO = 49;
    private static final int NEXT = 53;

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;
        private int page;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final CynthiStuff plugin;
    private final MissionRegistry registry;
    private final MissionService missions;

    public MissionMenu(CynthiStuff plugin, MissionRegistry registry, MissionService missions) {
        this.plugin = plugin;
        this.registry = registry;
        this.missions = missions;
    }

    public void open(Player player, int page) {
        Holder holder = new Holder();
        holder.inventory = plugin.getServer().createInventory(holder, SIZE, Messages.color("&5Misiones"));
        holder.page = page;
        render(player, holder);
        player.openInventory(holder.inventory);
    }

    private void render(Player player, Holder holder) {
        Inventory inventory = holder.inventory;
        inventory.clear();
        PlayerData data = missions.data(player);

        inventory.setItem(4, button(Material.CLOCK, "&bMisiones diarias",
                "&7Cambian en &f" + time(missions.millisLeft())));
        List<Mission> daily = missions.activeDaily();
        for (int i = 0; i < daily.size() && i < DAILY_SLOTS.length; i++) {
            inventory.setItem(DAILY_SLOTS[i], icon(daily.get(i), data));
        }

        inventory.setItem(22, button(Material.BOOK, "&dMisiones generales", "&7Siempre disponibles"));
        List<Mission> general = new ArrayList<>(registry.general().values());
        int pages = Math.max(1, (general.size() + PER_PAGE - 1) / PER_PAGE);
        holder.page = Math.max(0, Math.min(holder.page, pages - 1));
        for (int i = 0; i < PER_PAGE; i++) {
            int index = holder.page * PER_PAGE + i;
            if (index < general.size()) {
                inventory.setItem(GENERAL_START + i, icon(general.get(index), data));
            }
        }

        if (holder.page > 0) {
            inventory.setItem(PREVIOUS, button(Material.ARROW, "&ePágina anterior"));
        }
        if (holder.page < pages - 1) {
            inventory.setItem(NEXT, button(Material.ARROW, "&ePágina siguiente"));
        }
        int needed = plugin.getConfig().getInt("misiones.premio-especial.misiones-necesarias", 100);
        inventory.setItem(INFO, button(Material.ENCHANTED_BOOK, "&bPremio especial",
                "&7Diarias completadas: &f" + data.dailyCompleted() + "&7/&f" + needed,
                data.specialRewardGiven() ? "&a¡Ya lo has recibido!" : "&7Libro de Protección especial para yunque",
                "&8Página " + (holder.page + 1) + "/" + pages));
    }

    private ItemStack icon(Mission mission, PlayerData data) {
        PlayerData.Progress progress = data.progress(mission.daily(), mission.id());
        List<String> lore = new ArrayList<>();
        lore.add("&7Dificultad: " + mission.difficulty().label());
        lore.add("&7Objetivo: &f" + mission.type().label() + " x" + mission.amount());
        if (!mission.targets().isEmpty()) {
            List<String> targets = mission.targets().stream().sorted().map(MissionMenu::pretty).toList();
            for (int i = 0; i < targets.size(); i += 3) {
                lore.add("&8" + String.join(", ", targets.subList(i, Math.min(i + 3, targets.size()))));
            }
        }
        lore.add(progress.completed()
                ? "&a✔ Completada"
                : "&7Progreso: &f" + progress.amount() + "/" + mission.amount());
        lore.add("");
        lore.add("&6Recompensa:");
        lore.add("&7- " + mission.reward().experience() + " de experiencia");
        for (ItemStack item : mission.reward().items()) {
            lore.add("&7- " + item.getAmount() + "x " + pretty(item.getType().name()));
        }
        return button(progress.completed() ? Material.LIME_DYE : mission.icon(),
                "&f" + mission.name(), lore.toArray(String[]::new));
    }

    private static String pretty(String name) {
        return name.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String time(long millis) {
        long seconds = millis / 1000;
        return String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    private static ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Messages.item(name));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(Messages.item(line));
        }
        meta.lore(lines);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    public void refreshOpenMenus() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Holder holder) {
                render(player, holder);
            }
        }
    }

    public void closeAll() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Holder) {
                player.closeInventory();
            }
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int slot = event.getRawSlot();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() != Material.ARROW) {
            return;
        }
        if (slot == PREVIOUS) {
            holder.page--;
            render(player, holder);
        } else if (slot == NEXT) {
            holder.page++;
            render(player, holder);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Holder) {
            event.setCancelled(true);
        }
    }
}
