package hu.drugz.diamondsmp;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class DrugzDiamondSMP extends JavaPlugin implements CommandExecutor {

    private static final long STRING_COOLDOWN_MS = 2 * 60 * 1000L;

    private NamespacedKey goldenAppleKey;
    private NamespacedKey cobwebKey;
    private NamespacedKey maceRecipeKey;
    private NamespacedKey maceIdKey;

    private File dataFile;
    private YamlConfiguration data;
    /** Az aktualis (megkraftolt) buzogany azonositoja, vagy null ha nincs ilyen. */
    private String activeMaceId;

    private final Map<UUID, Long> stringCooldowns = new HashMap<>();

    @Override
    public void onEnable() {
        goldenAppleKey = new NamespacedKey(this, "golden_apple_nuggets");
        cobwebKey = new NamespacedKey(this, "cobweb_string");
        maceRecipeKey = new NamespacedKey(this, "mace");
        maceIdKey = new NamespacedKey(this, "mace_id");

        loadData();
        registerRecipes();

        getServer().getPluginManager().registerEvents(new Listeners(this), this);
        if (getCommand("string") != null) {
            getCommand("string").setExecutor(this);
        }
    }

    @Override
    public void onDisable() {
        Bukkit.removeRecipe(goldenAppleKey);
        Bukkit.removeRecipe(cobwebKey);
        Bukkit.removeRecipe(maceRecipeKey);
        saveData();
    }

    // ------------------------------------------------------------------ receptek

    private void registerRecipes() {
        // Aranyalma: 1 alma + 8 arany rog (az eredeti recept megmarad)
        ShapedRecipe apple = new ShapedRecipe(goldenAppleKey, new ItemStack(Material.GOLDEN_APPLE, 1));
        apple.shape("NNN", "NAN", "NNN");
        apple.setIngredient('N', Material.GOLD_NUGGET);
        apple.setIngredient('A', Material.APPLE);
        Bukkit.addRecipe(apple);

        // Pokhalo: 5 fonal X alakban
        ShapedRecipe web = new ShapedRecipe(cobwebKey, new ItemStack(Material.COBWEB, 1));
        web.shape("S S", " S ", "S S");
        web.setIngredient('S', Material.STRING);
        Bukkit.addRecipe(web);

        // Buzogany: a 32 db aranyalmat a Listeners ellenorzi/vonja le (PrepareItemCraftEvent / CraftItemEvent)
        ShapedRecipe mace = new ShapedRecipe(maceRecipeKey, new ItemStack(Material.MACE, 1));
        mace.shape(" S ", "ABA", " B ");
        mace.setIngredient('S', Material.DIAMOND_SWORD);
        mace.setIngredient('A', Material.GOLDEN_APPLE);
        mace.setIngredient('B', Material.BREEZE_ROD);
        Bukkit.addRecipe(mace);
    }

    public NamespacedKey maceRecipeKey() {
        return maceRecipeKey;
    }

    // ------------------------------------------------------------------ buzogany allapot

    private void loadData() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        dataFile = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
        String s = data.getString("active-mace-id");
        activeMaceId = (s == null || s.isBlank()) ? null : s;
    }

    private void saveData() {
        data.set("active-mace-id", activeMaceId);
        try {
            data.save(dataFile);
        } catch (IOException ex) {
            getLogger().warning("Nem sikerult menteni a data.yml-t: " + ex.getMessage());
        }
    }

    public boolean hasActiveMace() {
        return activeMaceId != null;
    }

    public void setActiveMace(String id) {
        activeMaceId = id;
        saveData();
    }

    /** Csak akkor torli az allapotot, ha pont az aktualis buzogany semmisult meg. */
    public void clearActiveMace(String id) {
        if (activeMaceId != null && activeMaceId.equals(id)) {
            activeMaceId = null;
            saveData();
        }
    }

    public ItemStack createMace(String id) {
        ItemStack item = new ItemStack(Material.MACE, 1);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(maceIdKey, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    /** A megkraftolt buzogany azonositoja, vagy null (nem buzogany / /give-vel kapott buzogany). */
    public String getMaceId(ItemStack item) {
        if (item == null || item.getType() != Material.MACE || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(maceIdKey, PersistentDataType.STRING);
    }

    // ------------------------------------------------------------------ /string

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Ezt a parancsot csak jatekos hasznalhatja.");
            return true;
        }

        long now = System.currentTimeMillis();
        boolean noCooldown = player.hasPermission("drugz.string.nocd");
        Long last = stringCooldowns.get(player.getUniqueId());
        if (!noCooldown && last != null && now - last < STRING_COOLDOWN_MS) {
            long remaining = (STRING_COOLDOWN_MS - (now - last) + 999) / 1000;
            player.sendMessage("§cMég " + remaining + " másodpercet kell várnod a /string újbóli használatáig.");
            return true;
        }

        PlayerInventory inv = player.getInventory();
        ItemStack[] contents = inv.getStorageContents(); // 36 slot (hotbar + fo inventory)
        boolean filled = false;
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] == null || contents[i].getType().isAir()) {
                contents[i] = new ItemStack(Material.STRING, 64);
                filled = true;
            }
        }

        if (!filled) {
            player.sendMessage("§cNincs üres hely az inventorydban.");
            return true;
        }

        inv.setStorageContents(contents);
        if (!noCooldown) {
            stringCooldowns.put(player.getUniqueId(), now);
        }
        return true;
    }
}
