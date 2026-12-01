package editor;

import java.util.HashMap;
import java.util.Map;

/**
 * Names of the national team slots as the patch uses them.
 *
 * The option file does not store national team names: the game takes them
 * from its own files, and patches reuse the slots (a "Classic England" slot
 * can hold South Africa). The editor only had the original PES 6 names, so
 * here the real name is taken, in order, from:
 *   1. the kit folder of the slot in kitserver GDB/uni/map.txt
 *      ("06 Otras Selecciones\057 Sudafrica" -> "Sudafrica"),
 *   2. the nationality most of the squad's players have,
 *   3. the original PES 6 name.
 */
public final class TeamNames {

	private TeamNames() {
	}

	/** Name of national slot n (0..63). */
	static String national(OptionFile of, int n) {
		String def = n < 57 ? (n < Stats.nation.length ? Stats.nation[n] : "?")
				: (n - 57 < PESUtils.extraSquad.length ? PESUtils.extraSquad[n - 57] : "?");
		try {
			NationalTeamExe ex = NationalTeamExe.of(of);
			if (ex != null && ex.ok() && n >= 0 && n < NationalTeamExe.COUNT && ex.names[n] != null
					&& ex.names[n].length() > 0) {
				return ex.names[n];
			}
			String f = folderName(PatchConfig.get(of).gdb().mapped("uni", n));
			if (f != null) {
				return f;
			}
			String m = majority(of, n);
			if (m != null) {
				if (n >= 57 && def.endsWith(m)) {
					return def; // a real classic team of that country
				}
				return m;
			}
		} catch (Exception e) {
			// fall back to the default name
		}
		return def;
	}

	/** "06 Otras Selecciones\057 Sudafrica 2026" -> "Sudafrica". */
	static String folderName(String path) {
		if (path == null) {
			return null;
		}
		String p = path.replace('/', '\\');
		int k = p.lastIndexOf('\\');
		String n = k >= 0 ? p.substring(k + 1) : p;
		n = n.replaceFirst("(?i)\\s*\\((importado|imported)\\)\\s*$", "");
		n = n.replaceFirst("^[0-9]+[\\s._-]*", "");
		n = n.replaceFirst("\\s+[0-9]{2,4}([-/][0-9]{2,4})?\\s*$", "");
		n = n.trim();
		return n.length() < 2 ? null : n;
	}

	/** Nationality shared by most players of national squad n, or null. */
	static String majority(OptionFile of, int n) {
		Map<Integer, Integer> count = new HashMap<Integer, Integer>();
		int total = 0;
		int a = Squads.slot23 + n * 46;
		for (int k = 0; k < 23; k++) {
			int id = (of.data[a + 2 * k] & 0xFF) | ((of.data[a + 2 * k + 1] & 0xFF) << 8);
			if (!TeamTransfer.validId(id)) {
				continue;
			}
			int nat = Stats.getValue(of, id, Stats.nationality);
			Integer c = count.get(nat);
			count.put(nat, c == null ? 1 : c + 1);
			total++;
		}
		int best = -1, bc = 0;
		for (Map.Entry<Integer, Integer> e : count.entrySet()) {
			if (e.getValue() > bc) {
				bc = e.getValue();
				best = e.getKey();
			}
		}
		if (total >= 5 && bc * 10 >= total * 6 && best >= 0 && best < Stats.nation.length) {
			return Stats.nation[best];
		}
		return null;
	}
}
