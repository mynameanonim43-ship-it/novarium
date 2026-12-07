package me.cortex.nvidium.util;

import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.gl.RenderDevice;
import me.cortex.nvidium.gl.buffers.IDeviceMappedBuffer;
import me.cortex.nvidium.gl.buffers.PersistentSparseAddressableBuffer;

public class BufferArena {
   SegmentedManager segments = new SegmentedManager();
   private final RenderDevice device;
   public final IDeviceMappedBuffer buffer;
   private long totalQuads;
   private final int vertexFormatSize;
   private final long memory_size;

   public BufferArena(RenderDevice device, long memory, int vertexFormatSize) {
      this.device = device;
      this.vertexFormatSize = vertexFormatSize;
      this.memory_size = memory;
      if (Nvidium.SUPPORTS_PERSISTENT_SPARSE_ADDRESSABLE_BUFFER) {
         this.buffer = device.createSparseBuffer(80000000000L);
      } else {
         this.buffer = device.createDeviceOnlyMappedBuffer(memory);
         this.segments.setLimit(memory / (4L * (long)this.vertexFormatSize));
      }

      this.allocQuads(1);
   }

   public int allocQuads(int quadCount) {
      this.totalQuads += (long)quadCount;
      int i = (int)this.segments.alloc(quadCount);
      if ((long)i == -1L) {
         return i;
      } else {
         IDeviceMappedBuffer idevicemappedbuffer = this.buffer;
         if (idevicemappedbuffer instanceof PersistentSparseAddressableBuffer) {
            PersistentSparseAddressableBuffer persistentsparseaddressablebuffer = (PersistentSparseAddressableBuffer)idevicemappedbuffer;
            persistentsparseaddressablebuffer.ensureAllocated(Integer.toUnsignedLong(i) * 4L * (long)this.vertexFormatSize, (long)quadCount * 4L * (long)this.vertexFormatSize);
         }

         return i;
      }
   }

   public void free(int addr) {
      int i = this.segments.free((long)addr);
      this.totalQuads -= (long)i;
      IDeviceMappedBuffer idevicemappedbuffer = this.buffer;
      if (idevicemappedbuffer instanceof PersistentSparseAddressableBuffer persistentsparseaddressablebuffer) {
         persistentsparseaddressablebuffer.deallocate(Integer.toUnsignedLong(addr) * 4L * (long)this.vertexFormatSize, (long)i * 4L * (long)this.vertexFormatSize);
      }

   }

   public long upload(UploadingBufferStream stream, int addr) {
      return stream.upload(this.buffer, Integer.toUnsignedLong(addr) * 4L * (long)this.vertexFormatSize, (long)((int)this.segments.getSize((long)addr) * 4 * this.vertexFormatSize));
   }

   public void delete() {
      this.buffer.delete();
   }

   public int getAllocatedMB() {
      IDeviceMappedBuffer idevicemappedbuffer = this.buffer;
      if (idevicemappedbuffer instanceof PersistentSparseAddressableBuffer persistentsparseaddressablebuffer) {
         return (int)((long)persistentsparseaddressablebuffer.getPagesCommitted() * 1048576L / 1048576L);
      } else {
         return (int)(this.memory_size / 1048576L);
      }
   }

   public int getUsedMB() {
      return (int)(this.totalQuads * (long)this.vertexFormatSize * 4L / 1048576L);
   }

   public long getMemoryUsed() {
      IDeviceMappedBuffer idevicemappedbuffer = this.buffer;
      if (idevicemappedbuffer instanceof PersistentSparseAddressableBuffer persistentsparseaddressablebuffer) {
         return (long)persistentsparseaddressablebuffer.getPagesCommitted() * 1048576L;
      } else {
         return this.memory_size;
      }
   }

   public float getFragmentation() {
      long i = this.totalQuads * (long)this.vertexFormatSize * 4L;
      return (float)((double)i / (double)this.getMemoryUsed());
   }

   public boolean canReuse(int addr, int quads) {
      return this.segments.getSize((long)addr) == (long)quads;
   }
}
