package net.ucucraft.naturalresources;

import java.util.function.Supplier;
import net.ucucraft.naturalresources.api.ClimateMap;
import org.bukkit.World;

/** {@link ClimateMap} over the current rules and raster. */
final class RasterClimateMap implements ClimateMap {
    private final Supplier<Rules> rules;

    RasterClimateMap(Supplier<Rules> rules) {
        this.rules = rules;
    }

    @Override
    public Column column(World world, int x, int z) {
        Rules r = rules.get();
        if (r == null || !r.governs(world)) return null;
        Raster raster = r.raster();
        int region = raster.region(x, z);
        if (region == Raster.OUTSIDE) return null;
        return new Column(region == Raster.NONE ? null : Regions.KEYS.get(region),
            raster.belt(x, z).key(), raster.surface(x, z));
    }
}
