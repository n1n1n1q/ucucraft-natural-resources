package net.ucucraft.naturalresources;

import java.util.Set;

/**
 * A growth rule from the config.
 *
 * @param regions     home region indices; empty means the belts are home
 * @param belts       home climate belts
 * @param foreign     growth outside the home belts: BLOCKED or KINDRED
 * @param surfaceOnly whether the rule lapses deep below the map surface
 */
public record Plant(String key, Set<Integer> regions, Set<Belt> belts, Growth foreign, boolean surfaceOnly) {}
