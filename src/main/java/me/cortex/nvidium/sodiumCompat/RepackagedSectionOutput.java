package me.cortex.nvidium.sodiumCompat;

import me.jellysquid.mods.sodium.client.util.NativeBuffer;
import org.joml.Vector3i;

public record RepackagedSectionOutput(int quads, NativeBuffer geometry, short[] offsets, Vector3i min, Vector3i size) {
   public void delete() {
      this.geometry.free();
   }
}
