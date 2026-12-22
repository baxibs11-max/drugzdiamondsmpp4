package hu.drugz.diamondsmp;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.BrewingStand;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseLootEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.BrewingStandFuelEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class Listeners implements Listener {

    private static final int MACE_APPLES = 32;
    // 3x3-as racs indexei: 0 1 2 / 3 4 5 / 6 7 8
    private static final int[] MACE_COST = {0, 1, 0, MACE_APPLES, 1, MACE_APPLES, 0, 1, 0};

    private static final String[] NETHERITE_GEAR_SUFFIXES = {
            "_SWORD", "_AXE", "_PICKAXE", "_SHOVEL", "_HOE", "_SPEAR",
            "_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS"
    };

    private final DrugzDiamondSMP plugin;

    public Listeners(DrugzDiamondSMP plugin) {
        this.plugin = plugin;
    }

    // ================================================================== segedek

    /** Netherite szett (eszkozok + pancel). Az ingot, a blokk, a scrap es a template NEM tiltott. */
    private static boolean isBannedNetherite(Material type) {
        String name = type.name();
        if (!name.startsWith("NETHERITE_")) {
            return false;
        }
        for (String suffix : NETHERITE_GEAR_SUFFIXES) {
            if (name.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isMace(ItemStack item) {
        return item != null && item.getType() == Material.MACE;
    }

    private boolean isMaceRecipe(Object recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().equals(plugin.maceRecipeKey());
    }

    private static boolean maceMatrixOk(ItemStack[] m) {
        if (m == null || m.length < 9) {
            return false;
        }
        return m[1] != null && m[1].getType() == Material.DIAMOND_SWORD
                && m[3] != null && m[3].getType() == Material.GOLDEN_APPLE && m[3].getAmount() >= MACE_APPLES
                && m[4] != null && m[4].getType() == Material.BREEZE_ROD
                && m[5] != null && m[5].getType() == Material.GOLDEN_APPLE && m[5].getAmount() >= MACE_APPLES
                && m[7] != null && m[7].getType() == Material.BREEZE_ROD;
    }

    // ================================================================== buzogany craftolas

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        if (!isMaceRecipe(e.getRecipe())) {
            return;
        }
        CraftingInventory inv = e.getInventory();
        if (plugin.hasActiveMace() || !maceMatrixOk(inv.getMatrix())) {
            inv.setResult(null);
            return;
        }
        inv.setResult(plugin.createMace(UUID.randomUUID().toString()));
    }

    @EventHandler
    public void onCraft(CraftItemEvent e) {
        if (!isMaceRecipe(e.getRecipe())) {
            return;
        }
        // Kezzel csinaljuk vegig, mert a 32 db aranyalma levonasat a vanilla nem tudja.
        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        CraftingInventory inv = e.getInventory();
        ItemStack[] matrix = inv.getMatrix();
        if (plugin.hasActiveMace() || !maceMatrixOk(matrix)) {
            return;
        }

        String id = UUID.randomUUID().toString();
        ItemStack mace = plugin.createMace(id);

        ClickType click = e.getClick();
        if (click.isShiftClick()) {
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(mace);
            if (!leftover.isEmpty()) {
                return; // nincs hely, nem csinal semmit
            }
        } else if (click == ClickType.LEFT || click == ClickType.RIGHT) {
            ItemStack cursor = e.getCursor();
            if (cursor != null && !cursor.getType().isAir()) {
                return;
            }
            player.setItemOnCursor(mace);
        } else {
            return;
        }

        for (int i = 0; i < 9 && i < matrix.length; i++) {
            int cost = MACE_COST[i];
            if (cost <= 0 || matrix[i] == null) {
                continue;
            }
            int left = matrix[i].getAmount() - cost;
            if (left <= 0) {
                matrix[i] = null;
            } else {
                matrix[i].setAmount(left);
            }
        }
        inv.setMatrix(matrix);

        plugin.setActiveMace(id);
        Bukkit.broadcastMessage("§6§lValaki megkraftolta a buzogányt!");

        Bukkit.getScheduler().runTask(plugin, player::updateInventory);
    }

    @EventHandler
    public void onCrafterCraft(CrafterCraftEvent e) {
        // A Crafter blokk nem tudja a 32 db aranyalmat, ezert ott nem lehet buzoganyt csinalni.
        if (e.getResult().getType() == Material.MACE) {
            e.setCancelled(true);
        }
    }

    // ================================================================== buzogany megsemmisules

    @EventHandler
    public void onItemEntityRemove(EntityRemoveEvent e) {
        if (!(e.getEntity() instanceof Item item)) {
            return;
        }
        EntityRemoveEvent.Cause cause = e.getCause();
        if (cause != EntityRemoveEvent.Cause.DEATH
                && cause != EntityRemoveEvent.Cause.DESPAWN
                && cause != EntityRemoveEvent.Cause.OUT_OF_WORLD) {
            return;
        }
        String id = plugin.getMaceId(item.getItemStack());
        if (id != null) {
            plugin.clearActiveMace(id);
        }
    }

    @EventHandler
    public void onItemBreak(PlayerItemBreakEvent e) {
        String id = plugin.getMaceId(e.getBrokenItem());
        if (id != null) {
            plugin.clearActiveMace(id);
        }
    }

    // ================================================================== buzogany enchant tiltas

    @EventHandler
    public void onPrepareEnchant(PrepareItemEnchantEvent e) {
        if (isMace(e.getItem())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEnchant(EnchantItemEvent e) {
        if (isMace(e.getItem())) {
            e.setCancelled(true);
        }
    }

    private static boolean carriesEnchants(ItemStack item) {
        if (item == null) {
            return false;
        }
        if (item.getItemMeta() instanceof EnchantmentStorageMeta storage && storage.hasStoredEnchants()) {
            return true;
        }
        return !item.getEnchantments().isEmpty();
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent e) {
        AnvilInventory inv = e.getInventory();
        ItemStack first = inv.getFirstItem();
        ItemStack second = inv.getSecondItem();
        if (isMace(first) && carriesEnchants(second)) {
            e.setResult(null);
        } else if (isMace(second) && carriesEnchants(first)) {
            e.setResult(null);
        }
    }

    @EventHandler
    public void onPlayerCommand(PlayerCommandPreprocessEvent e) {
        if (e.getMessage().toLowerCase(Locale.ROOT).contains("enchant")) {
            scheduleMaceEnchantStrip();
        }
    }

    @EventHandler
    public void onServerCommand(ServerCommandEvent e) {
        if (e.getCommand().toLowerCase(Locale.ROOT).contains("enchant")) {
            scheduleMaceEnchantStrip();
        }
    }

    /** A /enchant parancs lefutasa utan levesszuk az enchantokat a jatekosoknal levo buzoganyokrol. */
    private void scheduleMaceEnchantStrip() {
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                PlayerInventory inv = player.getInventory();
                for (int i = 0; i < inv.getSize(); i++) {
                    ItemStack item = inv.getItem(i);
                    if (isMace(item) && !item.getEnchantments().isEmpty()) {
                        ItemStack copy = item.clone();
                        for (Enchantment ench : new ArrayList<>(copy.getEnchantments().keySet())) {
                            copy.removeEnchantment(ench);
                        }
                        inv.setItem(i, copy);
                    }
                }
            }
        });
    }

    // ================================================================== loot szures (buzogany + netherite szett)

    private static List<ItemStack> filterLoot(List<ItemStack> loot) {
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack item : loot) {
            if (item != null && (item.getType() == Material.MACE || isBannedNetherite(item.getType()))) {
                continue;
            }
            result.add(item);
        }
        return result;
    }

    @EventHandler
    public void onLootGenerate(LootGenerateEvent e) {
        e.setLoot(filterLoot(e.getLoot()));
    }

    @EventHandler
    public void onVaultLoot(BlockDispenseLootEvent e) {
        e.setDispensedLoot(filterLoot(e.getDispensedLoot()));
    }

    // ================================================================== netherite szett tiltas (smithing)

    @EventHandler
    public void onPrepareSmithing(PrepareSmithingEvent e) {
        ItemStack result = e.getResult();
        if (result != null && isBannedNetherite(result.getType())) {
            e.setResult(null);
        }
    }

    @EventHandler
    public void onSmith(SmithItemEvent e) {
        ItemStack result = e.getInventory().getResult();
        if (result != null && isBannedNetherite(result.getType())) {
            e.setCancelled(true);
        }
    }

    // ================================================================== azonnali fozes

    private void scheduleBrewCheck(Location loc) {
        if (loc == null) {
            return;
        }
        for (long delay : new long[]{1L, 2L, 4L}) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> accelerateBrewing(loc), delay);
        }
    }

    private void accelerateBrewing(Location loc) {
        Block block = loc.getBlock();
        if (block.getType() != Material.BREWING_STAND) {
            return;
        }
        BlockState state = block.getState();
        if (state instanceof BrewingStand stand && stand.getBrewingTime() > 1) {
            stand.setBrewingTime(1);
            stand.update(true, false);
        }
    }

    @EventHandler
    public void onBrewClick(InventoryClickEvent e) {
        if (e.getView().getTopInventory() instanceof BrewerInventory brewer) {
            scheduleBrewCheck(brewer.getLocation());
        }
    }

    @EventHandler
    public void onBrewDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory() instanceof BrewerInventory brewer) {
            scheduleBrewCheck(brewer.getLocation());
        }
    }

    @EventHandler
    public void onBrewHopper(InventoryMoveItemEvent e) {
        if (e.getDestination() instanceof BrewerInventory brewer) {
            scheduleBrewCheck(brewer.getLocation());
        }
    }

    @EventHandler
    public void onBrewFuel(BrewingStandFuelEvent e) {
        scheduleBrewCheck(e.getBlock().getLocation());
    }

    @EventHandler
    public void onBrewDone(BrewEvent e) {
        scheduleBrewCheck(e.getBlock().getLocation());
    }

    // ================================================================== villager: vegtelen trade, allando arak

    private static void unlockRecipe(MerchantRecipe recipe) {
        recipe.setMaxUses(Integer.MAX_VALUE);
        recipe.setDemand(0);
    }

    @EventHandler
    public void onVillagerInteract(PlayerInteractEntityEvent e) {
        // Csak villager: a vandorkereskedo (WanderingTrader) nem villager, arra nem vonatkozik.
        if (!(e.getRightClicked() instanceof Villager villager)) {
            return;
        }
        List<MerchantRecipe> recipes = villager.getRecipes();
        boolean changed = false;
        for (MerchantRecipe recipe : recipes) {
            if (recipe.getMaxUses() != Integer.MAX_VALUE || recipe.getDemand() != 0) {
                unlockRecipe(recipe);
                changed = true;
            }
        }
        if (changed) {
            villager.setRecipes(recipes);
        }
    }

    @EventHandler
    public void onVillagerAcquireTrade(VillagerAcquireTradeEvent e) {
        MerchantRecipe recipe = e.getRecipe();
        unlockRecipe(recipe);
        e.setRecipe(recipe);
    }
}
