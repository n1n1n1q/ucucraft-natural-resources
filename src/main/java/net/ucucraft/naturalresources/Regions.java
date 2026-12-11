package net.ucucraft.naturalresources;

import java.util.List;

/** Region keys in worldgen index order (ucucraft-map world_data_meta.json biome_keys). */
public final class Regions {
    public static final List<String> KEYS = List.of("heartland", "westwood", "stormcrown", "blackmere",
        "silverbirch", "glacier", "snowpine", "shiverfjord", "sunscar", "dunesea", "emberleaf", "deepeye",
        "rustreach", "marblehold", "beryl", "verdigris", "wreckers", "whisperdeep", "lanternport", "kharadun",
        "breezespire", "aurum", "pyre", "verdhollow", "coralmere", "palehollow", "geodehaven", "mirewood",
        "mooshroom", "starfall", "floes", "skerry");
    private static final List<String> NAMES = List.of("Heartland", "Westwood", "Stormcrown", "Blackmere",
        "Silverbirch", "Glacier", "Snowpine", "Shiverfjord", "Sunscar", "Dunesea", "Emberleaf", "Deepeye",
        "Rustreach", "Marblehold", "Beryl", "Verdigris", "Wreckers", "Whisperdeep", "Lanternport", "Kharadun",
        "Breezespire", "Aurum", "Pyre", "Verdhollow", "Coralmere", "Pale Hollow", "Geodehaven", "Mirewood",
        "Mooshroom", "Starfall", "Floes", "Skerry");

    private Regions() {}

    public static String name(int region) {
        if (region == Raster.NONE) return "open sea";
        if (region == Raster.OUTSIDE) return "beyond the map";
        return NAMES.get(region);
    }
}
