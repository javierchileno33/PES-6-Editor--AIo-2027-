package editor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How many teams League mode plays in the five league-mode leagues (PES6.exe
 * club pairs 0..4: Premier League, Ligue 1, Serie A, Eredivisie, Primera).
 * <p>
 * The game builds the team list of a league from the PES6.exe range (see
 * ExeLeagues) into an array of 20 slots filled with 0xFFFF, and then plays a
 * fixed number of teams: 20 (Eredivisie 18), or what Kitserver's
 * leagues_size.dll sets from kitserver\leagues_size.dat
 * (leaguesSize.&lt;League&gt;.numTeams). If that number is bigger than the
 * clubs in the range, League mode takes "team" 0xFFFF and the game crashes.
 * If it is smaller, the last clubs are left out. So after changing the size of
 * a league, numTeams must follow (an even number, at most 20).
 */
final class LeagueSizes {

	static final String[] KEY = { "PremierLeague", "Ligue1", "SerieA", "Eredivisie", "Liga" };
	/** Teams the game plays without leagues_size.dll. */
	static final int[] GAME = { 20, 20, 20, 18, 20 };
	static final int LEAGUES = 5, MAX = 20;

	/** Result of a check: lines for the user, and what leagues_size.dat should say. */
	static final class Check {
		final List<String> lines = new ArrayList<String>();
		final int[] want = new int[LEAGUES];
		boolean datChanges; // leagues_size.dat needs new values
		boolean crash; // League mode would crash and nothing here can fix it (no leagues_size)
		boolean dll; // leagues_size.dll active
		File dat;

		String text() {
			StringBuilder b = new StringBuilder();
			for (String l : lines) {
				b.append(l).append('\n');
			}
			return b.toString();
		}
	}

	private LeagueSizes() {
	}

	static File kitserver(OptionFile of) {
		File game = PatchConfig.get(of).gameDir();
		return game == null ? null : GdbAssets.child(game, "kitserver");
	}

	/** leagues_size.dll present and loaded by kload.cfg (not commented out). */
	static boolean dllActive(File ks) {
		if (ks == null || GdbAssets.childFile(ks, "leagues_size.dll") == null) {
			return false;
		}
		File cfg = GdbAssets.childFile(ks, "kload.cfg");
		if (cfg == null) {
			return true;
		}
		try {
			for (String line : GdbAssets.decode(GdbAssets.readAll(cfg)).split("\r?\n")) {
				int h = line.indexOf('#');
				String t = (h >= 0 ? line.substring(0, h) : line).toLowerCase();
				if (t.contains("leagues_size.dll")) {
					return true;
				}
			}
		} catch (IOException e) {
			return true;
		}
		return false;
	}

	/** numTeams for a league of count clubs: even, at most 20. */
	static int teamsFor(int count) {
		int n = Math.min(count, MAX);
		return Math.max(0, n - n % 2);
	}

	static int count(int[] club, int p) {
		int from = club[2 * p], to = club[2 * p + 1];
		return from < 0 || to < from ? 0 : to - from + 1;
	}

	private static Pattern keyPattern(String key, String field) {
		return Pattern.compile("(?im)^(\\s*leaguesSize\\." + key + "\\." + field + "\\s*=\\s*)(-?\\d+)");
	}

	/** Value of leaguesSize.&lt;key&gt;.&lt;field&gt; in text, or def. */
	static int value(String text, String key, String field, int def) {
		Matcher m = keyPattern(key, field).matcher(text);
		return m.find() ? Integer.parseInt(m.group(2)) : def;
	}

	/** True when leagues_size.dat switches the module on (leaguesSize.enabled, default on). */
	static boolean enabled(String text) {
		Matcher m = Pattern.compile("(?im)^\\s*leaguesSize\\.enabled\\s*=\\s*(-?\\d+)").matcher(text);
		return !m.find() || Integer.parseInt(m.group(1)) != 0;
	}

	/**
	 * Checks League mode against the club values of PES6.exe (16 values, team
	 * ids; see ExeLeagues.club). names: league names for the messages (5), or
	 * null.
	 */
	static Check check(File ks, int[] club, String[] names) {
		Check c = new Check();
		c.dll = dllActive(ks);
		String text = null;
		if (c.dll) {
			c.dat = GdbAssets.childFile(ks, "leagues_size.dat");
			if (c.dat != null) {
				try {
					text = GdbAssets.decode(GdbAssets.readAll(c.dat));
				} catch (IOException e) {
					c.lines.add("Warning: could not read " + c.dat.getName() + ": " + e.getMessage());
				}
			}
			if (text != null && !enabled(text)) {
				c.dll = false; // switched off: the game plays its own sizes
				text = null;
			}
		}
		for (int p = 0; p < LEAGUES; p++) {
			String name = names != null && names[p] != null ? names[p] : KEY[p];
			int n = count(club, p);
			if (c.dll) {
				int now = text == null ? GAME[p] : value(text, KEY[p], "numTeams", GAME[p]);
				int want = teamsFor(n);
				c.want[p] = want;
				if (now != want) {
					c.datChanges = true;
					c.lines.add("League mode, " + name + ": " + now + " -> " + want + " teams (leagues_size.dat, "
							+ KEY[p] + ")." + (now > n ? " With " + now + " it would crash: the league has " + n + " clubs." : ""));
				}
				if (n % 2 == 1 && n <= MAX) {
					c.lines.add("Note: " + name + " has " + n + " clubs; League mode needs an even number, so its last club "
							+ "is left out of League mode.");
				}
			} else {
				c.want[p] = GAME[p];
				if (n < GAME[p]) {
					c.crash = true;
					c.lines.add("Warning: League mode with " + name + " will crash: the game plays it with " + GAME[p]
							+ " teams and it has " + n + ". Keep " + GAME[p] + " clubs there, or install Kitserver's "
							+ "leagues_size module (kitserver\\leagues_size.dll + leagues_size.dat).");
				} else if (n > GAME[p]) {
					c.lines.add("Note: League mode plays only the first " + GAME[p] + " clubs of " + name + " (it has " + n
							+ "); leagues_size.dll would let all of them play.");
				}
			}
		}
		return c;
	}

	static Check check(OptionFile of, int[] club) {
		return check(kitserver(of), club, names(of));
	}

	/** Names of the five league-mode leagues as the editor shows them. */
	static String[] names(OptionFile of) {
		String[] keys = { "eng", "fra", "ita", "net", "spa" };
		String[] n = new String[LEAGUES];
		try {
			for (LeagueGroups.Group g : LeagueGroups.all(of)) {
				for (int p = 0; p < LEAGUES; p++) {
					if (keys[p].equals(g.key)) {
						n[p] = LeagueGroups.name(of, g);
					}
				}
			}
		} catch (RuntimeException e) {
			// names are only for the messages
		}
		return n;
	}

	/**
	 * Writes the numTeams values of c into leagues_size.dat (backup
	 * leagues_size.dat.bak-&lt;stamp&gt;). Keeps every other line as it is.
	 */
	static void write(Check c, String stamp) throws IOException {
		if (c.dat == null) {
			// the module is installed without its file: create it with the sizes
			throw new IOException("kitserver\\leagues_size.dat not found");
		}
		byte[] raw = GdbAssets.readAll(c.dat);
		String text = GdbAssets.decode(raw);
		String nl = text.contains("\r\n") ? "\r\n" : "\n";
		for (int p = 0; p < LEAGUES; p++) {
			Matcher m = keyPattern(KEY[p], "numTeams").matcher(text);
			if (m.find()) {
				text = text.substring(0, m.start(2)) + c.want[p] + text.substring(m.end(2));
			} else {
				if (text.length() > 0 && !text.endsWith("\n")) {
					text += nl;
				}
				text += "leaguesSize." + KEY[p] + ".numTeams = " + c.want[p] + nl;
			}
		}
		File bak = new File(c.dat.getParentFile(), c.dat.getName() + ".bak-" + stamp);
		if (!bak.exists()) {
			OutputStream o = new FileOutputStream(bak);
			try {
				o.write(raw);
			} finally {
				o.close();
			}
		}
		OutputStream o = new FileOutputStream(c.dat);
		try {
			o.write(text.getBytes("ISO-8859-1"));
		} finally {
			o.close();
		}
	}

	/**
	 * After a change of league sizes in PES6.exe: updates leagues_size.dat when
	 * the module is there, and returns the lines for the report.
	 */
	static String sync(OptionFile of, int[] club, String stamp) {
		Check c = check(of, club);
		StringBuilder rep = new StringBuilder(c.text());
		if (c.datChanges) {
			try {
				write(c, stamp);
				rep.append("kitserver\\leagues_size.dat updated (backup leagues_size.dat.bak-").append(stamp).append(").\n");
			} catch (IOException e) {
				rep.append("Warning: could not update leagues_size.dat: ").append(e.getMessage())
						.append(". League mode may crash until it matches.\n");
			}
		}
		return rep.toString();
	}
}
