package me.cortex.nvidium.gl;

import me.cortex.nvidium.gl.buffers.Buffer;
import me.cortex.nvidium.gl.buffers.DeviceOnlyMappedBuffer;
import me.cortex.nvidium.gl.buffers.IClientMappedBuffer;
import me.cortex.nvidium.gl.buffers.IDeviceMappedBuffer;
import me.cortex.nvidium.gl.buffers.PersistentClientMappedBuffer;
import me.cortex.nvidium.gl.buffers.PersistentSparseAddressableBuffer;
import org.lwjgl.opengl.ARBDirectStateAccess;
import org.lwjgl.opengl.GL42C;

public class RenderDevice {
   public PersistentClientMappedBuffer createClientMappedBuffer(long size) {
      return new PersistentClientMappedBuffer(size);
   }

   public void flush(IClientMappedBuffer buffer, long offset, int size) {
      int i = ((GlObject)buffer).getId();
      ARBDirectStateAccess.glFlushMappedNamedBufferRange(i, offset, (long)size);
   }

   public void barrier(int flags) {
      GL42C.glMemoryBarrier(flags);
   }

   public void copyBuffer(Buffer src, Buffer dst, long srcOffset, long dstOffset, long size) {
      ARBDirectStateAccess.glCopyNamedBufferSubData(((GlObject)src).getId(), ((GlObject)dst).getId(), srcOffset, dstOffset, size);
   }

   public PersistentSparseAddressableBuffer createSparseBuffer(long totalSize) {
      return new PersistentSparseAddressableBuffer(totalSize);
   }

   public IDeviceMappedBuffer createDeviceOnlyMappedBuffer(long size) {
      return new DeviceOnlyMappedBuffer(size);
   }
}
