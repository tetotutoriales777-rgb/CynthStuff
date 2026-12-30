package com.cynthistuff.listener;

import com.cynthistuff.util.Messages;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.view.AnvilView;

/**
 * El yunque normal recorta Proteccion al nivel IV. Aqui se conserva el nivel superior
 * del libro de premio (y de las armaduras que ya lo tengan).
 */
public final class AnvilListener implements Listener {

    /** Coste en niveles si el yunque normal no calculo ninguno. */
    private static final int DEFAULT_COST = 8;

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareAnvilEvent event) {
        AnvilView view = event.getView();
        ItemStack left = view.getTopInventory().getItem(0);
        ItemStack right = view.getTopInventory().getItem(1);
        if (left == null || right == null || left.getType().isAir() || right.getType().isAir()) {
            return;
        }
        Enchantment protection = Enchantment.PROTECTION;
        int wanted = Math.max(level(left), level(right));
        // Hasta IV se encarga el juego. Solo armaduras (o libro con libro del mismo tipo).
        boolean isBook = left.getItemMeta() instanceof EnchantmentStorageMeta;
        // Unir el libro de premio con otro libro de Proteccion lo bajaria a IV: se impide.
        if (isBook && wanted > protection.getMaxLevel() && level(right) > 0) {
            event.setResult(null);
            return;
        }
        if (wanted <= protection.getMaxLevel() || isBook || !protection.canEnchantItem(left)) {
            return;
        }
        // La otra pieza debe ser un libro o el mismo tipo de armadura.
        if (!(right.getItemMeta() instanceof EnchantmentStorageMeta) && right.getType() != left.getType()) {
            return;
        }
        // Proteccion contra fuego, explosiones o proyectiles es incompatible.
        for (Enchantment other : left.getEnchantments().keySet()) {
            if (!other.equals(protection) && other.conflictsWith(protection)) {
                return;
            }
        }

        ItemStack vanilla = event.getResult();
        boolean hasVanilla = vanilla != null && !vanilla.getType().isAir();
        // Si no habria ningun cambio, no se gasta el libro.
        if (!hasVanilla && level(left) >= wanted) {
            return;
        }
        ItemStack result = (hasVanilla ? vanilla : left).clone();
        ItemMeta meta = result.getItemMeta();
        meta.addEnchant(protection, wanted, true);
        String name = view.getRenameText();
        if (!hasVanilla && name != null && !name.isBlank()) {
            meta.displayName(Messages.item(name.replace("&", "")));
        }
        result.setItemMeta(meta);
        event.setResult(result);
        if (view.getRepairCost() <= 0) {
            view.setRepairCost(DEFAULT_COST);
        }
    }

    /** Nivel de Proteccion de un objeto, tanto aplicado como guardado en un libro. */
    private static int level(ItemStack item) {
        if (item.getItemMeta() instanceof EnchantmentStorageMeta book) {
            return book.getStoredEnchantLevel(Enchantment.PROTECTION);
        }
        return item.getEnchantmentLevel(Enchantment.PROTECTION);
    }
}
