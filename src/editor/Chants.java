package editor;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Chant sounds of the patch: reading the five parts of a chant, installing
 * new ones (as afs2fs files, so the archives themselves are never rewritten)
 * and finding a chant number no team uses.
 */
final class Chants {

	private Chants() {
	}

	/** The five parts of a chant (null where there is no sound). */
	static byte[][] read(OptionFile of, int ref) {
		byte[][] p = new byte[ChantTable.PARTS][];
		AfsArchive a = GameSounds.archive(of, GameSounds.archiveOf(ref));
		if (a == null || !a.ok()) {
			return p;
		}
		for (int i = 0; i < ChantTable.PARTS; i++) {
			int e = GameSounds.entryOf(ref) + i;
			try {
				if (e < a.count() && !GameSounds.silent(a.size(e))) {
					byte[] b = a.read(e);
					p[i] = Adx.header(b) != null ? b : null;
				}
			} catch (IOException ex) {
				p[i] = null;
			}
		}
		return p;
	}

	static int count(byte[][] parts) {
		int n = 0;
		for (byte[] b : parts) {
			if (b != null) {
				n++;
			}
		}
		return n;
	}

	/** True if any of the five entries of the chant is an afs2fs file. */
	static boolean replaced(OptionFile of, int ref) {
		AfsArchive a = GameSounds.archive(of, GameSounds.archiveOf(ref));
		if (a == null || !a.ok()) {
			return false;
		}
		for (int i = 0; i < ChantTable.PARTS; i++) {
			if (a.overrideFile(GameSounds.entryOf(ref) + i) != null) {
				return true;
			}
		}
		return false;
	}

	/**
	 * A chant number that no entry of the exe table uses: an old chant inside
	 * the range the patch uses for chants, or five empty entries right after
	 * that range. -1 if there is none.
	 */
	static int freeRef(OptionFile of, ChantTable t, int preferArchive) {
		int[] order = { preferArchive, 2, 0 };
		for (int arch : order) {
			AfsArchive a = GameSounds.archive(of, arch);
			if (a == null || !a.ok()) {
				continue;
			}
			int lo = Integer.MAX_VALUE, hi = -1;
			int[] rem = new int[ChantTable.PARTS];
			java.util.Set<Integer> used = new java.util.HashSet<Integer>();
			for (int i = 0; i < ChantTable.VALUES; i++) {
				int r = t.v[i];
				used.add(Integer.valueOf(r));
				if (i < ChantTable.TEAMS && ChantTable.plausible(r) && GameSounds.archiveOf(r) == arch) {
					int e = GameSounds.entryOf(r);
					lo = Math.min(lo, e);
					hi = Math.max(hi, e);
					rem[e % ChantTable.PARTS]++;
				}
			}
			if (hi < 0) {
				continue;
			}
			int step = 0;
			for (int k = 1; k < ChantTable.PARTS; k++) {
				if (rem[k] > rem[step]) {
					step = k;
				}
			}
			// 1. an old chant inside the range that no team uses any more
			for (int e = lo; e <= hi && e + ChantTable.PARTS - 1 < a.count(); e++) {
				if (e % ChantTable.PARTS == step && free(a, used, arch, e, false)) {
					return GameSounds.ref(arch, e);
				}
			}
			// 2. empty entries right after it (patches keep space there for more chants)
			for (int e = hi + 1; e <= hi + 1000 && e + ChantTable.PARTS - 1 < a.count(); e++) {
				if (e % ChantTable.PARTS == step && free(a, used, arch, e, true)) {
					return GameSounds.ref(arch, e);
				}
			}
		}
		return -1;
	}

	private static boolean free(AfsArchive a, java.util.Set<Integer> used, int arch, int e, boolean empty) {
		if (used.contains(Integer.valueOf(GameSounds.ref(arch, e)))) {
			return false;
		}
		for (int k = 0; k < ChantTable.PARTS; k++) {
			if (a.overrideFile(e + k) != null || GameSounds.silent(a.archiveSize(e + k)) != empty) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Installs the parts (null = leave that part as it is) as afs2fs files of
	 * chant ref, gives the team that chant in PES6.exe and writes the exe.
	 */
	static String install(OptionFile of, ChantTable t, int teamId, byte[][] parts, int ref, String stamp)
			throws IOException {
		AfsArchive a = GameSounds.archive(of, GameSounds.archiveOf(ref));
		if (a == null || !a.ok()) {
			throw new IOException("the archive of chant " + GameSounds.describe(of, ref) + " is not in this patch");
		}
		List<String> files = new ArrayList<String>();
		for (int i = 0; i < parts.length && i < ChantTable.PARTS; i++) {
			if (parts[i] == null) {
				continue;
			}
			if (Adx.header(parts[i]) == null) {
				throw new IOException("part " + (i + 1) + " is not an ADX sound");
			}
			File f = a.install(GameSounds.entryOf(ref) + i, parts[i], stamp);
			files.add(f.getName());
		}
		StringBuilder rep = new StringBuilder();
		if (!files.isEmpty()) {
			rep.append(files.size()).append(" chant sound(s) put in ")
					.append(a.overrideDir(false).getPath()).append('\n');
		}
		if (t.get(teamId) != ref) {
			t.set(teamId, ref);
			t.write(stamp);
			rep.append("PES6.exe now gives the team chant ").append(GameSounds.describe(of, ref))
					.append(" (backup PES6.exe.bak-").append(stamp).append(").\n");
		}
		GameSounds.forget();
		return rep.toString();
	}

	/** Takes the afs2fs files of a chant away, so the archive's own sounds play again. */
	static int restore(OptionFile of, int ref, String stamp) throws IOException {
		AfsArchive a = GameSounds.archive(of, GameSounds.archiveOf(ref));
		int n = 0;
		for (int i = 0; a != null && i < ChantTable.PARTS; i++) {
			if (a.restore(GameSounds.entryOf(ref) + i, stamp)) {
				n++;
			}
		}
		GameSounds.forget();
		return n;
	}

	/**
	 * Brings the chant of a team package into slot li: into its own chant
	 * when no other team shares it, else (asking) into a free chant number or
	 * over the shared one. Returns a report line.
	 */
	static String importPackage(java.awt.Component parent, OptionFile of, int li, TeamTransfer.Package pk) {
		byte[][] parts = new byte[ChantTable.PARTS][];
		for (int i = 0; i < ChantTable.PARTS; i++) {
			parts[i] = pk.file("chant/" + (i + 1) + ".adx");
		}
		if (count(parts) == 0) {
			return "";
		}
		ChantTable t = ChantTable.of(of);
		if (!t.ok()) {
			return "Chant not imported: " + t.problem + "\n";
		}
		int id = PatchConfig.kitId(li);
		int cur = t.get(id);
		int target = cur;
		if (!ChantTable.plausible(cur) || t.users(cur).size() > 1) {
			int free = freeRef(of, t, ChantTable.plausible(cur) ? GameSounds.archiveOf(cur) : 2);
			List<String> opts = new ArrayList<String>();
			if (free >= 0) {
				opts.add("Use a chant number no team uses (" + GameSounds.describe(of, free) + ")");
			}
			if (ChantTable.plausible(cur)) {
				opts.add("Replace the shared chant (" + GameSounds.describe(of, cur) + ")");
			}
			opts.add("Do not import the chant");
			String others = ChantTable.plausible(cur) ? teamNames(of, t, cur, id, 6) : "";
			Object c = javax.swing.JOptionPane.showInputDialog(parent, "<html>The chant of this slot is shared"
					+ (others.length() > 0 ? " with " + KitsDialog.esc(others) : "")
					+ ".<br>Replacing it would change it for those teams too.</html>", "Import chant",
					javax.swing.JOptionPane.QUESTION_MESSAGE, null, opts.toArray(), opts.get(0));
			if (c == null || c.toString().startsWith("Do not")) {
				return "Chant not imported (kept the one of this slot).\n";
			}
			target = c.toString().startsWith("Use a chant") ? free : cur;
		}
		try {
			return install(of, t, id, parts, target, ExeLeagues.stamp());
		} catch (IOException e) {
			return "Chant not imported: " + e.getMessage() + "\n";
		}
	}

	/** Names of the teams (Team tab names) that use a chant. */
	static String teamNames(OptionFile of, ChantTable t, int ref, int except, int max) {
		StringBuilder b = new StringBuilder();
		int n = 0, more = 0;
		String[] clubs = Clubs.getNames(of);
		for (int id : t.users(ref)) {
			if (id == except) {
				continue;
			}
			if (n >= max) {
				more++;
				continue;
			}
			b.append(n > 0 ? ", " : "").append(teamName(of, clubs, id));
			n++;
		}
		if (more > 0) {
			b.append(" and ").append(more).append(" more");
		}
		return b.toString();
	}

	/** Name of team id (kit id). */
	static String teamName(OptionFile of, String[] clubs, int id) {
		if (id >= 64) {
			return clubs[id - 64];
		}
		return TeamNames.national(of, id);
	}
}
