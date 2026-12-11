package net.ucucraft.naturalresources;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Directional;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.StructureGrowEvent;

/**
 * Applies the growth rules.
 *
 * <ul>
 * <li>Random-tick growth (BlockGrowEvent, BlockSpreadEvent): kindred spots let a share of
 *     ticks through, blocked spots none.</li>
 * <li>Saplings (StructureGrowEvent): a sapling takes two growth ticks (stage, then tree), so
 *     the tree attempt passes with s/(2−s), which makes the whole wait 1/s times as long.</li>
 * <li>Bone meal (BlockFertilizeEvent): decided once per use. The grow and tree events it
 *     triggers are let through and the fertilize event keeps or reverts them all. On grass
 *     only the ruled flowers it places are thinned.</li>
 * </ul>
 */
public final class GrowthListener implements Listener {
    /** Bone meal reach around the used block: bamboo, kelp and trees grow beyond it. */
    private static final int REACH_XZ = 8, REACH_Y = 32;

    private final Supplier<Rules> rules;
    private final List<long[]> bonemeal = new ArrayList<>();
    private World bonemealWorld;

    public GrowthListener(Supplier<Rules> rules) {
        this.rules = rules;
    }

    // Bone meal context, so its grow events are not also thinned as random ticks.

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getItem() != null && event.getItem().getType() == Material.BONE_MEAL)
            markBonemeal(event.getClickedBlock());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDispense(BlockDispenseEvent event) {
        if (event.getItem().getType() == Material.BONE_MEAL && event.getBlock().getBlockData() instanceof Directional d)
            markBonemeal(event.getBlock().getRelative(d.getFacing()));
    }

    private void markBonemeal(Block block) {
        long tick = Bukkit.getCurrentTick();
        bonemeal.removeIf(m -> m[0] != tick);
        if (!block.getWorld().equals(bonemealWorld)) bonemeal.clear();
        bonemealWorld = block.getWorld();
        bonemeal.add(new long[]{tick, block.getX(), block.getY(), block.getZ()});
    }

    private boolean fromBonemeal(Block block) {
        if (bonemeal.isEmpty() || !block.getWorld().equals(bonemealWorld)) return false;
        long tick = Bukkit.getCurrentTick();
        for (long[] m : bonemeal)
            if (m[0] == tick && Math.abs(block.getX() - m[1]) <= REACH_XZ
                    && Math.abs(block.getY() - m[2]) <= REACH_Y && Math.abs(block.getZ() - m[3]) <= REACH_XZ)
                return true;
        return false;
    }

    // Random ticks

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onGrow(BlockGrowEvent event) {
        if (tickDenied(event.getBlock(), event.getNewState().getType(), event.getBlock().getType()))
            event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        if (tickDenied(event.getBlock(), event.getNewState().getType(), event.getSource().getType()))
            event.setCancelled(true);
    }

    private boolean tickDenied(Block block, Material grown, Material source) {
        Rules r = rules.get();
        if (!r.governs(block.getWorld()) || fromBonemeal(block)) return false;
        Plant plant = r.plant(grown);
        if (plant == null) plant = r.plant(source);
        if (plant == null) return false;
        return denied(r.growth(plant, block), r.kindredSpeed());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTree(StructureGrowEvent event) {
        Block at = event.getLocation().getBlock();
        Rules r = rules.get();
        if (event.isFromBonemeal() || !r.governs(at.getWorld()) || fromBonemeal(at)) return;
        Plant plant = r.plant(at.getType());
        if (plant == null) return;
        double s = r.kindredSpeed();
        if (denied(r.growth(plant, at), s / (2 - s))) event.setCancelled(true);
    }

    // Bone meal

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent event) {
        Rules r = rules.get();
        Block block = event.getBlock();
        if (!r.governs(block.getWorld())) return;
        Plant plant = r.plant(block.getType());
        if (plant != null) {
            if (denied(r.growth(plant, block), r.kindredSpeed())) event.setCancelled(true);
            return;
        }
        // Grass and similar: drop the ruled flowers that may not grow where they land.
        boolean thinned = event.getBlocks().removeIf(state -> {
            Plant placed = r.plant(state.getType());
            return placed != null && denied(r.growth(placed, state.getX(), state.getY(), state.getZ()), r.kindredSpeed());
        });
        if (thinned && event.getBlocks().isEmpty()) event.setCancelled(true);
    }

    private static boolean denied(Growth growth, double share) {
        return switch (growth) {
            case NATIVE -> false;
            case KINDRED -> ThreadLocalRandom.current().nextDouble() >= share;
            case BLOCKED -> true;
        };
    }
}
