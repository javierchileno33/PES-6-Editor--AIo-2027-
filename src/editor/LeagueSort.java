/*
 * PES Editor AIo - puts the clubs of a league in alphabetical order, in the
 * game too: the clubs swap slots (TeamSwap), so name, emblem, kits, squad,
 * tactics, kitserver kits and chants travel with each club.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package editor;

import java.io.IOException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class LeagueSort {

	private LeagueSort() {
	}

	/** Spanish rules, accents and capitals do not count (Álvarez next to Alvarado). */
	static Comparator<String> order() {
		final Collator c = Collator.getInstance(new Locale("es"));
		c.setStrength(Collator.PRIMARY);
		return new Comparator<String>() {
			public int compare(String a, String b) {
				int r = c.compare(a.trim(), b.trim());
				return r != 0 ? r : a.compareTo(b);
			}
		};
	}

	/** Club groups that can be sorted (clubs, shown in the game, with 2 or more teams). */
	static boolean sortable(LeagueGroups.Group g) {
		return g != null && !g.national && !g.hidden() && !g.empty() && g.size() > 1;
	}

	/**
	 * Swaps (club list indices) that leave group g in alphabetical order; empty
	 * if it already is. Selection sort: at most size - 1 swaps.
	 */
	static List<int[]> plan(OptionFile of, LeagueGroups.Group g) {
		List<int[]> swaps = new ArrayList<int[]>();
		if (!sortable(g)) {
			return swaps;
		}
		int n = g.to - g.from + 1;
		String[] names = new String[n];
		for (int k = 0; k < n; k++) {
			names[k] = Clubs.getName(of, g.from + k);
		}
		Comparator<String> cmp = order();
		for (int i = 0; i < n - 1; i++) {
			int best = i;
			for (int j = i + 1; j < n; j++) {
				if (cmp.compare(names[j], names[best]) < 0) {
					best = j;
				}
			}
			if (best != i) {
				swaps.add(new int[] { g.from + i, g.from + best });
				String t = names[i];
				names[i] = names[best];
				names[best] = t;
			}
		}
		return swaps;
	}

	/** Names of g in the order they will have. */
	static List<String> sortedNames(OptionFile of, LeagueGroups.Group g) {
		List<String> l = new ArrayList<String>();
		for (int c = g.from; c <= g.to; c++) {
			l.add(Clubs.getName(of, c));
		}
		java.util.Collections.sort(l, order());
		return l;
	}

	/** Clubs moved by the swaps whose emblem is a game emblem (0 when afs2fs moves them directly). */
	static int emblemsNeeded(OptionFile of, List<int[]> swaps) {
		if (GameEmblems.canSwapInAfs2fs(of)) {
			return 0;
		}
		Set<Integer> clubs = new HashSet<Integer>();
		for (int[] s : swaps) {
			clubs.add(Integer.valueOf(s[0]));
			clubs.add(Integer.valueOf(s[1]));
		}
		int need = 0;
		for (Integer c : clubs) {
			if (Clubs.getEmblem(of, c.intValue()) < Clubs.firstFlag) {
				need++;
			}
		}
		return need;
	}

	/**
	 * Clubs moved by the swaps whose game emblem cannot be read: a game
	 * emblem belongs to the slot, so it would stay behind and the clubs would
	 * show each other's emblems.
	 */
	static List<String> unreadableEmblems(OptionFile of, java.util.Collection<int[]> swaps) {
		if (GameEmblems.canSwapInAfs2fs(of)) {
			return new ArrayList<String>();
		}
		Set<Integer> clubs = new java.util.TreeSet<Integer>();
		for (int[] s : swaps) {
			clubs.add(Integer.valueOf(s[0]));
			clubs.add(Integer.valueOf(s[1]));
		}
		List<String> bad = new ArrayList<String>();
		for (Integer c : clubs) {
			int f = Clubs.getEmblem(of, c.intValue());
			if (f < Clubs.firstFlag && PatchConfig.get(of).emblem(f) == null) {
				bad.add(Clubs.getName(of, c.intValue()));
			}
		}
		return bad;
	}

	/** Does the swaps with one set of backups. Returns a short report. */
	static String apply(OptionFile of, List<int[]> swaps) throws IOException {
		return apply(of, swaps, ExeLeagues.stamp());
	}

	/** Does the swaps with the given backup stamp. Returns a short report. */
	static String apply(OptionFile of, List<int[]> swaps, String stamp) throws IOException {
		StringBuilder warn = new StringBuilder();
		boolean chants = false, kits = false;
		List<int[]> embSwaps = GameEmblems.canSwapInAfs2fs(of) ? new ArrayList<int[]>() : null;
		for (int[] s : swaps) {
			String r = TeamSwap.swap(of, s[0], s[1], stamp, embSwaps);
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
		rep.append(swaps.size()).append(swaps.size() == 1 ? " swap" : " swaps")
				.append(": name, emblem, colours, stadium, kits, tactics and squad moved with each club.\n");
		rep.append(embRep);
		if (kits) {
			rep.append("Kitserver kits (and anthems, logos, stadiums) moved too (backup map.txt.bak-").append(stamp)
					.append(").\n");
		}
		if (chants) {
			rep.append("Chants moved with the clubs (PES6.exe, backup PES6.exe.bak-").append(stamp).append(").\n");
		}
		rep.append(warn);
		return rep.toString();
	}
}
