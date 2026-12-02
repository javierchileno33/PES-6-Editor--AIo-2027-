package editor;

import java.awt.Component;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JOptionPane;

/**
 * Fixes the PES 6 Master League "stats = 1" bug for players placed in the
 * reserved unused player slots (IDs 4784..4999). Relocates every squad player
 * in 4784..4999 to a safe unattached player slot (< 4414), updating all club
 * and national squads and remapping their IDs in Kitserver GDB map.txt files
 * (faces, hair, boots, skins) with backups.
 */
final class MasterLeagueFix {

	private static final String[] PLAYER_MAPS = { "faces", "hair", "boots", "skins" };
	private static final Pattern MAP_ID = Pattern.compile("^(\\s*)(\\d+)(\\s*,.*)$");

	private MasterLeagueFix() {
	}

	/** All player IDs in 4784..4999 currently used by any club or national squad. */
	static List<Integer> findUnusedInSquads(OptionFile of) {
		Set<Integer> used = TeamTransfer.referenced(of, -1);
		List<Integer> bad = new ArrayList<Integer>();
		for (int id = Player.firstUnused; id < Player.total; id++) {
			if (used.contains(Integer.valueOf(id))) {
				bad.add(Integer.valueOf(id));
			}
		}
		return bad;
	}

	/**
	 * Finds safe unattached player IDs (< Player.firstML = 4414) that no squad references:
	 * first empty slots, then duplicates (a free agent who is the same player as one already
	 * in a squad: same name, nationality and about the same age, so nothing is lost), then the
	 * weakest free agents. The good free agents (signable in Master League) are used last.
	 */
	static List<Integer> findSafeFreeIds(OptionFile of, int needed) {
		return orderedFreeIds(of, TeamTransfer.referenced(of, -1), needed);
	}

	/** Same order as findSafeFreeIds, skipping the ids in notThese. */
	static List<Integer> orderedFreeIds(OptionFile of, Set<Integer> notThese, int needed) {
		Set<Integer> used = TeamTransfer.referenced(of, -1);
		Set<Integer> dup = duplicates(of, used);
		List<Integer> empty = new ArrayList<Integer>();
		List<Integer> dups = new ArrayList<Integer>();
		List<Integer> freeAgents = new ArrayList<Integer>();
		for (int id = Player.firstML - 1; id >= 1; id--) {
			Integer k = Integer.valueOf(id);
			if (used.contains(k) || notThese.contains(k)) {
				continue;
			}
			if (isEmpty(of, id)) {
				empty.add(k);
			} else if (dup.contains(k)) {
				dups.add(k);
			} else {
				freeAgents.add(k);
			}
		}
		final OptionFile f = of;
		java.util.Comparator<Integer> weakest = new java.util.Comparator<Integer>() {
			public int compare(Integer a, Integer b) {
				return average(f, a.intValue()) - average(f, b.intValue());
			}
		};
		java.util.Collections.sort(dups, weakest);
		java.util.Collections.sort(freeAgents, weakest);
		List<Integer> out = new ArrayList<Integer>();
		for (List<Integer> l : java.util.Arrays.asList(empty, dups, freeAgents)) {
			for (Integer id : l) {
				if (out.size() >= needed) {
					return out;
				}
				out.add(id);
			}
		}
		return out;
	}

	static boolean isEmpty(OptionFile of, int id) {
		String name = new Player(of, id, 0).name;
		return name == null || name.trim().length() == 0 || name.startsWith("<");
	}

	/** Letters only, no accents, lower case: "Matías Fernández" -> "matiasfernandez". */
	static String norm(String s) {
		if (s == null) {
			return "";
		}
		String d = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		return d.toLowerCase().replaceAll("[^a-z]", "");
	}

	/**
	 * Free agents (ids < 4414 in no squad) that are copies of a player already in a squad:
	 * same name, same nationality and age within 3 years. Patches leave them behind after
	 * transfers; replacing them loses nothing.
	 */
	static Set<Integer> duplicates(OptionFile of, Set<Integer> used) {
		Map<String, List<Integer>> byName = new HashMap<String, List<Integer>>();
		for (Integer id : used) {
			String k = norm(new Player(of, id.intValue(), 0).name);
			if (k.length() < 3) {
				continue;
			}
			List<Integer> l = byName.get(k);
			if (l == null) {
				l = new ArrayList<Integer>();
				byName.put(k, l);
			}
			l.add(id);
		}
		Set<Integer> dup = new HashSet<Integer>();
		for (int id = 1; id < Player.firstML; id++) {
			if (used.contains(Integer.valueOf(id))) {
				continue;
			}
			List<Integer> l = byName.get(norm(new Player(of, id, 0).name));
			if (l == null) {
				continue;
			}
			int nat = Stats.getValue(of, id, Stats.nationality), age = Stats.getValue(of, id, Stats.age);
			for (Integer o : l) {
				if (Stats.getValue(of, o.intValue(), Stats.nationality) == nat
						&& Math.abs(Stats.getValue(of, o.intValue(), Stats.age) - age) <= 3) {
					dup.add(Integer.valueOf(id));
					break;
				}
			}
		}
		return dup;
	}

	/** Average of the 26 abilities of player id (0..99). */
	static int average(OptionFile of, int id) {
		int sum = 0;
		for (int i = 0; i < Stats.ability99.length; i++) {
			sum += Stats.getValue(of, id, Stats.ability99[i]);
		}
		return sum / Stats.ability99.length;
	}

	/** Names of the real free agents (not empty, not duplicates) that fix() would overwrite. */
	static List<String> overwritten(OptionFile of, List<Integer> free) {
		List<String> l = new ArrayList<String>();
		Set<Integer> dup = duplicates(of, TeamTransfer.referenced(of, -1));
		for (Integer id : free) {
			String n = new Player(of, id.intValue(), 0).name;
			if (!dup.contains(id) && n != null && n.trim().length() > 0 && !n.startsWith("<")) {
				l.add(n);
			}
		}
		return l;
	}

	/** Relocates all squad players in 4784..4999 to safe IDs (< 4414). Returns a report. */
	static String fix(OptionFile of) throws IOException {
		List<Integer> bad = findUnusedInSquads(of);
		if (bad.isEmpty()) {
			return "No squad players are in unused slots (4784-4999). Nothing to fix.";
		}
		List<Integer> free = findSafeFreeIds(of, bad.size());
		if (free.size() < bad.size()) {
			throw new IOException("Found " + bad.size() + " players in unused slots (4784-4999), "
					+ "but only " + free.size() + " safe free slots (< 4414) are available.");
		}

		Map<Integer, Integer> remap = new LinkedHashMap<Integer, Integer>();
		for (int i = 0; i < bad.size(); i++) {
			remap.put(bad.get(i), free.get(i));
		}

		OptionFile beforeNames = new OptionFile();
		beforeNames.data = of.data.clone();
		// 1. Copy 124-byte player records to safe IDs and clear old unused slots
		for (Map.Entry<Integer, Integer> e : remap.entrySet()) {
			int oldId = e.getKey().intValue();
			int newId = e.getValue().intValue();
			int src = Player.startAdr + oldId * 124;
			int dst = Player.startAdr + newId * 124;
			System.arraycopy(of.data, src, of.data, dst, 124);
			Stats.setValue(of, newId, Stats.abilityEdited, 1);
			Arrays.fill(of.data, src, src + 124, (byte) 0);
		}

		// 2. Update every squad slot (national/extra 0..72, clubs 73..212, ML/shop lists 213..220,
		// the same squads TeamTransfer.referenced reads)
		int squadSlotsUpdated = 0;
		for (int s = 0; s < 221; s++) {
			int a = TeamTransfer.slotAdr(s);
			int sz = s < 73 ? 23 : 32;
			for (int k = 0; k < sz; k++) {
				int off = a + k * 2;
				int id = TeamTransfer.u16(of.data, off);
				Integer to = remap.get(Integer.valueOf(id));
				if (to != null) {
					int v = to.intValue();
					of.data[off] = (byte) (v & 0xFF);
					of.data[off + 1] = (byte) ((v >>> 8) & 0xFF);
					squadSlotsUpdated++;
				}
			}
		}

		// 3. Remap Kitserver GDB map.txt files (faces, hair, boots, skins)
		String stamp = ExeLeagues.stamp();
		GdbAssets gdb = PatchConfig.get(of).gdb();
		List<String> gdbDone = new ArrayList<String>();
		if (gdb != null && gdb.ok()) {
			for (int i = 0; i < PLAYER_MAPS.length; i++) {
				if (remapGdbMap(gdb, PLAYER_MAPS[i], remap, stamp)) {
					gdbDone.add(PLAYER_MAPS[i]);
				}
			}
			gdb.invalidate();
		}

		StringBuilder rep = new StringBuilder();
		List<String> gone = overwritten(beforeNames, free);
		rep.append("Moved ").append(remap.size())
				.append(remap.size() == 1 ? " player" : " players")
				.append(" out of unused slots (4784-4999) into safe Master League slots (< 4414).\n");
		rep.append("Updated ").append(squadSlotsUpdated).append(" squad slot")
				.append(squadSlotsUpdated == 1 ? "" : "s").append(".\n");
		if (!gdbDone.isEmpty()) {
			rep.append("Updated Kitserver GDB maps: ").append(String.join(", ", gdbDone))
					.append(" (backup map.txt.bak-").append(stamp).append(").\n");
		} else if (gdb == null || !gdb.ok()) {
			rep.append("Note: no GDB configured, so face/hair/boots/skins map.txt files were not updated.\n");
		}
		if (free.size() > gone.size()) {
			rep.append("Empty slots or duplicate free agents used (nothing lost): ").append(free.size() - gone.size())
					.append(".\n");
		}
		if (!gone.isEmpty()) {
			rep.append("Real free agents replaced (the weakest were used): ").append(gone.size()).append(sample(gone))
					.append(".\n");
		}
		rep.append("Start a NEW Master League afterwards: an existing one keeps the data it copied when it began.\n");
		rep.append("\nRemember to save the option file (File > Save).");
		return rep.toString();
	}

	/**
	 * Updates a player-keyed map.txt: comments out any stale lines for target
	 * newIds and rewrites oldId -> newId in place (with map.txt.bak-stamp).
	 */
	static boolean remapGdbMap(GdbAssets gdb, String cat, Map<Integer, Integer> remap, String stamp)
			throws IOException {
		File mf = gdb.mapFile(cat);
		if (mf == null || !mf.isFile()) {
			return false;
		}
		Set<Integer> newIds = new HashSet<Integer>(remap.values());
		byte[] raw = GdbAssets.readAll(mf);
		String[] lines = GdbAssets.decode(raw).split("\r?\n", -1);
		boolean changed = false;
		for (int i = 0; i < lines.length; i++) {
			Matcher m = MAP_ID.matcher(lines[i]);
			if (!m.find()) {
				continue;
			}
			int id;
			try {
				id = Integer.parseInt(m.group(2));
			} catch (NumberFormatException e) {
				continue;
			}
			Integer to = remap.get(Integer.valueOf(id));
			if (to != null) {
				lines[i] = m.group(1) + to.intValue() + m.group(3);
				changed = true;
			} else if (newIds.contains(Integer.valueOf(id))) {
				lines[i] = "# " + lines[i] + " # replaced by ML fix";
				changed = true;
			}
		}
		if (!changed) {
			return false;
		}
		File bak = new File(mf.getParentFile(), "map.txt.bak-" + stamp);
		if (!bak.exists()) {
			OutputStream o = new FileOutputStream(bak);
			try {
				o.write(raw);
			} finally {
				o.close();
			}
		}
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < lines.length; i++) {
			sb.append(lines[i]);
			if (i + 1 < lines.length) {
				sb.append("\r\n");
			}
		}
		GdbAssets.writeLike(mf, sb.toString(), raw);
		return true;
	}

	private static String sample(List<String> names) {
		StringBuilder b = new StringBuilder(" (");
		for (int i = 0; i < Math.min(6, names.size()); i++) {
			b.append(i > 0 ? ", " : "").append(names.get(i));
		}
		return b.append(names.size() > 6 ? " ...)" : ")").toString();
	}

	/** Interactive dialog from Fixes > Master League: players in unused IDs 4784-4999... */
	static boolean runDialog(Component parent, OptionFile of) {
		final String title = "Fix Master League unused players";
		List<Integer> bad = findUnusedInSquads(of);
		if (bad.isEmpty()) {
			JOptionPane.showMessageDialog(parent,
					"All squad players are already in safe Master League IDs (< 4784).\nNo unused-slot players found.",
					title, JOptionPane.INFORMATION_MESSAGE);
			return false;
		}
		List<Integer> free = findSafeFreeIds(of, bad.size());
		if (free.size() < bad.size()) {
			JOptionPane.showMessageDialog(parent,
					"Found " + bad.size() + " squad players in unused slots (4784-4999), but only "
							+ free.size() + " safe free slots (< 4414) are available.",
					title, JOptionPane.WARNING_MESSAGE);
			return false;
		}
		StringBuilder sample = new StringBuilder();
		for (int i = 0; i < Math.min(8, bad.size()); i++) {
			if (i > 0) {
				sample.append(", ");
			}
			sample.append(new Player(of, bad.get(i).intValue(), 0).name);
		}
		if (bad.size() > 8) {
			sample.append(" ...");
		}
		List<String> gone = overwritten(of, free);
		String msg = "Found " + bad.size() + (bad.size() == 1 ? " squad player" : " squad players")
				+ " in PES 6's unused slots (IDs 4784-4999):\n" + sample + "\n\n"
				+ "In Master League, players in IDs 4784-4999 lose their stats (set to 1) or cause crashes.\n\n"
				+ "Move all " + bad.size() + " players to safe unattached slots (< 4414)?\n"
				+ "Squads and Kitserver GDB maps (faces, hair, boots, skins) will be updated automatically\n"
				+ "(map.txt files are backed up first). Then save with File > Save.\n\n"
				+ (free.size() - gone.size() > 0 ? (free.size() - gone.size())
						+ " go to empty slots or to duplicate free agents (copies of players already in a squad): nothing is lost.\n" : "")
				+ (gone.isEmpty() ? "" : gone.size()
						+ " real free agents (not in any squad, the weakest first) will be replaced:" + sample(gone) + "\n")
				+ "\n"
				+ "Then start a NEW Master League: an existing one keeps the data it copied when it began.";
		if (JOptionPane.showConfirmDialog(parent, msg, title, JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
			return false;
		}
		try {
			String rep = fix(of);
			JOptionPane.showMessageDialog(parent, rep, title, JOptionPane.INFORMATION_MESSAGE);
			return true;
		} catch (Exception e) {
			JOptionPane.showMessageDialog(parent, "Could not fix players:\n" + e.getMessage(),
					title, JOptionPane.ERROR_MESSAGE);
			return false;
		}
	}
}
