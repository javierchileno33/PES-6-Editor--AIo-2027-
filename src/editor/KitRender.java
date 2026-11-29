package editor;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

/**
 * Draws the "mini-kit" of a kitserver 6 kit folder the same way kserv.dll
 * draws it in the strip selection screen (vertex/UV tables taken from
 * kitserver6 src/kserv_std.cpp), plus helpers to read config.txt and the kit
 * textures (all.png / shirt.png ..., overlay, shirt/shorts/socks.folder).
 */
final class KitRender {

	private KitRender() {
	}

	// [template type][vertex] = {x, y, u(/512), v(/256)}
	// 0 wide back, 1 narrow back, 2 pes6 squashed with logo, 3 pes6 template
	private static final float[][][] SHIRT_L = {
			{ { 21, 0, 41, 0 }, { 42, 0, 78, 0 }, { 21, 8, 41, 12 }, { 55, 8, 92, 12 }, { 21, 78, 41, 144 }, { 55, 78, 92, 144 } },
			{ { 21, 0, 41, 0 }, { 42, 0, 100, 0 }, { 21, 8, 41, 12 }, { 55, 8, 115, 12 }, { 21, 78, 41, 144 }, { 55, 78, 115, 144 } },
			{ { 21, 0, 75, 0 }, { 42, 0, 130, 0 }, { 21, 8, 75, 8 }, { 55, 8, 157, 8 }, { 21, 78, 75, 90 }, { 55, 78, 157, 90 } },
			{ { 21, 0, 75, 0 }, { 42, 0, 130, 0 }, { 21, 8, 75, 8 }, { 55, 8, 157, 8 }, { 21, 78, 75, 90 }, { 55, 78, 157, 90 } } };
	private static final float[][][] SHIRT_R = {
			{ { 89, 0, 143, 0 }, { 68, 0, 106, 0 }, { 89, 8, 143, 12 }, { 55, 8, 92, 12 }, { 89, 78, 143, 144 }, { 55, 78, 92, 144 } },
			{ { 89, 0, 192, 0 }, { 68, 0, 128, 0 }, { 89, 8, 192, 12 }, { 55, 8, 115, 12 }, { 89, 78, 192, 144 }, { 55, 78, 115, 144 } },
			{ { 89, 0, 240, 0 }, { 68, 0, 185, 0 }, { 89, 8, 240, 8 }, { 55, 8, 157, 8 }, { 89, 78, 240, 90 }, { 55, 78, 157, 90 } },
			{ { 89, 0, 240, 0 }, { 68, 0, 185, 0 }, { 89, 8, 240, 8 }, { 55, 8, 157, 8 }, { 89, 78, 240, 90 }, { 55, 78, 157, 90 } } };
	private static final float[][][] SLEEVE_L = {
			{ { 21, 0, 336, 153 }, { 38, 14, 397, 153 }, { -3, 25, 336, 82 }, { 16, 43, 397, 82 } },
			{ { 21, 0, 349, 159 }, { 38, 14, 349, 256 }, { -3, 25, 402, 159 }, { 16, 43, 402, 256 } },
			{ { 21, 0, 75, 200 }, { 38, 14, 190, 200 }, { -3, 25, 75, 160 }, { 16, 43, 190, 160 } },
			{ { 21, 0, 75, 200 }, { 38, 14, 190, 200 }, { -3, 25, 75, 160 }, { 16, 43, 190, 160 } } };
	private static final float[][][] SLEEVE_R = {
			{ { 89, 0, 448, 153 }, { 72, 14, 512, 153 }, { 113, 25, 448, 82 }, { 94, 43, 512, 82 } },
			{ { 89, 0, 459, 159 }, { 72, 14, 459, 256 }, { 113, 25, 512, 159 }, { 94, 43, 512, 256 } },
			{ { 89, 0, 268, 200 }, { 72, 14, 385, 200 }, { 113, 25, 268, 160 }, { 94, 43, 385, 160 } },
			{ { 89, 0, 268, 200 }, { 72, 14, 385, 200 }, { 113, 25, 268, 160 }, { 94, 43, 385, 160 } } };
	private static final float[][][] SHORTS = {
			{ { 40, 84, 120, 144 }, { 84, 84, 172, 144 }, { 40, 142, 120, 256 }, { 84, 142, 172, 256 } },
			{ { 40, 84, 120, 144 }, { 84, 84, 172, 144 }, { 40, 142, 120, 256 }, { 84, 142, 172, 256 } },
			{ { 40, 84, 224, 90 }, { 84, 84, 332, 90 }, { 40, 142, 224, 160 }, { 84, 142, 332, 160 } },
			{ { 40, 84, 224, 90 }, { 84, 84, 332, 90 }, { 40, 142, 224, 160 }, { 84, 142, 332, 160 } } };
	private static final float[][][] SHORTS2 = {
			{ { 27, 84, 33, 144 }, { 40, 84, 70, 144 }, { 20, 140, 33, 256 }, { 40, 142, 87, 256 } },
			{ { 27, 84, 33, 144 }, { 40, 84, 70, 144 }, { 20, 140, 33, 256 }, { 40, 142, 87, 256 } },
			{ { 27, 84, 68, 90 }, { 40, 84, 116, 90 }, { 20, 140, 68, 160 }, { 40, 142, 157, 160 } },
			{ { 27, 84, 68, 90 }, { 40, 84, 116, 90 }, { 20, 140, 68, 160 }, { 40, 142, 157, 160 } } };
	private static final float[][][] SHIN = {
			{ { 26, 156, 395, 0 }, { 51, 156, 433, 0 }, { 26, 206, 395, 66 }, { 51, 201, 433, 61 } },
			{ { 26, 156, 395, 0 }, { 51, 156, 433, 0 }, { 26, 206, 395, 66 }, { 51, 201, 433, 61 } },
			{ { 26, 156, 454, 215 }, { 51, 156, 454, 239 }, { 26, 206, 402, 215 }, { 51, 201, 410, 239 } },
			{ { 26, 156, 512, 215 }, { 51, 156, 512, 239 }, { 26, 206, 412, 215 }, { 51, 201, 420, 239 } } };
	private static final float[][][] FOOT = {
			{ { 26, 206, 395, 66 }, { 50, 201, 433, 61 }, { 52, 201, 435, 61 }, { 52, 208, 435, 65 }, { 33, 225, 380, 75 },
					{ 12, 225, 375, 75 }, { 8, 221, 370, 70 } },
			{ { 26, 206, 395, 66 }, { 50, 201, 433, 61 }, { 52, 201, 435, 61 }, { 52, 208, 435, 65 }, { 33, 225, 380, 75 },
					{ 12, 225, 375, 75 }, { 8, 221, 370, 70 } },
			{ { 26, 206, 402, 215 }, { 50, 201, 410, 239 }, { 52, 201, 410, 241 }, { 52, 208, 403, 241 },
					{ 33, 225, 392, 219 }, { 12, 225, 392, 215 }, { 8, 221, 400, 209 } },
			{ { 26, 206, 412, 215 }, { 50, 201, 420, 239 }, { 52, 201, 420, 241 }, { 52, 208, 413, 241 },
					{ 33, 225, 402, 219 }, { 12, 225, 402, 215 }, { 8, 221, 410, 209 } } };

	private static final float[][] SHIRT_OUT = { { 21, 0 }, { 42, 0 }, { 55, 8 }, { 68, 0 }, { 89, 0 }, { 89, 78 },
			{ 21, 78 }, { 21, 0 } };
	private static final float[][] SLEEVE_L_OUT = { { 21, 0 }, { 38, 14 }, { 16, 43 }, { -3, 25 }, { 21, 0 } };
	private static final float[][] SLEEVE_R_OUT = { { 89, 0 }, { 72, 14 }, { 94, 43 }, { 113, 25 }, { 89, 0 } };
	private static final float[][] SHORTS_OUT = { { 40, 84 }, { 84, 84 }, { 84, 142 }, { 40, 142 }, { 40, 84 } };
	private static final float[][] SHORTS2_OUT = { { 27, 84 }, { 40, 84 }, { 40, 142 }, { 20, 140 }, { 27, 84 } };
	private static final float[][] SOCK_OUT = { { 26, 156 }, { 50, 156 }, { 50, 201 }, { 52, 201 }, { 52, 208 },
			{ 33, 225 }, { 12, 225 }, { 8, 221 }, { 26, 206 }, { 26, 156 } };
	private static final float SOCK_SHIFT = 32;

	/** Size of the mini-kit in kserv units (x -3..113+, y 0..225). */
	static final int W = 120, H = 230, OX = 4, OY = 2;

	// ------------------------------------------------------------ model groups

	/** Default kserv.cfg lists (kitserver 6.x) used when the patch has none. */
	private static final String DEF_NARROW = "8";
	private static final String DEF_WIDE = "0,1,2,3,4,9,10,11,12,13,14,15,17,24,26,37,38,39,44,51,55,57,59,60,62,64,77,78,80,86,87,88,93,94,100,101,102,103,104,105,106,107,114";
	private static final String DEF_LOGO = "18,19,20,21,49,54,61,68,69,70,74,91,115,116,117,118,124,125,126,127,128,129,132,134,137,138,139,140,146,147,148";

	private static final Map<String, int[]> groupCache = new HashMap<String, int[]>();

	/** Template type for a model, reading kserv.cfg next to the GDB folder. */
	static synchronized int templateType(File gdbDir, int model) {
		String key = gdbDir == null ? "" : gdbDir.getAbsolutePath();
		int[] g = groupCache.get(key);
		if (g == null) {
			g = new int[256];
			for (int i = 0; i < 256; i++) {
				g[i] = 3;
			}
			String narrow = DEF_NARROW, wide = DEF_WIDE, logo = DEF_LOGO;
			File cfg = gdbDir == null ? null : new File(gdbDir.getParentFile(), "kserv.cfg");
			if (cfg != null && cfg.isFile()) {
				try {
					String t = GdbAssets.decode(GdbAssets.readAll(cfg));
					String n = list(t, "mini-kits.narrow-backs"), w = list(t, "mini-kits.wide-backs"), l = list(t,
							"mini-kits.squashed-with-logo");
					narrow = n != null ? n : narrow;
					wide = w != null ? w : wide;
					logo = l != null ? l : logo;
				} catch (IOException e) {
					// defaults
				}
			}
			mark(g, logo, 2);
			mark(g, narrow, 1);
			mark(g, wide, 0);
			groupCache.put(key, g);
		}
		return model >= 0 && model < 256 ? g[model] : 3;
	}

	private static String list(String text, String key) {
		Matcher m = Pattern.compile("(?m)^\\s*" + Pattern.quote(key) + "\\s*=\\s*\\[([^\\]]*)\\]").matcher(text);
		return m.find() ? m.group(1) : null;
	}

	private static void mark(int[] g, String list, int type) {
		for (String s : list.split("[,\\s]+")) {
			try {
				int m = Integer.parseInt(s.trim());
				if (m >= 0 && m < 256) {
					g[m] = type;
				}
			} catch (NumberFormatException e) {
				// skip
			}
		}
	}

	// ------------------------------------------------------------ config

	/** Attributes of config.txt (comments removed, quotes stripped), in file order. */
	static Map<String, String> config(File kitDir) {
		Map<String, String> m = new LinkedHashMap<String, String>();
		File f = GdbAssets.childFile(kitDir, "config.txt");
		if (f == null) {
			return m;
		}
		try {
			String t = GdbAssets.decode(GdbAssets.readAll(f));
			for (String line : t.split("\r?\n")) {
				int c = line.indexOf('#');
				if (c >= 0) {
					line = line.substring(0, c);
				}
				int e = line.indexOf('=');
				if (e <= 0) {
					continue;
				}
				String k = line.substring(0, e).trim().toLowerCase();
				String v = line.substring(e + 1).trim();
				if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
					v = v.substring(1, v.length() - 1);
				}
				m.put(k, v);
			}
		} catch (IOException e) {
			// empty
		}
		return m;
	}

	static int model(Map<String, String> cfg) {
		try {
			return Integer.parseInt(cfg.get("model").trim());
		} catch (Exception e) {
			return -1;
		}
	}

	// ------------------------------------------------------------ textures

	/** Folder used for shirt / shorts / socks (shirt.folder = ... in config.txt). */
	static File partDir(File kitDir, Map<String, String> cfg, String part) {
		String other = cfg.get(part + ".folder");
		if (other != null && other.trim().length() > 0) {
			File d = GdbAssets.child(kitDir.getParentFile(), other.trim().replace('\\', File.separatorChar));
			if (d != null) {
				return d;
			}
		}
		return kitDir;
	}

	/** Texture file of a part, as kserv looks for it: <part>.png, all.png, <part>.bmp, all.bmp (kit.png last). */
	static File partFile(File dir, String part) {
		String[] names = { part + ".png", "all.png", part + ".bmp", "all.bmp", "kit.png", "kit.bmp" };
		for (String n : names) {
			File f = GdbAssets.childFile(dir, n);
			if (f != null) {
				return f;
			}
		}
		return null;
	}

	/** Part texture with the kit's overlay drawn on top, or null. */
	static BufferedImage texture(File kitDir, Map<String, String> cfg, String part) {
		File f = partFile(partDir(kitDir, cfg, part), part);
		if (f == null) {
			return null;
		}
		BufferedImage src;
		try {
			src = ImageIO.read(f);
		} catch (Exception e) {
			return null;
		}
		if (src == null) {
			return null;
		}
		BufferedImage t = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = t.createGraphics();
		g.drawImage(src, 0, 0, null);
		String ov = cfg.get("overlay");
		if (ov != null && ov.length() > 0) {
			File of = GdbAssets.childFile(kitDir, ov.replace('\\', File.separatorChar));
			if (of != null) {
				try {
					BufferedImage o = ImageIO.read(of);
					if (o != null) {
						g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
								RenderingHints.VALUE_INTERPOLATION_BILINEAR);
						g.drawImage(o, 0, 0, t.getWidth(), t.getHeight(), null);
					}
				} catch (Exception e) {
					// no overlay
				}
			}
		}
		g.dispose();
		return t;
	}

	/** True if the folder looks like a kitserver kit (config.txt or a kit texture). */
	static boolean isKitDir(File d) {
		return d != null && d.isDirectory()
				&& (GdbAssets.childFile(d, "config.txt") != null || partFile(d, "shirt") != null);
	}

	// ------------------------------------------------------------ drawing

	/** The mini-kit of a kit folder, scaled by s (1 = kserv size 120x230). */
	static BufferedImage miniKit(File gdbDir, File kitDir, double s) {
		Map<String, String> cfg = config(kitDir);
		int tt = templateType(gdbDir, model(cfg));
		BufferedImage shirt = texture(kitDir, cfg, "shirt");
		BufferedImage shorts = sameOr(kitDir, cfg, "shorts", shirt);
		BufferedImage socks = sameOr(kitDir, cfg, "socks", shirt);
		int w = (int) Math.ceil(W * s), h = (int) Math.ceil(H * s);
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		if (shirt == null && shorts == null && socks == null) {
			return out;
		}
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.scale(s, s);
		g.translate(OX, OY);
		if (shirt != null) {
			strip(g, shirt, SLEEVE_L[tt], 0);
			strip(g, shirt, SLEEVE_R[tt], 0);
			strip(g, shirt, SHIRT_L[tt], 0);
			strip(g, shirt, SHIRT_R[tt], 0);
		}
		if (shorts != null) {
			strip(g, shorts, SHORTS[tt], 0);
			strip(g, shorts, SHORTS2[tt], 0);
		}
		if (socks != null) {
			strip(g, socks, SHIN[tt], 0);
			fan(g, socks, FOOT[tt], 0);
			strip(g, socks, SHIN[tt], SOCK_SHIFT);
			fan(g, socks, FOOT[tt], SOCK_SHIFT);
		}
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new Color(0, 0, 0, 200));
		g.setStroke(new BasicStroke((float) (1.0 / Math.max(1, s / 1.5))));
		if (shirt != null) {
			line(g, SLEEVE_L_OUT, 0);
			line(g, SLEEVE_R_OUT, 0);
			line(g, SHIRT_OUT, 0);
		}
		if (shorts != null) {
			line(g, SHORTS_OUT, 0);
			line(g, SHORTS2_OUT, 0);
		}
		if (socks != null) {
			line(g, SOCK_OUT, 0);
			line(g, SOCK_OUT, SOCK_SHIFT);
		}
		g.dispose();
		return out;
	}

	private static BufferedImage sameOr(File kitDir, Map<String, String> cfg, String part, BufferedImage shirt) {
		File a = partFile(partDir(kitDir, cfg, part), part);
		File b = partFile(partDir(kitDir, cfg, "shirt"), "shirt");
		if (a != null && a.equals(b)) {
			return shirt;
		}
		return texture(kitDir, cfg, part);
	}

	private static void strip(Graphics2D g, BufferedImage tex, float[][] v, float dx) {
		for (int i = 0; i + 2 < v.length; i++) {
			tri(g, tex, v[i], v[i + 1], v[i + 2], dx);
		}
	}

	private static void fan(Graphics2D g, BufferedImage tex, float[][] v, float dx) {
		for (int i = 1; i + 1 < v.length; i++) {
			tri(g, tex, v[0], v[i], v[i + 1], dx);
		}
	}

	/** Draws one textured triangle (affine texture mapping, like the D3D pre-transformed vertices). */
	private static void tri(Graphics2D g, BufferedImage tex, float[] a, float[] b, float[] c, float dx) {
		double tw = tex.getWidth() / 512.0, th = tex.getHeight() / 256.0;
		double u0 = a[2] * tw, v0 = a[3] * th, u1 = b[2] * tw, v1 = b[3] * th, u2 = c[2] * tw, v2 = c[3] * th;
		double x0 = a[0] + dx, y0 = a[1], x1 = b[0] + dx, y1 = b[1], x2 = c[0] + dx, y2 = c[1];
		double det = (u1 - u0) * (v2 - v0) - (u2 - u0) * (v1 - v0);
		if (Math.abs(det) < 1e-9) {
			return;
		}
		// solve [x] = M [u v 1]
		double m00 = ((x1 - x0) * (v2 - v0) - (x2 - x0) * (v1 - v0)) / det;
		double m01 = ((x2 - x0) * (u1 - u0) - (x1 - x0) * (u2 - u0)) / det;
		double m10 = ((y1 - y0) * (v2 - v0) - (y2 - y0) * (v1 - v0)) / det;
		double m11 = ((y2 - y0) * (u1 - u0) - (y1 - y0) * (u2 - u0)) / det;
		double m02 = x0 - m00 * u0 - m01 * v0;
		double m12 = y0 - m10 * u0 - m11 * v0;
		AffineTransform at = new AffineTransform(m00, m10, m01, m11, m02, m12);
		// clip slightly larger than the triangle to hide seams between triangles
		double cx = (x0 + x1 + x2) / 3, cy = (y0 + y1 + y2) / 3;
		Path2D.Double p = new Path2D.Double();
		p.moveTo(grow(x0, cx), grow(y0, cy));
		p.lineTo(grow(x1, cx), grow(y1, cy));
		p.lineTo(grow(x2, cx), grow(y2, cy));
		p.closePath();
		Shape old = g.getClip();
		g.clip(p);
		AffineTransform keep = g.getTransform();
		g.transform(at);
		g.setComposite(AlphaComposite.SrcOver);
		g.drawImage(tex, 0, 0, null);
		g.setTransform(keep);
		g.setClip(old);
	}

	private static double grow(double v, double c) {
		double d = v - c;
		return c + d + Math.signum(d) * 0.35;
	}

	private static void line(Graphics2D g, float[][] pts, float dx) {
		Path2D.Double p = new Path2D.Double();
		p.moveTo(pts[0][0] + dx, pts[0][1]);
		for (int i = 1; i < pts.length; i++) {
			p.lineTo(pts[i][0] + dx, pts[i][1]);
		}
		g.draw(p);
	}

	/** Full texture of the kit (shirt part) with overlay, for the detail view. */
	static BufferedImage fullTexture(File kitDir) {
		Map<String, String> cfg = config(kitDir);
		return texture(kitDir, cfg, "shirt");
	}

	/** Files referenced by a kit (for copying): textures of other folders, mask. */
	static Set<String> folderRefs(Map<String, String> cfg) {
		Set<String> s = new HashSet<String>();
		for (String p : new String[] { "shirt", "shorts", "socks" }) {
			String v = cfg.get(p + ".folder");
			if (v != null && v.trim().length() > 0) {
				s.add(v.trim());
			}
		}
		return s;
	}

	/** Parses "radar.color" etc. (RRGGBB) or returns null. */
	static Color color(String hex) {
		if (hex == null) {
			return null;
		}
		String h = hex.trim();
		if (h.startsWith("#")) {
			h = h.substring(1);
		}
		if (h.length() < 6) {
			return null;
		}
		try {
			return new Color(Integer.parseInt(h.substring(0, 6), 16));
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
