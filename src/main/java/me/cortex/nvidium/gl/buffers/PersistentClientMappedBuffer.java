package me.cortex.nvidium.gl.buffers;

import me.cortex.nvidium.gl.GlObject;
import org.lwjgl.opengl.ARBDirectStateAccess;
import org.lwjgl.opengl.GL30C;

public class PersistentClientMappedBuffer extends GlObject implements IClientMappedBuffer {
   public final long addr;
   public final long size;

   public PersistentClientMappedBuffer(long size) {
      super(ARBDirectStateAccess.glCreateBuffers());
      this.size = size;
      ARBDirectStateAccess.glNamedBufferStorage(this.id, size, 578);
      this.addr = ARBDirectStateAccess.nglMapNamedBufferRange(this.id, 0L, size, 114);
   }

   public long clientAddress() {
      return this.addr;
   }

   public void delete() {
      super.free0();
      ARBDirectStateAccess.glUnmapNamedBuffer(this.id);
      GL30C.glDeleteBuffers(this.id);
   }

   public void free() {
      this.delete();
   }

   public long getSize() {
      return this.size;
   }
}
