# Testing and known bugs

This file feeds the repo's GitHub issues. Each `###` entry under **Known bugs** becomes a Bug issue, and each one under **To test** a Testing issue. After adding entries, run `python3 scripts/sync_issues.py <path to this checkout>` from [ucucraft/.github](https://github.com/ucucraft/.github). It opens the missing issues and writes their numbers after the headings. When an issue is closed, remove its entry.

## Known bugs

### Can't run on the current Fabric servers · #2

The Sundered Sea servers documented in the map repo run Fabric, and this Paper plugin can't load there. Moving to Paper means pregenerating every reachable chunk with the Fabric worldgen first, because Paper has no Sundered Sea generator. `tools/pregenerate.py` covers the authored rectangle but not the sea band past the edge.

- Decide whether the live world moves to Paper, and pregenerate the sea band too before switching.

## To test

### Which events each plant fires on Paper · #3

**Kind:** Needs testing · **Environment:** scratch Paper 26.4 server, fresh Sundered Sea world, raised `randomTickSpeed`

From the README's "Not yet verified on a live server":

- [ ] Every listed plant reaches the event the plugin listens to (bamboo and cave vines may fire `BlockGrowEvent` instead of `BlockSpreadEvent`)
- [ ] The sapling stage step is silent, and the sapling is still in place at `StructureGrowEvent`
- [ ] Dispenser bone meal fires `BlockFertilizeEvent`, so dispensers can't bypass the rule

### Growth rates at home, kindred and foreign spots · #4

**Kind:** Needs testing · **Environment:** as above

- [ ] Plant wheat, oak saplings and sugar cane at a native, a kindred and a foreign spot; after a fixed time, kindred has about 25% of the native growth and foreign none
- [ ] `/growth` names the right region, belt and verdicts at Heartland centre (X 312, Z −299)
- [ ] Bone meal in a denied spot is refused and not used up
- [ ] Mushrooms deeper than `surface-depth` grow normally
