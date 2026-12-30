package my.rebutbenteng;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** GUI dikenal pasti melalui holder (selamat untuk 1.20 dan 1.21). */
public final class Menu implements InventoryHolder {
    public final boolean admin;
    private final Inventory inventory;

    private Menu(boolean admin, String title) {
        this.admin = admin;
        this.inventory = Bukkit.createInventory(this, 27, title);
    }

    @Override public Inventory getInventory() { return inventory; }

    public static final int[] KIT_SLOTS = {11, 13, 15};
    public static final String[] ADMIN_ACTIONS = {"buildmap", "undomap", "setlobby", "start", "stop"};
    public static final int[] ADMIN_SLOTS = {10, 11, 13, 15, 16};

    public static Inventory classes() {
        Menu m = new Menu(false, ChatColor.DARK_GREEN + "Pilih Kelas");
        for (Kit k : Kit.values()) {
            m.inventory.setItem(KIT_SLOTS[k.ordinal()],
                    Kit.item(k.ikon, 1, ChatColor.YELLOW + k.nama, ChatColor.GRAY + k.info));
        }
        return m.inventory;
    }

    public static Inventory adminPanel() {
        Menu m = new Menu(true, ChatColor.DARK_RED + "Urus Rebut Benteng");
        Material[] icons = {Material.BRICKS, Material.TNT, Material.COMPASS, Material.LIME_CONCRETE, Material.RED_CONCRETE};
        String[] names = {"Bina Arena (di lokasi anda)", "Undur Arena", "Tetapkan Lobi", "Mula Perlawanan", "Henti Perlawanan"};
        for (int i = 0; i < icons.length; i++) {
            m.inventory.setItem(ADMIN_SLOTS[i], Kit.item(icons[i], 1, ChatColor.AQUA + names[i]));
        }
        return m.inventory;
    }
}
