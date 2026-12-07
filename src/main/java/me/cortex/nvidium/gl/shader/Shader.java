package me.cortex.nvidium.gl.shader;

import java.util.HashMap;
import java.util.Map;
import me.cortex.nvidium.gl.GlObject;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL20C;

public class Shader extends GlObject {
   private Shader(int program) {
      super(program);
   }

   public static Shader.Builder make(IShaderProcessor processor) {
      return new Shader.Builder(processor);
   }

   public static Shader.Builder make() {
      return new Shader.Builder((aa, source) -> {
         return source;
      });
   }

   public void bind() {
      GL20.glUseProgram(this.id);
   }

   public void delete() {
      super.free0();
      GL20.glDeleteProgram(this.id);
   }

   public void free() {
      this.delete();
   }

   public static class Builder {
      private final Map<ShaderType, String> sources = new HashMap<>();
      private final IShaderProcessor processor;

      private Builder(IShaderProcessor processor) {
         this.processor = processor;
      }

      public Shader.Builder addSource(ShaderType type, String source) {
         this.sources.put(type, this.processor.process(type, source));
         return this;
      }

      public Shader compile() {
         int i = GL20C.glCreateProgram();
         int[] aint = this.sources.entrySet().stream().mapToInt((a) -> {
            return createShader(a.getKey(), a.getValue());
         }).toArray();

         for(int j : aint) {
            GL20C.glAttachShader(i, j);
         }

         GL20C.glLinkProgram(i);

         for(int k : aint) {
            GL20C.glDetachShader(i, k);
            GL20C.glDeleteShader(k);
         }

         printProgramLinkLog(i);
         verifyProgramLinked(i);
         return new Shader(i);
      }

      private static void printProgramLinkLog(int program) {
         String s = GL20C.glGetProgramInfoLog(program);
         if (!s.isEmpty()) {
            System.err.println(s);
         }

      }

      private static void verifyProgramLinked(int program) {
         int i = GL20C.glGetProgrami(program, 35714);
         if (i != 1) {
            throw new RuntimeException("Shader program linking failed, see log for details");
         }
      }

      private static int createShader(ShaderType type, String src) {
         int i = GL20C.glCreateShader(type.gl);
         GL20C.glShaderSource(i, src);
         GL20C.glCompileShader(i);
         String s = GL20C.glGetShaderInfoLog(i);
         if (!s.isEmpty()) {
            System.err.println(s);
         }

         int j = GL20C.glGetShaderi(i, 35713);
         if (j != 1) {
            GL20C.glDeleteShader(i);
            throw new RuntimeException("Shader compilation failed, see log for details");
         } else {
            return i;
         }
      }
   }
}
