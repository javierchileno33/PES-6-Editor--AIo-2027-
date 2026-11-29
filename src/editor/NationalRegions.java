/*
 * PES Editor AIo - national team regions: which team selector page and which
 * regional cup each national team belongs to (PES6.exe, see ExeLeagues).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package editor;

import java.util.ArrayList;
import java.util.List;

final class NationalRegions {

	static final int MAX = 20; // one page of the team selector

	private NationalRegions() {
	}

	/** Region (0..4) whose main range holds national team id (0..56), or -1. */
	static int regionOf(ExeLeagues e, int id) {
		for (int p = 0; p < 5; p++) {
			if (id >= e.natFirst(p) && id <= e.natLast(p)) {
				return p;
			}
		}
		return -1;
	}

	/** Regions a main-range team can go to: only the neighbour on the side where it is the edge. */
	static List<Integer> targets(ExeLeagues e, int id) {
		List<Integer> l = new ArrayList<Integer>();
		int p = regionOf(e, id);
		if (p < 0) {
			return l;
		}
		int size = e.natLast(p) - e.natFirst(p) + 1;
		if (size <= 1) {
			return l;
		}
		if (id == e.natLast(p) && p < 4 && size(e, p + 1) < MAX) {
			l.add(Integer.valueOf(p + 1));
		}
		if (id == e.natFirst(p) && p > 0 && size(e, p - 1) < MAX) {
			l.add(Integer.valueOf(p - 1));
		}
		return l;
	}

	static int size(ExeLeagues e, int p) {
		return e.natLast(p) - e.natFirst(p) + 1;
	}

	/** Why id cannot change region (null if it can). */
	static String whyNot(ExeLeagues e, int id) {
		if (!e.natOk()) {
			return e.problem != null ? e.problem : e.natProblem;
		}
		if (id >= 57) {
			return "This is an extra slot (57-63): use \"Regional cup (extra slot)\" instead.";
		}
		int p = regionOf(e, id);
		if (p < 0) {
			return "This national team is in no region of PES6.exe.";
		}
		if (!targets(e, id).isEmpty()) {
			return null;
		}
		if (size(e, p) <= 1) {
			return "It is the only team of " + ExeLeagues.REGION[p] + "; a region cannot be left empty.";
		}
		if (id != e.natFirst(p) && id != e.natLast(p)) {
			return "The regions are consecutive slots, so only the first or the last team of a region can pass "
					+ "to the next one. This team is in the middle of " + ExeLeagues.REGION[p] + ".";
		}
		return "The neighbouring region already has " + MAX + " teams (one page of the team selector).";
	}

	/** New values 0..9 after moving id to region target. */
	static int[] moved(ExeLeagues e, int id, int target) {
		int[] v = e.nat.clone();
		int p = regionOf(e, id);
		if (target == p + 1) {
			v[2 * p + 1]--;
			v[2 * target]--;
		} else if (target == p - 1) {
			v[2 * p]++;
			v[2 * target + 1]++;
		}
		return v;
	}

	/** Short text for an extra slot (57..63): its selector page and its regional cup. */
	static String extraInfo(ExeLeagues e, int id) {
		if (!e.natOk() || id < 57) {
			return "";
		}
		int g = e.selectorGroupOfExtra(id);
		String page = g == -2 ? "?" : g < 0 ? "none" : g < 5 ? ExeLeagues.REGION[g] : "group " + g;
		int c = e.cupRegionOfExtra(id);
		return "page: " + page + ", cup: " + (c < 0 ? "none" : ExeLeagues.REGION_CUP[c]);
	}

	/** Table A pair (21 Europe page 2, 23 America) and its cup region, for the choices. */
	static final int[] CUP_PAIRS = { ExeLeagues.CUP_EXTRA_EUR, ExeLeagues.CUP_EXTRA_AME };
	static final int[] CUP_PAIR_REGION = { 1, 3 };

	static int first(ExeLeagues e, int pair) {
		return e.extra[2 * pair - 42];
	}

	static int last(ExeLeagues e, int pair) {
		return e.extra[2 * pair - 41];
	}

	/**
	 * Ranges of pairs 21 and 23 after putting extra slot id in the cup of
	 * choice (-1 = no cup): {f21, l21, f23, l23}. Returns a problem text in
	 * err[0] when it cannot be done.
	 */
	static int[] cupChange(ExeLeagues e, int id, int choice, String[] err) {
		int[] r = { first(e, 21), last(e, 21), first(e, 23), last(e, 23) };
		for (int k = 0; k < 2; k++) {
			boolean in = r[2 * k] >= 0 && id >= r[2 * k] && id <= r[2 * k + 1];
			if (in && k != choice) {
				// leave this cup: only from an edge of its range
				if (r[2 * k] == r[2 * k + 1]) {
					r[2 * k] = -1;
					r[2 * k + 1] = -1;
				} else if (id == r[2 * k]) {
					r[2 * k]++;
				} else if (id == r[2 * k + 1]) {
					r[2 * k + 1]--;
				} else {
					err[0] = "The extra slots of a cup are a range of consecutive slots; only its first or last "
							+ "team can leave it.";
					return null;
				}
			}
		}
		if (choice >= 0) {
			int k = choice;
			if (r[2 * k] < 0) {
				r[2 * k] = id;
				r[2 * k + 1] = id;
			} else {
				r[2 * k] = Math.min(r[2 * k], id);
				r[2 * k + 1] = Math.max(r[2 * k + 1], id);
			}
			int o = 1 - k;
			if (r[2 * o] >= 0 && r[2 * o] <= r[2 * k + 1] && r[2 * k] <= r[2 * o + 1]) {
				err[0] = "That would put slots of the other cup in this one too (the ranges would overlap).";
				return null;
			}
		}
		return r;
	}
}
