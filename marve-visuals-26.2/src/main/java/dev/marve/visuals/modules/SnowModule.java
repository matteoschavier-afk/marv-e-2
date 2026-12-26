package dev.marve.visuals.modules;

import dev.marve.visuals.api.*;
import dev.marve.visuals.core.*;
import dev.marve.visuals.core.Module;
import dev.marve.visuals.util.*;

public class SnowModule extends Module {
   private final Setting.Num amount = this.num("Amount", 250, 50, 600, 10);
   private final Setting.Num speed = this.num("Speed", 1.0, 0.2, 3.0, 0.1);
   private final Mesh mesh = new Mesh();

   public SnowModule(Marve ctx) {
      super(ctx, "Snowfall", "Sanfter Schneefall um dich herum.", Category.WORLD, "Atmosphere");
   }

   private static double wrap(double v, double size) {
      return v - Math.floor(v / size) * size - size / 2;
   }

   @Override
   public void onWorld(Scene3D s, Frame f) {
      int n = (int) Math.round(this.amount.get());
      double t = Colors.time() * this.speed.f();
      double yaw = Math.toRadians(f.yaw());
      float rx = (float) Math.cos(yaw), rz = (float) Math.sin(yaw);
      for (int i = 0; i < n; i++) {
         float x = (float) wrap(i * 7.31 + Math.sin(t * 0.7 + i) * 0.6 - f.camX(), 24);
         float y = (float) wrap(i * 3.17 - t * (0.8 + i % 5 * 0.12) - f.camY(), 16);
         float z = (float) wrap(i * 11.93 + Math.cos(t * 0.6 + i) * 0.6 - f.camZ(), 24);
         float r = 0.025F + i % 4 * 0.007F;
         int c = Colors.a(0xFFFFFF, 0.8F);
         this.mesh.quad(x - rx * r, y, z - rz * r, c, x, y - r, z, c, x + rx * r, y, z + rz * r, c, x, y + r, z, c);
      }
      this.mesh.flush(s, false);
   }
}
