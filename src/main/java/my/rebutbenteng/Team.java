package my.rebutbenteng;

import org.bukkit.ChatColor;
import org.bukkit.Color;

public enum Team {
    MERAH("Merah", ChatColor.RED, Color.RED),
    BIRU("Biru", ChatColor.BLUE, Color.BLUE);

    public final String nama;
    public final ChatColor warna;
    public final Color debu;

    Team(String nama, ChatColor warna, Color debu) {
        this.nama = nama;
        this.warna = warna;
        this.debu = debu;
    }

    public Team lawan() { return this == MERAH ? BIRU : MERAH; }

    public String label() { return warna + "Pasukan " + nama; }
}
