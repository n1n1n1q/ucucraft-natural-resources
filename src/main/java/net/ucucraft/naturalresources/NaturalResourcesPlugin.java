package net.ucucraft.naturalresources;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class NaturalResourcesPlugin extends JavaPlugin {
    private static final String USE = "ucucraft.naturalresources.use";
    private static final String ADMIN = "ucucraft.naturalresources.admin";
    private final Lang lang = new Lang(this);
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
        lang.load(getConfig().getString("language", "en"));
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
        String sub = args.length == 0 ? "here" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> {
                lang.send(sender, "help-header");
                lang.line(sender, "help-here");
                if (sender.hasPermission(ADMIN)) lang.line(sender, "help-reload");
            }
            case "reload" -> {
                if (!sender.hasPermission(ADMIN)) {
                    lang.send(sender, "no-permission");
                    return true;
                }
                try {
                    reload();
                    lang.send(sender, "reloaded");
                } catch (IOException e) {
                    lang.send(sender, "reload-failed", "error", String.valueOf(e.getMessage()));
                }
            }
            case "here" -> {
                if (!(sender instanceof Player player)) {
                    lang.send(sender, "players-only");
                    return true;
                }
                if (!sender.hasPermission(USE)) {
                    lang.send(sender, "no-permission");
                    return true;
                }
                here(player);
            }
            default -> lang.send(sender, "usage");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) return List.of();
        List<String> options = sender.hasPermission(ADMIN) ? List.of("help", "here", "reload") : List.of("help", "here");
        String typed = args[0].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.startsWith(typed)).toList();
    }

    private void here(Player player) {
        Rules r = rules;
        var b = player.getLocation().getBlock();
        if (!r.governs(b.getWorld())) {
            lang.send(player, "here-other-world");
            return;
        }
        int region = r.raster().region(b.getX(), b.getZ());
        if (region == Raster.OUTSIDE) {
            lang.send(player, "here-outside");
            return;
        }
        String regionName = region == Raster.NONE ? lang.raw("region.open_sea") : lang.raw("region." + Regions.KEYS.get(region));
        lang.send(player, "here-header", "region", regionName,
            "belt", lang.raw("belt." + r.raster().belt(b.getX(), b.getZ()).key()));
        List<String> full = new ArrayList<>(), slow = new ArrayList<>();
        for (Plant p : r.plants()) {
            String name = lang.raw("plant." + p.key());
            if (name.equals("plant." + p.key())) name = p.key().replace('_', ' ');
            switch (r.growth(p, b)) {
                case NATIVE -> full.add(name);
                case KINDRED -> slow.add(name);
                case BLOCKED -> {}
            }
        }
        int percent = (int) Math.round(r.kindredSpeed() * 100);
        String nothing = lang.raw("here-nothing");
        lang.line(player, "here-native", "plants", full.isEmpty() ? nothing : String.join(", ", full));
        lang.line(player, "here-kindred", "percent", String.valueOf(percent),
            "plants", slow.isEmpty() ? nothing : String.join(", ", slow));
        lang.line(player, "here-blocked");
    }
}
