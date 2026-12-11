package net.ucucraft.naturalresources;

import java.util.*;
import java.util.function.Predicate;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

/** The configured plants and the growth verdict at a block. */
public final class Rules {
    private final Raster raster;
    private final Set<String> worlds;
    private final double kindredSpeed;
    private final int surfaceDepth;
    private final Map<String, Plant> byBlock;
    private final List<Plant> plants;

    private Rules(Raster raster, Set<String> worlds, double kindredSpeed, int surfaceDepth,
                  Map<String, Plant> byBlock, List<Plant> plants) {
        this.raster = raster;
        this.worlds = worlds;
        this.kindredSpeed = kindredSpeed;
        this.surfaceDepth = surfaceDepth;
        this.byBlock = byBlock;
        this.plants = plants;
    }

    /** Loads the rules; {@code isBlock} tells whether a block name exists on this server. */
    public static Rules load(FileConfiguration config, Raster raster, Logger log, Predicate<String> isBlock) {
        var worlds = Set.copyOf(config.getStringList("worlds"));
        double speed = Math.clamp(config.getDouble("kindred-speed", .25), 0, 1);
        int depth = Math.max(0, config.getInt("surface-depth", 8));
        var byBlock = new HashMap<String, Plant>();
        var plants = new ArrayList<Plant>();
        ConfigurationSection section = config.getConfigurationSection("plants");
        if (section != null) for (String key : section.getKeys(false)) {
            ConfigurationSection p = section.getConfigurationSection(key);
            if (p == null) continue;
            var regions = new HashSet<Integer>();
            for (String r : p.getStringList("regions")) {
                int i = Regions.KEYS.indexOf(r.toLowerCase(Locale.ROOT));
                if (i < 0) log.warning("plants." + key + ": unknown region " + r);
                else regions.add(i);
            }
            var belts = EnumSet.noneOf(Belt.class);
            for (String b : p.getStringList("belts")) {
                try {
                    belts.add(Belt.valueOf(b.toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    log.warning("plants." + key + ": unknown belt " + b);
                }
            }
            Growth foreign = switch (p.getString("foreign", "blocked").toLowerCase(Locale.ROOT)) {
                case "kindred" -> Growth.KINDRED;
                case "blocked" -> Growth.BLOCKED;
                default -> {
                    log.warning("plants." + key + ".foreign must be blocked or kindred; using blocked");
                    yield Growth.BLOCKED;
                }
            };
            var plant = new Plant(key, Set.copyOf(regions), Collections.unmodifiableSet(belts), foreign,
                p.getBoolean("surface-only", false));
            plants.add(plant);
            for (String name : p.getStringList("blocks")) {
                String block = name.toLowerCase(Locale.ROOT).replaceFirst("^minecraft:", "");
                if (!isBlock.test(block)) {
                    log.warning("plants." + key + ": unknown block " + name + " (skipped)");
                    continue;
                }
                Plant previous = byBlock.put(block, plant);
                if (previous != null) log.warning(name + " is listed under both " + previous.key() + " and " + key);
            }
        }
        return new Rules(raster, worlds, speed, depth, byBlock, List.copyOf(plants));
    }

    public Raster raster() {
        return raster;
    }

    public double kindredSpeed() {
        return kindredSpeed;
    }

    public List<Plant> plants() {
        return plants;
    }

    /** The plant a block type belongs to, or null if growth of that type is not ruled. */
    public Plant plant(Material type) {
        return plant(type.name());
    }

    /** As {@link #plant(Material)}, by block name such as {@code wheat}. */
    public Plant plant(String block) {
        return byBlock.get(block.toLowerCase(Locale.ROOT));
    }

    public boolean governs(World world) {
        return world.getEnvironment() == World.Environment.NORMAL && worlds.contains(world.getName());
    }

    public Growth growth(Plant plant, Block block) {
        if (!governs(block.getWorld())) return Growth.NATIVE;
        return growth(plant, block.getX(), block.getY(), block.getZ());
    }

    /** The verdict for a plant at a position in a governed world. */
    public Growth growth(Plant plant, int x, int y, int z) {
        int region = raster.region(x, z);
        if (region == Raster.OUTSIDE) return Growth.NATIVE;
        if (plant.surfaceOnly() && y < raster.surface(x, z) - surfaceDepth) return Growth.NATIVE;
        if (plant.regions().contains(region)) return Growth.NATIVE;
        if (plant.belts().contains(raster.belt(x, z)))
            return plant.regions().isEmpty() ? Growth.NATIVE : Growth.KINDRED;
        return plant.foreign();
    }
}
