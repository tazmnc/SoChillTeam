package me.sochill.taz.hook;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Optional Vault economy integration. Gracefully degrades when Vault or an economy plugin is absent.
 */
public final class VaultHook {

    private Economy economy;

    public void setup() {
        if (!Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            this.economy = null;
            return;
        }
        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        this.economy = rsp != null ? rsp.getProvider() : null;
    }

    public boolean isAvailable() {
        return economy != null;
    }

    public double getBalance(OfflinePlayer player) {
        if (economy == null || player == null) {
            return 0.0;
        }
        return economy.getBalance(player);
    }

    public boolean has(OfflinePlayer player, double amount) {
        return economy != null && player != null && economy.has(player, amount);
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        if (economy == null || player == null || amount <= 0) {
            return false;
        }
        return economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    public boolean deposit(OfflinePlayer player, double amount) {
        if (economy == null || player == null || amount <= 0) {
            return false;
        }
        return economy.depositPlayer(player, amount).transactionSuccess();
    }
}
