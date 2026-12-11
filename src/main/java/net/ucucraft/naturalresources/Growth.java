package net.ucucraft.naturalresources;

/** How a plant grows at a spot. */
public enum Growth {
    /** Vanilla speed; bone meal works. */
    NATIVE,
    /** A share of growth ticks; bone meal works as often. */
    KINDRED,
    /** No growth; bone meal fails. */
    BLOCKED
}
