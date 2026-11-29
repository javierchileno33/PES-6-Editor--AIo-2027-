package editor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Moves a club to another league changing how many slots each league has
 * (PES6.exe Team-Position table, see ExeLeagues). Leagues are consecutive
 * ranges of club slots, so the boundaries between the source and the target
 * league shift by one; one swap per crossed boundary carries the club along
 * (every league in between keeps the same clubs, only its first/last one
 * changes place inside it).
 */
final class LeagueMove {

	private LeagueMove() {
	}

	static final class Plan {
		LeagueGroups.Group source, target;
		final List<int[]> swaps = new ArrayList<int[]>(); // club pairs, in order
		int[] values; // new club values 16..31 for PES6.exe
		final List<LeagueGroups.Group> before = new ArrayList<LeagueGroups.Group>();
		final List<LeagueGroups.Group> after = new ArrayList<LeagueGroups.Group>();
		String problem;
		int finalSlot = -1;
	}

	/** Groups of clubs ordered by their first slot. */
	static List<LeagueGroups.Group> clubGroups(LeagueGroups.Group[] all) {
		List<LeagueGroups.Group> l = new ArrayList<LeagueGroups.Group>();
		for (LeagueGroups.Group g : all) {
			if (!g.national) {
				l.add(g);
			}
		}
		java.util.Collections.sort(l, new java.util.Comparator<LeagueGroups.Group>() {
			public int compare(LeagueGroups.Group a, LeagueGroups.Group b) {
				return a.from - b.from;
			}
		});
		return l;
	}

	static Plan plan(OptionFile of, int club, LeagueGroups.Group target) {
		Plan p = new Plan();
		ExeLeagues ex = ExeLeagues.read(ExeLeagues.exeOf(of));
		if (!ex.ok()) {
			p.problem = ex.problem;
			return p;
		}
		LeagueGroups.Group[] all = LeagueGroups.fromExe(ex);
		if (all == LeagueGroups.ALL && !sameAsDefaults(ex)) {
			p.problem = "La tabla de ligas de este PES6.exe tiene una forma que no reconozco "
					+ "(ligas que se saltan cupos o se pisan). No la toco.";
			return p;
		}
		List<LeagueGroups.Group> gs = clubGroups(all);
		int si = -1, ti = -1;
		for (int i = 0; i < gs.size(); i++) {
			if (gs.get(i).contains(club)) {
				si = i;
			}
			if (gs.get(i).key.equals(target.key)) {
				ti = i;
			}
		}
		if (club < 0 || club >= Clubs.total || si < 0) {
			p.problem = "Solo se pueden mover clubes.";
			return p;
		}
		if (ti < 0 || target.national) {
			p.problem = "Las selecciones no se pueden agrandar ni achicar: su nombre lo pone el juego según el cupo.";
			return p;
		}
		p.source = gs.get(si);
		p.target = gs.get(ti);
		if (si == ti) {
			p.problem = "El club ya está en esa liga.";
			return p;
		}
		if (p.source.size() <= 1 && !p.source.hidden()) {
			p.problem = "No puedo dejar una liga sin equipos.";
			return p;
		}
		if (p.target.size() + 1 > p.target.capacity()) {
			p.problem = "Esa liga ya tiene " + p.target.size() + " equipos; el menú del juego muestra hasta "
					+ p.target.capacity() + " por liga. Saca primero un equipo de ella.";
			return p;
		}
		for (int i = Math.min(si, ti); i < Math.max(si, ti); i++) {
			if (gs.get(i).to + 1 != gs.get(i + 1).from) {
				p.problem = "Entre esas ligas hay cupos que no son de ninguna liga; no puedo correr los límites.";
				return p;
			}
		}
		int[] from = new int[gs.size()], to = new int[gs.size()];
		for (int i = 0; i < gs.size(); i++) {
			from[i] = gs.get(i).from;
			to[i] = gs.get(i).to;
		}
		int cur = club;
		if (ti > si) {
			if (cur != to[si]) {
				p.swaps.add(new int[] { cur, to[si] });
			}
			cur = to[si];
			to[si]--;
			for (int i = si + 1; i < ti; i++) {
				p.swaps.add(new int[] { cur, to[i] });
				cur = to[i];
				from[i]--;
				to[i]--;
			}
			from[ti]--;
		} else {
			if (cur != from[si]) {
				p.swaps.add(new int[] { cur, from[si] });
			}
			cur = from[si];
			from[si]++;
			for (int i = si - 1; i > ti; i--) {
				p.swaps.add(new int[] { cur, from[i] });
				cur = from[i];
				from[i]++;
				to[i]++;
			}
			to[ti]++;
		}
		p.finalSlot = cur;
		p.values = ex.club.clone();
		for (int i = 0; i < gs.size(); i++) {
			LeagueGroups.Group g = gs.get(i);
			p.before.add(g);
			p.after.add(g.with(from[i], to[i]));
			int pair = g.exePair();
			if (pair < 0) {
				continue; // hidden slots: not in the exe
			}
			int f = from[i] + 64, t = to[i] + 64;
			if (pair == 5) { // League A (page 1, 20) + League B (page 2, the rest)
				int aEnd = Math.min(f + 19, t);
				p.values[10] = f;
				p.values[11] = aEnd;
				p.values[12] = aEnd < t ? aEnd + 1 : -1;
				p.values[13] = aEnd < t ? t : -1;
			} else {
				p.values[2 * pair] = f;
				p.values[2 * pair + 1] = t;
			}
		}
		return p;
	}

	private static boolean sameAsDefaults(ExeLeagues e) {
		int[] def = { 64, 83, 84, 103, 104, 123, 124, 141, 142, 161, 162, 181, 182, 191, 192, 203 };
		return Arrays.equals(def, e.club);
	}

	/** Emblems that must be copied into the option file (default ones belong to the slot). */
	static int emblemsNeeded(OptionFile of, Plan p) {
		java.util.Set<Integer> clubs = new java.util.HashSet<Integer>();
		for (int[] s : p.swaps) {
			clubs.add(s[0]);
			clubs.add(s[1]);
		}
		int n = 0;
		for (int c : clubs) {
			if (Clubs.getEmblem(of, c) < Clubs.firstFlag) {
				n++;
			}
		}
		return n;
	}

	/** Clubs of the swaps whose game emblem (bound to the slot) cannot be read. */
	static List<String> unreadableEmblems(OptionFile of, Plan p) {
		java.util.Set<Integer> clubs = new java.util.TreeSet<Integer>();
		for (int[] s : p.swaps) {
			clubs.add(s[0]);
			clubs.add(s[1]);
		}
		List<String> bad = new ArrayList<String>();
		for (int c : clubs) {
			int f = Clubs.getEmblem(of, c);
			if (f < Clubs.firstFlag && PatchConfig.get(of).emblem(f) == null) {
				bad.add(Clubs.getName(of, c));
			}
		}
		return bad;
	}

	/** Does the swaps, writes PES6.exe and moves the league titles of uni\map.txt. */
	static String apply(OptionFile of, Plan p) throws IOException {
		StringBuilder rep = new StringBuilder();
		File exe = ExeLeagues.exeOf(of);
		ExeLeagues ex = ExeLeagues.read(exe);
		if (!ex.ok()) {
			throw new IOException(ex.problem);
		}
		String stamp = ExeLeagues.stamp();
		// exe first: if it is locked (game open) nothing else changes
		ex.write(p.values, stamp);
		rep.append("PES6.exe actualizado (respaldo: ").append(exe.getName()).append(".bak-").append(stamp)
				.append(").\n");
		for (int[] s : p.swaps) {
			String r = TeamSwap.swap(of, s[0], s[1]);
			for (String line : r.split("\n")) {
				if (line.startsWith("Aviso")) {
					rep.append(line).append('\n');
				}
			}
		}
		GdbAssets gdb = PatchConfig.get(of).gdb();
		if (gdb.ok()) {
			try {
				if (moveHeaders(gdb, p, stamp)) {
					rep.append("Títulos de liga de GDB\\uni\\map.txt acomodados a los nuevos cupos.\n");
				}
			} catch (IOException e) {
				rep.append("Aviso: no pude acomodar los títulos de uni\\map.txt: ").append(e.getMessage()).append('\n');
			}
			gdb.invalidate();
		}
		LeagueGroups.forget();
		return rep.toString();
	}

	private static final Pattern ID = Pattern.compile("^\\s*#?\\s*(\\d+)\\s*,");

	/**
	 * The section titles of uni\map.txt ("# 10 COMBINADO DEL MUNDO") name the
	 * leagues: each one is moved to just above the new first team of its
	 * league.
	 */
	static boolean moveHeaders(GdbAssets gdb, Plan p, String stamp) throws IOException {
		File mf = gdb.mapFile("uni");
		if (mf == null || !mf.isFile()) {
			return false;
		}
		byte[] raw = GdbAssets.readAll(mf);
		List<String> lines = new ArrayList<String>(Arrays.asList(GdbAssets.decode(raw).split("\r?\n", -1)));
		boolean changed = false;
		for (int i = 0; i < p.before.size(); i++) {
			int oldFirst = p.before.get(i).from + 64, newFirst = p.after.get(i).from + 64;
			if (oldFirst == newFirst) {
				continue;
			}
			int at = firstLineOf(lines, oldFirst);
			if (at < 0) {
				continue;
			}
			// the title: nearest header above, with only blank / commented lines in between
			int h = -1;
			for (int k = at - 1; k >= 0; k--) {
				String t = lines.get(k).trim();
				if (t.length() == 0 || ID.matcher(t).find()) {
					continue;
				}
				if (isHeader(t)) {
					h = k;
				}
				break;
			}
			if (h < 0) {
				continue;
			}
			// block = title + blank lines after it
			int end = h + 1;
			while (end < lines.size() && lines.get(end).trim().length() == 0) {
				end++;
			}
			List<String> block = new ArrayList<String>(lines.subList(h, end));
			for (int k = h; k < end; k++) {
				lines.remove(h);
			}
			int dest = firstLineOf(lines, newFirst);
			if (dest < 0) {
				lines.addAll(h, block); // put it back
				continue;
			}
			// keep a blank line between the previous league and the title
			if (dest > 0 && lines.get(dest - 1).trim().length() > 0 && !block.isEmpty()
					&& block.get(0).trim().length() > 0) {
				block.add(0, "");
			}
			lines.addAll(dest, block);
			changed = true;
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
		for (int i = 0; i < lines.size(); i++) {
			sb.append(lines.get(i));
			if (i + 1 < lines.size()) {
				sb.append("\r\n");
			}
		}
		GdbAssets.writeLike(mf, sb.toString(), raw);
		return true;
	}

	/** First line (commented or not) of team id, -1 if none. */
	private static int firstLineOf(List<String> lines, int id) {
		for (int i = 0; i < lines.size(); i++) {
			Matcher m = ID.matcher(lines.get(i));
			if (m.find() && Integer.parseInt(m.group(1)) == id) {
				// include commented lines of the same id right above
				int k = i;
				while (k > 0) {
					Matcher m2 = ID.matcher(lines.get(k - 1));
					if (m2.find() && Integer.parseInt(m2.group(1)) == id) {
						k--;
					} else {
						break;
					}
				}
				return k;
			}
		}
		return -1;
	}

	private static boolean isHeader(String t) {
		if (!t.startsWith("#")) {
			return false;
		}
		String h = t.replaceFirst("^#+", "").trim().toLowerCase();
		return h.length() > 0 && !h.matches("^\\d+\\s*,.*") && !h.startsWith("map generated")
				&& !h.startsWith("last updated") && !h.startsWith("format");
	}
}
