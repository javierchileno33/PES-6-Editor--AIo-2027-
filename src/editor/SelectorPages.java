package editor;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;

/**
 * Second team-selector page table of PES6.exe (the one the Master League team selection reads).
 *
 * PES6.exe has a fixed table of 12 pages at file offset 0xA847C8 (VA 0xE847C8), read by the
 * function at VA 0xAAC1E0 (called from 0xAAE267). Each page is 20 bytes:
 * u32 group (0-4 national regions, 8 Premier, 9 Ligue 1, 11 Serie A, 12 Eredivisie,
 * 13 Primera, 14 League A, 15 League B), u32 page title (text 0x66xxxx), u32 icon,
 * u16 first team id, u16 last team id, u16 extra first, u16 extra last (0xFFFF = none).
 * The function lists, for each page, the unlocked teams first..last and then the extra range,
 * at most 20 per page. There is no League C page.
 *
 * The Team-Position table (ExeLeagues: table A, table B and the code copy) does not include
 * this one, so patches or editors that change the league sizes leave it at the original
 * PES 6 ranges (Premier 64-83, Ligue 1 84-103, Serie A 104-123...). Then a page shows the
 * end of the previous league, or the "Edited" / hidden slots that follow a smaller league.
 * This class keeps it in step with table A.
 */
final class SelectorPages {

	static final int AT = 0xA847C8, REC = 20, PAGES = 12;

	/** Group of each page, as in the exe. */
	static final int[] GROUP = { 0, 1, 2, 3, 4, 8, 9, 11, 12, 13, 14, 15 };

	static final String[] NAME = { "Europe (page 1)", "Europe (page 2)", "Africa", "America", "Asia & Oceania",
			"Premier League slot", "Ligue 1 slot", "Serie A slot", "Eredivisie slot", "Primera Division slot",
			"League A", "League B" };

	final File exe;
	final int[] first = new int[PAGES], last = new int[PAGES];
	String problem;

	private SelectorPages(File exe) {
		this.exe = exe;
	}

	static SelectorPages read(File f) {
		SelectorPages s = new SelectorPages(f);
		if (f == null || !f.isFile()) {
			s.problem = "PES6.exe not found in the game folder (Tools > Folders of this patch).";
			return s;
		}
		try {
			RandomAccessFile r = new RandomAccessFile(f, "r");
			try {
				if (r.length() < AT + REC * PAGES) {
					s.problem = "This PES6.exe is smaller than expected (another game version).";
					return s;
				}
				byte[] b = new byte[REC * PAGES];
				r.seek(AT);
				r.readFully(b);
				for (int p = 0; p < PAGES; p++) {
					int o = p * REC;
					int group = u32(b, o), text = u32(b, o + 4);
					if (group != GROUP[p] || (text >>> 16) != 0x66) {
						s.problem = "This PES6.exe does not have the team selector pages where expected "
								+ "(another version or a modified exe). Left untouched.";
						return s;
					}
					s.first[p] = u16(b, o + 12);
					s.last[p] = u16(b, o + 14);
				}
			} finally {
				r.close();
			}
		} catch (IOException e) {
			s.problem = "Could not read PES6.exe: " + e.getMessage();
		}
		return s;
	}

	boolean ok() {
		return problem == null;
	}

	/**
	 * Ranges each page should have according to table A: national regions 0-4 and club leagues
	 * 0-6 (Premier slot ... League B). {first, last}; a disabled league gives {1, 0} (empty page).
	 * Null entries mean "leave as it is" (national regions unknown).
	 */
	static int[][] expected(ExeLeagues ex) {
		int[][] w = new int[PAGES][];
		if (ex.natOk()) {
			for (int p = 0; p < 5; p++) {
				w[p] = range(ex.natFirst(p), ex.natLast(p));
			}
		}
		for (int k = 0; k < 7; k++) {
			w[5 + k] = range(ex.first(k), ex.last(k));
		}
		return w;
	}

	private static int[] range(int f, int l) {
		if (f < 0 || l < f || l > 0xFFFE) {
			return new int[] { 1, 0 };
		}
		return new int[] { f, l };
	}

	/** Pages that differ from what table A says, as readable lines. */
	List<String> differences(int[][] want) {
		List<String> d = new ArrayList<String>();
		for (int p = 0; p < PAGES; p++) {
			if (want[p] == null) {
				continue;
			}
			if (first[p] != want[p][0] || last[p] != want[p][1]) {
				d.add(NAME[p] + ": shows teams " + show(first[p], last[p]) + ", the league has " + show(want[p][0], want[p][1]));
			}
		}
		return d;
	}

	private static String show(int f, int l) {
		return f > l ? "none" : f + "-" + l;
	}

	/** Writes the page ranges (backup PES6.exe.bak-stamp first, once per stamp). */
	void write(int[][] want, String stamp) throws IOException {
		File bak = new File(exe.getParentFile(), exe.getName() + ".bak-" + stamp);
		if (!bak.exists()) {
			KitsDialog.copy(exe, bak);
		}
		RandomAccessFile r = new RandomAccessFile(exe, "rw");
		try {
			write(r, want);
		} finally {
			r.close();
		}
	}

	/** Writes into an exe already open for writing (used by ExeLeagues after a league change). */
	void write(RandomAccessFile r, int[][] want) throws IOException {
		for (int p = 0; p < PAGES; p++) {
			if (want[p] == null) {
				continue;
			}
			r.seek(AT + p * REC + 12);
			int f = want[p][0], l = want[p][1];
			r.write(new byte[] { (byte) f, (byte) (f >> 8), (byte) l, (byte) (l >> 8) });
			first[p] = f;
			last[p] = l;
		}
	}

	private static int u32(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
	}

	private static int u16(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8);
	}
}
