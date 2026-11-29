package editor;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Menu textures of the language text archive (e_text.afs, s_text.afs, ...):
 * competition logos ("emb_eng_leag_4040" ...) and the team selection buttons
 * ("mn_ts_eng_l" ...). Reads and writes them in the AFS, or in the afs2fs
 * loose file (kitserver/dat/s_text.afs/unnamed_8.bin) when the patch uses one.
 */
public final class GameTexts {

	private final File afs;
	private final List<File> looseRoots;
	/** texture name -> places that hold it */
	private final Map<String, List<Place>> index = new LinkedHashMap<String, List<Place>>();
	private String error = "";
	private static final Set<String> BACKED_UP = new HashSet<String>();

	static final class Place {
		int entry;
		int sub;
		File loose; // null = inside the AFS
	}

	GameTexts(File textAfs, List<File> afs2fsRoots) {
		afs = textAfs;
		looseRoots = afs2fsRoots == null ? new ArrayList<File>() : afs2fsRoots;
		try {
			scan();
		} catch (Exception e) {
			error = e.toString();
		}
	}

	boolean ok() {
		return !index.isEmpty();
	}

	File file() {
		return afs;
	}

	String error() {
		return error;
	}

	boolean has(String name) {
		return index.containsKey(name);
	}

	/** Names of textures starting with prefix (e.g. "emb_eng_leag_"). */
	List<String> names(String prefix) {
		List<String> l = new ArrayList<String>();
		for (String n : index.keySet()) {
			if (n.startsWith(prefix)) {
				l.add(n);
			}
		}
		return l;
	}

	/** Where a texture is stored, for the status line. */
	String where(String name) {
		List<Place> ps = index.get(name);
		if (ps == null || ps.isEmpty()) {
			return "-";
		}
		Place p = ps.get(0);
		return p.loose != null ? p.loose.getPath() : afs.getName() + " #" + p.entry;
	}

	// ------------------------------------------------------------ reading

	private void scan() throws IOException {
		if (afs == null || !afs.isFile()) {
			error = "no se encontró el archivo de textos (e_text.afs / s_text.afs)";
			return;
		}
		RandomAccessFile raf = new RandomAccessFile(afs, "r");
		try {
			byte[] h = new byte[8];
			raf.readFully(h);
			if (h[0] != 'A' || h[1] != 'F' || h[2] != 'S') {
				error = afs.getName() + " no es un archivo AFS";
				return;
			}
			int n = u32(h, 4);
			byte[] toc = new byte[8 * n];
			raf.seek(8);
			raf.readFully(toc);
			for (int i = 0; i < n; i++) {
				int off = u32(toc, 8 * i), size = u32(toc, 8 * i + 4);
				if (size < 64 || size > (8 << 20)) {
					continue;
				}
				byte[] head = new byte[4];
				raf.seek(off & 0xffffffffL);
				raf.readFully(head);
				if (u32(head, 0) != 0x200) {
					continue;
				}
				File loose = looseFile(i);
				byte[] d;
				if (loose != null) {
					d = GdbAssets.readAll(loose);
				} else {
					d = new byte[size];
					raf.seek(off & 0xffffffffL);
					raf.readFully(d);
				}
				String[] names = containerNames(d);
				for (int k = 0; names != null && k < names.length; k++) {
					Place p = new Place();
					p.entry = i;
					p.sub = k;
					p.loose = loose;
					List<Place> l = index.get(names[k]);
					if (l == null) {
						l = new ArrayList<Place>();
						index.put(names[k], l);
					}
					l.add(p);
				}
			}
		} finally {
			raf.close();
		}
	}

	/** afs2fs override of an entry: <root>/s_text.afs/unnamed_8.bin (any zero padding). */
	private File looseFile(int entry) {
		for (File root : looseRoots) {
			File dir = GdbAssets.child(root, afs.getName());
			if (dir == null) {
				continue;
			}
			String[] l = dir.list();
			for (int i = 0; l != null && i < l.length; i++) {
				String s = l[i].toLowerCase();
				if (s.endsWith(".bin") && s.matches("^(unnamed|unknow|unknown)_0*" + entry + "\\.bin$")) {
					return new File(dir, l[i]);
				}
			}
		}
		return null;
	}

	private byte[] entryData(Place p) throws IOException {
		if (p.loose != null) {
			return GdbAssets.readAll(p.loose);
		}
		RandomAccessFile raf = new RandomAccessFile(afs, "r");
		try {
			byte[] t = new byte[8];
			raf.seek(8L + 8L * p.entry);
			raf.readFully(t);
			byte[] d = new byte[u32(t, 4)];
			raf.seek(u32(t, 0) & 0xffffffffL);
			raf.readFully(d);
			return d;
		} finally {
			raf.close();
		}
	}

	/** Image of a texture, or null. */
	BufferedImage image(String name) {
		List<Place> ps = index.get(name);
		if (ps == null) {
			return null;
		}
		try {
			Place p = ps.get(0);
			byte[] d = entryData(p);
			Container c = new Container(d);
			byte[] t = c.texture(p.sub);
			return t == null ? null : decode(t);
		} catch (Exception e) {
			return null;
		}
	}

	// ------------------------------------------------------------ writing

	/**
	 * Replaces every texture with one of these names by the image (resized to
	 * each texture's size). Returns a short report.
	 */
	String replace(List<String> names, BufferedImage img) throws IOException {
		Map<String, List<int[]>> byPlace = new LinkedHashMap<String, List<int[]>>();
		Map<String, Place> placeOf = new LinkedHashMap<String, Place>();
		for (String n : names) {
			List<Place> ps = index.get(n);
			if (ps == null) {
				continue;
			}
			for (Place p : ps) {
				String key = p.loose != null ? p.loose.getAbsolutePath() : "#" + p.entry;
				List<int[]> subs = byPlace.get(key);
				if (subs == null) {
					subs = new ArrayList<int[]>();
					byPlace.put(key, subs);
					placeOf.put(key, p);
				}
				subs.add(new int[] { p.sub });
			}
		}
		if (byPlace.isEmpty()) {
			return "no se encontró la textura en " + afs.getName();
		}
		String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
		StringBuilder rep = new StringBuilder();
		for (Map.Entry<String, List<int[]>> e : byPlace.entrySet()) {
			Place p = placeOf.get(e.getKey());
			byte[] d = entryData(p);
			Container c = new Container(d);
			for (int[] s : e.getValue()) {
				byte[] t = c.texture(s[0]);
				if (t == null) {
					continue;
				}
				c.setTexture(s[0], encode(t, img));
			}
			byte[] out = c.build();
			if (p.loose != null) {
				backup(p.loose, stamp);
				OutputStream o = new FileOutputStream(p.loose);
				try {
					o.write(out);
				} finally {
					o.close();
				}
				rep.append(p.loose.getPath()).append('\n');
			} else {
				backup(afs, stamp);
				writeEntry(p.entry, out);
				rep.append(afs.getName()).append(" entrada ").append(p.entry).append('\n');
			}
		}
		return rep.toString();
	}

	private static void backup(File f, String stamp) throws IOException {
		String key = f.getAbsolutePath();
		synchronized (BACKED_UP) {
			if (BACKED_UP.contains(key)) {
				return;
			}
			File b = new File(f.getParentFile(), f.getName() + ".bak-" + stamp);
			InputStream in = new FileInputStream(f);
			OutputStream o = new FileOutputStream(b);
			try {
				byte[] buf = new byte[1 << 20];
				int n;
				while ((n = in.read(buf)) > 0) {
					o.write(buf, 0, n);
				}
			} finally {
				in.close();
				o.close();
			}
			BACKED_UP.add(key);
		}
	}

	/** Writes an AFS entry in place, or at the end of the file if it grew. */
	private void writeEntry(int entry, byte[] data) throws IOException {
		RandomAccessFile raf = new RandomAccessFile(afs, "rw");
		try {
			byte[] h = new byte[8];
			raf.readFully(h);
			int n = u32(h, 4);
			byte[] toc = new byte[8 * n];
			raf.seek(8);
			raf.readFully(toc);
			long off = u32(toc, 8 * entry) & 0xffffffffL;
			long limit = raf.length();
			for (int i = 0; i < n; i++) {
				long o = u32(toc, 8 * i) & 0xffffffffL;
				if (o > off && o < limit) {
					limit = o;
				}
			}
			if (off + data.length > limit) {
				off = (raf.length() + 2047) / 2048 * 2048;
			}
			raf.seek(off);
			raf.write(data);
			long end = off + data.length;
			if (end >= raf.length() && end % 2048 != 0) {
				raf.setLength((end + 2047) / 2048 * 2048);
			}
			byte[] t = new byte[8];
			put32(t, 0, (int) off);
			put32(t, 4, data.length);
			raf.seek(8L + 8L * entry);
			raf.write(t);
		} finally {
			raf.close();
		}
	}

	// ------------------------------------------------------------ container

	/** PES 6 texture container (type 0x200) with zlib-compressed textures. */
	static final class Container {
		final byte[] d;
		final int n, table;
		final int[] offs;
		final byte[][] blocks;

		Container(byte[] data) throws IOException {
			d = data;
			if (u32(d, 0) != 0x200) {
				throw new IOException("no es un contenedor de texturas");
			}
			n = u32(d, 32);
			table = u32(d, 40);
			offs = new int[n];
			for (int i = 0; i < n; i++) {
				offs[i] = u32(d, 32 + table + 4 * i);
			}
			blocks = new byte[n][];
			int end = 32 + u32(d, 4);
			if (end > d.length || end <= 32) {
				end = d.length;
			}
			for (int i = 0; i < n; i++) {
				int a = 32 + offs[i];
				int b = i + 1 < n ? 32 + offs[i + 1] : end;
				if (a < 0 || b > d.length || b < a) {
					throw new IOException("contenedor dañado");
				}
				blocks[i] = Arrays.copyOfRange(d, a, b);
			}
		}

		/** Decompressed texture i, or null. */
		byte[] texture(int i) {
			byte[] b = blocks[i];
			if (b.length >= 32 && u32(b, 0) == 0x10300) {
				int cs = u32(b, 4), us = u32(b, 8);
				Inflater inf = new Inflater();
				try {
					inf.setInput(b, 32, Math.min(cs, b.length - 32));
					byte[] out = new byte[us];
					int got = 0;
					while (got < us && !inf.finished()) {
						int k = inf.inflate(out, got, us - got);
						if (k == 0) {
							break;
						}
						got += k;
					}
					return got == us ? out : null;
				} catch (Exception e) {
					return null;
				} finally {
					inf.end();
				}
			}
			if (b.length >= 32 && u32(b, 0) == 0x29857294) {
				return b;
			}
			return null;
		}

		void setTexture(int i, byte[] tex) {
			Deflater def = new Deflater(9);
			def.setInput(tex);
			def.finish();
			ByteArrayOutputStream o = new ByteArrayOutputStream();
			byte[] buf = new byte[65536];
			while (!def.finished()) {
				int k = def.deflate(buf);
				o.write(buf, 0, k);
			}
			def.end();
			byte[] z = o.toByteArray();
			int len = 32 + z.length;
			len = (len + 15) / 16 * 16;
			byte[] b = new byte[len];
			put32(b, 0, 0x10300);
			put32(b, 4, z.length);
			put32(b, 8, tex.length);
			System.arraycopy(z, 0, b, 32, z.length);
			blocks[i] = b;
		}

		byte[] build() {
			int start = 32 + offs[0];
			int total = start;
			for (int i = 0; i < n; i++) {
				total += blocks[i].length;
			}
			byte[] out = new byte[total];
			System.arraycopy(d, 0, out, 0, start);
			int pos = start;
			for (int i = 0; i < n; i++) {
				put32(out, 32 + table + 4 * i, pos - 32);
				System.arraycopy(blocks[i], 0, out, pos, blocks[i].length);
				pos += blocks[i].length;
			}
			put32(out, 4, pos - 32);
			return out;
		}
	}

	static String[] containerNames(byte[] d) {
		try {
			int n = u32(d, 32);
			if (n <= 0 || n > 4096 || 48 + 4 * n > d.length) {
				return null;
			}
			int table = 32 + u32(d, 40);
			int regionEnd = Math.min(d.length, 32 + u32(d, table));
			int[] no = new int[n];
			for (int i = 0; i < n; i++) {
				no[i] = 32 + u32(d, 48 + 4 * i);
			}
			String[] out = new String[n];
			for (int i = 0; i < n; i++) {
				int limit = regionEnd;
				for (int k = 0; k < n; k++) {
					if (no[k] > no[i] && no[k] < limit) {
						limit = no[k];
					}
				}
				int end = no[i];
				while (end < limit && d[end] != 0) {
					end++;
				}
				out[i] = new String(d, no[i], Math.max(0, end - no[i]), "ISO-8859-1");
			}
			return out;
		} catch (Exception e) {
			return null;
		}
	}

	// ------------------------------------------------------------ texture

	/** 8 bit paletted PES texture -> image (PS2 swizzle detected automatically). */
	static BufferedImage decode(byte[] t) {
		int pix = u16(t, 16), pal = u16(t, 18), w = u16(t, 20), h = u16(t, 22);
		if ((t[24] & 0xFF) != 2 || w <= 0 || h <= 0 || pix + w * h > t.length) {
			return null;
		}
		int[] p = palette(t, pal);
		byte[] px = Arrays.copyOfRange(t, pix, pix + w * h);
		if (swizzled(px, p, w, h)) {
			px = unswizzle(px, w, h);
		}
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		for (int i = 0; i < w * h; i++) {
			img.setRGB(i % w, i / w, p[px[i] & 0xFF]);
		}
		return img;
	}

	private static int[] palette(byte[] t, int pal) {
		int[] p = new int[256];
		for (int i = 0; i < 256; i++) {
			int o = pal + 4 * i;
			int a = Math.min(255, (t[o + 3] & 0xFF) * 2);
			p[i] = (a << 24) | ((t[o] & 0xFF) << 16) | ((t[o + 1] & 0xFF) << 8) | (t[o + 2] & 0xFF);
		}
		int[] q = p.clone();
		for (int b = 0; b < 256; b += 32) {
			for (int k = 0; k < 8; k++) {
				q[b + 8 + k] = p[b + 16 + k];
				q[b + 16 + k] = p[b + 8 + k];
			}
		}
		return q;
	}

	/** True when the swizzled reading gives a smoother picture. */
	private static boolean swizzled(byte[] px, int[] p, int w, int h) {
		if (w % 16 != 0 || h % 4 != 0) {
			return false;
		}
		return roughness(unswizzle(px, w, h), p, w, h) < roughness(px, p, w, h);
	}

	private static long roughness(byte[] px, int[] p, int w, int h) {
		long s = 0;
		for (int y = 0; y < h; y++) {
			for (int x = 1; x < w; x++) {
				int a = p[px[y * w + x - 1] & 0xFF], b = p[px[y * w + x] & 0xFF];
				s += Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)) + Math.abs(((a >> 8) & 255) - ((b >> 8) & 255))
						+ Math.abs((a & 255) - (b & 255));
			}
		}
		return s;
	}

	private static int swz(int x, int y, int w) {
		int bl = (y & ~0xf) * w + (x & ~0xf) * 2;
		int ss = (((y + 2) >> 2) & 1) * 4;
		int py = (((y & ~3) >> 1) + (y & 1)) & 7;
		int cl = py * w * 2 + ((x + ss) & 7) * 4;
		int bn = ((y >> 1) & 1) + ((x >> 2) & 2);
		return bl + cl + bn;
	}

	static byte[] unswizzle(byte[] in, int w, int h) {
		byte[] out = new byte[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int s = swz(x, y, w);
				out[y * w + x] = s < in.length ? in[s] : 0;
			}
		}
		return out;
	}

	static byte[] swizzle(byte[] in, int w, int h) {
		byte[] out = new byte[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int s = swz(x, y, w);
				if (s < out.length) {
					out[s] = in[y * w + x];
				}
			}
		}
		return out;
	}

	/** New texture bytes: same header and size as the old one, picture from img. */
	static byte[] encode(byte[] old, BufferedImage src) {
		int pix = u16(old, 16), pal = u16(old, 18), w = u16(old, 20), h = u16(old, 22);
		int[] oldPal = palette(old, pal);
		byte[] oldPx = Arrays.copyOfRange(old, pix, pix + w * h);
		boolean sw = swizzled(oldPx, oldPal, w, h);

		BufferedImage a = fit(src, w, h);
		int[] argb = a.getRGB(0, 0, w, h, null, 0, w);
		List<int[]> colours = new ArrayList<int[]>();
		for (int i = 0; i < argb.length; i++) {
			int al = argb[i] >>> 24;
			if (al >= 8) {
				colours.add(new int[] { (argb[i] >> 16) & 255, (argb[i] >> 8) & 255, argb[i] & 255, al });
			}
		}
		List<int[]> pals = medianCut(colours, 255);
		int[] palArgb = new int[256];
		for (int i = 0; i < pals.size(); i++) {
			int[] c = pals.get(i);
			palArgb[i + 1] = (c[3] << 24) | (c[0] << 16) | (c[1] << 8) | c[2];
		}
		byte[] px = new byte[w * h];
		Map<Integer, Integer> memo = new java.util.HashMap<Integer, Integer>();
		for (int i = 0; i < argb.length; i++) {
			int al = argb[i] >>> 24;
			if (al < 8) {
				continue;
			}
			Integer key = Integer.valueOf(argb[i]);
			Integer best = memo.get(key);
			if (best == null) {
				int r = (argb[i] >> 16) & 255, g = (argb[i] >> 8) & 255, b = argb[i] & 255;
				int bi = 1;
				long bd = Long.MAX_VALUE;
				for (int k = 0; k < pals.size(); k++) {
					int[] c = pals.get(k);
					long dd = (long) (c[0] - r) * (c[0] - r) + (long) (c[1] - g) * (c[1] - g) + (long) (c[2] - b) * (c[2] - b)
							+ 2L * (c[3] - al) * (c[3] - al);
					if (dd < bd) {
						bd = dd;
						bi = k + 1;
					}
				}
				best = Integer.valueOf(bi);
				memo.put(key, best);
			}
			px[i] = (byte) best.intValue();
		}
		if (sw) {
			px = swizzle(px, w, h);
		}
		byte[] t = old.clone();
		// palette: PS2 CLUT order (swap 8-15 / 16-23 of each 32) and alpha 0-128
		int[] stored = palArgb.clone();
		for (int b = 0; b < 256; b += 32) {
			for (int k = 0; k < 8; k++) {
				stored[b + 8 + k] = palArgb[b + 16 + k];
				stored[b + 16 + k] = palArgb[b + 8 + k];
			}
		}
		for (int i = 0; i < 256; i++) {
			int o = pal + 4 * i;
			int c = stored[i];
			t[o] = (byte) ((c >> 16) & 255);
			t[o + 1] = (byte) ((c >> 8) & 255);
			t[o + 2] = (byte) (c & 255);
			t[o + 3] = (byte) (((c >>> 24) * 128 + 127) / 255);
		}
		System.arraycopy(px, 0, t, pix, px.length);
		return t;
	}

	/** Scales keeping the proportions, centred on a transparent canvas. */
	static BufferedImage fit(BufferedImage src, int w, int h) {
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		double k = Math.min(w / (double) src.getWidth(), h / (double) src.getHeight());
		int sw = Math.max(1, (int) Math.round(src.getWidth() * k));
		int sh = Math.max(1, (int) Math.round(src.getHeight() * k));
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(src, (w - sw) / 2, (h - sh) / 2, sw, sh, null);
		g.dispose();
		return out;
	}

	/** Median cut over RGBA vectors. */
	static List<int[]> medianCut(List<int[]> colours, int max) {
		Set<Long> uniq = new HashSet<Long>();
		List<int[]> distinct = new ArrayList<int[]>();
		for (int[] c : colours) {
			long key = ((long) c[0] << 24) | (c[1] << 16) | (c[2] << 8) | c[3];
			if (uniq.add(key)) {
				distinct.add(c);
			}
		}
		if (distinct.size() <= max) {
			return distinct;
		}
		List<List<int[]>> boxes = new ArrayList<List<int[]>>();
		boxes.add(new ArrayList<int[]>(colours));
		while (boxes.size() < max) {
			int bi = -1, range = 0, ch = 0;
			for (int i = 0; i < boxes.size(); i++) {
				List<int[]> bx = boxes.get(i);
				if (bx.size() < 2) {
					continue;
				}
				for (int c = 0; c < 4; c++) {
					int lo = 255, hi = 0;
					for (int[] v : bx) {
						lo = Math.min(lo, v[c]);
						hi = Math.max(hi, v[c]);
					}
					if (hi - lo > range) {
						range = hi - lo;
						bi = i;
						ch = c;
					}
				}
			}
			if (bi < 0) {
				break;
			}
			final int cc = ch;
			List<int[]> bx = boxes.remove(bi);
			java.util.Collections.sort(bx, new java.util.Comparator<int[]>() {
				public int compare(int[] x, int[] y) {
					return x[cc] - y[cc];
				}
			});
			int mid = bx.size() / 2;
			boxes.add(new ArrayList<int[]>(bx.subList(0, mid)));
			boxes.add(new ArrayList<int[]>(bx.subList(mid, bx.size())));
		}
		List<int[]> pal = new ArrayList<int[]>();
		for (List<int[]> bx : boxes) {
			if (bx.isEmpty()) {
				continue;
			}
			long[] s = new long[4];
			for (int[] v : bx) {
				for (int c = 0; c < 4; c++) {
					s[c] += v[c];
				}
			}
			pal.add(new int[] { (int) (s[0] / bx.size()), (int) (s[1] / bx.size()), (int) (s[2] / bx.size()),
					(int) (s[3] / bx.size()) });
		}
		return pal;
	}

	static int u16(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8);
	}

	static int u32(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
	}

	static void put32(byte[] b, int o, int v) {
		b[o] = (byte) v;
		b[o + 1] = (byte) (v >> 8);
		b[o + 2] = (byte) (v >> 16);
		b[o + 3] = (byte) (v >> 24);
	}
}
