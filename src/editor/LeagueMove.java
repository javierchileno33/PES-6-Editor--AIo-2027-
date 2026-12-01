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
				return a.from != b.from ? a.from - b.from : a.to - b.to; // an empty page goes first
			}
		});
		return l;
	}

	static Plan plan(OptionFile of, int club, LeagueGroups.Group target) {
		return plan(of, club, target, -1);
	}

	/**
	 * Plans moving club into target league. When targetPos &gt;= 0, also shifts
	 * the club inside target so it lands at 0-based position targetPos (keeping
	 * the relative order of target's existing clubs).
	 */
	static Plan plan(OptionFile of, int club, LeagueGroups.Group target, int targetPos) {
		Plan p = new Plan();
		ExeLeagues ex = ExeLeagues.read(ExeLeagues.exeOf(of));
		if (!ex.ok()) {
			p.problem = ex.problem;
			return p;
		}
		LeagueGroups.Group[] all = LeagueGroups.fromExe(ex);
		if (all == LeagueGroups.ALL && !sameAsDefaults(ex)) {
			p.problem = "The league table of this PES6.exe has a layout I do not recognise "
					+ "(leagues that skip or overlap slots). Left untouched.";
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
			p.problem = "Only clubs can be moved.";
			return p;
		}
		if (ti < 0 || target.national) {
			p.problem = "National team groups cannot grow or shrink: the game names national teams by their slot.";
			return p;
		}
		p.source = gs.get(si);
		p.target = gs.get(ti);
		if (si == ti) {
			p.problem = "The club is already in that league.";
			return p;
		}
		if (p.source.size() <= 1 && !p.source.hidden() && p.source.exePair() != 6) {
			p.problem = "A league cannot be left without teams.";
			return p;
		}
		if (p.target.size() + 1 > p.target.capacity()) {
			p.problem = "That league already has " + p.target.size() + " teams; the game menu shows up to "
					+ p.target.capacity() + " per league. Move a team out of it first.";
			return p;
		}
		for (int i = Math.min(si, ti); i < Math.max(si, ti); i++) {
			if (gs.get(i).to + 1 != gs.get(i + 1).from) {
				p.problem = "There are slots in no league between those leagues; the limits cannot be shifted.";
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
				if (cur != to[i]) { // an empty page in between: nothing to swap
					p.swaps.add(new int[] { cur, to[i] });
				}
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
				if (cur != from[i]) { // an empty page in between: nothing to swap
					p.swaps.add(new int[] { cur, from[i] });
				}
				cur = from[i];
				from[i]++;
				to[i]++;
			}
			to[ti]++;
		}
		if (targetPos >= 0) {
			int dest = from[ti] + targetPos;
			if (dest < from[ti]) {
				dest = from[ti];
			}
			if (dest > to[ti]) {
				dest = to[ti];
			}
			while (cur < dest) {
				p.swaps.add(new int[] { cur, cur + 1 });
				cur++;
			}
			while (cur > dest) {
				p.swaps.add(new int[] { cur, cur - 1 });
				cur--;
			}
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
			boolean none = to[i] < from[i]; // League B (page 2) left empty: switched off
			p.values[2 * pair] = none ? -1 : from[i] + 64;
			p.values[2 * pair + 1] = none ? -1 : to[i] + 64;
		}
		return p;
	}

	private static boolean sameAsDefaults(ExeLeagues e) {
		int[] def = { 64, 83, 84, 103, 104, 123, 124, 141, 142, 161, 162, 181, 182, 191, 192, 203 };
		return Arrays.equals(def, e.club);
	}

	/** Emblems that must be copied into the option file (0 when afs2fs moves them directly). */
	static int emblemsNeeded(OptionFile of, Plan p) {
		if (GameEmblems.canSwapInAfs2fs(of)) {
			return 0;
		}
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
		if (GameEmblems.canSwapInAfs2fs(of)) {
			return new ArrayList<String>();
		}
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
		rep.append("PES6.exe updated (backup: ").append(exe.getName()).append(".bak-").append(stamp)
				.append(").\n");
		// League mode plays a fixed number of teams per league: keep leagues_size.dat in step
		rep.append(LeagueSizes.sync(of, p.values, stamp));
		boolean chants = false;
		List<int[]> embSwaps = GameEmblems.canSwapInAfs2fs(of) ? new ArrayList<int[]>() : null;
		for (int[] s : p.swaps) {
			String r = TeamSwap.swap(of, s[0], s[1], stamp, embSwaps);
			for (String line : r.split("\n")) {
				if (line.startsWith("Warning") && rep.indexOf(line) < 0) {
					rep.append(line).append('\n');
				}
				if (line.startsWith("Chants moved")) {
					chants = true;
				}
			}
		}
		if (embSwaps != null && !embSwaps.isEmpty()) {
			rep.append(GameEmblems.swapInAfs2fs(of, embSwaps, stamp));
		}
		if (chants) {
			rep.append("Chants moved with the clubs (in PES6.exe).\n");
		}
		GdbAssets gdb = PatchConfig.get(of).gdb();
		if (gdb.ok()) {
			try {
				if (moveHeaders(gdb, p, stamp)) {
					rep.append("League titles in GDB\\uni\\map.txt moved to the new slots.\n");
				}
			} catch (IOException e) {
				rep.append("Warning: could not move the titles of uni\\map.txt: ").append(e.getMessage()).append('\n');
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
			if (oldFirst == newFirst || p.before.get(i).empty() || p.after.get(i).empty()) {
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
				if (t.length() == 0) {
					continue;
				}
				if (ID.matcher(t).find()) {
					break; // another team right above: this group shares its title (League A + B)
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
