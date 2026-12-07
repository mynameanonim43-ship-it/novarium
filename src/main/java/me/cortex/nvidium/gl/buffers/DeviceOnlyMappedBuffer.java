package me.cortex.nvidium.gl.buffers;

import me.cortex.nvidium.gl.GlObject;
import org.lwjgl.opengl.ARBDirectStateAccess;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.NVShaderBufferLoad;

public class DeviceOnlyMappedBuffer extends GlObject implements IDeviceMappedBuffer {
   public final long size;
   public final long addr;

   public DeviceOnlyMappedBuffer(long size) {
      super(ARBDirectStateAccess.glCreateBuffers());
      this.size = size;
      ARBDirectStateAccess.glNamedBufferStorage(this.id, size, 0);
      long[] along = new long[1];
      NVShaderBufferLoad.glGetNamedBufferParameterui64vNV(this.id, 36637, along);
      NVShaderBufferLoad.glMakeNamedBufferResidentNV(this.id, 35002);
      this.addr = along[0];
      if (this.addr == 0L) {
         throw new IllegalStateException();
      }
   }

   public void delete() {
      super.free0();
      NVShaderBufferLoad.glMakeNamedBufferNonResidentNV(this.id);
      GL15C.glDeleteBuffers(this.id);
   }

   public long getDeviceAddress() {
      return this.addr;
   }

   public void free() {
      this.delete();
   }

   public long getSize() {
      return this.size;
   }
}
