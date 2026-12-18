package net.ucucraft.naturalresources;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RulesTest {
    static Raster raster;
    static YamlConfiguration config;
    static Rules rules;

    @BeforeAll
    static void load() throws Exception {
        raster = Raster.read(RulesTest.class.getResourceAsStream("/sundered-sea/third_mega.raster"));
        config = YamlConfiguration.loadConfiguration(new InputStreamReader(
            RulesTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        rules = Rules.load(config, raster, Logger.getLogger("test"), name -> true);
    }

    static int region(String key) {
        return Regions.KEYS.indexOf(key);
    }

    /** First land cell (every 16 blocks) matching a region and belt, as {x, z}. */
    static int[] find(int region, Belt belt) {
        for (int z = -4096; z < 4096; z += 16)
            for (int x = -5460; x < 8190; x += 16)
                if (raster.region(x, z) == region && raster.belt(x, z) == belt && raster.surface(x, z) >= 63)
                    return new int[]{x, z};
        return fail("no " + belt + " cell in region " + region);
    }

    static int[] findBelt(Belt belt, boolean land) {
        for (int z = -4096; z < 4096; z += 16)
            for (int x = -5460; x < 8190; x += 16) {
                int r = raster.region(x, z);
                if ((land ? r < 32 : r == Raster.NONE) && raster.belt(x, z) == belt) return new int[]{x, z};
            }
        return fail("no " + belt + (land ? " land" : " open sea"));
    }

    @Test
    void heartlandCentreFromHandoff() {
        assertEquals(region("heartland"), raster.region(312, -299));
        assertEquals(Belt.TEMPERATE, raster.belt(312, -299));
        assertEquals("0.9.7", raster.worldgenVersion());
        assertEquals("third_mega", raster.preset());
    }

    @Test
    void configParsesEveryPlant() {
        assertEquals(28, rules.plants().size());
        assertNotNull(rules.plant("wheat"));
        assertEquals("pumpkins", rules.plant("pumpkin").key());
        assertEquals("oak", rules.plant("oak_sapling").key());
        assertNull(rules.plant("nether_wart"));
    }

    @Test
    void wheatNativeKindredBlocked() {
        Plant wheat = rules.plant("wheat");
        assertEquals(Growth.NATIVE, rules.growth(wheat, 312, 80, -299));
        int[] kindred = find(region("westwood"), Belt.TEMPERATE);
        assertEquals(Growth.KINDRED, rules.growth(wheat, kindred[0], 80, kindred[1]));
        int[] foreign = find(region("pyre"), Belt.TROPICAL);
        assertEquals(Growth.BLOCKED, rules.growth(wheat, foreign[0], 80, foreign[1]));
    }

    @Test
    void beyondTheMapIsVanilla() {
        Plant wheat = rules.plant("wheat");
        assertEquals(Raster.OUTSIDE, raster.region(20000, 0));
        assertEquals(Growth.NATIVE, rules.growth(wheat, 20000, 80, 0));
        assertEquals(Growth.NATIVE, rules.growth(wheat, 0, 80, 30000));
    }

    @Test
    void kelpFollowsBeltsOnly() {
        Plant kelp = rules.plant("kelp");
        int[] cold = findBelt(Belt.POLAR, false), hot = findBelt(Belt.TROPICAL, false);
        assertEquals(Growth.NATIVE, rules.growth(kelp, cold[0], 40, cold[1]));
        assertEquals(Growth.BLOCKED, rules.growth(kelp, hot[0], 40, hot[1]));
    }

    @Test
    void mushroomsOnlyRuledNearTheSurface() {
        Plant mushrooms = rules.plant("red_mushroom");
        int[] at = find(region("pyre"), Belt.TROPICAL);
        int surface = raster.surface(at[0], at[1]);
        assertEquals(Growth.BLOCKED, rules.growth(mushrooms, at[0], surface + 1, at[1]));
        assertEquals(Growth.NATIVE, rules.growth(mushrooms, at[0], surface - 30, at[1]));
    }

    @Test
    void oakForeignIsConfigurable() {
        int[] at = find(region("pyre"), Belt.TROPICAL);
        Plant oak = rules.plant("oak_sapling");
        assertEquals(Growth.BLOCKED, rules.growth(oak, at[0], 80, at[1]));
        var changed = YamlConfiguration.loadConfiguration(new java.io.StringReader(config.saveToString()));
        changed.set("plants.oak.foreign", "kindred");
        var kindred = Rules.load(changed, raster, Logger.getLogger("test"), name -> true);
        assertEquals(Growth.KINDRED, kindred.growth(kindred.plant("oak_sapling"), at[0], 80, at[1]));
        int[] westwood = find(region("westwood"), Belt.TEMPERATE);
        assertEquals(Growth.NATIVE, kindred.growth(kindred.plant("oak_sapling"), westwood[0], 80, westwood[1]));
    }
}
