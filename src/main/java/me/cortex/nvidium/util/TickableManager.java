package me.cortex.nvidium.util;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

public class TickableManager {
   private static final Set<UploadingBufferStream> UPLOADERS = new LinkedHashSet<>();
   private static final Set<DownloadTaskStream> DOWNLOADERS = new LinkedHashSet<>();

   public static void register(UploadingBufferStream stream) {
      UPLOADERS.add(stream);
   }

   public static void register(DownloadTaskStream stream) {
      DOWNLOADERS.add(stream);
   }

   public static void remove(UploadingBufferStream stream) {
      UPLOADERS.remove(stream);
   }

   public static void remove(DownloadTaskStream stream) {
      DOWNLOADERS.remove(stream);
   }

   public static void TickAll() {
      Iterator<UploadingBufferStream> iterator = UPLOADERS.iterator();

      while(iterator.hasNext()) {
         iterator.next().tick();
      }

      Iterator<DownloadTaskStream> iterator1 = DOWNLOADERS.iterator();

      while(iterator1.hasNext()) {
         iterator1.next().tick();
      }

   }
}
