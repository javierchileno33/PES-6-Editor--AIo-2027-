package editor;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;

import javax.imageio.ImageIO;

/**
 * Reads the kitserver GDB (faces, hair, boots, skins) of the PES 6 folder set
 * for the in-game emblems, so the squad window can show what a player looks
 * like in the game.
 */
public final class GdbAssets {

	private static final Pattern LINE = Pattern
			.compile("^\\s*(\\d+)\\s*,\\s*\"([^\"]*)\"(?:\\s*,\\s*\"([^\"]*)\")?");

	private final File gdb;
	private final Map<String, Map<Integer, String[]>> maps = new HashMap<String, Map<Integer, String[]>>();
	private final Map<String, Object> cache = new HashMap<String, Object>();
	private Map<Integer, String> groups;

	GdbAssets(File gdbDir) {
		gdb = gdbDir;
	}

	File dir() {
		return gdb;
	}

	boolean ok() {
		return gdb != null && gdb.isDirectory();
	}

	/** Forget cached maps (after the import wrote to them). */
	synchronized void invalidate() {
		maps.clear();
		cache.clear();
		groups = null;
	}

	/** Finds a sub folder ignoring case (Kitserver / kitserver ...). */
	static File child(File dir, String name) {
		if (dir == null) {
			return null;
		}
		File f = new File(dir, name);
		if (f.isDirectory()) {
			return f;
		}
		String[] list = dir.list();
		if (list != null) {
			for (int i = 0; i < list.length; i++) {
				if (list[i].equalsIgnoreCase(name)) {
					f = new File(dir, list[i]);
					if (f.isDirectory()) {
						return f;
					}
				}
			}
		}
		return null;
	}

	/** A file in dir ignoring the case of its name (and a relative sub path), or null. */
	static File childFile(File dir, String name) {
		if (dir == null || name == null) {
			return null;
		}
		File f = new File(dir, name);
		if (f.isFile()) {
			return f;
		}
		String n = name.replace('\\', '/');
		int k = n.lastIndexOf('/');
		File d = dir;
		if (k >= 0) {
			for (String part : n.substring(0, k).split("/")) {
				if (part.length() > 0) {
					d = child(d, part);
				}
				if (d == null) {
					return null;
				}
			}
			n = n.substring(k + 1);
		}
		String[] l = d.list();
		for (int i = 0; l != null && i < l.length; i++) {
			if (l[i].equalsIgnoreCase(n) && new File(d, l[i]).isFile()) {
				return new File(d, l[i]);
			}
		}
		return null;
	}

	File categoryDir(String category) {
		return ok() ? child(gdb, category) : null;
	}

	/** Path written in <category>/map.txt for this id, or null. */
	synchronized String mapped(String category, int id) {
		String[] v = map(category).get(Integer.valueOf(id));
		return v == null ? null : v[0];
	}

	/** How many players use each path of <category>/map.txt (key: norm(path)). */
	synchronized Map<String, Integer> usage(String category) {
		Map<String, Integer> u = new HashMap<String, Integer>();
		for (String[] v : map(category).values()) {
			String k = norm(v[0]);
			Integer n = u.get(k);
			u.put(k, n == null ? 1 : n + 1);
		}
		return u;
	}

	/** Comparable form of a map path. */
	static String norm(String rel) {
		String r = rel == null ? "" : rel.trim().replace('/', '\\').toLowerCase();
		while (r.startsWith("\\")) {
			r = r.substring(1);
		}
		return r;
	}

	/** Second path of the line (gloves in skins/map.txt), or null. */
	synchronized String mapped2(String category, int id) {
		String[] v = map(category).get(Integer.valueOf(id));
		return v == null ? null : v[1];
	}

	/** Resolves a map path relative to the category folder. */
	File resolve(String category, String rel) {
		File cat = categoryDir(category);
		if (rel == null || cat == null) {
			return null;
		}
		String r = rel.replace('\\', File.separatorChar).replace('/', File.separatorChar);
		File f = new File(cat, r);
		if (!f.exists()) {
			// some modules (Teams Logo) keep the files under "textures"
			File t = child(cat, "textures");
			if (t != null && new File(t, r).exists()) {
				return new File(t, r);
			}
		}
		return f;
	}

	/** The file the GDB map points to (may not exist). */
	synchronized File file(String category, int id) {
		return resolve(category, mapped(category, id));
	}

	private Map<Integer, String[]> map(String category) {
		Map<Integer, String[]> m = maps.get(category);
		if (m != null) {
			return m;
		}
		m = new HashMap<Integer, String[]>();
		maps.put(category, m);
		String[] lines = lines(category);
		for (int i = 0; i < lines.length; i++) {
			Matcher mt = LINE.matcher(lines[i]);
			if (mt.find()) {
				try {
					String g = mt.group(3);
					m.put(Integer.valueOf(mt.group(1)), new String[] { mt.group(2).trim(),
							g == null ? null : g.trim() });
				} catch (NumberFormatException e) {
					// ignore
				}
			}
		}
		return m;
	}

	File mapFile(String category) {
		File cat = categoryDir(category);
		return cat == null ? null : new File(cat, "map.txt");
	}

	/** Lines of <category>/map.txt (empty if missing). */
	String[] lines(String category) {
		File f = mapFile(category);
		if (f == null || !f.isFile()) {
			return new String[0];
		}
		try {
			return decode(readAll(f)).split("\r?\n", -1);
		} catch (IOException e) {
			return new String[0];
		}
	}

	/** Writes text with the same encoding (and BOM) the original bytes had. */
	static void writeLike(File f, String text, byte[] original) throws IOException {
		boolean bom = original.length >= 3 && (original[0] & 0xFF) == 0xEF && (original[1] & 0xFF) == 0xBB
				&& (original[2] & 0xFF) == 0xBF;
		boolean utf8 = bom;
		if (!utf8) {
			boolean non = false;
			for (int i = 0; i < original.length && !non; i++) {
				non = original[i] < 0;
			}
			if (non) {
				try {
					java.nio.charset.Charset.forName("UTF-8").newDecoder()
							.decode(java.nio.ByteBuffer.wrap(original));
					utf8 = true;
				} catch (Exception e) {
					utf8 = false;
				}
			}
		}
		java.io.OutputStream o = new java.io.FileOutputStream(f);
		try {
			if (bom) {
				o.write(new byte[] { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF });
			}
			o.write(text.getBytes(utf8 ? "UTF-8" : "windows-1252"));
		} finally {
			o.close();
		}
	}

	/** UTF-8 (with or without BOM) when valid, otherwise Windows-1252. */
	static String decode(byte[] raw) {
		int off = 0;
		if (raw.length >= 3 && (raw[0] & 0xFF) == 0xEF && (raw[1] & 0xFF) == 0xBB
				&& (raw[2] & 0xFF) == 0xBF) {
			off = 3;
		}
		try {
			java.nio.charset.CharsetDecoder dec = java.nio.charset.Charset.forName("UTF-8")
					.newDecoder();
			return dec.decode(java.nio.ByteBuffer.wrap(raw, off, raw.length - off)).toString();
		} catch (Exception e) {
			try {
				return new String(raw, off, raw.length - off, "windows-1252");
			} catch (java.io.UnsupportedEncodingException e2) {
				return new String(raw, off, raw.length - off);
			}
		}
	}

	/**
	 * League / group of a kit id, read from the "# ..." section titles of
	 * uni/map.txt (GDB Manager style). Null if the map has no sections.
	 */
	synchronized String group(int kitId) {
		if (groups == null) {
			groups = new HashMap<Integer, String>();
			String[] lines = lines("uni");
			String header = null;
			int sectionNo = 0;
			Map<String, List<Object[]>> sections = new java.util.LinkedHashMap<String, List<Object[]>>();
			Pattern num = Pattern.compile("^\\s*(\\d+)\\s*,\\s*\"([^\"]*)\"");
			for (int i = 0; i < lines.length; i++) {
				String l = lines[i].trim();
				if (l.startsWith("#")) {
					String h = l.replaceFirst("^#+", "").trim();
					// ignore commented-out entries and tool banners
					if (h.length() > 0 && !h.matches("^\\d+\\s*,.*")
							&& !h.toLowerCase().startsWith("map generated")
							&& !h.toLowerCase().startsWith("last updated")
							&& !h.toLowerCase().startsWith("format")) {
						header = h;
						sectionNo++;
					}
					continue;
				}
				Matcher mt = num.matcher(l);
				if (mt.find()) {
					int id;
					try {
						id = Integer.parseInt(mt.group(1));
					} catch (NumberFormatException e) {
						continue;
					}
					if (header == null) {
						String g = folderGroup(mt.group(2));
						if (g != null && g.length() > 0) {
							groups.put(Integer.valueOf(id), g);
						}
						continue;
					}
					List<Object[]> sec = sections.get(header + "\u0000" + sectionNo);
					if (sec == null) {
						sec = new ArrayList<Object[]>();
						sections.put(header + "\u0000" + sectionNo, sec);
					}
					sec.add(new Object[] { Integer.valueOf(id), mt.group(2) });
				}
			}
			// one name per section: the kit folder name that matches the title
			// (nicer case), else the title itself
			for (Map.Entry<String, List<Object[]>> e : sections.entrySet()) {
				String header0 = e.getKey().substring(0, e.getKey().indexOf('\u0000'));
				String plain = pretty(header0, null);
				String name = plain;
				for (Object[] o : e.getValue()) {
					String pr = pretty(header0, (String) o[1]);
					if (!pr.equals(plain)) {
						name = pr;
						break;
					}
				}
				for (Object[] o : e.getValue()) {
					groups.put((Integer) o[0], name);
				}
			}
		}
		return groups.get(Integer.valueOf(kitId));
	}

	/** "7 PREMIER LEAGUE" -> "Premier League" (using the kit folder name when it matches). */
	static String pretty(String header, String path) {
		String h = header.replaceFirst("^[0-9]+([-\\s.][0-9]+)*[\\s.)-]*", "").trim();
		if (h.length() == 0) {
			h = header.trim();
		}
		if (path != null) {
			String p = path.replace('/', '\\');
			int k = p.indexOf('\\');
			if (k > 0) {
				String folder = p.substring(0, k).replaceFirst("^[0-9]+([-\\s.][0-9]+)*[\\s.)-]*", "").trim();
				if (folder.length() > 0 && dist(letters(folder).toLowerCase(), letters(h).toLowerCase()) <= 2) {
					return folder;
				}
			}
		}
		return h;
	}

	/** "00 Selecciones\\Europa\\0Austria 2026" -> "Selecciones / Europa". */
	static String folderGroup(String path) {
		String p = path.replace('/', '\\');
		int k = p.lastIndexOf('\\');
		if (k <= 0) {
			return null;
		}
		String[] parts = p.substring(0, k).split("\\\\");
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < parts.length; i++) {
			String x = parts[i].replaceFirst("^[0-9]+([-\\s.][0-9]+)*[\\s.)-]*", "").trim();
			if (x.length() == 0) {
				continue;
			}
			if (b.length() > 0) {
				b.append(" / ");
			}
			b.append(x);
		}
		return b.length() == 0 ? null : b.toString();
	}

	private static int dist(String a, String b) {
		int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) {
			prev[j] = j;
		}
		for (int i = 1; i <= a.length(); i++) {
			cur[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + c);
			}
			int[] t = prev;
			prev = cur;
			cur = t;
		}
		return prev[b.length()];
	}

	private static String letters(String s) {
		return s.replaceAll("[^A-Za-z]", "");
	}

	/** Face texture of a GDB face .bin (64x128), or null. */
	synchronized BufferedImage face(int id) {
		return binTexture("faces", id);
	}

	/** Hair texture of a GDB hair .bin, or null. */
	synchronized BufferedImage hair(int id) {
		return binTexture("hair", id);
	}

	/** Boots texture (PNG) from GDB/boots, or null. */
	synchronized BufferedImage boots(int id) {
		return png("boots", id);
	}

	/** Skin/tattoo texture (PNG) from GDB/skins, or null. */
	synchronized BufferedImage skin(int id) {
		return png("skins", id);
	}

	private BufferedImage png(String category, int id) {
		File f = file(category, id);
		if (f == null || !f.isFile()) {
			return null;
		}
		String key = f.getAbsolutePath();
		if (cache.containsKey(key)) {
			return (BufferedImage) cache.get(key);
		}
		BufferedImage img = null;
		try {
			img = ImageIO.read(f);
		} catch (Exception e) {
			img = null;
		}
		cache.put(key, img);
		return img;
	}

	/** "<name>.png" beside a face/hair .bin (kitserver HD texture), or null. */
	static File companionPng(File bin) {
		if (bin == null || !bin.getName().toLowerCase().endsWith(".bin")) {
			return null;
		}
		String base = bin.getName().substring(0, bin.getName().length() - 4);
		File dir = bin.getParentFile();
		File p = new File(dir, base + ".png");
		if (p.isFile()) {
			return p;
		}
		String[] l = dir == null ? null : dir.list();
		for (int i = 0; l != null && i < l.length; i++) {
			if (l[i].equalsIgnoreCase(base + ".png")) {
				return new File(dir, l[i]);
			}
		}
		return null;
	}

	private BufferedImage binTexture(String category, int id) {
		File f = file(category, id);
		if (f == null || !f.isFile()) {
			return null;
		}
		File png = companionPng(f);
		if (png != null) {
			String pk = png.getAbsolutePath();
			if (!cache.containsKey(pk)) {
				BufferedImage im = null;
				try {
					im = ImageIO.read(png);
				} catch (Exception e) {
					im = null;
				}
				cache.put(pk, im);
			}
			if (cache.get(pk) != null) {
				return (BufferedImage) cache.get(pk);
			}
		}
		String key = f.getAbsolutePath();
		if (cache.containsKey(key)) {
			return (BufferedImage) cache.get(key);
		}
		BufferedImage img = null;
		try {
			img = decodeBin(readAll(f));
		} catch (Exception e) {
			img = null;
		}
		cache.put(key, img);
		return img;
	}

	/** Decodes the first 8-bit texture inside a (compressed) PES 6 model bin. */
	static BufferedImage decodeBin(byte[] b) throws Exception {
		byte[] d = b;
		if (b.length > 32 && u32(b, 0) == 0x00010600) {
			int cs = u32(b, 4);
			int us = u32(b, 8);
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
		for (int o = 0; o + 32 < d.length; o += 4) {
			if ((d[o] & 0xFF) == 0x94 && (d[o + 1] & 0xFF) == 0x72
					&& (d[o + 2] & 0xFF) == 0x85 && (d[o + 3] & 0xFF) == 0x29) {
				BufferedImage img = texture(d, o);
				if (img != null) {
					return img;
				}
			}
		}
		return null;
	}

	private static BufferedImage texture(byte[] d, int o) {
		int pix = u16(d, o + 16);
		int pal = u16(d, o + 18);
		int w = u16(d, o + 20);
		int h = u16(d, o + 22);
		int bpp = d[o + 24] & 0xFF; // 0x02 = 8 bit paletted
		if (w <= 0 || h <= 0 || w > 2048 || h > 2048) {
			return null;
		}
		int colors = 256;
		if (bpp != 2 && pal + 64 <= d.length && pix - pal == 64) {
			colors = 16;
		}
		if (o + pal + colors * 4 > d.length) {
			return null;
		}
		int[] p = new int[colors];
		for (int i = 0; i < colors; i++) {
			int q = o + pal + i * 4;
			int a = Math.min(255, (d[q + 3] & 0xFF) * 2);
			p[i] = (a << 24) | ((d[q] & 0xFF) << 16) | ((d[q + 1] & 0xFF) << 8)
					| (d[q + 2] & 0xFF);
		}
		if (colors == 256) {
			for (int blk = 0; blk < 256; blk += 32) {
				for (int i = 0; i < 8; i++) {
					int t = p[blk + 8 + i];
					p[blk + 8 + i] = p[blk + 16 + i];
					p[blk + 16 + i] = t;
				}
			}
		}
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int idx;
				if (colors == 256) {
					int q = o + pix + y * w + x;
					if (q >= d.length) {
						return img;
					}
					idx = d[q] & 0xFF;
				} else {
					int q = o + pix + (y * w + x) / 2;
					if (q >= d.length) {
						return img;
					}
					idx = ((x & 1) == 0) ? (d[q] & 0x0F) : ((d[q] >> 4) & 0x0F);
				}
				img.setRGB(x, y, p[idx]);
			}
		}
		return img;
	}

	static byte[] readAll(File f) throws IOException {
		InputStream in = new FileInputStream(f);
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream((int) Math.max(16, f.length()));
			byte[] buf = new byte[65536];
			int r;
			while ((r = in.read(buf)) > 0) {
				out.write(buf, 0, r);
			}
			return out.toByteArray();
		} finally {
			in.close();
		}
	}

	private static int u16(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8);
	}

	private static int u32(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16)
				| ((b[o + 3] & 0xFF) << 24);
	}
}
