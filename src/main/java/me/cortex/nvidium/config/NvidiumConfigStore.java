package me.cortex.nvidium.config;

import me.cortex.nvidium.Nvidium;
import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;

public class NvidiumConfigStore implements OptionStorage<NvidiumConfig> {
   private final NvidiumConfig config;

   public NvidiumConfigStore() {
      this.config = Nvidium.config;
   }

   public NvidiumConfig getData() {
      return this.config;
   }

   public void save() {
      this.config.save();
   }
}
