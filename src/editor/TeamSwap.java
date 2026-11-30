package editor;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Moves a club to another club slot by exchanging the two slots completely
 * (the number of slots per league is fixed by the game): name, abbreviation,
 * emblem, colours, stadium, OF kits, tactics, squad and numbers, and the
 * kitserver maps that are keyed by team (kits, anthems, team logos, stadiums).
 * Players are not touched, so faces, boots etc. stay right.
 */
public final class TeamSwap {

	/** GDB folders whose map.txt is keyed by team id (not by player). */
	static final String[] TEAM_MAPS = { "uni", "anthems-server", "Teams Logo", "stadiums", "stadium" };

	private TeamSwap() {
	}

	/** Problem that prevents the swap, or null. */
	static String check(int a, int b) {
		if (a == b) {
			return "It is the same team.";
		}
		if (a < 0 || b < 0) {
			return "Choose two teams.";
		}
		if (a >= Clubs.total || b >= Clubs.total) {
			return "Only clubs can be moved. National teams cannot: the game names them by their slot, "
					+ "so they would show the wrong name in the game.";
		}
		return null;
	}

	/** Exchanges clubs a and b. Returns a report. */
	static String swap(OptionFile of, int a, int b) throws IOException {
		return swap(of, a, b, new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()));
	}

	/** Same, with the stamp of the backups (one set of backups for several swaps). */
	static String swap(OptionFile of, int a, int b, String stamp) throws IOException {
		if (GameEmblems.canSwapInAfs2fs(of)) {
			List<int[]> emb = new ArrayList<int[]>();
			String r = swap(of, a, b, stamp, emb);
			if (!emb.isEmpty()) {
				String er = GameEmblems.swapInAfs2fs(of, emb, stamp);
				int idx = r.lastIndexOf("Remember to save");
				r = idx >= 0 ? r.substring(0, idx) + er + r.substring(idx) : r + er;
			}
			return r;
		}
		return swap(of, a, b, stamp, null);
	}

	/**
	 * Exchanges clubs a and b. When afsEmblemSwaps is non-null, game emblems
	 * are kept as default slot emblems and recorded in afsEmblemSwaps so the
	 * caller can swap them once in 0_text.afs (#535/#536) via afs2fs without
	 * using any option file emblem slots.
	 */
	static String swap(OptionFile of, int a, int b, String stamp, List<int[]> afsEmblemSwaps) throws IOException {
		String err = check(a, b);
		if (err != null) {
			throw new IOException(err);
		}
		StringBuilder rep = new StringBuilder();
		String na = Clubs.getName(of, a), nb = Clubs.getName(of, b);

		// 1. emblems
		boolean defA = Clubs.getEmblem(of, a) < Clubs.firstFlag;
		boolean defB = Clubs.getEmblem(of, b) < Clubs.firstFlag;
		if (afsEmblemSwaps == null) {
			// fallback without afs2fs: copy default game emblems into the option file
			rep.append(fixEmblem(of, a));
			rep.append(fixEmblem(of, b));
		}

		// 2. option file data
		swapClub(of, a, b);
		if (afsEmblemSwaps != null) {
			if (defB) {
				Clubs.setEmblem(of, a, null); // club b (now in slot a) uses slot a's swapped game emblem
			}
			if (defA) {
				Clubs.setEmblem(of, b, null); // club a (now in slot b) uses slot b's swapped game emblem
			}
			if (defA || defB) {
				afsEmblemSwaps.add(new int[] { a, b });
			}
		}
		swapBytes(of, TeamTransfer.kitAdr(a), TeamTransfer.kitAdr(b), Kits.sizeC);
		swapBytes(of, Formations.startAdr + (a + 64) * Formations.size, Formations.startAdr + (b + 64)
				* Formations.size, Formations.size);
		int sa = a + 73, sb = b + 73;
		swapBytes(of, TeamTransfer.slotAdr(sa), TeamTransfer.slotAdr(sb), 64);
		swapBytes(of, TeamTransfer.numAdr(sa), TeamTransfer.numAdr(sb), 32);
		Squads.fixForm(of, sa, true);
		Squads.fixForm(of, sb, true);
		rep.append(na).append(" and ").append(nb)
				.append(" swapped slots (name, emblem, colours, stadium, kits, tactics and squad).\n");

		// 3. kitserver
		GdbAssets gdb = PatchConfig.get(of).gdb();
		if (gdb.ok()) {
			int ka = PatchConfig.kitId(a), kb = PatchConfig.kitId(b);
			List<String> done = new ArrayList<String>();
			for (int i = 0; i < TEAM_MAPS.length; i++) {
				if (swapMap(gdb, TEAM_MAPS[i], ka, kb, stamp)) {
					String c = TEAM_MAPS[i];
					done.add("uni".equals(c) ? "kits" : c.startsWith("anthems") ? "anthems"
							: c.startsWith("Teams") ? "team logos" : "stadiums");
				}
			}
			gdb.invalidate();
			if (!done.isEmpty()) {
				rep.append("Kitserver: also swapped ").append(String.join(", ", done))
						.append(" (backup map.txt.bak-").append(stamp).append(").\n");
			}
		} else {
			rep.append("No GDB configured: the kitserver kits were not moved.\n");
		}

		// 4. chants: a table in PES6.exe keyed by team id
		rep.append(ChantTable.swapTeams(of, a, b, stamp));
		rep.append("Remember to save the option file (File > Save).");
		return rep.toString();
	}

	/**
	 * Adjacent swaps that move club 'from' to slot 'to', shifting every club in
	 * between by one slot so their relative order stays intact.
	 */
	static List<int[]> movePlan(int from, int to) {
		List<int[]> swaps = new ArrayList<int[]>();
		if (from < to) {
			for (int k = from; k < to; k++) {
				swaps.add(new int[] { k, k + 1 });
			}
		} else if (from > to) {
			for (int k = from; k > to; k--) {
				swaps.add(new int[] { k, k - 1 });
			}
		}
		return swaps;
	}

	/**
	 * Moves club 'from' to slot 'to' by shifting the clubs in between by one
	 * slot (using a single set of backups). Returns a short report.
	 */
	static String move(OptionFile of, int from, int to) throws IOException {
		String err = check(from, to);
		if (err != null) {
			throw new IOException(err);
		}
		List<int[]> swaps = movePlan(from, to);
		String stamp = ExeLeagues.stamp();
		String name = Clubs.getName(of, from);
		StringBuilder warn = new StringBuilder();
		boolean chants = false, kits = false;
		List<int[]> embSwaps = GameEmblems.canSwapInAfs2fs(of) ? new ArrayList<int[]>() : null;
		for (int[] s : swaps) {
			String r = swap(of, s[0], s[1], stamp, embSwaps);
			for (String line : r.split("\n")) {
				if (line.startsWith("Warning") && warn.indexOf(line) < 0) {
					warn.append(line).append('\n');
				}
				if (line.startsWith("Chants moved")) {
					chants = true;
				}
				if (line.startsWith("Kitserver")) {
					kits = true;
				}
			}
		}
		String embRep = (embSwaps != null && !embSwaps.isEmpty())
				? GameEmblems.swapInAfs2fs(of, embSwaps, stamp) : "";
		LeagueGroups.forget();
		StringBuilder rep = new StringBuilder();
		rep.append(name).append(" moved (").append(swaps.size())
				.append(swaps.size() == 1 ? " slot shift" : " slot shifts")
				.append("): name, emblem, colours, stadium, kits, tactics and squad moved with each club.\n");
		rep.append(embRep);
		if (kits) {
			rep.append("Kitserver kits (and anthems, logos, stadiums) moved too (backup map.txt.bak-")
					.append(stamp).append(").\n");
		}
		if (chants) {
			rep.append("Chants moved with the clubs (PES6.exe, backup PES6.exe.bak-").append(stamp).append(").\n");
		}
		rep.append(warn);
		rep.append("Remember to save the option file (File > Save).");
		return rep.toString();
	}

	private static String fixEmblem(OptionFile of, int club) {
		int f = Clubs.getEmblem(of, club);
		if (f >= Clubs.firstFlag) {
			return ""; // already an option file emblem: it travels with the club
		}
		BufferedImage img = PatchConfig.get(of).emblem(f);
		if (img == null) {
			return "Warning: could not read the game emblem of " + Clubs.getName(of, club)
					+ " (set up Tools > Folders of this patch); it keeps its emblem number.\n";
		}
		if (Emblems.getFree128(of) <= 0) {
			return "Warning: no free emblem space in the option file; " + Clubs.getName(of, club)
					+ " keeps its emblem number.\n";
		}
		String r = TeamTransfer.importEmblem(of, club, img, null, f);
		return r.startsWith("Emblem imported") ? "" : "Warning (" + Clubs.getName(of, club) + "): " + r + "\n";
	}

	private static void swapClub(OptionFile of, int a, int b) {
		int pa = Clubs.startAdr + a * Clubs.size, pb = Clubs.startAdr + b * Clubs.size;
		byte ka = of.data[pa + 54], kb = of.data[pb + 54]; // slot data, stays
		swapBytes(of, pa, pb, Clubs.size);
		of.data[pa + 54] = ka;
		of.data[pb + 54] = kb;
	}

	private static void swapBytes(OptionFile of, int a, int b, int len) {
		byte[] t = Arrays.copyOfRange(of.data, a, a + len);
		System.arraycopy(of.data, b, of.data, a, len);
		System.arraycopy(t, 0, of.data, b, len);
	}

	private static final Pattern LINE = Pattern.compile("^(\\s*)(\\d+)(\\s*,.*)$");

	/**
	 * Exchanges what ids ka and kb point to in <category>\map.txt. The lines
	 * stay where they are, so each team keeps the section (league) of its new
	 * slot.
	 */
	static boolean swapMap(GdbAssets gdb, String category, int ka, int kb, String stamp) throws IOException {
		File mf = gdb.mapFile(category);
		if (mf == null || !mf.isFile()) {
			return false;
		}
		byte[] raw = GdbAssets.readAll(mf);
		String[] lines = GdbAssets.decode(raw).split("\r?\n", -1);
		int la = -1, lb = -1;
		for (int i = 0; i < lines.length; i++) {
			Matcher m = LINE.matcher(lines[i]);
			if (m.find()) {
				int id;
				try {
					id = Integer.parseInt(m.group(2));
				} catch (NumberFormatException e) {
					continue;
				}
				if (id == ka && la < 0) {
					la = i;
				} else if (id == kb && lb < 0) {
					lb = i;
				}
			}
		}
		if (la < 0 && lb < 0) {
			return false;
		}
		if (la >= 0 && lb >= 0) {
			Matcher ma = LINE.matcher(lines[la]), mb = LINE.matcher(lines[lb]);
			ma.find();
			mb.find();
			String restA = ma.group(3), restB = mb.group(3);
			lines[la] = ma.group(1) + ka + restB;
			lines[lb] = mb.group(1) + kb + restA;
		} else if (la >= 0) {
			Matcher ma = LINE.matcher(lines[la]);
			ma.find();
			lines[la] = ma.group(1) + kb + ma.group(3);
		} else {
			Matcher mb = LINE.matcher(lines[lb]);
			mb.find();
			lines[lb] = mb.group(1) + ka + mb.group(3);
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
}
