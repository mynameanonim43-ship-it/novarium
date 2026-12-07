package me.cortex.nvidium.util;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongBidirectionalIterator;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongListIterator;
import it.unimi.dsi.fastutil.longs.LongRBTreeSet;
import java.util.Random;

public class SegmentedManager {
   public static final long SIZE_LIMIT = -1L;
   private final int ADDR_BITS = 34;
   private final int SIZE_BITS = 30;
   private final long SIZE_MSK = 1073741823L;
   private final long ADDR_MSK = 17179869183L;
   private final LongRBTreeSet FREE = new LongRBTreeSet();
   private final LongRBTreeSet TAKEN = new LongRBTreeSet();
   private long sizeLimit = Long.MAX_VALUE;
   private long totalSize;
   public boolean resized;

   public long getSize() {
      return this.totalSize;
   }

   public long alloc(int size) {
      if (size == 0) {
         throw new IllegalArgumentException();
      } else {
         LongBidirectionalIterator longbidirectionaliterator = this.FREE.iterator(((long)size << 34) - 1L);
         if (!longbidirectionaliterator.hasNext()) {
            this.resized = true;
            long j = this.totalSize;
            if (this.totalSize + (long)size > this.sizeLimit) {
               return -1L;
            } else {
               this.totalSize += (long)size;
               this.TAKEN.add(j << 30 | (long)size);
               return j;
            }
         } else {
            long i = longbidirectionaliterator.nextLong();
            longbidirectionaliterator.remove();
            if (i >>> 34 == (long)size) {
               this.TAKEN.add(i << 30 | i >>> 34);
            } else {
               this.TAKEN.add((i & 17179869183L) << 30 | (long)size);
               this.FREE.add((i >>> 34) - (long)size << 34 | (i & 17179869183L) + (long)size);
            }

            this.resized = false;
            return i & 17179869183L;
         }
      }
   }

   public int free(long addr) {
      addr &= 17179869183L;
      LongBidirectionalIterator longbidirectionaliterator = this.TAKEN.iterator(addr << 30);
      long i = longbidirectionaliterator.nextLong();
      if (i >> 30 != addr) {
         throw new IllegalStateException();
      } else {
         long j = i & 1073741823L;
         longbidirectionaliterator.remove();
         if (longbidirectionaliterator.hasPrevious()) {
            long k = longbidirectionaliterator.previousLong();
            long l = (k >>> 30) + (k & 1073741823L);
            if (l != addr) {
               long i1 = addr - l;
               this.FREE.remove(i1 << 34 | l);
               i = l << 30 | (i & 1073741823L) + i1;
            }

            longbidirectionaliterator.nextLong();
         } else if (!this.FREE.isEmpty() && this.FREE.remove(addr << 34)) {
            i = addr + j;
         }

         if (longbidirectionaliterator.hasNext()) {
            long j1 = longbidirectionaliterator.nextLong();
            long k1 = (i >>> 30) + (i & 1073741823L);
            if (k1 != j1 >>> 30) {
               long l1 = (j1 >>> 30) - k1;
               this.FREE.remove(l1 << 34 | k1);
               i = i & -1073741824L | (i & 1073741823L) + l1;
            }

            this.resized = false;
            i = i >>> 30 | i << 34;
            this.FREE.add(i);
            return (int)j;
         } else {
            this.resized = true;
            this.totalSize -= i & 1073741823L;
            return (int)j;
         }
      }
   }

   public boolean expand(long addr, int extra) {
      addr &= 17179869183L;
      LongBidirectionalIterator longbidirectionaliterator = this.TAKEN.iterator(addr << 30);
      if (!longbidirectionaliterator.hasNext()) {
         return false;
      } else {
         long i = longbidirectionaliterator.nextLong();
         if (i >> 30 != addr) {
            throw new IllegalStateException();
         } else {
            long j = i & -1073741824L | (i & 1073741823L) + (long)extra;
            this.resized = false;
            if (longbidirectionaliterator.hasNext()) {
               long k = longbidirectionaliterator.nextLong();
               long l = (i >>> 30) + (i & 1073741823L);
               long i1 = (k >>> 30) - l;
               if ((long)extra <= i1) {
                  this.FREE.remove(i1 << 34 | l);
                  longbidirectionaliterator.previousLong();
                  longbidirectionaliterator.previousLong();
                  longbidirectionaliterator.remove();
                  this.TAKEN.add(j);
                  if ((long)extra != i1) {
                     this.FREE.add(i1 - (long)extra << 34 | l + (long)extra);
                  }

                  return true;
               } else {
                  return false;
               }
            } else if (this.totalSize + (long)extra > this.sizeLimit) {
               return false;
            } else {
               longbidirectionaliterator.remove();
               this.TAKEN.add(j);
               this.totalSize += (long)extra;
               this.resized = true;
               return true;
            }
         }
      }
   }

   public long getSize(long addr) {
      addr &= 17179869183L;
      LongBidirectionalIterator longbidirectionaliterator = this.TAKEN.iterator(addr << 30);
      if (!longbidirectionaliterator.hasNext()) {
         throw new IllegalArgumentException();
      } else {
         long i = longbidirectionaliterator.nextLong();
         if (i >> 30 != addr) {
            throw new IllegalStateException();
         } else {
            return i & 1073741823L;
         }
      }
   }

   public static void main(String[] args) {
      for(int i = 0; i < 10000; ++i) {
         Random random = new Random((long)i);
         SegmentedManager segmentedmanager = new SegmentedManager();
         LongList longlist = new LongArrayList();

         for(int j = 0; j < 5000; ++j) {
            int k = random.nextInt(3);
            if (k != 0 && !longlist.isEmpty()) {
               if (k == 1) {
                  segmentedmanager.free(longlist.removeLong(random.nextInt(longlist.size())));
               } else {
                  segmentedmanager.expand(longlist.getLong(random.nextInt(longlist.size())), random.nextInt(10) + 1);
               }
            } else {
               long l = segmentedmanager.alloc(random.nextInt(1000) + 1);
               longlist.add(l);
            }
         }

         LongListIterator longlistiterator = longlist.iterator();

         while(longlistiterator.hasNext()) {
            long i1 = longlistiterator.next();
            segmentedmanager.free(i1);
         }

         if (segmentedmanager.getSize() != 0L) {
            System.out.println(i);
            return;
         }
      }

   }

   public void setLimit(long size) {
      this.sizeLimit = size;
   }
}
