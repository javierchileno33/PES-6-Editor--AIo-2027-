package editor;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Inflater;

import javax.swing.JPanel;

/**
 * Draws a PES 6 face / hair model (.bin of the kitserver GDB) in 3D with its
 * texture, like the game shows it: the .bin holds the mesh (vertices with
 * position, normal*8 and UV, plus one triangle strip) and the texture; the
 * HD ".png" next to the .bin replaces the texture (fserv).
 *
 * Model layout (decompressed): u32 count, u32 8, u32 offsets[count]; entry 0
 * starts with 0x20040520; header u32[4] = vertex block, u32[5] = index block
 * (relative to the entry). Vertex block: +8 u16 count, +10 u16 stride, data
 * from +16 (x, y, z, nx*8, ny*8, nz*8, u, v floats). Index block: u16 count,
 * then the strip.
 */
final class HeadRender {

	private HeadRender() {
	}

	static final class Mesh {
		float[] p; // x y z
		float[] n; // normals
		float[] uv;
		int[] tri;
		BufferedImage tex;
		int texW, texH;
		int[] texel;
	}

	private static final Map<String, Mesh> CACHE = Collections.synchronizedMap(new HashMap<String, Mesh>());

	/** Mesh of a face/hair .bin with the given texture (HD png or the .bin one). Null if unreadable. */
	static Mesh load(File bin, BufferedImage tex) {
		if (bin == null || !bin.isFile()) {
			return null;
		}
		String key = bin.getAbsolutePath() + "|" + bin.lastModified() + "|" + System.identityHashCode(tex);
		Mesh m = CACHE.get(key);
		if (m != null) {
			return m;
		}
		try {
			m = parse(GdbAssets.readAll(bin));
		} catch (Exception e) {
			m = null;
		}
		if (m == null) {
			return null;
		}
		if (tex == null) {
			try {
				tex = GdbAssets.decodeBin(GdbAssets.readAll(bin));
			} catch (Exception e) {
				tex = null;
			}
		}
		setTexture(m, tex);
		if (CACHE.size() > 60) {
			CACHE.clear();
		}
		CACHE.put(key, m);
		return m;
	}

	private static void setTexture(Mesh m, BufferedImage tex) {
		m.tex = tex;
		if (tex != null) {
			m.texW = tex.getWidth();
			m.texH = tex.getHeight();
			m.texel = tex.getRGB(0, 0, m.texW, m.texH, null, 0, m.texW);
		}
	}

	static Mesh parse(byte[] b) throws Exception {
		byte[] d = b;
		if (b.length > 32 && u32(b, 0) == 0x00010600) {
			int cs = u32(b, 4), us = u32(b, 8);
			Inflater inf = new Inflater();
			inf.setInput(b, 32, Math.min(cs, b.length - 32));
			d = new byte[us];
			int n = 0;
			while (n < us && !inf.finished()) {
				int r = inf.inflate(d, n, us - n);
				if (r == 0 && (inf.needsInput() || inf.needsDictionary())) {
					break;
				}
				n += r;
			}
			inf.end();
		}
		int count = u32(d, 0);
		if (count < 1 || count > 16) {
			return null;
		}
		int e0 = u32(d, 8);
		if (e0 <= 0 || e0 + 24 > d.length || u32(d, e0) != 0x20040520) {
			return null;
		}
		int vb = e0 + u32(d, e0 + 16);
		int ib = e0 + u32(d, e0 + 20);
		if (vb + 16 > d.length || ib + 2 > d.length) {
			return null;
		}
		int nv = u16(d, vb + 8), stride = u16(d, vb + 10);
		if (stride < 32 || nv <= 0 || vb + 16 + nv * stride > d.length) {
			return null;
		}
		Mesh m = new Mesh();
		m.p = new float[nv * 3];
		m.n = new float[nv * 3];
		m.uv = new float[nv * 2];
		for (int i = 0; i < nv; i++) {
			int o = vb + 16 + i * stride;
			for (int k = 0; k < 3; k++) {
				m.p[i * 3 + k] = f32(d, o + k * 4);
				m.n[i * 3 + k] = f32(d, o + 12 + k * 4) / 8f;
			}
			m.uv[i * 2] = f32(d, o + 24);
			m.uv[i * 2 + 1] = f32(d, o + 28);
		}
		int ni = u16(d, ib);
		if (ib + 2 + ni * 2 > d.length) {
			return null;
		}
		List<Integer> t = new ArrayList<Integer>();
		for (int i = 0; i + 2 < ni; i++) {
			int a = u16(d, ib + 2 + i * 2), bb = u16(d, ib + 4 + i * 2), c = u16(d, ib + 6 + i * 2);
			if (a == bb || bb == c || a == c || a >= nv || bb >= nv || c >= nv || !ok(m, a) || !ok(m, bb)
					|| !ok(m, c)) {
				continue;
			}
			t.add(a);
			t.add(bb);
			t.add(c);
		}
		m.tri = new int[t.size()];
		for (int i = 0; i < m.tri.length; i++) {
			m.tri[i] = t.get(i);
		}
		return m;
	}

	/** Vertices far from the head (hidden parts / garbage) are skipped. */
	private static boolean ok(Mesh m, int i) {
		for (int k = 0; k < 3; k++) {
			float v = m.p[i * 3 + k];
			if (Float.isNaN(v) || Float.isInfinite(v) || Math.abs(v) > 120f) {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------ render

	/**
	 * Renders the meshes (face first, then hair) turned by yaw degrees
	 * (0 = front). Framing uses the face (or the hair when there is no face).
	 */
	static BufferedImage render(Mesh face, Mesh hair, double yawDeg, int w, int h, Color bg) {
		int ss = 2, W = w * ss, H = h * ss;
		int[] px = new int[W * H];
		float[] zb = new float[W * H];
		Arrays.fill(zb, -Float.MAX_VALUE);
		int bgc = bg == null ? 0 : bg.getRGB();
		Arrays.fill(px, bgc);
		double a = Math.toRadians(yawDeg), ca = Math.cos(a), sa = Math.sin(a);

		// framing: 3..97 percentiles of the projected points
		Mesh frame = face != null ? face : hair;
		if (frame == null) {
			return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		}
		List<Mesh> all = new ArrayList<Mesh>();
		if (face != null) {
			all.add(face);
		}
		if (hair != null) {
			all.add(hair);
		}
		// only the head: y (down) between the top of the hair and just under the chin
		List<Float> lx0 = new ArrayList<Float>(), ly0 = new ArrayList<Float>();
		for (Mesh m : all) {
			boolean[] used = new boolean[m.p.length / 3];
			for (int t : m.tri) {
				used[t] = true;
			}
			for (int i = 0; i < used.length; i++) {
				float y = m.p[i * 3 + 1];
				if (used[i] && y > -100f && y < 22f) {
					lx0.add((float) sx(m, i, ca, sa));
					ly0.add(y);
				}
			}
		}
		float[] sxs = new float[lx0.size()], sys = new float[ly0.size()];
		for (int i = 0; i < sxs.length; i++) {
			sxs[i] = lx0.get(i);
			sys[i] = ly0.get(i);
		}
		Arrays.sort(sxs);
		Arrays.sort(sys);
		float x0 = pct(sxs, 0.01), x1 = pct(sxs, 0.99), y0 = pct(sys, 0.01), y1 = pct(sys, 0.995);
		float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
		float span = Math.max((x1 - x0) / W, (y1 - y0) / H) * 1.12f;
		if (span <= 0) {
			span = 1;
		}
		// light (camera space): from the front, a bit from above and the left
		double lx = 0.45, ly = -0.55, lz = 0.70; // x = right, y = down, z = towards viewer
		double ll = Math.sqrt(lx * lx + ly * ly + lz * lz);
		lx /= ll;
		ly /= ll;
		lz /= ll;

		for (Mesh m : all) {
			int nv = m.p.length / 3;
			float[] X = new float[nv], Y = new float[nv], Z = new float[nv], L = new float[nv];
			for (int i = 0; i < nv; i++) {
				double x = m.p[i * 3], y = m.p[i * 3 + 1], z = m.p[i * 3 + 2];
				double depth = x * ca - z * sa; // model +x looks at the camera
				double side = -(x * sa + z * ca);
				X[i] = (float) ((side - cx) / span + W / 2.0);
				Y[i] = (float) ((y - cy) / span + H / 2.0);
				Z[i] = (float) depth;
				double nx = m.n[i * 3], ny = m.n[i * 3 + 1], nz = m.n[i * 3 + 2];
				double nd = nx * ca - nz * sa, ns = -(nx * sa + nz * ca);
				double dot = ns * lx + ny * ly + nd * lz;
				L[i] = (float) (0.42 + 0.68 * Math.abs(dot));
			}
			for (int t = 0; t + 2 < m.tri.length; t += 3) {
				raster(m, m.tri[t], m.tri[t + 1], m.tri[t + 2], X, Y, Z, L, px, zb, W, H);
			}
		}
		BufferedImage big = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
		big.setRGB(0, 0, W, H, px, 0, W);
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(big, 0, 0, w, h, null);
		g.dispose();
		return out;
	}

	private static double sx(Mesh m, int i, double ca, double sa) {
		double x = m.p[i * 3], z = m.p[i * 3 + 2];
		return -(x * sa + z * ca);
	}

	private static float pct(float[] sorted, double q) {
		if (sorted.length == 0) {
			return 0;
		}
		return sorted[Math.min(sorted.length - 1, (int) (q * sorted.length))];
	}

	private static void raster(Mesh m, int i0, int i1, int i2, float[] X, float[] Y, float[] Z, float[] L,
			int[] px, float[] zb, int W, int H) {
		float x0 = X[i0], y0 = Y[i0], x1 = X[i1], y1 = Y[i1], x2 = X[i2], y2 = Y[i2];
		float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
		if (Math.abs(area) < 1e-6f) {
			return;
		}
		int minX = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2))));
		int maxX = Math.min(W - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
		int minY = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2))));
		int maxY = Math.min(H - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
		if (minX > maxX || minY > maxY) {
			return;
		}
		float u0 = m.uv[i0 * 2], v0 = m.uv[i0 * 2 + 1], u1 = m.uv[i1 * 2], v1 = m.uv[i1 * 2 + 1];
		float u2 = m.uv[i2 * 2], v2 = m.uv[i2 * 2 + 1];
		float inv = 1f / area;
		for (int y = minY; y <= maxY; y++) {
			float py = y + 0.5f;
			for (int x = minX; x <= maxX; x++) {
				float pxf = x + 0.5f;
				float w0 = ((x1 - pxf) * (y2 - py) - (x2 - pxf) * (y1 - py)) * inv;
				float w1 = ((x2 - pxf) * (y0 - py) - (x0 - pxf) * (y2 - py)) * inv;
				float w2 = 1f - w0 - w1;
				if (w0 < -0.001f || w1 < -0.001f || w2 < -0.001f) {
					continue;
				}
				float z = w0 * Z[i0] + w1 * Z[i1] + w2 * Z[i2];
				int k = y * W + x;
				if (z <= zb[k]) {
					continue;
				}
				int c;
				if (m.texel != null) {
					float u = w0 * u0 + w1 * u1 + w2 * u2, v = w0 * v0 + w1 * v1 + w2 * v2;
					u -= (float) Math.floor(u);
					v -= (float) Math.floor(v);
					int tx = Math.min(m.texW - 1, (int) (u * m.texW));
					int ty = Math.min(m.texH - 1, (int) (v * m.texH));
					c = m.texel[ty * m.texW + tx];
					if ((c >>> 24) < 110) {
						continue; // transparent (hair strands)
					}
				} else {
					c = 0xFFD8A880;
				}
				float l = w0 * L[i0] + w1 * L[i1] + w2 * L[i2];
				int r = Math.min(255, (int) (((c >> 16) & 0xFF) * l));
				int g = Math.min(255, (int) (((c >> 8) & 0xFF) * l));
				int bl = Math.min(255, (int) ((c & 0xFF) * l));
				px[k] = 0xFF000000 | (r << 16) | (g << 8) | bl;
				zb[k] = z;
			}
		}
	}

	private static int u32(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
	}

	private static int u16(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8);
	}

	private static float f32(byte[] b, int o) {
		return Float.intBitsToFloat(u32(b, o));
	}

	// ------------------------------------------------------------ view

	/** Panel with a head that turns when dragged with the mouse. */
	static class View extends JPanel {
		private Mesh face, hair;
		private double yaw, defYaw;
		private BufferedImage img;
		private String empty = "";
		private int lastX;
		private boolean dragging;
		private final Color back = new Color(0x30, 0x30, 0x38);

		View(int w, int h, double defaultYaw) {
			setPreferredSize(new Dimension(w, h));
			setBackground(back);
			defYaw = defaultYaw;
			yaw = defaultYaw;
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			MouseAdapter ma = new MouseAdapter() {
				public void mousePressed(MouseEvent e) {
					lastX = e.getX();
					dragging = false;
				}

				public void mouseDragged(MouseEvent e) {
					if (face == null && hair == null) {
						return;
					}
					dragging = true;
					yaw += (e.getX() - lastX) * 1.5;
					lastX = e.getX();
					img = null;
					repaint();
				}

				public void mouseReleased(MouseEvent e) {
					dragging = false;
				}
			};
			addMouseListener(ma);
			addMouseMotionListener(ma);
		}

		boolean wasDragged() {
			return dragging;
		}

		void set(Mesh f, Mesh h, String emptyText) {
			face = f;
			hair = h;
			empty = emptyText == null ? "" : emptyText;
			yaw = defYaw;
			img = null;
			repaint();
		}

		boolean hasModel() {
			return face != null || hair != null;
		}

		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			int W = getWidth(), H = getHeight();
			if (face == null && hair == null) {
				g0.setColor(new Color(0xA0, 0xA0, 0xA8));
				g0.setFont(getFont().deriveFont(10f));
				java.awt.FontMetrics fm = g0.getFontMetrics();
				int y = H / 2;
				for (String line : empty.split("\n")) {
					g0.drawString(line, (W - fm.stringWidth(line)) / 2, y);
					y += fm.getHeight();
				}
				return;
			}
			if (img == null || img.getWidth() != W || img.getHeight() != H) {
				img = render(face, hair, yaw, Math.max(8, W), Math.max(8, H), null);
			}
			g0.drawImage(img, 0, 0, null);
		}
	}
}
