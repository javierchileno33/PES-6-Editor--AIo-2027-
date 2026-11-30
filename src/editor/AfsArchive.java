package editor;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only view of a PES 6 AFS archive (0_sound.afs, s_sound.afs, 0_text.afs
 * ...), entry by entry, without loading the whole file. Files that afs2fs
 * serves instead of an entry (kitserver/dat/&lt;archive&gt;/unknow_00480.adx) win
 * over the archive, the same way they do in the game.
 * <p>
 * Layout: "AFS\0", u32 count, count x (u32 offset, u32 size), then (u32
 * offset, u32 size) of the name table: count x 48 bytes, the first 32 being
 * the entry name.
 */
final class AfsArchive {

	final File file;
	private final List<File> looseRoots;
	private int[] off, size;
	private String[] names;
	private String error;

	private AfsArchive(File f, List<File> roots) {
		file = f;
		looseRoots = roots == null ? new ArrayList<File>() : roots;
	}

	static AfsArchive open(File f, List<File> afs2fsRoots) {
		AfsArchive a = new AfsArchive(f, afs2fsRoots);
		a.scan();
		return a;
	}

	boolean ok() {
		return error == null;
	}

	String error() {
		return error;
	}

	int count() {
		return off == null ? 0 : off.length;
	}

	/** Size of the entry as the game will get it (afs2fs file or archive). */
	long size(int i) {
		File f = overrideFile(i);
		if (f != null) {
			return f.length();
		}
		return i >= 0 && i < count() ? size[i] & 0xffffffffL : -1;
	}

	/** Size inside the archive itself, ignoring afs2fs. */
	long archiveSize(int i) {
		return i >= 0 && i < count() ? size[i] & 0xffffffffL : -1;
	}

	/** Name of entry i ("unknow_00480.adx"), as afs2fs expects it. */
	String name(int i) {
		if (names != null && i >= 0 && i < names.length && isSafeFileName(names[i])) {
			return names[i];
		}
		return String.format("unknow_%05d.%s", i, file.getName().toLowerCase().contains("sound") ? "adx" : "bin");
	}

	private static boolean isSafeFileName(String s) {
		if (s == null || s.length() == 0) {
			return false;
		}
		for (int k = 0; k < s.length(); k++) {
			char c = s.charAt(k);
			if (c < 32 || c >= 127 || "<>:\"/\\|?*".indexOf(c) >= 0) {
				return false;
			}
		}
		return true;
	}

	private void scan() {
		if (file == null || !file.isFile()) {
			error = (file == null ? "archive" : file.getName()) + " not found";
			return;
		}
		RandomAccessFile r = null;
		try {
			r = new RandomAccessFile(file, "r");
			byte[] h = new byte[8];
			r.readFully(h);
			if (h[0] != 'A' || h[1] != 'F' || h[2] != 'S' || h[3] != 0) {
				error = file.getName() + " is not an AFS archive";
				return;
			}
			int n = u32(h, 4);
			if (n <= 0 || n > 200000 || 8L + 8L * n + 8 > r.length()) {
				error = file.getName() + ": damaged table of contents";
				return;
			}
			byte[] toc = new byte[8 * n + 8];
			r.readFully(toc);
			off = new int[n];
			size = new int[n];
			for (int i = 0; i < n; i++) {
				off[i] = u32(toc, 8 * i);
				size[i] = u32(toc, 8 * i + 4);
			}
			long nt = u32(toc, 8 * n) & 0xffffffffL;
			long ns = u32(toc, 8 * n + 4) & 0xffffffffL;
			if (nt > 0 && ns >= 48L * n && nt + 48L * n <= r.length()) {
				byte[] t = new byte[48 * n];
				r.seek(nt);
				r.readFully(t);
				names = new String[n];
				for (int i = 0; i < n; i++) {
					int e = 0;
					while (e < 32 && t[48 * i + e] != 0) {
						e++;
					}
					names[i] = new String(t, 48 * i, e, "ISO-8859-1");
				}
			}
		} catch (IOException e) {
			error = file.getName() + ": " + e.getMessage();
		} finally {
			close(r);
		}
	}

	/** The afs2fs file that replaces entry i, or null. */
	File overrideFile(int i) {
		for (File root : looseRoots) {
			File dir = GdbAssets.child(root, file.getName());
			if (dir == null || !dir.isDirectory()) {
				continue;
			}
			String want = name(i);
			String[] l = dir.list();
			for (int k = 0; l != null && k < l.length; k++) {
				String s = l[k].toLowerCase();
				if (s.equalsIgnoreCase(want) || s.matches("^(unnamed|unknow|unknown)_0*" + i + "\\.[a-z0-9]+$")) {
					File f = new File(dir, l[k]);
					if (f.isFile()) {
						return f;
					}
				}
			}
		}
		return null;
	}

	/** Bytes of entry i as the game sees them (afs2fs file first). */
	byte[] read(int i) throws IOException {
		File f = overrideFile(i);
		if (f != null) {
			return GdbAssets.readAll(f);
		}
		return readArchive(i);
	}

	/** First n bytes (or fewer) of entry i as the game sees it. */
	byte[] readHead(int i, int n) throws IOException {
		File f = overrideFile(i);
		if (f != null) {
			byte[] b = new byte[(int) Math.min(n, f.length())];
			InputStream in = new FileInputStream(f);
			try {
				int got = 0;
				while (got < b.length) {
					int k = in.read(b, got, b.length - got);
					if (k < 0) {
						break;
					}
					got += k;
				}
			} finally {
				in.close();
			}
			return b;
		}
		if (i < 0 || i >= count()) {
			throw new IOException("entry " + i + " is not in " + file.getName());
		}
		byte[] b = new byte[(int) Math.min(n, size[i] & 0xffffffffL)];
		RandomAccessFile r = new RandomAccessFile(file, "r");
		try {
			r.seek(off[i] & 0xffffffffL);
			r.readFully(b);
		} finally {
			r.close();
		}
		return b;
	}

	/** Bytes of entry i inside the archive, ignoring afs2fs. */
	byte[] readArchive(int i) throws IOException {
		if (i < 0 || i >= count()) {
			throw new IOException("entry " + i + " is not in " + file.getName() + " (it has " + count() + ")");
		}
		long s = size[i] & 0xffffffffL;
		if (s > (64L << 20)) {
			throw new IOException("entry " + i + " is too big");
		}
		byte[] b = new byte[(int) s];
		RandomAccessFile r = new RandomAccessFile(file, "r");
		try {
			r.seek(off[i] & 0xffffffffL);
			r.readFully(b);
		} finally {
			r.close();
		}
		return b;
	}

	/** Folder where afs2fs takes files for this archive from (created when needed). */
	File overrideDir(boolean create) {
		if (looseRoots.isEmpty()) {
			return null;
		}
		for (File root : looseRoots) {
			File dir = GdbAssets.child(root, file.getName());
			if (dir != null && dir.isDirectory()) {
				return dir;
			}
		}
		File dir = new File(looseRoots.get(0), file.getName());
		if (create && !dir.isDirectory() && !dir.mkdirs()) {
			return null;
		}
		return dir;
	}

	/**
	 * Makes afs2fs serve src instead of entry i. An existing loose file is
	 * kept as name.bak-stamp. Returns the file written.
	 */
	File install(int i, File src, String stamp) throws IOException {
		File dir = overrideDir(true);
		if (dir == null) {
			throw new IOException("afs2fs is not set up in this patch (kitserver\\afs2fs.cfg), "
					+ "so a replacement for " + file.getName() + " cannot be added");
		}
		File old = overrideFile(i);
		File dst = old != null ? old : new File(dir, name(i));
		if (old != null) {
			File bak = new File(old.getParentFile(), old.getName() + ".bak-" + stamp);
			if (!bak.exists()) {
				copy(old, bak);
			}
		}
		copy(src, dst);
		return dst;
	}

	/** Same as install, from bytes. */
	File install(int i, byte[] data, String stamp) throws IOException {
		File tmp = File.createTempFile("afs", ".tmp");
		try {
			OutputStream o = new FileOutputStream(tmp);
			try {
				o.write(data);
			} finally {
				o.close();
			}
			return install(i, tmp, stamp);
		} finally {
			tmp.delete();
		}
	}

	/** Takes the afs2fs file of entry i away (renamed to .off-stamp), so the archive's own entry plays again. */
	boolean restore(int i, String stamp) throws IOException {
		File f = overrideFile(i);
		if (f == null) {
			return false;
		}
		File to = new File(f.getParentFile(), f.getName() + ".off-" + stamp);
		if (!f.renameTo(to)) {
			throw new IOException("could not rename " + f.getPath());
		}
		return true;
	}

	static void copy(File a, File b) throws IOException {
		InputStream in = new FileInputStream(a);
		try {
			OutputStream o = new FileOutputStream(b);
			try {
				byte[] buf = new byte[1 << 16];
				int n;
				while ((n = in.read(buf)) > 0) {
					o.write(buf, 0, n);
				}
			} finally {
				o.close();
			}
		} finally {
			in.close();
		}
	}

	private static void close(RandomAccessFile r) {
		if (r != null) {
			try {
				r.close();
			} catch (IOException e) {
				// ignore
			}
		}
	}

	static int u32(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
	}
}
