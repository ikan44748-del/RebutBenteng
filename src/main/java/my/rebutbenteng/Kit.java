package my.rebutbenteng;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.Arrays;

public enum Kit {
    PENYERANG("Penyerang", Material.AMETHYST_SHARD, "Pedang besi, zirah rantai, Permata Terjah (12s)"),
    PEMANAH("Pemanah", Material.BOW, "Busur Infinity, pedang batu, Perangkap Jaring x2"),
    PERTAHANAN("Pertahanan", Material.SHIELD, "Kapak besi, perisai, Cokmar Penolak, Resistance di kubu");

    public static final String DASH_NAME = ChatColor.LIGHT_PURPLE + "Permata Terjah";

    public final String nama;
    public final Material ikon;
    public final String info;

    Kit(String nama, Material ikon, String info) {
        this.nama = nama;
        this.ikon = ikon;
        this.info = info;
    }

    public static ItemStack item(Material m, int amount, String name, String... lore) {
        ItemStack stack = new ItemStack(m, amount);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(lore));
        meta.setUnbreakable(true);
        stack.setItemMeta(meta);
        return stack;
    }

    private static ItemStack dyed(Material m, Team team) {
        ItemStack stack = new ItemStack(m);
        LeatherArmorMeta meta = (LeatherArmorMeta) stack.getItemMeta();
        meta.setColor(team.debu);
        meta.setUnbreakable(true);
        stack.setItemMeta(meta);
        return stack;
    }

    public void give(Player p, Team team) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setHelmet(dyed(Material.LEATHER_HELMET, team));
        if (this == PENYERANG) {
            inv.setChestplate(new ItemStack(Material.CHAINMAIL_CHESTPLATE));
            inv.setLeggings(new ItemStack(Material.CHAINMAIL_LEGGINGS));
            inv.setBoots(new ItemStack(Material.CHAINMAIL_BOOTS));
            inv.addItem(item(Material.IRON_SWORD, 1, ChatColor.WHITE + "Pedang Penyerang"),
                    item(Material.AMETHYST_SHARD, 1, DASH_NAME, ChatColor.GRAY + "Klik kanan untuk menerjah"));
        } else {
            inv.setChestplate(dyed(Material.LEATHER_CHESTPLATE, team));
            inv.setLeggings(dyed(Material.LEATHER_LEGGINGS, team));
            inv.setBoots(dyed(Material.LEATHER_BOOTS, team));
            if (this == PEMANAH) {
                ItemStack bow = item(Material.BOW, 1, ChatColor.GREEN + "Busur Pemanah");
                bow.addUnsafeEnchantment(Compat.enchant("infinity"), 1);
                inv.addItem(item(Material.STONE_SWORD, 1, ChatColor.WHITE + "Pedang Batu"), bow,
                        item(Material.COBWEB, 2, ChatColor.AQUA + "Perangkap Jaring"));
                inv.setItem(9, new ItemStack(Material.ARROW));
            } else {
                ItemStack stick = item(Material.STICK, 1, ChatColor.GOLD + "Cokmar Penolak");
                stick.addUnsafeEnchantment(Compat.enchant("knockback"), 1);
                inv.addItem(item(Material.IRON_AXE, 1, ChatColor.WHITE + "Kapak Pertahanan"), stick);
                inv.setItemInOffHand(item(Material.SHIELD, 1, team.warna + "Perisai Kubu"));
            }
        }
        inv.setHeldItemSlot(0);
    }
}
