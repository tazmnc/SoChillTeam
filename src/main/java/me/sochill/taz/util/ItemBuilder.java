package me.sochill.taz.util;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Clean ItemStack builder using Adventure components, safe Material resolution,
 * full ItemFlag hiding, and Paper-native skull texture/owner support.
 */
public final class ItemBuilder {

    private final ItemStack stack;
    private final ItemMeta meta;

    public ItemBuilder(Material material) {
        this.stack = new ItemStack(material == null ? Material.STONE : material);
        this.meta = this.stack.getItemMeta();
    }

    public ItemBuilder(String materialName) {
        this(resolveMaterial(materialName, Material.STONE));
    }

    public static Material resolveMaterial(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material mat = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        return mat != null ? mat : fallback;
    }

    public ItemBuilder amount(int amount) {
        stack.setAmount(Math.max(1, Math.min(64, amount)));
        return this;
    }

    public ItemBuilder name(String name) {
        if (meta != null && name != null) {
            meta.displayName(ColorUtils.toItemComponent(name));
        }
        return this;
    }

    public ItemBuilder lore(List<String> lines) {
        if (meta != null && lines != null) {
            meta.lore(ColorUtils.toItemLore(lines));
        }
        return this;
    }

    public ItemBuilder customModelData(Integer data) {
        if (meta != null && data != null && data > 0) {
            meta.setCustomModelData(data);
        }
        return this;
    }

    public ItemBuilder glow(boolean glow) {
        if (meta != null && glow) {
            Enchantment ench = Enchantment.getByKey(NamespacedKey.minecraft("unbreaking"));
            if (ench != null) {
                meta.addEnchant(ench, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
        }
        return this;
    }

    public ItemBuilder hideFlags() {
        if (meta != null) {
            meta.addItemFlags(ItemFlag.values());
        }
        return this;
    }

    public ItemBuilder skullOwner(UUID uuid) {
        if (meta instanceof SkullMeta skullMeta && uuid != null) {
            OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
            skullMeta.setOwningPlayer(offline);
        }
        return this;
    }

    public ItemBuilder skullOwner(OfflinePlayer offlinePlayer) {
        if (meta instanceof SkullMeta skullMeta && offlinePlayer != null) {
            skullMeta.setOwningPlayer(offlinePlayer);
        }
        return this;
    }

    @SuppressWarnings("deprecation")
    public ItemBuilder skullOwnerName(String name) {
        if (meta instanceof SkullMeta skullMeta && name != null && !name.isBlank()) {
            Player online = Bukkit.getPlayerExact(name);
            if (online != null) {
                skullMeta.setOwningPlayer(online);
            } else {
                skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(name));
            }
        }
        return this;
    }

    public ItemBuilder skullTexture(String base64) {
        if (meta instanceof SkullMeta skullMeta && base64 != null && !base64.isBlank()) {
            try {
                PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID());
                profile.setProperty(new ProfileProperty("textures", base64.trim()));
                skullMeta.setPlayerProfile(profile);
            } catch (Throwable ignored) {
            }
        }
        return this;
    }

    public ItemStack build() {
        if (meta != null) {
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
