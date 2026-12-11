import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.IntStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipFile;

/**
 * Bakes the Sundered Sea region, climate belt and surface height into a raster that the
 * Paper plugin reads. It calls the worldgen mod's own lookup classes, so run it with the
 * worldgen jar that generated the world (see tools/bake.sh).
 *
 * Usage: java -cp <worldgen jar>:<datafixerupper jar> tools/BakeRaster.java <preset> <out>
 * Presets: third_mega (deployed), quarter_mega, half_mega, mega.
 */
public final class BakeRaster {
    static final int CELL = 4, MAGIC = 0x4E525253, FORMAT = 1;
    static final int NONE = 62, OUTSIDE = 63;
    static final double[] BELT_EDGES = {.12, .22, .32, .42, .58, .68, .80};
    static final String[] BELTS = {"polar", "subarctic", "boreal", "cool_temperate", "temperate",
        "warm_temperate", "subtropical", "tropical"};
    /** Water cells take the region of land within this many cells, so shore farms keep theirs. */
    static final int SHORE_FILL = 4;

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("usage: BakeRaster <preset> <out>");
        int divisor = switch (args[0]) {
            case "third_mega" -> 3; case "quarter_mega" -> 4; case "half_mega" -> 2; case "mega" -> 1;
            default -> throw new IllegalArgumentException("unknown preset " + args[0]);
        };
        boolean mega = true;
        String version = worldgenVersion();

        // World blocks where MapLayout.weight is 1: the map rectangle plus its sea band.
        int band = sea.MapLayout.SEA_BAND + CELL;
        int x0 = Math.floorDiv(Math.floorDiv(sea.TerrainMap.X0, divisor) - band, CELL) * CELL;
        int z0 = Math.floorDiv(Math.floorDiv(sea.TerrainMap.Z0, divisor) - band, CELL) * CELL;
        int x1 = Math.floorDiv(sea.TerrainMap.X0 + sea.TerrainMap.WIDTH * 16, divisor) + band;
        int z1 = Math.floorDiv(sea.TerrainMap.Z0 + sea.TerrainMap.HEIGHT * 16, divisor) + band;
        int width = Math.ceilDiv(x1 - x0, CELL), height = Math.ceilDiv(z1 - z0, CELL);
        System.out.printf("worldgen %s, preset %s, cells %d x %d from (%d, %d)%n",
            version, args[0], width, height, x0, z0);

        byte[] region = new byte[width * height], belt = new byte[width * height];
        short[] surface = new short[width * height];
        long start = System.nanoTime();
        IntStream.range(0, height).parallel().forEach(row -> {
            for (int col = 0; col < width; col++) {
                int i = row * width + col, x = x0 + col * CELL + CELL / 2, z = z0 + row * CELL + CELL / 2;
                if (sea.MapLayout.weight(x, z, divisor) < 1) { region[i] = OUTSIDE; continue; }
                int mx = sea.MapLayout.mapX(x, z, divisor), mz = sea.MapLayout.mapZ(x, z, divisor);
                float base = sea.MapLayout.baseHeight(x, z, mega, divisor);
                boolean land = base >= 62.5f;
                region[i] = (byte) (land ? sea.TerrainMap.biome(mx, mz) : NONE);
                belt[i] = (byte) belt(sea.MapClimate.heat(mx, mz, sea.TerrainMap.height(mx, mz)));
                surface[i] = (short) Math.round(land ? sea.MapLayout.height(x, z, mega, divisor) : base);
            }
        });
        System.out.printf("sampled in %.1f s%n", (System.nanoTime() - start) / 1e9);
        int filled = shoreFill(region, width, height);
        System.out.printf("shore fill gave %d water cells a region%n", filled);

        Path out = Path.of(args[1]);
        Files.createDirectories(out.toAbsolutePath().getParent());
        try (var data = new DataOutputStream(new BufferedOutputStream(
                new GZIPOutputStream(Files.newOutputStream(out), 1 << 16)))) {
            data.writeInt(MAGIC); data.writeInt(FORMAT);
            data.writeUTF(version); data.writeUTF(args[0]);
            data.writeInt(CELL); data.writeInt(x0); data.writeInt(z0); data.writeInt(width); data.writeInt(height);
            for (int i = 0; i < region.length; i++) {
                int y = Math.clamp((surface[i] + 64) / 3, 0, 127);
                data.writeShort(region[i] & 63 | (belt[i] & 7) << 6 | y << 9);
            }
        }
        System.out.printf("wrote %s (%d bytes)%n", out, Files.size(out));
        report(region, belt, width, height, x0, z0);
    }

    static int belt(double heat) {
        int b = 0;
        while (b < BELT_EDGES.length && heat >= BELT_EDGES[b]) b++;
        return b;
    }

    /** Breadth-first spread of land regions into water, at most SHORE_FILL cells. */
    static int shoreFill(byte[] region, int width, int height) {
        int[] frontier = IntStream.range(0, region.length).filter(i -> region[i] < NONE).toArray();
        int filled = 0;
        for (int step = 0; step < SHORE_FILL; step++) {
            int[] next = new int[frontier.length * 4];
            int n = 0;
            byte[] snapshot = region.clone();
            for (int i : frontier) {
                int col = i % width, row = i / width;
                int[] around = {col > 0 ? i - 1 : -1, col < width - 1 ? i + 1 : -1,
                    row > 0 ? i - width : -1, row < height - 1 ? i + width : -1};
                for (int j : around)
                    if (j >= 0 && region[j] == NONE) { region[j] = snapshot[i]; next[n++] = j; filled++; }
            }
            frontier = Arrays.copyOf(next, n);
        }
        return filled;
    }

    /** Land share by belt per region, to compare with LIVING_RESOURCES_HANDOFF.md, plus spot checks. */
    static void report(byte[] region, byte[] belt, int width, int height, int x0, int z0) throws IOException {
        String[] keys = regionKeys();
        long[][] counts = new long[32][8];
        // Every 16 blocks, as the handoff measured.
        for (int row = 0; row < height; row += 4) for (int col = 0; col < width; col += 4) {
            int i = row * width + col;
            if (region[i] < 32) counts[region[i]][belt[i]]++;
        }
        System.out.println("region: land share by belt (>=5%)");
        for (int r = 0; r < 32; r++) {
            long total = Arrays.stream(counts[r]).sum();
            var line = new StringBuilder(String.format("  %-12s", keys[r]));
            for (int b = 0; b < 8; b++) if (total > 0 && counts[r][b] * 20 >= total)
                line.append(String.format(" %s %d%%", BELTS[b], Math.round(100.0 * counts[r][b] / total)));
            System.out.println(line);
        }
    }

    static String[] regionKeys() throws IOException {
        var keys = new String[32];
        Arrays.setAll(keys, i -> "region" + i);
        try (var in = BakeRaster.class.getResourceAsStream("/regions.txt")) {
            if (in != null) {
                var list = new String(in.readAllBytes()).lines().toList();
                for (int i = 0; i < list.size() && i < 32; i++) keys[i] = list.get(i);
            }
        }
        String fromEnv = System.getProperty("regions");
        if (fromEnv != null) {
            var list = fromEnv.split(",");
            for (int i = 0; i < list.length && i < 32; i++) keys[i] = list[i];
        }
        return keys;
    }

    static String worldgenVersion() {
        try {
            var url = sea.TerrainMap.class.getProtectionDomain().getCodeSource().getLocation();
            try (var zip = new ZipFile(new File(url.toURI()))) {
                var entry = zip.getEntry("fabric.mod.json");
                if (entry == null) return "unknown";
                var json = new String(zip.getInputStream(entry).readAllBytes());
                var m = java.util.regex.Pattern.compile("\"version\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
                return m.find() ? m.group(1) : "unknown";
            }
        } catch (Exception e) {
            return "unknown";
        }
    }
}
