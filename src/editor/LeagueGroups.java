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

		/** Index of the club pair in PES6.exe (0..7, League A+B = 5), -1 for national teams. */
		int exePair() {
			String[] k = { "eng", "fra", "ita", "net", "spa", "int", "", "lat" };
			for (int i = 0; i < k.length; i++) {
				if (k[i].equals(key)) {
					return i;
				}
			}
			return -1;
		}

		/** Max teams the group can show: one menu page = 20, two pages (League A + B) = 40. */
		int capacity() {
			return hidden() ? Clubs.total : "int".equals(key) ? 40 : 20;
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
			new Group("eur", N + 0, N + 31, true, -1, null, new String[] { "mn_ts_w_euro", "mn_ts_e_euro" },
					new String[] { "Botón Europa (1)", "Botón Europa (2)" }, "Europa"),
			new Group("afr", N + 32, N + 39, true, -1, null, new String[] { "mn_ts_africa" },
					new String[] { "Botón África" }, "África"),
			new Group("ame", N + 40, N + 51, true, -1, null, new String[] { "mn_ts_america" },
					new String[] { "Botón América" }, "América"),
			new Group("asi", N + 52, N + 56, true, -1, null, new String[] { "mn_ts_asia" },
					new String[] { "Botón Asia y Oceanía" }, "Asia y Oceanía"),
			new Group("oth", N + 57, N + 63, true, -1, null, new String[0], new String[0],
					"Otras selecciones / clásicos"),
			new Group("eng", 0, 19, false, 1, "eng", new String[] { "mn_ts_eng_l" },
					new String[] { "Botón menú de equipos" }, "Liga inglesa"),
			new Group("fra", 20, 39, false, 2, "fra", new String[] { "mn_ts_fra_l" },
					new String[] { "Botón menú de equipos" }, "Liga francesa"),
			new Group("ita", 40, 59, false, 4, "ita", new String[] { "mn_ts_ita_l" },
					new String[] { "Botón menú de equipos" }, "Liga italiana"),
			new Group("net", 60, 77, false, 5, "net", new String[] { "mn_ts_net_l" },
					new String[] { "Botón menú de equipos" }, "Liga holandesa"),
			new Group("spa", 78, 97, false, 6, "spa", new String[] { "mn_ts_spa_l" },
					new String[] { "Botón menú de equipos" }, "Liga española"),
			new Group("int", 98, 127, false, 0, "int", new String[] { "mn_ts_etc01_l", "mn_ts_etc02_l" },
					new String[] { "Botón menú (pág. 1)", "Botón menú (pág. 2)" },
					"Otros equipos de Europa"),
			new Group("lat", 128, 139, false, -1, null, new String[] { "mn_ts_etc03_l" },
					new String[] { "Botón menú de equipos" }, "Otros equipos de Latinoamérica") };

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
			if (p == 5 && e.first(6) != -1) {
				if (e.first(6) != t + 1) {
					return ALL; // League B not right after League A
				}
				t = e.last(6);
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
						"Cupos sin liga (no salen en el menú del juego)"));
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

	/** Name of the group as this patch calls it. */
	static String name(OptionFile of, Group g) {
		if (g.hidden()) {
			return g.defName;
		}
		GdbAssets gdb = PatchConfig.get(of).gdb();
		Set<String> names = new LinkedHashSet<String>();
		for (int t = g.from; t <= g.to; t++) {
			String n = gdb.group(PatchConfig.kitId(t));
			if (n != null && n.length() > 0) {
				names.add(n);
			}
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
		String n = Leagues.get(of, g.leagueSlot);
		return n == null || n.startsWith("<") ? null : n;
	}

	/**
	 * Renames a group: the league name in the option file (when the group has
	 * one) and the section title in uni\map.txt (what the editor shows).
	 */
	static String rename(OptionFile of, Group g, String name) throws IOException {
		StringBuilder rep = new StringBuilder();
		if (g.leagueSlot >= 0) {
			if (name.getBytes("UTF-8").length > Leagues.maxLen) {
				throw new IOException("el nombre es muy largo (máximo " + Leagues.maxLen + " letras)");
			}
			Leagues.set(of, g.leagueSlot, name);
			rep.append("Nombre de la liga guardado en el option file (se aplica al guardar con File > Save).\n");
		}
		GdbAssets gdb = PatchConfig.get(of).gdb();
		File mf = gdb.mapFile("uni");
		if (mf != null && mf.isFile()) {
			byte[] raw = GdbAssets.readAll(mf);
			String text = GdbAssets.decode(raw);
			String[] lines = text.split("\r?\n", -1);
			Pattern idp = Pattern.compile("^\\s*(\\d+)\\s*,");
			int header = -1;
			boolean changed = false;
			for (int i = 0; i < lines.length && !changed; i++) {
				String l = lines[i].trim();
				if (l.startsWith("#")) {
					String h = l.replaceFirst("^#+", "").trim();
					if (h.length() > 0 && !h.matches("^\\d+\\s*,.*")) {
						header = i;
					}
					continue;
				}
				Matcher m = idp.matcher(l);
				if (m.find() && header >= 0) {
					int kit = Integer.parseInt(m.group(1));
					int team = kit >= 64 ? kit - 64 : kit + Clubs.total;
					if (kit < 204 && g.contains(team)) {
						String old = lines[header].trim().replaceFirst("^#+", "").trim();
						Matcher pm = Pattern.compile("^([0-9]+([-\\s.][0-9]+)*[\\s.)-]*)").matcher(old);
						String prefix = pm.find() ? pm.group(1) : "";
						if (prefix.length() > 0 && !prefix.endsWith(" ")) {
							prefix = prefix + " ";
						}
						lines[header] = "# " + prefix + name;
						changed = true;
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
				for (int i = 0; i < lines.length; i++) {
					sb.append(lines[i]);
					if (i + 1 < lines.length) {
						sb.append("\r\n");
					}
				}
				GdbAssets.writeLike(mf, sb.toString(), raw);
				gdb.invalidate();
				rep.append("Título de la sección actualizado en GDB\\uni\\map.txt (respaldo: map.txt.bak-")
						.append(stamp).append(").\n");
			}
		}
		return rep.toString();
	}
}
