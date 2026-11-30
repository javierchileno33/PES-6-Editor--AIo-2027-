/*
 * PES Editor AIo - the game's own menu texts (string tables inside the
 * language archive: e_text.afs, s_text.afs ...).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package editor;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A string of the game is asked for with an id 0xTTTTNNNN: table TTTT, string
 * NNNN. The tables are compressed entries of the language text archive (block
 * header 0x00010600, see CallnameList.unpack). Unpacked layout, checked with
 * The Den (s_text.afs entry 2 holds table 0x66):
 * <ul>
 * <li>u32 count, u32 8, then count u32 offsets of sub-blocks;</li>
 * <li>a sub-block: 0x20 bytes of header, then u32 n, u32 table id, then n
 * records (u32 string number, u16, u16, u32 offset from the end of the
 * header) and the zero-terminated UTF-8 strings.</li>
 * </ul>
 * League and cup names: PES6.exe keeps one text id per option file slot at
 * VA 0xC96DEC (8 bytes each); the game shows that text when the slot's
 * "edited" flag is off (function at VA 0x861640).
 */
final class GameStrings {

	static final int LEAGUE_TEXT_IDS = 0x896DEC; // file offset of VA 0xC96DEC

	private static final Map<String, Map<Integer, String>> CACHE = new HashMap<String, Map<Integer, String>>();

	private GameStrings() {
	}

	/** Strings of table tid (string number -> text), empty if not found. */
	static synchronized Map<Integer, String> table(File textAfs, List<File> roots, int tid) {
		String key = textAfs + "|" + textAfs.lastModified() + "|" + roots + "|" + tid;
		Map<Integer, String> m = CACHE.get(key);
		if (m == null) {
			m = new HashMap<Integer, String>();
			try {
				read(AfsArchive.open(textAfs, roots), tid, m);
			} catch (Exception e) {
				// no table: callers fall back to their own names
			}
			CACHE.put(key, m);
		}
		return m;
	}

	static synchronized void forget() {
		CACHE.clear();
	}

	private static void read(AfsArchive afs, int tid, Map<Integer, String> out) throws IOException {
		if (afs == null || !afs.ok()) {
			return;
		}
		for (int i = 0; i < afs.count(); i++) {
			if (afs.size(i) < 64 || afs.size(i) > (8 << 20)) {
				continue;
			}
			byte[] h = afs.readHead(i, 4);
			if (h == null || h.length < 4 || (AfsArchive.u32(h, 0) & 0xFFFF00FF) != 0x00010000) {
				continue;
			}
			byte[] b;
			try {
				b = CallnameList.unpack(afs.read(i));
			} catch (IOException e) {
				continue;
			}
			if (parse(b, tid, out)) {
				return;
			}
		}
	}

	/** Looks for sub-block tid in an unpacked string file; true if found. */
	static boolean parse(byte[] b, int tid, Map<Integer, String> out) {
		if (b.length < 16) {
			return false;
		}
		int n = AfsArchive.u32(b, 0);
		if (n <= 0 || n > 4096 || AfsArchive.u32(b, 4) != 8 || 8 + 4 * n > b.length) {
			return false;
		}
		for (int k = 0; k < n; k++) {
			int st = AfsArchive.u32(b, 8 + 4 * k);
			int base = st + 0x20;
			if (st < 0 || base + 8 > b.length) {
				continue;
			}
			int cnt = AfsArchive.u32(b, base), id = AfsArchive.u32(b, base + 4);
			if (id != tid || cnt <= 0 || cnt > 65536 || base + 8 + 12L * cnt > b.length) {
				continue;
			}
			for (int r = 0; r < cnt; r++) {
				int rec = base + 8 + 12 * r;
				int num = AfsArchive.u32(b, rec), off = AfsArchive.u32(b, rec + 8);
				int s = base + off;
				if (off < 0 || s >= b.length) {
					continue;
				}
				int e = s;
				while (e < b.length && b[e] != 0) {
					e++;
				}
				try {
					out.put(Integer.valueOf(num), new String(b, s, e - s, "UTF-8"));
				} catch (java.io.UnsupportedEncodingException ex) {
					// UTF-8 is always there
				}
			}
			return true;
		}
		return false;
	}

	private static final Map<String, int[]> IDS = new HashMap<String, int[]>();

	/** Text ids of the 29 league/cup slots read from PES6.exe, or null (cached per file). */
	static synchronized int[] leagueTextIds(File exe) {
		if (exe == null || !exe.isFile()) {
			return null;
		}
		String key = exe.getAbsolutePath() + "|" + exe.lastModified();
		if (IDS.containsKey(key)) {
			return IDS.get(key);
		}
		int[] r = readIds(exe);
		IDS.put(key, r);
		return r;
	}

	private static int[] readIds(File exe) {
		try {
			RandomAccessFile r = new RandomAccessFile(exe, "r");
			try {
				if (r.length() < LEAGUE_TEXT_IDS + 8 * Leagues.total) {
					return null;
				}
				int[] ids = new int[Leagues.total];
				byte[] b = new byte[8 * Leagues.total];
				r.seek(LEAGUE_TEXT_IDS);
				r.readFully(b);
				for (int i = 0; i < ids.length; i++) {
					ids[i] = AfsArchive.u32(b, 8 * i);
					if ((ids[i] >>> 16) != 0x66) {
						return null; // not the known layout
					}
				}
				return ids;
			} finally {
				r.close();
			}
		} catch (IOException e) {
			return null;
		}
	}

	/**
	 * What the game shows for league/cup slot n when its option file name is
	 * not used (flag off): the patch's own text; null if it cannot be read.
	 */
	static String leagueText(OptionFile of, int n) {
		try {
			PatchConfig pc = PatchConfig.get(of);
			GameTexts tx = pc.texts();
			int[] ids = leagueTextIds(ExeLeagues.exeOf(of));
			if (ids == null || tx == null || !tx.ok() || n < 0 || n >= ids.length) {
				return null;
			}
			Map<Integer, String> t = table(tx.file(), PatchConfig.afs2fsRoots(pc.gameDir()), ids[n] >>> 16);
			String s = t.get(Integer.valueOf(ids[n] & 0xFFFF));
			return s == null || s.trim().length() == 0 ? null : s;
		} catch (Exception e) {
			return null;
		}
	}
}
