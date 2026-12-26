package dev.marve.visuals.gui;

import dev.marve.visuals.modules.PresetsModule;
import dev.marve.visuals.modules.SkyModule;
import dev.marve.visuals.api.Canvas;
import dev.marve.visuals.core.Category;
import dev.marve.visuals.core.Marve;
import dev.marve.visuals.core.Module;
import dev.marve.visuals.core.Setting;
import dev.marve.visuals.util.Anim;
import dev.marve.visuals.util.Clock;
import dev.marve.visuals.util.Colors;
import dev.marve.visuals.util.Gfx;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ClickGui {
   public static final int KEY_ESCAPE = 256;
   public static final int KEY_BACKSPACE = 259;
   private static final int HEAD = 40;
   private static final int CARD = 30;
   private static final int STEP = 34;
   private static final Map<String, String> SUB = new HashMap<>();
   private final Marve ctx;
   private final List<ClickGui.Hit> hits = new ArrayList<>();
   private final Anim.Smooth open = new Anim.Smooth();
   private final Anim.Smooth page = new Anim.Smooth();
   private final Anim.Smooth glide = new Anim.Smooth();
   private final Map<Object, Anim.Smooth> hovers = new HashMap<>();
   private Category category;
   private Module detail;
   private String query = "";
   private boolean closing;
   private int scroll;
   private int spin;
   private float spinPos;
   private float spinVel;
   private long spinTime;
   private int maxScroll;
   private int rx;
   private int ry;
   private long rippleAt;
   private Object rippleKey;
   private ClickGui.Click drag;

   public ClickGui(Marve ctx) {
      this.ctx = ctx;
   }

   public void open() {
      this.closing = false;
      this.query = "";
      this.drag = null;
      this.open.snap(0.0F);
      this.page.snap(0.0F);
   }

   public void close() {
      this.closing = true;
      this.drag = null;
      this.ctx.config.saveCurrent();
   }

   public boolean isClosed() {
      return this.closing && this.open.get() <= 0.02F;
   }

   public String query() {
      return this.query;
   }

   private void go(Category c, Module m) {
      this.category = c;
      this.detail = m;
      this.query = "";
      this.scroll = 0;
      this.glide.snap(0.0F);
      this.page.snap(0.0F);
   }

   private void back() {
      if (!this.query.isEmpty()) {
         this.query = "";
         this.scroll = 0;
      } else if (this.detail != null) {
         this.go(this.category, null);
      } else {
         this.go(null, null);
      }
   }

   private static String fit(Canvas c, String s, int w) {
      if (c.textWidth(s) <= w) {
         return s;
      } else {
         while (!s.isEmpty() && c.textWidth(s + "..") > w) {
            s = s.substring(0, s.length() - 1);
         }

         return s + "..";
      }
   }

   private static void round(Canvas c, int x, int y, int w, int h, int r, int argb) {
      r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
      c.fill(x, y + r, x + w, y + h - r, argb);

      for (int i = 0; i < r; i++) {
         double dy = r - i - 0.5;
         double in = r - Math.sqrt(r * r - dy * dy);
         int n = (int)Math.ceil(in);
         int soft = Colors.a(argb, (argb >>> 24) / 255.0F * (float)(n - in));

         for (int row : new int[]{y + i, y + h - 1 - i}) {
            c.fill(x + n, row, x + w - n, row + 1, argb);
            if (n > 0) {
               c.fill(x + n - 1, row, x + n, row + 1, soft);
               c.fill(x + w - n, row, x + w - n + 1, row + 1, soft);
            }
         }
      }
   }

   private float hover(Object key, boolean on) {
      return this.hovers.computeIfAbsent(key, k -> new Anim.Smooth()).to(on ? 1.0F : 0.0F, 18.0F);
   }

   private void card(Canvas c, Object key, int x, int y, int w, int h, boolean hot, float on, float o) {
      float hv = this.hover(key, hot);
      float age = key.equals(this.rippleKey) ? (float)(Clock.nanos() - this.rippleAt) / 4.5E8F : 1.0F;
      int s = age < 0.3F ? 1 : 0;
      int accent = this.ctx.theme.accent();
      if (on > 0.02F || hv > 0.02F) {
         round(c, x + s - 1, y + s - 1, w - 2 * s + 2, h - 2 * s + 2, 7, Colors.a(accent, Math.max(on * 0.4F, hv * 0.55F) * o));
      }

      round(c, x + s, y + s, w - 2 * s, h - 2 * s, 6, Colors.a(Colors.lerp(Colors.lerp(2236966, 2894898, hv), accent, on * 0.08F), o));
      if (age < 1.0F) {
         c.clip(x + 1, y + 1, x + w - 1, y + h - 1);
         int r = Math.round(Anim.outCubic(age) * w);
         round(c, this.rx - r, this.ry - r, 2 * r, 2 * r, r, Colors.a(16777215, 0.14F * (1.0F - age) * o));
         c.unclip();
      }
   }

   public void render(Canvas c, int mx, int my) {
      this.hits.clear();
      float o = this.open.to(this.closing ? 0.0F : 1.0F, 14.0F);
      if (!(o <= 0.02F)) {
         float in = Anim.outBack(o);
         float turn = Anim.outCubic(this.page.to(1.0F, 6.0F));
         int W = Math.min(400, c.width() - 16);
         int H = Math.min(300, c.height() - 16);
         int w = Math.round(W * (0.9F + 0.1F * in));
         int h = Math.round(H * (0.9F + 0.1F * in));
         int x = (c.width() - w) / 2;
         int y = (c.height() - h) / 2 + Math.round((1.0F - o) * 14.0F);
         int accent = this.ctx.theme.accent();
         c.fill(0, 0, c.width(), c.height(), Colors.a(0x05030F, 0.55F * o));
         if (this.category == null && this.query.isEmpty()) {
            this.home(c, mx, my, o);
            return;
         }

         this.snow(c, c.width(), c.height(), o * 0.6F);

         for (int i = 4; i > 0; i--) {
            round(c, x - i, y - i + 2, w + 2 * i, h + 2 * i, 10 + i, Colors.a(0, 0.09F * o));
         }

         this.border(c, x, y, w, h, o);
         round(c, x, y, w, h, 10, Colors.a(0x100E1A, 0.97F * o));
         c.clip(x, y, x + w, y + h);
         boolean home = this.category == null && this.query.isEmpty();
         boolean canBack = this.category != null || !this.query.isEmpty();
         int tx = x + 10;
         if (canBack) {
            float hv = this.hover("back", inside(mx, my, x + 9, y + 9, 22, 22));
            round(c, x + 9, y + 9, 22, 22, 6, Colors.a(Colors.lerp(2697518, accent, hv * 0.6F), o));
            c.bold("<", x + 17 - Math.round(hv * 2.0F), y + 16, Colors.a(16777215, o));
            this.add(x + 9, y + 9, 22, 22, (px, b) -> this.back(), false);
            tx = x + 39;
         }

         String title = !this.query.isEmpty() ? "Search" : (this.detail != null ? this.detail.name : (this.category != null ? this.category.label : "Marve"));
         String subtitle = !this.query.isEmpty()
            ? "All modules"
            : (
               this.detail != null
                  ? SUB.getOrDefault(this.detail.name, "Settings")
                  : (
                     this.category == null
                        ? "Visual client"
                        : this.category.hint
                  )
            );
         if (!home) {
            c.bold(title, tx, y + 11, Colors.a(16777215, o));
            c.small(subtitle, tx, y + 23, Colors.a(10132130, o));
         }
         int sw = Math.min(118, w / 2 - 16);
         int sx = home ? x + (w - sw) / 2 : x + w - sw - 9;
         int searchY = home ? y + h - 28 : y + 10;
         round(c, sx, searchY, sw, 20, 10, Colors.a(this.query.isEmpty() ? 2697518 : 3421244, o));
         c.text(
            this.query.isEmpty() ? "Search modules..." : fit(c, this.query, sw - 20) + ((Clock.nanos() / 500000000L & 1L) == 0L ? "|" : ""),
            sx + 9,
            searchY + 6,
            Colors.a(this.query.isEmpty() ? 8750477 : 16777215, o)
         );
         int top = home ? y + 6 : y + 40;
         int bottom = home ? y + h - 32 : y + h - 8;
         int left = x + 9;
         int cw = w - 22;
         float sc = this.glide.to(this.scroll, 18.0F);
         int cy = top + Math.round((1.0F - turn) * 16.0F) - Math.round(sc);
         float a = o * turn;
         boolean live = my >= top && my < bottom;
         c.clip(x, top, x + w, bottom);
         int first = this.hits.size();
         int content;
         if (this.detail != null && this.query.isEmpty()) {
            int py = cy;

            for (Setting<?> s : this.detail.settings) {
               if (s.visible()) {
                  int sh = height(s);
                  this.setting(c, s, left, py, cw, a);
                  py += sh + 4;
               }
            }

            if (this.detail.settings.isEmpty()) {
               c.text("No settings", left + 4, cy + 4, Colors.a(10132130, a));
            }

            content = py - cy;
         } else {
            String q = this.query.toLowerCase(Locale.ROOT);
            List<Module> mods = new ArrayList<>();

            for (Module m : this.query.isEmpty() ? this.ctx.modules.in(this.category) : this.ctx.modules.all) {
               if (q.isEmpty() || (m.name + " " + SUB.getOrDefault(m.name, "")).toLowerCase(Locale.ROOT).contains(q)) {
                  mods.add(m);
               }
            }

            int half = (cw - 6) / 2;

            for (int i = 0; i < mods.size(); i++) {
               Module mxx = mods.get(i);
               int bx = left + i % 2 * (half + 6);
               int by = cy + i / 2 * 34 + Math.round((1.0F - turn) * (i / 2) * 4.0F);
               float on = mxx.guiOn.to(mxx.isEnabled() ? 1.0F : 0.0F, 12.0F);
               if (by + 30 >= top && by <= bottom) {
                  this.card(c, mxx, bx, by, half, 30, live && inside(mx, my, bx, by, half, 30), on, a);
                  c.bold(fit(c, mxx.name, half - 38), bx + 9, by + 6, Colors.a(mxx.broken ? 16281969 : 16777215, a));
                  c.small(fit(c, SUB.getOrDefault(mxx.name, mxx.sub), half - 36), bx + 9, by + 18, Colors.a(10132130, a));
                  round(c, bx + half - 29, by + 9, 22, 12, 6, Colors.a(Colors.lerp(4539724, accent, on), a));
                  float k = mxx.isEnabled() ? Anim.outBack(on) : 1.0F - Anim.outBack(1.0F - on);
                  round(c, bx + half - 27 + Math.round(10.0F * k), by + 11, 8, 8, 4, Colors.a(16777215, a));
                  this.add(bx, by, half, 30, (px, b) -> {
                     this.ripple(mxx, px);
                     if (b == 1) {
                        this.go(mxx.category, mxx);
                     } else if (b == 0 && !mxx.broken) {
                        mxx.toggle();
                     }
                  }, false);
               }
            }

            content = (mods.size() + 1) / 2 * 34;
            if (mods.isEmpty()) {
               c.text("Nothing found", left + 4, cy + 4, Colors.a(10132130, a));
            }
         }

         c.unclip();

         for (int ix = this.hits.size() - 1; ix >= first; ix--) {
            ClickGui.Hit t = this.hits.get(ix);
            int y1 = Math.max(t.y, top);
            int y2 = Math.min(t.y + t.h, bottom);
            if (y2 <= y1) {
               this.hits.remove(ix);
            } else {
               this.hits.set(ix, new ClickGui.Hit(t.x, y1, t.w, y2 - y1, t.click, t.draggable));
            }
         }

         this.maxScroll = Math.max(0, content - (bottom - top));
         this.scroll = Math.min(this.scroll, this.maxScroll);
         if (this.maxScroll > 0) {
            int track = bottom - top;
            int bar = Math.max(16, track * track / content);
            round(c, x + w - 8, top + Math.round((track - bar) * Math.min(1.0F, sc / this.maxScroll)), 3, bar, 1, Colors.a(7039860, o));
         }

         c.unclip();
         if (this.category != null && this.detail == null && this.query.isEmpty() && y + h + 12 <= c.height()) {
            Gfx.centered(c, "Right-click a card for settings", c.width() / 2, y + h + 3, Colors.a(13684950, o));
         }
      }
   }

   private void home(Canvas c, int mx, int my, float o) {
      float k = Math.min(c.width() / 480.0F, c.height() / 320.0F) * 0.5F;
      float W = c.width() / k, H = c.height() / k;
      int cx = Math.round(W / 2.0F), top = Math.round((H - 640.0F) / 2.0F);
      int hx = Math.round(mx / k), hy = Math.round(my / k);
      float t = Colors.time();
      float in = Anim.outCubic(this.page.to(1.0F, 4.5F));
      this.glideTo();
      c.push(0.0F, 0.0F, k);
      this.snow(c, W, H, o);

      logo(c, "MARVE VISUALS", cx, top + 26 - Math.round((1.0F - in) * 40.0F), 9, o);
      this.emblem(c, cx, top + 102 + Math.round((float) Math.sin(t * 1.6F) * 5.0F), o * in);
      label(c, "v0.2.0  \u00b7  Minecraft 26.2", cx, top + 222, 2.0F, Colors.a(0xC4B5FD, o * in));

      Category[] cats = Category.values();
      int n = cats.length;
      Integer[] order = new Integer[n];
      float[] dist = new float[n];

      for (int i = 0; i < n; i++) {
         order[i] = i;
         float d = ((i - this.spinPos) % n + n) % n;
         dist[i] = d > n / 2.0F ? d - n : d;
      }

      java.util.Arrays.sort(order, (p, q) -> Float.compare(Math.abs(dist[q]), Math.abs(dist[p])));

      for (int i : order) {
         Category cat = cats[i];
         float d = dist[i];
         float ad = Math.abs(d);
         float focus = Anim.clamp01(1.0F - ad);
         float fade = Anim.clamp01((3.0F - ad) * 1.4F) * o * in;
         int bw = 150, bh = 170;
         float scale = 1.18F - Math.min(ad, 2.5F) * 0.17F;
         float px = cx + d * 165.0F;
         float py = top + 356 + ad * ad * 11.0F + (1.0F - in) * (60.0F + ad * 30.0F);
         boolean hot = inside(hx, hy, Math.round(px - bw * scale / 2), Math.round(py - bh * scale / 2), Math.round(bw * scale), Math.round(bh * scale));
         float hv = this.hover(cat, hot);
         scale += hv * 0.05F;
         c.push(px - bw * scale / 2.0F, py - bh * scale / 2.0F, scale);

         for (int glow = 5; glow >= 1; glow--) {
            round(c, -glow * 2, -glow * 2, bw + glow * 4, bh + glow * 4, 26 + glow * 2, Colors.a(cat.color, (focus * 0.07F + hv * 0.03F) * fade));
         }

         round(c, 0, 0, bw, bh, 26, Colors.a(Colors.lerp(0x3B3654, cat.color, focus), 0.95F * fade));
         round(c, 3, 3, bw - 6, bh - 6, 23, Colors.a(Colors.lerp(0x151226, cat.color, 0.08F + focus * 0.12F), 0.96F * fade));
         c.push(bw / 2.0F - 28.0F, 30.0F - hv * 4.0F, 4.0F);
         icon(c, cat, 0, 0, Colors.a(Colors.lerp(0x8E8AAA, cat.color, 0.4F + focus * 0.6F), fade));
         c.pop();
         label(c, cat.label, bw / 2, 108, 2.0F, Colors.a(0xFFFFFF, fade));
         label(c, this.ctx.modules.in(cat).size() + " Module", bw / 2, 136, 1.6F, Colors.a(0x9A9AB8, fade));
         c.pop();

         if (ad < 2.4F) {
            int index = i;
            this.add(Math.round((px - bw * scale / 2) * k), Math.round((py - bh * scale / 2) * k), Math.round(bw * scale * k), Math.round(bh * scale * k), (x, btn) -> {
               if (index == this.selected()) {
                  this.go(cat, null);
               } else {
                  this.spinBy(Math.round(dist[index]));
               }
            }, false);
         }
      }

      Category sel = cats[this.selected()];
      label(c, sel.hint + "  \u00b7  Klick zum \u00d6ffnen", cx, top + 478, 2.0F, Colors.a(sel.color, o * in));
      String names = String.join("   ", this.ctx.modules.in(sel).stream().limit(4).map(m -> m.name).toList());
      label(c, names, cx, top + 508, 1.7F, Colors.a(0xB8B5D0, o * in));

      for (int side = -1; side <= 1; side += 2) {
         int ax = cx + side * Math.min(450, cx - 40) - 26, ay = top + 314, dir = side;
         float hv = this.hover("arrow" + side, inside(hx, hy, ax, ay, 52, 52));
         round(c, ax, ay, 52, 52, 26, Colors.a(Colors.lerp(0x221E38, 0x8B5CF6, hv), o * in));
         label(c, side < 0 ? "<" : ">", ax + 26, ay + 18, 2.4F, Colors.a(0xFFFFFF, o * in));
         this.add(Math.round(ax * k), Math.round(ay * k), Math.round(52 * k), Math.round(52 * k), (x, btn) -> this.spinBy(dir), false);
      }

      SkyModule sky = this.ctx.modules.get(SkyModule.class);
      String[] dock = {"Sky: " + sky.preset.get(), "Presets", "Theme"};

      for (int i = 0; i < 3; i++) {
         int bx = cx - 345 + i * 236, by = top + 554 + Math.round((1.0F - in) * 50.0F);
         float hv = this.hover("dock" + i, inside(hx, hy, bx, by, 218, 58));
         int lift = Math.round(hv * 6.0F), which = i;
         round(c, bx - 2, by - lift - 2, 222, 62, 22, Colors.a(0x8B5CF6, (0.3F + hv * 0.7F) * o * in));
         round(c, bx, by - lift, 218, 58, 20, Colors.a(0x151226, 0.96F * o * in));
         label(c, dock[i], bx + 109, by - lift + 21, 2.0F, Colors.a(0xFFFFFF, o * in));
         this.add(Math.round(bx * k), Math.round(by * k), Math.round(218 * k), Math.round(58 * k), (x, btn) -> {
            if (which == 0) {
               sky.setEnabled(true);
               sky.preset.step(btn == 1 ? -1 : 1);
            } else {
               Module m = which == 1 ? this.ctx.modules.get(PresetsModule.class) : this.ctx.theme;
               this.go(m.category, m);
            }
         }, false);
      }

      label(c, "Mausrad / Pfeiltasten drehen  \u00b7  Tippen sucht", cx, top + 622, 1.5F, Colors.a(0x77738F, o * in));
      c.pop();
   }

   /** Gedaempfte Feder: startet und bremst weich, unabhaengig von der Framerate. */
   private void glideTo() {
      long now = Clock.nanos();
      float dt = this.spinTime == 0L ? 0.0F : Math.min((now - this.spinTime) / 1.0E9F, 0.05F);
      this.spinTime = now;

      for (int i = 0; i < 4; i++) {
         float h = dt / 4.0F;
         this.spinVel += ((this.spin - this.spinPos) * 120.0F - this.spinVel * 20.0F) * h;
         this.spinPos += this.spinVel * h;
      }
   }

   private int selected() {
      return Math.floorMod(this.spin, Category.values().length);
   }

   private void spinBy(int steps) {
      this.spin += steps;
   }

   private static void label(Canvas c, String s, int cx, int y, float scale, int argb) {
      if (argb >>> 24 >= 8) {
         c.push(cx - c.textWidth(s) * scale / 2.0F, y, scale);
         c.text(s, 0, 0, argb);
         c.pop();
      }
   }

   private void emblem(Canvas c, int cx, int y, float a) {
      int x = cx - 52, base = y + 30;

      for (int row = 0; row < 80; row++) {
         int rgb = Colors.lerp(0xFFFFFF, 0xA78BFA, row / 80.0F);
         int col = Colors.a(rgb, a);
         int slant = Math.round(Math.min(row, 40) * 0.72F);
         c.fill(x, base + row, x + 22, base + row + 1, col);
         c.fill(x + 82, base + row, x + 104, base + row + 1, col);

         if (row < 52) {
            c.fill(x + 6 + slant, base + row, x + 28 + slant, base + row + 1, col);
            c.fill(x + 76 - slant, base + row, x + 98 - slant, base + row + 1, col);
         }
      }

      // Weihnachtsmuetze: Spitze faellt nach rechts
      for (int row = 0; row < 40; row++) {
         float p = row / 40.0F;
         int left = x + 58 - Math.round((float) Math.sin(p * 1.5708F) * 40.0F);
         int right = x + 76 + Math.round(p * p * 14.0F);
         c.fill(left, y - 4 + row, right, y - 3 + row, Colors.a(Colors.lerp(0xEF4444, 0xB91C1C, p), a));
      }

      round(c, x + 72, y - 12, 22, 22, 11, Colors.a(0xFFFFFF, a));
      round(c, x + 10, y + 30, 88, 16, 8, Colors.a(0xF8FAFC, a));
   }

   private void snow(Canvas c, float W, float H, float o) {
      float t = Colors.time();

      for (int i = 0; i < 130; i++) {
         float depth = 0.4F + (i % 7) / 10.0F;
         float x = (((i * 7919 % 1009) * 1.7F + (float) Math.sin(t * depth + i) * 24.0F) % W + W) % W;
         float y = ((i * 6151 % 997) * 1.3F + t * 55.0F * depth) % H;
         int size = 2 + Math.round(depth * 5.0F);
         c.push(x, y, 1.0F);
         round(c, 0, 0, size, size, size / 2, Colors.a(0xFFFFFF, 0.25F + depth * 0.45F) & 0xFFFFFF | Math.round((0.25F + depth * 0.45F) * o * 255.0F) << 24);
         c.pop();
      }
   }

   private static void logo(Canvas c, String text, int cx, int y, int px, float a) {
      String chars = "MARVEISUL ";
      int[][] glyphs = {
         {17, 27, 21, 17, 17}, {14, 17, 31, 17, 17}, {30, 17, 30, 18, 17}, {17, 17, 17, 10, 4}, {31, 16, 30, 16, 31},
         {31, 4, 4, 4, 31}, {15, 16, 14, 1, 30}, {17, 17, 17, 17, 14}, {16, 16, 16, 16, 31}, {0, 0, 0, 0, 0}
      };
      int width = text.length() * 6 * px - px;
      int x = cx - width / 2;
      float t = Colors.time();

      for (int n = 0; n < text.length(); n++) {
         int[] g = glyphs[chars.indexOf(text.charAt(n))];
         int bob = Math.round((float) Math.sin(t * 3.0F - n * 0.5F) * 1.2F);
         int rgb = Colors.palette(n / 16.0F - t * 0.25F, 0x8B5CF6, 0x38BDF8, 0xF472B6);

         for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) {
               if ((g[row] & 16 >> col) != 0) {
                  int gx = x + n * 6 * px + col * px;
                  int gy = y + row * px + bob;
                  c.fill(gx + 1, gy + 2, gx + px + 1, gy + px + 2, Colors.a(rgb, 0.3F * a));
                  c.fill(gx, gy, gx + px, gy + px, Colors.a(Colors.lerp(rgb, 0xFFFFFF, row < 2 ? 0.3F : 0.0F), a));
               }
            }
         }
      }
   }

   private static void icon(Canvas c, Category cat, int x, int y, int argb) {
      String[] rows = switch (cat) {
         case SKY -> new String[]{"...#...", "...#...", "..###..", "#######", "..###..", "...#...", "...#..."};
         case COMBAT -> new String[]{".....##", "....###", "#..###.", "####...", ".##....", "###....", "#..#..."};
         case COSMETICS -> new String[]{".......", "...#...", "..###..", ".#####.", "#######", ".......", "#.#.#.#"};
         case WORLD -> new String[]{"..###..", ".#.#.#.", "#..#..#", "#######", "#..#..#", ".#.#.#.", "..###.."};
         case HUD -> new String[]{"#######", "#.....#", "#.##..#", "#.....#", "#######", "..###..", ".#####."};
         case CLIENT -> new String[]{"..#.#..", "#######", ".##.##.", "##...##", ".##.##.", "#######", "..#.#.."};
      };

      for (int r = 0; r < 7; r++) {
         for (int k = 0; k < 7; k++) {
            if (rows[r].charAt(k) == '#') {
               c.fill(x + k * 2, y + r * 2, x + k * 2 + 2, y + r * 2 + 2, argb);
            }
         }
      }
   }

   private void border(Canvas c, int x, int y, int w, int h, float o) {
      float t = Colors.time() * 0.2F;

      for (int ring = 3; ring >= 1; ring--) {
         float alpha = (ring == 1 ? 0.95F : 0.18F) * o;

         for (int i = 10; i < w - 10; i += 4) {
            int len = Math.min(4, w - 10 - i);
            c.fill(x + i, y - ring, x + i + len, y - ring + 1, Colors.a(wave((float) i / w - t), alpha));
            c.fill(x + i, y + h + ring - 1, x + i + len, y + h + ring, Colors.a(wave((float) i / w + t), alpha));
         }

         for (int i = 10; i < h - 10; i += 4) {
            int len = Math.min(4, h - 10 - i);
            c.fill(x - ring, y + i, x - ring + 1, y + i + len, Colors.a(wave((float) i / h + t), alpha));
            c.fill(x + w + ring - 1, y + i, x + w + ring, y + i + len, Colors.a(wave((float) i / h - t), alpha));
         }
      }
   }

   private static int wave(float phase) {
      return Colors.palette(phase, 0x8B5CF6, 0x38BDF8, 0xF472B6);
   }

   private void ripple(Object key, int px) {
      this.rippleKey = key;
      this.rippleAt = Clock.nanos();
      this.rx = px;
   }

   private static boolean inside(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private static int height(Setting<?> s) {
      return s instanceof Setting.Num ? 20 : (s instanceof Setting.Color ? 36 : 14);
   }

   private void add(int x, int y, int w, int h, ClickGui.Click click, boolean draggable) {
      this.hits.add(new ClickGui.Hit(x, y, w, h, click, draggable));
   }

   private static float ratio(int mx, int x, int w) {
      return Anim.clamp01((float)(mx - x) / w);
   }

   private void setting(Canvas c, Setting<?> s, int x, int y, int w, float o) {
      int text = Colors.a(13223386, o);
      int accent = Colors.a(this.ctx.theme.accent(), o);
      int bx = x + 7;
      int bw = w - 14;
      c.fill(x, y, x + w, y + height(s), Colors.a(723728, 0.96F * o));
      if (s instanceof Setting.Bool b) {
         Gfx.text(c, fit(c, s.name, w - 28), bx, y + 3, text);
         Gfx.roundRect(c, x + w - 19, y + 3, 12, 8, 4, b.get() ? accent : Colors.a(3486271, o));
         int knob = x + w - (b.get() ? 14 : 18);
         c.fill(knob, y + 4, knob + 6, y + 10, Colors.a(16777215, o));
         this.add(x, y, w, 14, (px, btn) -> b.set(!(Boolean)b.get()), false);
      } else if (s instanceof Setting.Num n) {
         String val = n.display();
         Gfx.text(c, fit(c, s.name, bw - c.textWidth(val) - 4), bx, y + 2, text);
         Gfx.text(c, val, x + w - 7 - c.textWidth(val), y + 2, Colors.a(16777215, o));
         c.fill(bx, y + 14, bx + bw, y + 16, Colors.a(3486271, o));
         c.fill(bx, y + 14, bx + (int)Math.round(bw * ((Double)n.get() - n.min) / (n.max - n.min)), y + 16, accent);
         this.add(x, y, w, 20, (px, btn) -> n.setRaw(n.min + (n.max - n.min) * ratio(px, bx, bw)), true);
      } else if (s instanceof Setting.Mode m) {
         String val = fit(c, (String)m.get(), bw / 2 + 8);
         Gfx.text(c, fit(c, s.name, bw - c.textWidth(val) - 4), bx, y + 3, text);
         Gfx.text(c, val, x + w - 7 - c.textWidth(val), y + 3, accent);
         this.add(x, y, w, 14, (px, btn) -> m.step(btn == 1 ? -1 : 1), false);
      } else if (s instanceof Setting.Color col) {
         Gfx.text(c, fit(c, s.name, w - 28), bx, y + 2, text);
         c.fill(x + w - 19, y + 2, x + w - 7, y + 10, Colors.a((Integer)col.get(), o));
         float[] hsb = col.hsb();

         for (int row = 0; row < 3; row++) {
            int ch = row;
            int ry = y + 13 + row * 7;
            Gfx.hBar(c, bx, ry, bw, 5, i -> {
               float t = (float)i / bw;
               return Colors.hsb(ch == 0 ? t : hsb[0], ch == 1 ? t : (ch == 0 ? 0.85F : hsb[1]), ch == 2 ? t : (ch == 0 ? 1.0F : hsb[2]));
            }, o);
            int mark = bx + Math.round(hsb[row] * (bw - 1));
            c.fill(mark, ry - 1, mark + 1, ry + 6, Colors.a(16777215, o));
            this.add(bx, ry, bw, 6, (px, btn) -> {
               float[] now = col.hsb();
               now[ch] = ratio(px, bx, bw - 1);
               col.setHsb(now[0], now[1], now[2]);
            }, true);
         }
      } else if (s instanceof Setting.Action a) {
         Gfx.roundRect(c, bx, y + 1, bw, 12, 3, Colors.a(2762296, o));
         Gfx.centered(c, fit(c, s.name, bw - 4), x + w / 2, y + 3, text);
         this.add(x, y, w, 14, (px, btn) -> {
            if (btn == 0) {
               a.run.run();
            }
         }, false);
      }
   }

   public void mouseDown(int mx, int my, int button) {
      if (!this.closing) {
         for (int i = this.hits.size() - 1; i >= 0; i--) {
            ClickGui.Hit h = this.hits.get(i);
            if (inside(mx, my, h.x, h.y, h.w, h.h)) {
               if (h.draggable) {
                  if (button != 0) {
                     return;
                  }

                  this.drag = h.click;
               }

               this.ry = my;
               h.click.on(mx, button);
               return;
            }
         }
      }
   }

   public void mouseDrag(int mx) {
      if (this.drag != null) {
         this.drag.on(mx, 0);
      }
   }

   public void mouseUp() {
      this.drag = null;
   }

   public void scroll(double amount) {
      if (this.category == null && this.query.isEmpty()) {
         this.spinBy(amount > 0 ? -1 : 1);
         return;
      }

      this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - (int)Math.round(amount * 24.0)));
   }

   public void charTyped(char ch) {
      if (ch >= ' ' && ch != 127 && this.query.length() < 24) {
         this.query = this.query + ch;
         this.scroll = 0;
      }
   }

   public void keyPressed(int key) {
      if (this.category == null && this.query.isEmpty()) {
         if (key == 263) {
            this.spinBy(-1);
         } else if (key == 262) {
            this.spinBy(1);
         } else if (key == 257) {
            this.go(Category.values()[this.selected()], null);
         }
      }

      if (key == 256) {
         this.close();
      } else if (key == 259 && !this.query.isEmpty()) {
         this.query = this.query.substring(0, this.query.length() - 1);
      }
   }

   static {
      String[] d = "Sky=Sky presets;Lyrics=3D Spotify lyrics;Hit Effects=Hit particles;China Hat=Animated hat;Trails=Glowing trail;FPS Counter=Frame rate;CPS Counter=Clicks per second;Keystrokes=Key display;Crosshair=Custom crosshair;Theme=Colors & style;Presets=Save & load;Jump Circles=Jump rings;Halo=Ring of light;Target Ring=Target marker;Ambience=Floating particles;Shield=Energy bubble;Constellation=Linked stars;Aurora=Sky curtains;Petals=Falling petals;Lanterns=Sky lanterns;Stardust=Twinkling stars;Wings=Glowing wings;Orbit Orbs=Circling lights;Shooting Stars=Night streaks;Watermark=Logo;Clock=Local time;Coordinates=Your position;Combo Counter=Hit streak;Grid=Ground grid;Energy=Rising streaks;Footsteps=Glowing footprints;Kill Effects=Finishers on your kills;Block Overlay=Block highlight"
         .split(";");

      for (String e : d) {
         String[] kv = e.split("=", 2);
         SUB.put(kv[0], kv[1]);
      }
   }

   private interface Click {
      void on(int var1, int var2);
   }

   private record Hit(int x, int y, int w, int h, ClickGui.Click click, boolean draggable) {
   }
}
