package net.ucucraft.naturalresources;

import java.util.Locale;

/** Climate belts by heat, cold to hot, as in the worldgen's MapClimate. */
public enum Belt {
    POLAR, SUBARCTIC, BOREAL, COOL_TEMPERATE, TEMPERATE, WARM_TEMPERATE, SUBTROPICAL, TROPICAL;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String displayName() {
        return key().replace('_', ' ');
    }
}
