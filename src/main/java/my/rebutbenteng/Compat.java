package my.rebutbenteng;

import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Nama yang berubah antara 1.20.x dan 1.21.x dicari ketika runtime. */
public final class Compat {
    private Compat() {}

    public static final Particle DUST = particle();

    private static Particle particle() {
        try {
            return Particle.valueOf("DUST");
        } catch (IllegalArgumentException lama) {
            return Particle.valueOf("REDSTONE");
        }
    }

    public static PotionEffect effect(String key, int ticks, int amplifier) {
        PotionEffectType type = PotionEffectType.getByKey(NamespacedKey.minecraft(key));
        return new PotionEffect(type, ticks, amplifier, true, false, true);
    }

    public static Enchantment enchant(String key) {
        return Enchantment.getByKey(NamespacedKey.minecraft(key));
    }
}
