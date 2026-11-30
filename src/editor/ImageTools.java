/*
 * PES Editor AIo - image helpers for emblems and logos: removing a plain
 * background (white or any single colour) that a PNG brings without
 * transparency.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.image.BufferedImage;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

final class ImageTools {

	/** How far (largest channel difference) a pixel may be from the background colour. */
	static final int TOLERANCE = 40;

	private ImageTools() {
	}

	/** True if some pixel is not fully opaque (the image already has a transparent part). */
	static boolean hasTransparency(BufferedImage img) {
		if (!img.getColorModel().hasAlpha()) {
			return false;
		}
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				if ((img.getRGB(x, y) >>> 24) < 250) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * The colour (0xRRGGBB, no alpha) of the image's border when most of it
	 * (70%) is one colour, else -1. That colour is taken as the background.
	 */
	static int borderColour(BufferedImage img) {
		int w = img.getWidth(), h = img.getHeight();
		if (w < 3 || h < 3) {
			return -1;
		}
		java.util.Map<Integer, Integer> count = new java.util.HashMap<Integer, Integer>();
		int n = 0;
		for (int x = 0; x < w; x++) {
			n += add(count, img.getRGB(x, 0)) + add(count, img.getRGB(x, h - 1));
		}
		for (int y = 1; y < h - 1; y++) {
			n += add(count, img.getRGB(0, y)) + add(count, img.getRGB(w - 1, y));
		}
		// the most common border colour, then how many border pixels are close to it
		int best = 0, bc = -1;
		for (java.util.Map.Entry<Integer, Integer> e : count.entrySet()) {
			if (e.getValue().intValue() > bc) {
				bc = e.getValue().intValue();
				best = e.getKey().intValue();
			}
		}
		int near = 0;
		for (java.util.Map.Entry<Integer, Integer> e : count.entrySet()) {
			if (diff(e.getKey().intValue(), best) <= TOLERANCE) {
				near += e.getValue().intValue();
			}
		}
		return near * 10 >= n * 7 ? best & 0xFFFFFF : -1;
	}

	private static int add(java.util.Map<Integer, Integer> m, int rgb) {
		Integer k = Integer.valueOf(rgb | 0xFF000000);
		Integer v = m.get(k);
		m.put(k, Integer.valueOf(v == null ? 1 : v.intValue() + 1));
		return 1;
	}

	/** Largest difference of the red, green and blue channels. */
	static int diff(int a, int b) {
		int dr = Math.abs(((a >> 16) & 255) - ((b >> 16) & 255));
		int dg = Math.abs(((a >> 8) & 255) - ((b >> 8) & 255));
		int db = Math.abs((a & 255) - (b & 255));
		return Math.max(dr, Math.max(dg, db));
	}

	/**
	 * Copy of img where the background (pixels of colour bg connected to the
	 * border) is transparent; the same colour inside the crest is kept. Pixels
	 * on the edge of the removed part get partial transparency so the outline
	 * is not left with a white rim.
	 */
	static BufferedImage removeBackground(BufferedImage img, int bg) {
		int w = img.getWidth(), h = img.getHeight();
		int[] px = img.getRGB(0, 0, w, h, null, 0, w);
		boolean[] gone = new boolean[px.length];
		int[] queue = new int[px.length];
		int head = 0, tail = 0;
		for (int x = 0; x < w; x++) {
			tail = seed(px, gone, queue, tail, x, bg);
			tail = seed(px, gone, queue, tail, (h - 1) * w + x, bg);
		}
		for (int y = 0; y < h; y++) {
			tail = seed(px, gone, queue, tail, y * w, bg);
			tail = seed(px, gone, queue, tail, y * w + w - 1, bg);
		}
		while (head < tail) {
			int p = queue[head++];
			int x = p % w, y = p / w;
			if (x > 0) {
				tail = seed(px, gone, queue, tail, p - 1, bg);
			}
			if (x < w - 1) {
				tail = seed(px, gone, queue, tail, p + 1, bg);
			}
			if (y > 0) {
				tail = seed(px, gone, queue, tail, p - w, bg);
			}
			if (y < h - 1) {
				tail = seed(px, gone, queue, tail, p + w, bg);
			}
		}
		int[] out = new int[px.length];
		int soft = TOLERANCE * 3;
		for (int p = 0; p < px.length; p++) {
			if (gone[p]) {
				out[p] = 0;
				continue;
			}
			int a = px[p] >>> 24;
			int x = p % w, y = p / w;
			boolean edge = (x > 0 && gone[p - 1]) || (x < w - 1 && gone[p + 1]) || (y > 0 && gone[p - w])
					|| (y < h - 1 && gone[p + w]);
			if (edge) {
				int d = diff(px[p], bg);
				if (d < soft) {
					a = a * d / soft;
				}
			}
			out[p] = (a << 24) | (px[p] & 0xFFFFFF);
		}
		BufferedImage r = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		r.setRGB(0, 0, w, h, out, 0, w);
		return r;
	}

	private static int seed(int[] px, boolean[] gone, int[] queue, int tail, int p, int bg) {
		if (!gone[p] && (px[p] >>> 24) >= 128 && diff(px[p], bg) <= TOLERANCE) {
			gone[p] = true;
			queue[tail++] = p;
		}
		return tail;
	}

	/**
	 * For an image without transparency on a plain background: shows it before
	 * and after removing the background and asks. Returns the image to use, or
	 * null if the user cancels.
	 */
	static BufferedImage askBackground(Component parent, BufferedImage img, String title) {
		if (hasTransparency(img)) {
			return img;
		}
		int bg = borderColour(img);
		if (bg == -1) {
			return img;
		}
		BufferedImage clean = removeBackground(img, bg);
		JPanel p = new JPanel(new BorderLayout(6, 6));
		String name = bg == 0xFFFFFF ? "white" : String.format("#%06X", Integer.valueOf(bg));
		p.add(new JLabel("<html>This image has no transparent background: its background is " + name
				+ ".<br>Remove it so the logo has no square around it?</html>"), BorderLayout.NORTH);
		JPanel pics = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
		pics.add(preview(img, "As it is"));
		pics.add(preview(clean, "Without background"));
		p.add(pics, BorderLayout.CENTER);
		String[] opt = { "Remove background", "Keep it", "Cancel" };
		int r = JOptionPane.showOptionDialog(parent, p, title, JOptionPane.YES_NO_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, opt, opt[0]);
		if (r == 0) {
			return clean;
		}
		return r == 1 ? img : null;
	}

	private static JPanel preview(final BufferedImage img, String label) {
		JPanel box = new JPanel(new BorderLayout(2, 2));
		JPanel pic = new JPanel() {
			private static final long serialVersionUID = 1L;

			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				for (int y = 0; y < getHeight(); y += 8) {
					for (int x = 0; x < getWidth(); x += 8) {
						g.setColor(((x + y) / 8) % 2 == 0 ? new Color(200, 200, 200) : new Color(245, 245, 245));
						g.fillRect(x, y, 8, 8);
					}
				}
				double k = Math.min((getWidth() - 4) / (double) img.getWidth(), (getHeight() - 4)
						/ (double) img.getHeight());
				int w = (int) (img.getWidth() * k), h = (int) (img.getHeight() * k);
				g.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
			}
		};
		pic.setPreferredSize(new Dimension(128, 128));
		box.add(pic, BorderLayout.CENTER);
		JLabel l = new JLabel(label, JLabel.CENTER);
		box.add(l, BorderLayout.SOUTH);
		return box;
	}
}
