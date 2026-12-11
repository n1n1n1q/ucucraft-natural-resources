package net.ucucraft.naturalresources;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/**
 * Region, climate belt and surface height of the Sundered Sea per 4 × 4 block column, baked
 * from the worldgen mod by tools/BakeRaster.java. Each cell packs region (6 bits), belt
 * (3 bits) and surface height in 3-block steps (7 bits).
 */
public final class Raster {
    private static final int MAGIC = 0x4E525253, FORMAT = 1;
    /** Water with no land nearby: belt rule only. */
    public static final int NONE = 62;
    /** Past the authored map and its sea band: vanilla growth. */
    public static final int OUTSIDE = 63;

    private final String worldgenVersion, preset;
    private final int cell, x0, z0, width, height;
    private final short[] cells;

    private Raster(String worldgenVersion, String preset, int cell, int x0, int z0, int width, int height, short[] cells) {
        this.worldgenVersion = worldgenVersion;
        this.preset = preset;
        this.cell = cell;
        this.x0 = x0;
        this.z0 = z0;
        this.width = width;
        this.height = height;
        this.cells = cells;
    }

    public static Raster read(InputStream raw) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw, 1 << 16), 1 << 16))) {
            if (in.readInt() != MAGIC) throw new IOException("not a natural resources raster");
            int format = in.readInt();
            if (format != FORMAT) throw new IOException("unsupported raster format " + format);
            String version = in.readUTF(), preset = in.readUTF();
            int cell = in.readInt(), x0 = in.readInt(), z0 = in.readInt(), width = in.readInt(), height = in.readInt();
            if (cell <= 0 || width <= 0 || height <= 0 || (long) width * height > 64_000_000L)
                throw new IOException("bad raster dimensions");
            short[] cells = new short[width * height];
            for (int i = 0; i < cells.length; i++) cells[i] = in.readShort();
            if (in.read() != -1) throw new IOException("trailing raster data");
            return new Raster(version, preset, cell, x0, z0, width, height, cells);
        }
    }

    private int code(int x, int z) {
        int col = Math.floorDiv(x - x0, cell), row = Math.floorDiv(z - z0, cell);
        if (col < 0 || row < 0 || col >= width || row >= height) return OUTSIDE;
        return cells[row * width + col] & 0xffff;
    }

    /** Region index (0..31), {@link #NONE} or {@link #OUTSIDE}. */
    public int region(int x, int z) {
        return code(x, z) & 63;
    }

    public Belt belt(int x, int z) {
        return Belt.values()[code(x, z) >> 6 & 7];
    }

    /** Approximate surface height of the generated terrain (open water: sea floor). */
    public int surface(int x, int z) {
        return (code(x, z) >> 9) * 3 - 64;
    }

    public String worldgenVersion() {
        return worldgenVersion;
    }

    public String preset() {
        return preset;
    }
}
