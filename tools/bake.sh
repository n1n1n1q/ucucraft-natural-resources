#!/bin/sh
# Bake the region/belt/surface raster from the worldgen jar that generated the world.
# Usage: tools/bake.sh <worldgen jar> <server dir with libraries/> [preset]
# Example: tools/bake.sh ~/sundered_sea_worldgen/dist/sundered-sea-26.4-0.9.6.jar \
#            ~/sundered_sea_worldgen/build/climate-095-server third_mega
set -eu
jar=$1; server=$2; preset=${3:-third_mega}
here=$(cd -- "$(dirname -- "$0")" && pwd)
java=${JAVA:-java}
# DataFixerUpper (for MapLayout's codec) and what it needs, from the server's libraries.
libs=$(find "$server/libraries" -name '*.jar' | tr '\n' ':')
[ -n "$libs" ] || { echo "no jars under $server/libraries" >&2; exit 1; }
regions=$(grep -o '"biome_keys": *\[[^]]*\]' "$here/../../ucucraft-map/world_data_meta.json" 2>/dev/null \
  | sed 's/.*\[//; s/\]//; s/[" ]//g' || true)
exec "$java" -Xmx4G -Dregions="$regions" -cp "$jar:$libs" "$here/BakeRaster.java" "$preset" \
  "$here/../src/main/resources/sundered-sea/$preset.raster"
