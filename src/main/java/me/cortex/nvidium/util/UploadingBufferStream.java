package me.cortex.nvidium.util;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongListIterator;
import java.util.ArrayDeque;
import java.util.Deque;
import me.cortex.nvidium.gl.GlFence;
import me.cortex.nvidium.gl.RenderDevice;
import me.cortex.nvidium.gl.buffers.Buffer;
import me.cortex.nvidium.gl.buffers.PersistentClientMappedBuffer;
import org.lwjgl.opengl.ARBDirectStateAccess;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL42;

public class UploadingBufferStream {
   private final SegmentedManager allocationArena = new SegmentedManager();
   private final PersistentClientMappedBuffer uploadBuffer;
   private final Deque<UploadingBufferStream.UploadFrame> frames = new ArrayDeque<>();
   private final LongArrayList thisFrameAllocations = new LongArrayList();
   private final Deque<UploadingBufferStream.UploadData> uploadList = new ArrayDeque<>();
   private final LongArrayList flushList = new LongArrayList();
   private long caddr = -1L;
   private long offset = 0L;

   public UploadingBufferStream(RenderDevice device, long size) {
      this.allocationArena.setLimit(size);
      this.uploadBuffer = device.createClientMappedBuffer(size);
      TickableManager.register(this);
   }

   public long upload(Buffer buffer, long destOffset, long size) {
      if (size <= 2147483647L && size != 0L && size >= 0L) {
         if (destOffset < 0L) {
            throw new IllegalStateException();
         } else if (destOffset + size > buffer.getSize()) {
            throw new IllegalStateException();
         } else {
            long i;
            if (this.caddr != -1L && this.allocationArena.expand(this.caddr, (int)size)) {
               i = this.caddr + this.offset;
               this.offset += size;
            } else {
               this.caddr = this.allocationArena.alloc((int)size);
               if (this.caddr == -1L) {
                  this.commit();
                  int j = 10;

                  while(true) {
                     --j;
                     if (j == 0 || this.caddr != -1L) {
                        if (this.caddr == -1L) {
                           throw new IllegalStateException("Could not allocate memory segment big enough for upload even after force flush");
                        }
                        break;
                     }

                     GL11.glFinish();
                     this.tick();
                     this.caddr = this.allocationArena.alloc((int)size);
                  }
               }

               this.flushList.add(this.caddr);
               this.offset = size;
               i = this.caddr;
            }

            if (this.caddr + size > this.uploadBuffer.size) {
               throw new IllegalStateException();
            } else {
               this.uploadList.add(new UploadingBufferStream.UploadData(buffer, i, destOffset, size));
               return this.uploadBuffer.addr + i;
            }
         }
      } else {
         throw new IllegalArgumentException();
      }
   }

   public void commit() {
      LongListIterator longlistiterator = this.flushList.iterator();

      while(longlistiterator.hasNext()) {
         long i = longlistiterator.next();
         ARBDirectStateAccess.glFlushMappedNamedBufferRange(this.uploadBuffer.getId(), i, this.allocationArena.getSize(i));
         this.thisFrameAllocations.add(i);
      }

      this.flushList.clear();
      GL42.glMemoryBarrier(16384);

      for(UploadingBufferStream.UploadData uploadingbufferstream$uploaddata : this.uploadList) {
         ARBDirectStateAccess.glCopyNamedBufferSubData(this.uploadBuffer.getId(), uploadingbufferstream$uploaddata.target.getId(), uploadingbufferstream$uploaddata.uploadOffset, uploadingbufferstream$uploaddata.targetOffset, uploadingbufferstream$uploaddata.size);
      }

      this.uploadList.clear();
      GL42.glMemoryBarrier(512);
      this.caddr = -1L;
      this.offset = 0L;
   }

   public void tick() {
      this.commit();
      if (!this.thisFrameAllocations.isEmpty()) {
         this.frames.add(new UploadingBufferStream.UploadFrame(new GlFence(), new LongArrayList(this.thisFrameAllocations)));
         this.thisFrameAllocations.clear();
      }

      while(!this.frames.isEmpty() && (this.frames.peek()).fence.signaled()) {
         UploadingBufferStream.UploadFrame uploadingbufferstream$uploadframe = this.frames.pop();
         uploadingbufferstream$uploadframe.allocations.forEach(this.allocationArena::free);
         uploadingbufferstream$uploadframe.fence.free();
      }

   }

   public void delete() {
      TickableManager.remove(this);
      this.uploadBuffer.delete();
      this.frames.forEach((frame) -> {
         frame.fence.free();
      });
   }

   private static record UploadData(Buffer target, long uploadOffset, long targetOffset, long size) {
   }

   private static record UploadFrame(GlFence fence, LongArrayList allocations) {
   }
}
