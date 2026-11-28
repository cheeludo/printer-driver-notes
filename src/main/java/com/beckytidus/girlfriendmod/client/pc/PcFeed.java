package com.beckytidus.girlfriendmod.client.pc;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.DataInputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Your PC's monitor, live, as a texture for the Big Screen and the wall TVs. On Windows a small PowerShell helper
 * copies the screen (with the mouse pointer) about 10 times a second and hands the pixels over a pipe; nothing
 * leaves your PC. It only runs while a powered screen is actually on your screen, and stops 2 seconds after.
 * Elsewhere (and in tests) a test picture is shown instead.
 */
@Environment(EnvType.CLIENT)
public final class PcFeed {
    public static final Identifier TEX = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "dynamic/pc_screen");
    private static final int MAX_W = 960, FPS = 10;
    private static DynamicTexture tex;
    private static int texW, texH;
    private static volatile int[] pending;
    private static volatile int pendW, pendH;
    private static volatile long wantedUntil;
    private static volatile int wantMonitor, runningMonitor = -1;
    private static Thread worker;
    /** Tests: frames shown so far, and whether the real capture or the test picture is in use. */
    public static volatile int frames;
    public static volatile String source = "none";

    private PcFeed() {
    }

    public record Info(Identifier id, int width, int height) {
    }

    /** A powered screen is being drawn this frame: keep the feed running and get the latest picture (null = none yet). */
    public static Info use(int monitor) {
        wantedUntil = System.currentTimeMillis() + 2000;
        wantMonitor = monitor;
        if (worker == null || !worker.isAlive()) {
            worker = new Thread(PcFeed::run, "girlfriend-pc-screen");
            worker.setDaemon(true);
            worker.start();
        }
        upload();
        return tex == null ? null : new Info(TEX, texW, texH);
    }

    /** On the render thread: the newest frame into the texture. */
    private static void upload() {
        int[] px = pending;
        if (px == null) return;
        pending = null;
        int w = pendW, h = pendH;
        if (tex == null || texW != w || texH != h) {
            NativeImage img = new NativeImage(w, h, false);
            if (tex != null) tex.close();
            tex = new DynamicTexture(() -> "pc screen", img);
            Minecraft.getInstance().getTextureManager().register(TEX, tex);
            texW = w;
            texH = h;
        }
        NativeImage img = tex.getPixels();
        if (img == null) return;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) img.setPixel(x, y, px[row + x]);
        }
        tex.upload();
        frames++;
    }

    private static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win") && System.getProperty("fabric.client.gametest") == null;
    }

    private static void run() {
        if (windows()) {
            try {
                capture();
                return;
            } catch (Exception e) {
                GirlfriendMod.LOGGER.warn("[girlfriend] PC screen capture stopped: {}", e.toString());
            }
        }
        testPicture();
    }

    /** The real thing: a PowerShell helper that sends one frame per request. Restarts when you switch monitors. */
    private static void capture() throws Exception {
        Path script = Files.createTempFile("girlfriend-pc-screen", ".ps1");
        Files.writeString(script, SCRIPT, StandardCharsets.UTF_8);
        script.toFile().deleteOnExit();
        while (System.currentTimeMillis() < wantedUntil) {
            int mon = wantMonitor;
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", script.toString(),
                "-mon", String.valueOf(mon), "-maxW", String.valueOf(MAX_W)).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            runningMonitor = mon;
            source = "windows";
            try (OutputStream ask = p.getOutputStream(); DataInputStream in = new DataInputStream(p.getInputStream())) {
                byte[] buf = new byte[0];
                while (System.currentTimeMillis() < wantedUntil && wantMonitor == mon) {
                    long t0 = System.currentTimeMillis();
                    ask.write('\n');
                    ask.flush();
                    int w = Integer.reverseBytes(in.readInt()), h = Integer.reverseBytes(in.readInt());
                    if (w <= 0 || h <= 0 || w > 4096 || h > 4096) throw new java.io.IOException("bad frame " + w + "x" + h);
                    if (buf.length != w * h * 4) buf = new byte[w * h * 4];
                    in.readFully(buf);
                    int[] px = new int[w * h];
                    for (int i = 0, j = 0; i < px.length; i++, j += 4)
                        px[i] = 0xFF000000 | (buf[j + 2] & 0xFF) << 16 | (buf[j + 1] & 0xFF) << 8 | (buf[j] & 0xFF); // BGRA -> ARGB
                    pendW = w;
                    pendH = h;
                    pending = px;
                    long wait = 1000 / FPS - (System.currentTimeMillis() - t0);
                    if (wait > 0) Thread.sleep(wait);
                }
                try {
                    ask.write("q\n".getBytes(StandardCharsets.UTF_8));
                    ask.flush();
                } catch (Exception ignored) {
                }
            } finally {
                p.destroy();
                runningMonitor = -1;
            }
        }
    }

    /** Not on Windows (or in tests): a moving test picture, so the screen still shows it's working. */
    private static void testPicture() {
        source = "test";
        int w = 320, h = 180;
        long t = 0;
        while (System.currentTimeMillis() < wantedUntil) {
            int[] px = new int[w * h];
            int[] bars = {0xFFE0E0E0, 0xFFE0E000, 0xFF00E0E0, 0xFF00E000, 0xFFE000E0, 0xFFE00000, 0xFF0000E0};
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int c = y < h * 2 / 3 ? bars[x * bars.length / w] : ((x / 10 + y / 10) % 2 == 0 ? 0xFF202020 : 0xFF101010);
                    if (Math.abs(x - (t * 4 % w)) < 3) c = 0xFFFF7EB6; // a pink line sweeping across
                    px[y * w + x] = c;
                }
            pendW = w;
            pendH = h;
            pending = px;
            t++;
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static final String SCRIPT = String.join("\r\n",
        "param([int]$mon=0,[int]$maxW=960)",
        "$ErrorActionPreference='SilentlyContinue'",
        "Add-Type -TypeDefinition 'using System;using System.Runtime.InteropServices;public class GfDpi{[DllImport(\"user32.dll\")]public static extern bool SetProcessDPIAware();}'",
        "[GfDpi]::SetProcessDPIAware() | Out-Null",
        "Add-Type -AssemblyName System.Drawing",
        "Add-Type -AssemblyName System.Windows.Forms",
        "$all=[System.Windows.Forms.Screen]::AllScreens",
        "if($mon -ge $all.Length){$mon=0}",
        "$b=$all[$mon].Bounds",
        "$W=[Math]::Min($maxW,$b.Width); $H=[int]($W*$b.Height/$b.Width)",
        "$fmt=[System.Drawing.Imaging.PixelFormat]::Format32bppArgb",
        "$full=New-Object System.Drawing.Bitmap($b.Width,$b.Height,$fmt)",
        "$g=[System.Drawing.Graphics]::FromImage($full)",
        "$small=New-Object System.Drawing.Bitmap($W,$H,$fmt)",
        "$gs=[System.Drawing.Graphics]::FromImage($small)",
        "$gs.InterpolationMode=[System.Drawing.Drawing2D.InterpolationMode]::Bilinear",
        "$rect=New-Object System.Drawing.Rectangle(0,0,$W,$H)",
        "$buf=New-Object byte[] ($W*$H*4)",
        "$hdr=New-Object byte[] 8",
        "[Array]::Copy([BitConverter]::GetBytes([int]$W),0,$hdr,0,4)",
        "[Array]::Copy([BitConverter]::GetBytes([int]$H),0,$hdr,4,4)",
        "$out=[Console]::OpenStandardOutput()",
        "while($true){",
        "  $l=[Console]::In.ReadLine(); if($l -eq $null -or $l -eq 'q'){break}",
        "  $g.CopyFromScreen($b.X,$b.Y,0,0,$b.Size)",
        "  $c=[System.Windows.Forms.Cursor]::Position",
        "  if($c.X -ge $b.X -and $c.Y -ge $b.Y -and $c.X -lt $b.Right -and $c.Y -lt $b.Bottom){",
        "    [System.Windows.Forms.Cursors]::Arrow.Draw($g,(New-Object System.Drawing.Rectangle(($c.X-$b.X),($c.Y-$b.Y),32,32)))",
        "  }",
        "  $gs.DrawImage($full,0,0,$W,$H)",
        "  $d=$small.LockBits($rect,[System.Drawing.Imaging.ImageLockMode]::ReadOnly,$fmt)",
        "  [System.Runtime.InteropServices.Marshal]::Copy($d.Scan0,$buf,0,$buf.Length)",
        "  $small.UnlockBits($d)",
        "  $out.Write($hdr,0,8); $out.Write($buf,0,$buf.Length); $out.Flush()",
        "}",
        "");
}
