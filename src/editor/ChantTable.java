package editor;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Which chant each team uses, a table inside PES6.exe: 274 u32 values at
 * file offset 0x7AEE20, the first 204 by team id (national teams 0..63, clubs
 * 64..203). A value is a sound reference, (archive &lt;&lt; 16) | entry (see
 * GameSounds): 480 = 0_sound.afs #480, 136352 = 2 &lt;&lt; 16 | 5280 = the
 * language sound archive #5280. A chant is five consecutive entries (the
 * crowd songs of one team), so references go in steps of 5.
 */
final class ChantTable {

	static final int AT = 0x7AEE20, VALUES = 274, TEAMS = 204, PARTS = 5;

	final File exe;
	final int[] v = new int[VALUES];
	String problem;

	private ChantTable(File f) {
		exe = f;
	}

	static ChantTable read(File exe) {
		ChantTable t = new ChantTable(exe);
		if (exe == null || !exe.isFile()) {
			t.problem = "PES6.exe not found in the game folder (Tools > Folders of this patch).";
			return t;
		}
		if (!ExeLeagues.read(exe).ok()) {
			t.problem = "This PES6.exe is not the version the editor knows, so its chant table is left alone.";
			return t;
		}
		try {
			RandomAccessFile r = new RandomAccessFile(exe, "r");
			try {
				byte[] b = new byte[4 * VALUES];
				r.seek(AT);
				r.readFully(b);
				int sane = 0;
				for (int i = 0; i < VALUES; i++) {
					t.v[i] = AfsArchive.u32(b, 4 * i);
					if (i < TEAMS && plausible(t.v[i])) {
						sane++;
					}
				}
				if (sane < TEAMS * 3 / 4) {
					t.problem = "The chant table of this PES6.exe does not look right; it is left alone.";
				}
			} finally {
				r.close();
			}
		} catch (IOException e) {
			t.problem = "Could not read PES6.exe: " + e.getMessage();
		}
		return t;
	}

	static ChantTable of(OptionFile of) {
		return read(ExeLeagues.exeOf(of));
	}

	static boolean plausible(int ref) {
		return ref > 0 && GameSounds.archiveOf(ref) <= 3;
	}

	boolean ok() {
		return problem == null;
	}

	/** Chant reference of team id (kit id), or -1. */
	int get(int teamId) {
		return teamId >= 0 && teamId < TEAMS ? v[teamId] : -1;
	}

	void set(int teamId, int ref) {
		if (teamId < 0 || teamId >= TEAMS) {
			throw new IllegalArgumentException("no such team: " + teamId);
		}
		v[teamId] = ref;
	}

	void swap(int a, int b) {
		int t = get(a);
		set(a, get(b));
		set(b, t);
	}

	/** Teams (ids) that use this chant. */
	java.util.List<Integer> users(int ref) {
		java.util.List<Integer> l = new java.util.ArrayList<Integer>();
		for (int i = 0; i < TEAMS; i++) {
			if (v[i] == ref) {
				l.add(Integer.valueOf(i));
			}
		}
		return l;
	}

	/** Writes the table back (PES6.exe.bak-stamp first, once per stamp) and checks it. */
	void write(String stamp) throws IOException {
		if (!ok()) {
			throw new IOException(problem);
		}
		File bak = new File(exe.getParentFile(), exe.getName() + ".bak-" + stamp);
		if (!bak.exists()) {
			AfsArchive.copy(exe, bak);
		}
		byte[] b = new byte[4 * VALUES];
		for (int i = 0; i < VALUES; i++) {
			b[4 * i] = (byte) v[i];
			b[4 * i + 1] = (byte) (v[i] >> 8);
			b[4 * i + 2] = (byte) (v[i] >> 16);
			b[4 * i + 3] = (byte) (v[i] >> 24);
		}
		RandomAccessFile r;
		try {
			r = new RandomAccessFile(exe, "rw");
		} catch (IOException e) {
			throw new IOException("PES6.exe cannot be written (is the game running?): " + e.getMessage());
		}
		try {
			r.seek(AT);
			r.write(b);
		} finally {
			r.close();
		}
		ChantTable back = read(exe);
		for (int i = 0; i < VALUES; i++) {
			if (back.v[i] != v[i]) {
				throw new IOException("PES6.exe did not take the change");
			}
		}
	}

	/**
	 * Swaps the chants of two teams (team indexes of the Team tab) in
	 * PES6.exe. Returns a line for the report ("" when there is no table).
	 */
	static String swapTeams(OptionFile of, int a, int b, String stamp) {
		ChantTable t = of(of);
		if (!t.ok()) {
			return "Warning: chants not moved: " + t.problem + "\n";
		}
		int ka = PatchConfig.kitId(a), kb = PatchConfig.kitId(b);
		if (t.get(ka) == t.get(kb)) {
			return "";
		}
		t.swap(ka, kb);
		try {
			t.write(stamp);
			return "Chants moved with the clubs (PES6.exe, backup PES6.exe.bak-" + stamp + ").\n";
		} catch (IOException e) {
			return "Warning: chants not moved: " + e.getMessage() + "\n";
		}
	}
}
