package editor;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Reads and edits the 64 playable national teams (0..63) inside PES6.exe:
 * - Table 1 at file offset 0x7A3160 (64 entries x 16 bytes):
 *     +0 u32 nameVA, +4 u32 abvVA, +8 u16 flag1, +10 u16 flag2, +12 u32 flags
 * - Table 2 at file offset 0x7A5D08 (nationalities, entries 0..56 share the
 *   exact same nameVA / abvVA pointers as Table 1 0..56).
 * - String pool around 0x7A52C0..0x7A58A0 holding the Cp1252 null-terminated
 *   names and 3-letter acronyms.
 */
final class NationalTeamExe {

	static final int COUNT = 64;
	static final int NAT_SHARED = 57;
	static final int TABLE1 = 0x7A3160;
	static final int TABLE2 = 0x7A5D08;
	static final int VA_BASE = 0x400000;
	static final int POOL_MIN = 0x7A5200;
	static final int POOL_MAX = 0x7A58A0;

	final File exe;
	final String[] names = new String[COUNT];
	final String[] abvs = new String[COUNT];
	final int[] flags = new int[COUNT];
	private final int[] nameOff = new int[COUNT];
	private final int[] abvOff = new int[COUNT];
	private final boolean[] shareT2 = new boolean[COUNT];
	private int poolStart = POOL_MAX, poolEnd = POOL_MIN;
	String problem;

	private NationalTeamExe(File f) {
		exe = f;
	}

	boolean ok() {
		return problem == null;
	}

	private static String cacheKey;
	private static NationalTeamExe cacheVal;

	static synchronized NationalTeamExe of(OptionFile of) {
		File f = ExeLeagues.exeOf(of);
		String k = f == null ? "" : f.getAbsolutePath() + "|" + f.lastModified() + "|" + f.length();
		if (k.equals(cacheKey) && cacheVal != null) {
			return cacheVal;
		}
		cacheKey = k;
		cacheVal = read(f);
		return cacheVal;
	}

	static synchronized void forget() {
		cacheKey = null;
		cacheVal = null;
	}

	static NationalTeamExe read(File exe) {
		NationalTeamExe t = new NationalTeamExe(exe);
		if (exe == null || !exe.isFile()) {
			t.problem = "PES6.exe not found in the game folder (Tools > Folders of this patch).";
			return t;
		}
		if (!ExeLeagues.read(exe).ok()) {
			t.problem = "This PES6.exe is not the known PES 6 v1.0 layout.";
			return t;
		}
		try {
			byte[] b = GdbAssets.readAll(exe);
			if (b.length < TABLE2 + 8 * NAT_SHARED) {
				t.problem = "PES6.exe is smaller than expected.";
				return t;
			}
			for (int i = 0; i < COUNT; i++) {
				int r1 = TABLE1 + 16 * i;
				int no = AfsArchive.u32(b, r1) - VA_BASE;
				int ao = AfsArchive.u32(b, r1 + 4) - VA_BASE;
				int f1 = (b[r1 + 8] & 0xFF) | ((b[r1 + 9] & 0xFF) << 8);
				if (no < 0 || no >= b.length - 2 || ao < 0 || ao >= b.length - 2) {
					t.problem = "National team table in PES6.exe has unexpected pointers.";
					return t;
				}
				String ns = readZStr(b, no, 48);
				String as = readZStr(b, ao, 8);
				if (ns.length() == 0 || as.length() == 0 || as.length() > 4) {
					t.problem = "National team names in PES6.exe do not look right.";
					return t;
				}
				t.names[i] = ns;
				t.abvs[i] = as;
				t.flags[i] = f1;
				t.nameOff[i] = no;
				t.abvOff[i] = ao;
				if (i < NAT_SHARED) {
					int r2 = TABLE2 + 8 * i;
					int n2 = AfsArchive.u32(b, r2) - VA_BASE;
					int a2 = AfsArchive.u32(b, r2 + 4) - VA_BASE;
					t.shareT2[i] = (n2 == no && a2 == ao);
				}
				if (no >= POOL_MIN && no < POOL_MAX) {
					t.poolStart = Math.min(t.poolStart, no);
					t.poolEnd = Math.max(t.poolEnd, no + byteLen(ns) + 1);
				}
				if (ao >= POOL_MIN && ao < POOL_MAX) {
					t.poolStart = Math.min(t.poolStart, ao);
					t.poolEnd = Math.max(t.poolEnd, ao + byteLen(as) + 1);
				}
			}
			// Include trailing zero padding inside the string pool up to POOL_MAX
			while (t.poolEnd < POOL_MAX && b[t.poolEnd] == 0) {
				t.poolEnd++;
			}
			if (t.poolEnd <= t.poolStart) {
				t.problem = "Could not locate national team string pool in PES6.exe.";
			}
		} catch (IOException e) {
			t.problem = "Could not read PES6.exe: " + e.getMessage();
		}
		return t;
	}

	/** Writes updated name, 3-letter acronym and/or flag id for national team n (0..63). */
	void saveTeam(int n, String newName, String newAbv, int newFlag, String stamp) throws IOException {
		if (!ok()) {
			throw new IOException(problem);
		}
		if (n < 0 || n >= COUNT) {
			throw new IllegalArgumentException("no such national team: " + n);
		}
		if (newName != null) {
			names[n] = newName;
		}
		if (newAbv != null) {
			abvs[n] = newAbv.toUpperCase();
		}
		if (newFlag >= 0) {
			flags[n] = newFlag;
		}

		// Pack all 64 (abv\0, name\0) strings cleanly into [poolStart .. poolEnd]
		byte[][] abvB = new byte[COUNT][];
		byte[][] nameB = new byte[COUNT][];
		int needed = 0;
		for (int i = 0; i < COUNT; i++) {
			abvB[i] = toCp1252(abvs[i]);
			nameB[i] = toCp1252(names[i]);
			needed += abvB[i].length + 1 + nameB[i].length + 1;
		}
		int cap = poolEnd - poolStart;
		if (needed > cap) {
			throw new IOException("The national team names are too long for PES6.exe's string pool ("
					+ needed + " bytes needed, " + cap + " available). Try a shorter name.");
		}

		File bak = new File(exe.getParentFile(), exe.getName() + ".bak-" + stamp);
		if (!bak.exists()) {
			AfsArchive.copy(exe, bak);
		}

		byte[] pool = new byte[cap];
		int[] newAbvOff = new int[COUNT];
		int[] newNameOff = new int[COUNT];
		int cur = 0;
		for (int i = COUNT - 1; i >= 0; i--) {
			newAbvOff[i] = poolStart + cur;
			System.arraycopy(abvB[i], 0, pool, cur, abvB[i].length);
			cur += abvB[i].length + 1; // +1 zero terminator
			newNameOff[i] = poolStart + cur;
			System.arraycopy(nameB[i], 0, pool, cur, nameB[i].length);
			cur += nameB[i].length + 1;
		}

		RandomAccessFile r;
		try {
			r = new RandomAccessFile(exe, "rw");
		} catch (IOException e) {
			throw new IOException("PES6.exe cannot be written (is the game running?): " + e.getMessage());
		}
		try {
			// 1. Write repacked string pool
			r.seek(poolStart);
			r.write(pool);
			// 2. Update Table 1 (all 64 national teams: nameVA, abvVA, flag1, flag2)
			for (int i = 0; i < COUNT; i++) {
				byte[] rec = new byte[12];
				putU32(rec, 0, newNameOff[i] + VA_BASE);
				putU32(rec, 4, newAbvOff[i] + VA_BASE);
				rec[8] = (byte) flags[i];
				rec[9] = (byte) (flags[i] >> 8);
				rec[10] = (byte) flags[i];
				rec[11] = (byte) (flags[i] >> 8);
				r.seek(TABLE1 + 16L * i);
				r.write(rec);
			}
			// 3. Update Table 2 for shared entries 0..56
			for (int i = 0; i < NAT_SHARED; i++) {
				if (shareT2[i]) {
					byte[] rec = new byte[8];
					putU32(rec, 0, newNameOff[i] + VA_BASE);
					putU32(rec, 4, newAbvOff[i] + VA_BASE);
					r.seek(TABLE2 + 8L * i);
					r.write(rec);
				}
			}
		} finally {
			r.close();
		}
	}

	private static String readZStr(byte[] b, int o, int max) {
		int e = o;
		while (e < b.length && e < o + max && b[e] != 0) {
			e++;
		}
		try {
			return new String(b, o, e - o, "Cp1252");
		} catch (Exception ex) {
			return new String(b, o, e - o);
		}
	}

	private static byte[] toCp1252(String s) {
		try {
			return s.getBytes("Cp1252");
		} catch (Exception ex) {
			return s.getBytes();
		}
	}

	private static int byteLen(String s) {
		return toCp1252(s).length;
	}

	private static void putU32(byte[] b, int o, int v) {
		b[o] = (byte) v;
		b[o + 1] = (byte) (v >> 8);
		b[o + 2] = (byte) (v >> 16);
		b[o + 3] = (byte) (v >> 24);
	}
}
