package net.ucucraft.naturalresources;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class NaturalResourcesPlugin extends JavaPlugin {
    private volatile Rules rules;
    private Raster raster;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            reload();
        } catch (IOException e) {
            getLogger().severe("Could not load the region raster: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(new GrowthListener(() -> rules), this);
        getServer().getServicesManager().register(net.ucucraft.naturalresources.api.ClimateMap.class,
            new RasterClimateMap(() -> rules), this, org.bukkit.plugin.ServicePriority.Normal);
    }

    private void reload() throws IOException {
        reloadConfig();
        String preset = getConfig().getString("preset", "third_mega");
        if (raster == null || !raster.preset().equals(preset)) {
            var in = getResource("sundered-sea/" + preset + ".raster");
            if (in == null) throw new IOException("no baked raster for preset " + preset);
            raster = Raster.read(in);
        }
        rules = Rules.load(getConfig(), raster, getLogger(), name -> {
            Material m = Material.matchMaterial(name);
            return m != null && m.isBlock();
        });
        getLogger().info("Growth rules for " + rules.plants().size() + " plants on " + raster.preset()
            + " (worldgen " + raster.worldgenVersion() + ")");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "here" : args[0].toLowerCase();
        switch (sub) {
            case "reload" -> {
                if (!sender.hasPermission("naturalresources.admin")) {
                    sender.sendMessage(ChatColor.RED + "You may not reload Natural Resources.");
                    return true;
                }
                try {
                    reload();
                    sender.sendMessage(ChatColor.GREEN + "Natural Resources reloaded.");
                } catch (IOException e) {
                    sender.sendMessage(ChatColor.RED + "Reload failed: " + e.getMessage());
                }
            }
            case "here" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Run this in game.");
                    return true;
                }
                if (!sender.hasPermission("naturalresources.here")) {
                    sender.sendMessage(ChatColor.RED + "You may not use this.");
                    return true;
                }
                here(player);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void here(Player player) {
        Rules r = rules;
        var b = player.getLocation().getBlock();
        if (!r.governs(b.getWorld())) {
            player.sendMessage(ChatColor.GRAY + "Plants grow normally in this world.");
            return;
        }
        int region = r.raster().region(b.getX(), b.getZ());
        if (region == Raster.OUTSIDE) {
            player.sendMessage(ChatColor.GRAY + "Beyond the map: plants grow normally.");
            return;
        }
        player.sendMessage(ChatColor.GOLD + Regions.name(region) + ChatColor.GRAY + ", "
            + r.raster().belt(b.getX(), b.getZ()).displayName() + " belt");
        List<String> full = new ArrayList<>(), slow = new ArrayList<>();
        for (Plant p : r.plants()) {
            switch (r.growth(p, b)) {
                case NATIVE -> full.add(p.key().replace('_', ' '));
                case KINDRED -> slow.add(p.key().replace('_', ' '));
                case BLOCKED -> {}
            }
        }
        int percent = (int) Math.round(r.kindredSpeed() * 100);
        player.sendMessage(ChatColor.GREEN + "Grows well: " + ChatColor.WHITE + (full.isEmpty() ? "nothing" : String.join(", ", full)));
        player.sendMessage(ChatColor.YELLOW + "Grows slowly (" + percent + "%): " + ChatColor.WHITE
            + (slow.isEmpty() ? "nothing" : String.join(", ", slow)));
        player.sendMessage(ChatColor.DARK_GRAY + "Everything else listed in the config does not grow here.");
    }
}
