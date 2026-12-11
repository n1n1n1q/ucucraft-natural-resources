package net.ucucraft.naturalresources.api;

import org.bukkit.World;
import org.jspecify.annotations.Nullable;

/**
 * Read-only Sundered Sea climate lookup, registered with Bukkit's ServicesManager:
 * {@code Bukkit.getServicesManager().load(ClimateMap.class)}. Backed by the baked raster
 * (4 × 4 block cells), so calls are cheap enough for per-tick use.
 */
public interface ClimateMap {
    /**
     * The column at a position, or null where the map does not apply: worlds not listed in
     * the Natural Resources config, the Nether and End, and beyond the map's sea band.
     */
    @Nullable Column column(World world, int x, int z);

    /**
     * @param region   region key such as {@code heartland}; null over open sea (water more
     *                 than about 16 blocks from land)
     * @param belt     climate belt key, cold to hot: polar, subarctic, boreal, cool_temperate,
     *                 temperate, warm_temperate, subtropical, tropical
     * @param surfaceY generated surface height in 3-block steps (sea floor over water)
     */
    record Column(@Nullable String region, String belt, int surfaceY) {
        public boolean openSea() {
            return region == null;
        }
    }
}
