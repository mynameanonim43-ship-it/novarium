package me.cortex.nvidium.renderers;

import me.cortex.nvidium.gl.shader.Shader;
import me.cortex.nvidium.gl.shader.ShaderType;
import me.cortex.nvidium.sodiumCompat.ShaderLoader;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.NVMeshShader;

public class RegionRasterizer extends Phase {
   private final Shader shader = Shader.make()
         .addSource(ShaderType.MESH, ShaderLoader.parse(new ResourceLocation("novarium", "occlusion/region_raster/mesh.glsl")))
         .addSource(ShaderType.FRAGMENT, ShaderLoader.parse(new ResourceLocation("novarium", "occlusion/region_raster/fragment.frag")))
         .compile();

   public void raster(int regionCount) {
      this.shader.bind();
      NVMeshShader.glDrawMeshTasksNV(0, regionCount);
   }

   public void delete() {
      this.shader.delete();
   }
}
