package editor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/**
 * Side view of a boot from a bootserver texture (the 170x256 "C" layout):
 * the outer side of the boot (lower arm of the C, toe on the left, heel on
 * the right) is bent onto a boot silhouette, with the sole edge and studs in
 * the colours of the texture, and the sole (bottom of the texture) below.
 * The real 3D boot is inside 0_text.afs of the game, so this is an
 * approximation of how the boot looks in the game, not the flat texture.
 */
final class BootRender {

	private BootRender() {
	}

	static final int W = 320, H = 250;

	// texture regions (normalised 0..1)
	private static final double SIDE_U0 = 0.03, SIDE_U1 = 0.80; // toe .. heel
	private static final double SIDE_V_SOLE = 0.665, SIDE_V_TOP = 0.430; // sole edge .. collar/laces edge
	private static final double SOLE_U0 = 0.0, SOLE_U1 = 0.78, SOLE_V0 = 0.70, SOLE_V1 = 0.995;

	/** Boot picture (side view + sole), transparent background. */
	static BufferedImage render(BufferedImage tex) {
		BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
		if (tex == null) {
			return out;
		}
		int tw = tex.getWidth(), th = tex.getHeight();
		int[] t = tex.getRGB(0, 0, tw, th, null, 0, tw);

		// ---- side view
		int left = 14, right = W - 14, sideTop = 6;
		int soleBase = 140; // sole line at the heel
		int[] topY = new int[W], botY = new int[W];
		for (int x = left; x <= right; x++) {
			double s = (x - left) / (double) (right - left); // 0 toe .. 1 heel
			botY[x] = (int) Math.round(soleBase + 4 * s - 14 * Math.max(0, 0.16 - s) / 0.16); // toe spring
			topY[x] = (int) Math.round(sideTop + interp(s, new double[] { 0, 0.04, 0.12, 0.30, 0.50, 0.64, 0.72,
					0.80, 0.90, 0.97, 1.0 }, new double[] { 118, 100, 88, 78, 64, 40, 28, 34, 26, 22, 30 }));
		}
		Color soleCol = avg(t, tw, th, 0.25, 0.80, 0.55, 0.90);
		Color studCol = pick(t, tw, th, 0.82, 0.82);
		if (studCol == null) {
			studCol = soleCol.darker();
		}
		for (int x = left; x <= right; x++) {
			double s = (x - left) / (double) (right - left);
			double u = SIDE_U0 + s * (SIDE_U1 - SIDE_U0);
			int top = topY[x], bot = botY[x];
			// rounded toe: shrink the first columns
			if (s < 0.035) {
				double k = Math.sqrt(1 - Math.pow(1 - s / 0.035, 2));
				int mid = (top + bot) / 2;
				top = (int) (mid - (mid - top) * k);
				bot = (int) (mid + (bot - mid) * k);
			}
			for (int y = top; y <= bot; y++) {
				double f = (bot - y) / (double) Math.max(1, bot - top); // 0 sole .. 1 top
				double v = SIDE_V_SOLE + f * (SIDE_V_TOP - SIDE_V_SOLE);
				int c = sample(t, tw, th, u, v);
				if ((c >>> 24) < 60) {
					c = 0xFF000000 | (soleCol.getRGB() & 0xFFFFFF);
				}
				double shade = 0.78 + 0.32 * Math.sin(Math.PI * Math.min(1, f * 1.05)) - 0.10 * s;
				out.setRGB(x, y, shadeRGB(c, shade));
			}
		}
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		// sole edge
		Path2D.Double sole = new Path2D.Double();
		sole.moveTo(left + 2, botY[left + 2] - 1);
		for (int x = left + 2; x <= right; x += 2) {
			sole.lineTo(x, botY[x] - 1);
		}
		for (int x = right; x >= left + 2; x -= 2) {
			sole.lineTo(x, botY[x] + 7);
		}
		sole.closePath();
		g.setColor(soleCol);
		g.fill(sole);
		g.setColor(soleCol.darker().darker());
		g.setStroke(new BasicStroke(1f));
		g.draw(sole);
		// studs: four under the forefoot, two under the heel
		double[] studs = { 0.12, 0.24, 0.36, 0.48, 0.80, 0.93 };
		for (double s : studs) {
			int x = (int) (left + s * (right - left));
			int y = botY[x] + 7;
			Path2D.Double st = new Path2D.Double();
			st.moveTo(x - 7, y);
			st.lineTo(x + 7, y);
			st.lineTo(x + 4, y + 10);
			st.lineTo(x - 4, y + 10);
			st.closePath();
			g.setColor(studCol);
			g.fill(st);
			g.setColor(studCol.darker());
			g.draw(st);
		}
		// outline of the upper
		Path2D.Double up = new Path2D.Double();
		up.moveTo(left, (topY[left] + botY[left]) / 2.0);
		for (int x = left; x <= right; x += 2) {
			up.lineTo(x, topY[x]);
		}
		up.lineTo(right, botY[right]);
		g.setColor(new Color(0, 0, 0, 120));
		g.draw(up);

		// ---- sole (bottom view)
		int sy0 = 172, sy1 = H - 4, sx0 = 20, sx1 = W - 20;
		for (int y = sy0; y <= sy1; y++) {
			double fy = (y - sy0) / (double) (sy1 - sy0);
			for (int x = sx0; x <= sx1; x++) {
				double fx = (x - sx0) / (double) (sx1 - sx0);
				int c = sample(t, tw, th, SOLE_U0 + fx * (SOLE_U1 - SOLE_U0), SOLE_V0 + fy * (SOLE_V1 - SOLE_V0));
				if ((c >>> 24) >= 110) {
					out.setRGB(x, y, c | 0xFF000000);
				}
			}
		}
		g.dispose();
		return out;
	}

	private static double interp(double s, double[] xs, double[] ys) {
		for (int i = 1; i < xs.length; i++) {
			if (s <= xs[i]) {
				double k = (s - xs[i - 1]) / (xs[i] - xs[i - 1]);
				k = k * k * (3 - 2 * k); // smooth
				return ys[i - 1] + k * (ys[i] - ys[i - 1]);
			}
		}
		return ys[ys.length - 1];
	}

	/** Bilinear sample, u/v in 0..1. */
	private static int sample(int[] t, int tw, int th, double u, double v) {
		double x = Math.max(0, Math.min(tw - 1.001, u * tw - 0.5)), y = Math.max(0, Math.min(th - 1.001, v * th - 0.5));
		int x0 = (int) x, y0 = (int) y;
		double fx = x - x0, fy = y - y0;
		int c00 = t[y0 * tw + x0], c10 = t[y0 * tw + x0 + 1], c01 = t[(y0 + 1) * tw + x0], c11 = t[(y0 + 1) * tw + x0 + 1];
		int r = 0;
		for (int sh = 0; sh <= 24; sh += 8) {
			double a = ((c00 >>> sh) & 0xFF) * (1 - fx) * (1 - fy) + ((c10 >>> sh) & 0xFF) * fx * (1 - fy)
					+ ((c01 >>> sh) & 0xFF) * (1 - fx) * fy + ((c11 >>> sh) & 0xFF) * fx * fy;
			r |= (Math.min(255, (int) Math.round(a)) & 0xFF) << sh;
		}
		return r;
	}

	private static int shadeRGB(int c, double k) {
		int r = Math.min(255, (int) (((c >> 16) & 0xFF) * k));
		int g = Math.min(255, (int) (((c >> 8) & 0xFF) * k));
		int b = Math.min(255, (int) ((c & 0xFF) * k));
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private static Color avg(int[] t, int tw, int th, double u0, double v0, double u1, double v1) {
		long r = 0, g = 0, b = 0, n = 0;
		for (int y = (int) (v0 * th); y < (int) (v1 * th); y++) {
			for (int x = (int) (u0 * tw); x < (int) (u1 * tw); x++) {
				int c = t[y * tw + x];
				if ((c >>> 24) > 128) {
					r += (c >> 16) & 0xFF;
					g += (c >> 8) & 0xFF;
					b += c & 0xFF;
					n++;
				}
			}
		}
		if (n == 0) {
			return new Color(0x40, 0x40, 0x40);
		}
		return new Color((int) (r / n), (int) (g / n), (int) (b / n));
	}

	private static Color pick(int[] t, int tw, int th, double u, double v) {
		int c = t[Math.min(th - 1, (int) (v * th)) * tw + Math.min(tw - 1, (int) (u * tw))];
		return (c >>> 24) < 128 ? null : new Color(c & 0xFFFFFF);
	}
}
