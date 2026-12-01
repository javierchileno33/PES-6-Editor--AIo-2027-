package editor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The groups of the in-game team selection menu, in the order the game shows
 * them: national teams by region, then the club leagues. The team slots of
 * each group are fixed by PES 6; patches only rename them and change their
 * logos.
 *
 * Team index = Team tab index: clubs 0..139, national teams 140..203.
 */
public final class LeagueGroups {

	static final class Group {
		final String key;
		final int from, to; // team indexes, inclusive
		final boolean national;
		final int leagueSlot; // OF league name slot, -1 = none
		final String comp; // competition logo id: emb_<comp>_leag_4040
		final String[] menu; // team selection buttons
		final String[] menuLabel;
		final String defName;

		Group(String key, int from, int to, boolean national, int slot, String comp, String[] menu,
				String[] menuLabel, String defName) {
			this.key = key;
			this.from = from;
			this.to = to;
			this.national = national;
			this.leagueSlot = slot;
			this.comp = comp;
			this.menu = menu;
			this.menuLabel = menuLabel;
			this.defName = defName;
		}

		/** Same group with other team range (read from PES6.exe). */
		Group with(int f, int t) {
			return new Group(key, f, t, national, leagueSlot, comp, menu, menuLabel, defName);
		}

		/** Region of a national group in PES6.exe (0..4: Europe p1, Europe p2, Africa, America, Asia), else -1. */
		int region() {
			String[] k = { "eur", "eur2", "afr", "ame", "asi" };
			for (int i = 0; i < k.length; i++) {
				if (k[i].equals(key)) {
					return i;
				}
			}
			return -1;
		}

		/** Index of the club pair in PES6.exe (0..7; League A = 5, League B = 6), -1 for national teams. */
		int exePair() {
			String[] k = { "eng", "fra", "ita", "net", "spa", "int", "int2", "lat" };
			for (int i = 0; i < k.length; i++) {
				if (k[i].equals(key)) {
					return i;
				}
			}
			return -1;
		}

		/** Max teams the group can show: one menu page = 20. */
		int capacity() {
			return hidden() ? Clubs.total : 20;
		}

		/**
		 * Menu page of a group that the game shows as two buttons (Europe,
		 * League A / League B): 1 or 2; 0 for the others.
		 */
		int page() {
			return "eur".equals(key) || "int".equals(key) ? 1 : "eur2".equals(key) || "int2".equals(key) ? 2 : 0;
		}

		/** Key of the other page of a two-page group, or null. */
		String otherPage() {
			int p = page();
			return p == 1 ? key + "2" : p == 2 ? key.substring(0, key.length() - 1) : null;
		}

		/** A page with no teams (League B switched off in PES6.exe). */
		boolean empty() {
			return to < from;
		}

		/** Club slots that PES6.exe puts in no league (they do not appear in the menus). */
		boolean hidden() {
			return key.startsWith("hid");
		}

		boolean contains(int team) {
			return team >= from && team <= to;
		}

		int size() {
			return to - from + 1;
		}

		/** Competition logo textures (small and big). */
		List<String> compTextures() {
			List<String> l = new ArrayList<String>();
			if (comp != null) {
				l.add("emb_" + comp + "_leag_4040");
				l.add("emb_" + comp + "_leag_8080");
			}
			return l;
		}
	}

	private static final int N = Clubs.total;

	static final Group[] ALL = {
			new Group("eur", N + 0, N + 19, true, -1, null, new String[] { "mn_ts_w_euro" },
					new String[] { "Menu button (page 1)" }, "Europe"),
			new Group("eur2", N + 20, N + 31, true, -1, null, new String[] { "mn_ts_e_euro" },
					new String[] { "Menu button (page 2)" }, "Europe"),
			new Group("afr", N + 32, N + 39, true, -1, null, new String[] { "mn_ts_africa" },
					new String[] { "Africa button" }, "Africa"),
			new Group("ame", N + 40, N + 51, true, -1, null, new String[] { "mn_ts_america" },
					new String[] { "America button" }, "America"),
			new Group("asi", N + 52, N + 56, true, -1, null, new String[] { "mn_ts_asia" },
					new String[] { "Asia & Oceania button" }, "Asia & Oceania"),
			new Group("oth", N + 57, N + 63, true, -1, null, new String[0], new String[0],
					"Other national teams / classics"),
			new Group("eng", 0, 19, false, 1, "eng", new String[] { "mn_ts_eng_l" },
					new String[] { "Team menu button" }, "English league"),
			new Group("fra", 20, 39, false, 2, "fra", new String[] { "mn_ts_fra_l" },
					new String[] { "Team menu button" }, "French league"),
			new Group("ita", 40, 59, false, 4, "ita", new String[] { "mn_ts_ita_l" },
					new String[] { "Team menu button" }, "Italian league"),
			new Group("net", 60, 77, false, 5, "net", new String[] { "mn_ts_net_l" },
					new String[] { "Team menu button" }, "Dutch league"),
			new Group("spa", 78, 97, false, 6, "spa", new String[] { "mn_ts_spa_l" },
					new String[] { "Team menu button" }, "Spanish league"),
			// League A page: its title is a fixed game text, not the option file's
			// league #0 (the International League, a custom league: checked in
			// PES6.exe at VA 0x9E2A99 and in game)
			new Group("int", 98, 117, false, -1, "int", new String[] { "mn_ts_etc01_l" },
					new String[] { "Menu button (page 1)" }, "Other European teams"),
			new Group("int2", 118, 127, false, -1, "int", new String[] { "mn_ts_etc02_l" },
					new String[] { "Menu button (page 2)" }, "Other European teams"),
			new Group("lat", 128, 139, false, -1, null, new String[] { "mn_ts_etc03_l" },
					new String[] { "Team menu button" }, "Other Latin American teams") };

	private LeagueGroups() {
	}

	private static final java.util.Map<String, Group[]> CACHE = new java.util.HashMap<String, Group[]>();

	/**
	 * The groups of this patch: the club ranges come from its PES6.exe
	 * (Team-Position table) when it can be read, else the PES 6 defaults.
	 */
	static synchronized Group[] all(OptionFile of) {
		File exe = ExeLeagues.exeOf(of);
		if (exe == null) {
			return ALL;
		}
		String key = exe.getAbsolutePath() + "|" + exe.lastModified() + "|" + exe.length();
		Group[] g = CACHE.get(key);
		if (g == null) {
			g = fromExe(ExeLeagues.read(exe));
			CACHE.put(key, g);
		}
		return g;
	}

	static synchronized void forget() {
		CACHE.clear();
	}

	/** Defaults with the club ranges of the exe; the defaults if the exe is unknown or odd. */
	static Group[] fromExe(ExeLeagues e) {
		if (e == null || !e.ok()) {
			return ALL;
		}
		Group[] g = ALL.clone();
		boolean[] used = new boolean[Clubs.total];
		for (int i = 0; i < g.length; i++) {
			int p = g[i].exePair();
			if (p < 0) {
				continue;
			}
			int f = e.first(p), t = e.last(p);
			if (p == 6 && f == -1 && t == -1) {
				// League B switched off: an empty page 2 right after League A, so
				// a club can still be dragged onto it
				int a = e.last(5);
				if (a == -1) {
					return ALL;
				}
				g[i] = g[i].with(a - 64 + 1, a - 64);
				continue;
			}
			if (f == -1 || t == -1) {
				return ALL;
			}
			f -= 64;
			t -= 64;
			if (f < 0 || t >= Clubs.total || f > t) {
				return ALL;
			}
			for (int k = f; k <= t; k++) {
				if (used[k]) {
					return ALL;
				}
				used[k] = true;
			}
			g[i] = g[i].with(f, t);
		}
		// national team regions (pairs 0..4) when this exe has the known layout
		if (e.natOk()) {
			String[] nk = { "eur", "eur2", "afr", "ame", "asi" };
			for (int i = 0; i < g.length; i++) {
				for (int p = 0; p < nk.length; p++) {
					if (nk[p].equals(g[i].key)) {
						g[i] = g[i].with(N + e.natFirst(p), N + e.natLast(p));
					}
				}
			}
		}
		// club slots in no league: shown as "hidden" groups
		List<Group> out = new ArrayList<Group>(Arrays.asList(g));
		int n = 0;
		for (int k = 0; k < used.length; k++) {
			if (!used[k]) {
				int e2 = k;
				while (e2 + 1 < used.length && !used[e2 + 1]) {
					e2++;
				}
				out.add(new Group("hid" + (n++), k, e2, false, -1, null, new String[0], new String[0],
						"Slots in no league (not shown in the game menu)"));
				k = e2;
			}
		}
		return out.toArray(new Group[out.size()]);
	}

	static Group of(OptionFile of, int team) {
		Group[] all = all(of);
		for (int i = 0; i < all.length; i++) {
			if (all[i].contains(team)) {
				return all[i];
			}
		}
		return null;
	}

	static Group of(int team) {
		for (int i = 0; i < ALL.length; i++) {
			if (ALL[i].contains(team)) {
				return ALL[i];
			}
		}
		return null;
	}

	/**
	 * Name of the group as this patch calls it. The two pages of Europe and of
	 * League A / B get " - page 1/2" when the patch gives them the same name.
	 */
	static String name(OptionFile of, Group g) {
		String n = baseName(of, g);
		String other = g.otherPage();
		if (other == null) {
			return n;
		}
		Group o = null;
		for (Group x : all(of)) {
			if (x.key.equals(other)) {
				o = x;
			}
		}
		if (o == null) {
			return n;
		}
		String on = baseName(of, o);
		if (g.empty()) {
			return on + " - page 2 (switched off)";
		}
		if (!o.empty() && n.equals(on)) {
			return n + " - page " + g.page();
		}
		return n;
	}

	private static String baseName(OptionFile of, Group g) {
		if (g.hidden()) {
			return g.defName;
		}
		if (!g.national && g.leagueSlot >= 0) {
			String custom = gameName(of, g);
			if (custom != null && custom.length() > 0) {
				return custom;
			}
		}
		GdbAssets gdb = PatchConfig.get(of).gdb();
		Set<String> names = new LinkedHashSet<String>();
		java.util.Map<String, Integer> count = new java.util.HashMap<String, Integer>();
		for (int t = g.from; t <= g.to; t++) {
			String n = gdb.group(PatchConfig.kitId(t));
			if (n != null && n.length() > 0) {
				names.add(n);
				count.put(n, Integer.valueOf(count.containsKey(n) ? count.get(n).intValue() + 1 : 1));
			}
		}
		if (g.national && names.size() > 1) {
			// a national team moved to the next region keeps its kitserver section:
			// name the region after most of its teams
			String best = null;
			for (String n : names) {
				if (best == null || count.get(n).intValue() > count.get(best).intValue()) {
					best = n;
				}
			}
			return best;
		}
		if (!names.isEmpty() && names.size() <= 3) {
			StringBuilder b = new StringBuilder();
			for (String n : names) {
				if (b.length() > 0) {
					b.append(" / ");
				}
				b.append(n);
			}
			return b.toString();
		}
		String l = gameName(of, g);
		return l != null ? l : g.defName;
	}

	/** League name saved in the option file (shown in League mode), or null. */
	static String gameName(OptionFile of, Group g) {
		if (g.leagueSlot < 0) {
			return null;
		}
		// with the flag off the game shows its own text, not what is stored here
		return Leagues.custom(of, g.leagueSlot);
	}

	/**
	 * Renames a group: the league name in the option file (when the group has
	 * one) and the section title in uni\map.txt (what the editor shows).
	 */
	static String rename(OptionFile of, Group g, String name) throws IOException {
		StringBuilder rep = new StringBuilder();
		if (g.leagueSlot >= 0) {
			if (name.getBytes("UTF-8").length > Leagues.maxLen) {
				throw new IOException("the name is too long (max " + Leagues.maxLen + " letters)");
			}
			Leagues.set(of, g.leagueSlot, name);
			rep.append("League name stored in the option file (applied when you save with File > Save).\n");
		}
		GdbAssets gdb = PatchConfig.get(of).gdb();
		File mf = gdb.mapFile("uni");
		if (mf != null && mf.isFile()) {
			byte[] raw = GdbAssets.readAll(mf);
			String text = GdbAssets.decode(raw);
			List<String> lines = new ArrayList<String>(Arrays.asList(text.split("\r?\n", -1)));
			Pattern idp = Pattern.compile("^\\s*(\\d+)\\s*,");
			int header = -1;
			boolean shared = false; // the section also holds teams of another group
			boolean changed = false;
			for (int i = 0; i < lines.size() && !changed; i++) {
				String l = lines.get(i).trim();
				if (l.startsWith("#")) {
					String h = l.replaceFirst("^#+", "").trim();
					if (h.length() > 0 && !h.matches("^\\d+\\s*,.*")) {
						header = i;
						shared = false;
					}
					continue;
				}
				Matcher m = idp.matcher(l);
				if (m.find() && header >= 0) {
					int kit = Integer.parseInt(m.group(1));
					int team = kit >= 64 ? kit - 64 : kit + Clubs.total;
					if (kit < 204 && g.contains(team)) {
						if (shared) {
							// one title for both pages (League A + B): page 2 gets its own
							int at = i;
							while (at > 0 && idp.matcher(lines.get(at - 1).trim().replaceFirst("^#+", "").trim()).find()
									&& lines.get(at - 1).trim().startsWith("#")) {
								at--; // keep commented lines of this team below the new title
							}
							lines.add(at, "# " + name);
							if (at > 0 && lines.get(at - 1).trim().length() > 0) {
								lines.add(at, "");
							}
						} else {
							String old = lines.get(header).trim().replaceFirst("^#+", "").trim();
							Matcher pm = Pattern.compile("^([0-9]+([-\\s.][0-9]+)*[\\s.)-]*)").matcher(old);
							String prefix = pm.find() ? pm.group(1) : "";
							if (prefix.length() > 0 && !prefix.endsWith(" ")) {
								prefix = prefix + " ";
							}
							lines.set(header, "# " + prefix + name);
						}
						changed = true;
					} else {
						shared = true;
					}
				}
			}
			if (changed) {
				String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
				File bak = new File(mf.getParentFile(), "map.txt.bak-" + stamp);
				OutputStream o = new FileOutputStream(bak);
				try {
					o.write(raw);
				} finally {
					o.close();
				}
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < lines.size(); i++) {
					sb.append(lines.get(i));
					if (i + 1 < lines.size()) {
						sb.append("\r\n");
					}
				}
				GdbAssets.writeLike(mf, sb.toString(), raw);
				gdb.invalidate();
				rep.append("Section title updated in GDB\\uni\\map.txt (backup: map.txt.bak-")
						.append(stamp).append(").\n");
			}
		}
		return rep.toString();
	}
}
