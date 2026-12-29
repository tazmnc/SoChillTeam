package me.sochill.taz.util;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Paper-native inventory serializer using ItemStack.serializeAsBytes()/deserializeBytes().
 * Works across Paper & Folia 1.20.x–1.21.11+.
 */
public final class InventorySerializer {

    private InventorySerializer() {
    }

    public static String serialize(Inventory inventory) {
        if (inventory == null) {
            return "";
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(baos)) {
            int size = inventory.getSize();
            int nonEmptyCount = 0;
            for (int i = 0; i < size; i++) {
                ItemStack item = inventory.getItem(i);
                if (item != null && !item.getType().isAir()) {
                    nonEmptyCount++;
                }
            }
            out.writeInt(nonEmptyCount);
            for (int i = 0; i < size; i++) {
                ItemStack item = inventory.getItem(i);
                if (item != null && !item.getType().isAir()) {
                    byte[] bytes = item.serializeAsBytes();
                    out.writeInt(i);
                    out.writeInt(bytes.length);
                    out.write(bytes);
                }
            }
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (IOException ex) {
            Logger.getLogger("SoChillTeam").log(Level.WARNING, "Failed to serialize team enderchest", ex);
            return "";
        }
    }

    public static void deserializeInto(String base64, Inventory inventory) {
        if (base64 == null || base64.isBlank() || inventory == null) {
            return;
        }
        byte[] raw;
        try {
            raw = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException ex) {
            Logger.getLogger("SoChillTeam").log(Level.WARNING, "Corrupted base64 enderchest payload", ex);
            return;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw))) {
            int count = in.readInt();
            int size = inventory.getSize();
            for (int i = 0; i < count; i++) {
                int slot = in.readInt();
                int len = in.readInt();
                if (len < 0 || len > 5_000_000) {
                    throw new IOException("Invalid item byte length: " + len);
                }
                byte[] itemBytes = in.readNBytes(len);
                if (itemBytes.length != len) {
                    throw new IOException("Truncated item payload");
                }
                if (slot >= 0 && slot < size) {
                    ItemStack item = ItemStack.deserializeBytes(itemBytes);
                    inventory.setItem(slot, item);
                }
            }
        } catch (Exception ex) {
            Logger.getLogger("SoChillTeam").log(Level.WARNING, "Failed to deserialize team enderchest", ex);
        }
    }

    public static boolean hasItems(Inventory inventory) {
        if (inventory == null) {
            return false;
        }
        for (ItemStack item : inventory.getContents()) {
            if (item != null && !item.getType().isAir()) {
                return true;
            }
        }
        return false;
    }
}
