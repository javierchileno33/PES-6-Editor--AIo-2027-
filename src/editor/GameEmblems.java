package editor;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.zip.Inflater;

/*
 * Reads the in-game (default) team emblems of one PES 6 installation / patch.
 *
 * The source can be:
 *   - a loose afs2fs file  <game>/kitserver/dat/0_text.afs/unnamed_536.bin
 *   - the game AFS          <game>/dat/0_text.afs  (entry 536, or a nearby one
 *                            if the patch moved it, or the entry set by hand)
 *   - any .bin/.afs file chosen by hand in "Carpetas del parche".
 * Emblem image N is the image for emblem id N (115+club = club default emblem).
 */
public final class GameEmblems {

	static final int ENTRY = 536;

	private int w, h;
	private int[] count = new int[3];
	private int[][] palette = new int[3][];
	private byte[][] pixels;
	private BufferedImage[] cache;
	private String source = "";
	private String error = "";

	/**
	 * @param file
	 *            the emblem texture file (.bin) or an AFS archive
	 * @param entry
	 *            AFS entry to use, or -1 to look for it around 536
	 */
	GameEmblems(File file, int entry) {
		try {
			load(file, entry);
		} catch (Exception e) {
			pixels = null;
		}
		if (pixels == null) {
			source = "";
			if (error.length() == 0) {
				error = "no se encontraron escudos en " + (file == null ? "(sin archivo)" : file.getPath());
			}
		}
	}

	boolean ok() {
		return pixels != null;
	}

	int total() {
		return pixels == null ? 0 : pixels.length;
	}

	String source() {
		return source;
	}

	String error() {
		return error;
	}

	/** Image for an emblem id, or null. */
	synchronized BufferedImage get(int id) {
		if (pixels == null || id < 0 || id >= pixels.length) {
			return null;
		}
		if (cache[id] == null) {
			cache[id] = decodeImage(id);
		}
		return cache[id];
	}

	private void load(File f, int entry) throws IOException {
		if (f == null || !f.isFile()) {
			error = "archivo no encontrado: " + (f == null ? "-" : f.getPath());
			return;
		}
		if (isAfs(f)) {
			if (entry >= 0) {
				byte[] d = readAfsEntry(f, entry);
				if (d != null) {
					parse(unwrap(d));
				}
				if (pixels != null) {
					source = f.getAbsolutePath() + " #" + entry;
				} else {
					error = "la entrada " + entry + " de " + f.getName() + " no es la textura de escudos";
				}
				return;
			}
			for (int k = 0; k <= 64 && pixels == null; k++) {
				int idx = ENTRY + ((k % 2 == 0) ? k / 2 : -(k + 1) / 2);
				byte[] d = readAfsEntry(f, idx);
				if (d != null) {
					parse(unwrap(d));
					if (pixels != null && pixels.length < 115 + 140) {
						pixels = null;
					}
					if (pixels != null) {
						source = f.getAbsolutePath() + " #" + idx;
					}
				}
			}
			if (pixels == null) {
				// last resort: scan the whole archive for an emblem texture
				int n = afsCount(f);
				for (int idx = 0; idx < n && pixels == null; idx++) {
					byte[] d = readAfsEntry(f, idx);
					if (d != null && d.length > 96) {
						parse(unwrap(d));
						if (pixels != null && pixels.length < 115 + 140) {
							pixels = null;
						}
						if (pixels != null) {
							source = f.getAbsolutePath() + " #" + idx;
						}
					}
				}
			}
		} else {
			parse(unwrap(readAll(f)));
			if (pixels != null) {
				source = f.getAbsolutePath();
			}
		}
	}

	static boolean isAfs(File f) {
		try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
			byte[] h = new byte[4];
			if (raf.length() < 8) {
				return false;
			}
			raf.readFully(h);
			return h[0] == 'A' && h[1] == 'F' && h[2] == 'S';
		} catch (IOException e) {
			return false;
		}
	}

	private static int afsCount(File afs) {
		try (RandomAccessFile raf = new RandomAccessFile(afs, "r")) {
			byte[] head = new byte[8];
			raf.readFully(head);
			return u32(head, 4);
		} catch (IOException e) {
			return 0;
		}
	}

	private static byte[] readAll(File f) throws IOException {
		try (FileInputStream in = new FileInputStream(f)) {
			ByteArrayOutputStream out = new ByteArrayOutputStream((int) f.length());
			byte[] buf = new byte[65536];
			int n;
			while ((n = in.read(buf)) > 0) {
				out.write(buf, 0, n);
			}
			return out.toByteArray();
		}
	}

	private static byte[] readAfsEntry(File afs, int index) throws IOException {
		try (RandomAccessFile raf = new RandomAccessFile(afs, "r")) {
			byte[] head = new byte[8];
			raf.readFully(head);
			if (head[0] != 'A' || head[1] != 'F' || head[2] != 'S') {
				return null;
			}
			int n = u32(head, 0 + 4);
			if (index >= n) {
				return null;
			}
			byte[] toc = new byte[8];
			raf.seek(8L + 8L * index);
			raf.readFully(toc);
			long off = u32(toc, 0) & 0xffffffffL;
			int size = u32(toc, 4);
			if (size <= 0 || size > (16 << 20) || off + size > raf.length()) {
				return null;
			}
			byte[] data = new byte[size];
			raf.seek(off);
			raf.readFully(data);
			return data;
		}
	}

	/** Removes the WESYS zlib wrapper some AFS entries have. */
	private static byte[] unwrap(byte[] d) {
		if (d.length > 16 && d[3] == 'W' && d[4] == 'E' && d[5] == 'S' && d[6] == 'Y'
				&& d[7] == 'S') {
			int comp = u32(d, 8);
			int size = u32(d, 12);
			byte[] out = new byte[size];
			Inflater inf = new Inflater();
			try {
				inf.setInput(d, 16, Math.min(comp, d.length - 16));
				int got = 0;
				while (got < size && !inf.finished()) {
					int k = inf.inflate(out, got, size - got);
					if (k == 0) {
						break;
					}
					got += k;
				}
				return got == size ? out : null;
			} catch (Exception e) {
				return null;
			} finally {
				inf.end();
			}
		}
		return d;
	}

	private void parse(byte[] d) {
		pixels = null;
		if (d == null || d.length < 96 || u32(d, 0) != 1280) {
			return;
		}
		int px = u32(d, 32);
		w = d[36] & 0xff;
		h = d[37] & 0xff;
		if (w <= 0 || h <= 0 || px != w * h) {
			return;
		}
		int total = 0;
		for (int g = 0; g < 3; g++) {
			count[g] = u32(d, 40 + 12 * g + 4);
			if (count[g] < 0 || count[g] > 4096) {
				return;
			}
			total += count[g];
		}
		if (total == 0 || 80 + 8 * total > d.length) {
			return;
		}
		for (int g = 0; g < 3; g++) {
			int start = 32 + u32(d, 40 + 12 * g + 8);
			int end = g + 1 < 3 ? 32 + u32(d, 40 + 12 * (g + 1) + 8) : d.length;
			int colours = (end - start) / 4;
			if (colours != 16 && colours != 256) {
				colours = 256;
			}
			if (start < 0 || start + colours * 4 > d.length) {
				return;
			}
			int[] pal = new int[colours];
			for (int i = 0; i < colours; i++) {
				int o = start + 4 * i;
				int a = Math.min((d[o + 3] & 0xff) * 2, 255);
				pal[i] = (a << 24) | ((d[o] & 0xff) << 16) | ((d[o + 1] & 0xff) << 8)
						| (d[o + 2] & 0xff);
			}
			palette[g] = interlace(pal);
		}
		byte[][] pix = new byte[total][];
		for (int i = 0; i < total; i++) {
			int r = 80 + 8 * i;
			int len = u16(d, r + 2);
			int off = 32 + u32(d, r + 4);
			if (len <= 0 || off < 0 || off + len > d.length) {
				return;
			}
			pix[i] = inflate(d, off, len, px);
			if (pix[i] == null) {
				return;
			}
		}
		pixels = pix;
		cache = new BufferedImage[total];
	}

	/** PS2 CLUT ordering: swaps blocks 8-15 and 16-23 in every 32 entries. */
	private static int[] interlace(int[] p) {
		int[] o = p.clone();
		for (int b = 0; b + 32 <= p.length; b += 32) {
			for (int k = 0; k < 8; k++) {
				o[b + 8 + k] = p[b + 16 + k];
				o[b + 16 + k] = p[b + 8 + k];
			}
		}
		return o;
	}

	private BufferedImage decodeImage(int id) {
		int g = 0, acc = 0;
		while (g < 3 && id >= acc + count[g]) {
			acc += count[g];
			g++;
		}
		int[] pal = palette[Math.min(g, 2)];
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		byte[] p = pixels[id];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int c = p[y * w + x] & 0xff;
				img.setRGB(x, y, pal[c < pal.length ? c : pal.length - 1]);
			}
		}
		return img;
	}

	private static byte[] inflate(byte[] d, int off, int len, int size) {
		byte[] out = new byte[size];
		Inflater inf = new Inflater();
		try {
			inf.setInput(d, off, len);
			int got = 0;
			while (got < size && !inf.finished()) {
				int k = inf.inflate(out, got, size - got);
				if (k == 0) {
					break;
				}
				got += k;
			}
			return got == size ? out : null;
		} catch (Exception e) {
			return null;
		} finally {
			inf.end();
		}
	}

	private static int u16(byte[] b, int o) {
		return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8);
	}

	private static int u32(byte[] b, int o) {
		return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8) | ((b[o + 2] & 0xff) << 16)
				| ((b[o + 3] & 0xff) << 24);
	}
}
