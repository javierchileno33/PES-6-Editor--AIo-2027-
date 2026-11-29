package editor;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Moving callname recordings between patches. A player keeps the number of
 * his recording; another patch may have no sound at that number (Konami
 * leaves 72-byte empty entries) or another voice there. The sound is then
 * put in as an afs2fs file: at the same number when that entry is empty,
 * else at an empty entry of the callname range, and the player is given
 * that number.
 */
final class CallnameSounds {

	/** Where Konami keeps player callnames in the commentary archive. */
	static final int RANGE_FIRST = 8156, RANGE_LAST = 11953;

	/** Same recording number -> where it went, for one batch of imports. */
	final Map<String, Integer> placed = new HashMap<String, Integer>();
	final String stamp;
	int added, renumbered, missing;

	CallnameSounds(String stamp) {
		this.stamp = stamp;
	}

	/** The recording of number v in this patch, or null when there is no sound. */
	static byte[] recording(OptionFile of, int v) {
		AfsArchive a = GameSounds.archive(of, 2);
		return recording(a, v);
	}

	static byte[] recording(AfsArchive a, int v) {
		if (a == null || !a.ok() || v == CallnameList.NONE || v < 0 || v >= a.count()
				|| GameSounds.silent(a.size(v))) {
			return null;
		}
		try {
			byte[] b = a.read(v);
			return Adx.header(b) != null ? b : null;
		} catch (IOException e) {
			return null;
		}
	}

	/** True when the player's callname has a sound in this patch. */
	static boolean audible(OptionFile of, int v) {
		AfsArchive a = GameSounds.archive(of, 2);
		return a != null && a.ok() && v != CallnameList.NONE && v >= 0 && v < a.count()
				&& !GameSounds.silent(a.size(v));
	}

	/**
	 * Makes the player's callname (recording adx, number v in the patch it
	 * came from) sound in this patch.
	 */
	void bring(OptionFile of, int player, byte[] adx, int v) throws IOException {
		AfsArchive a = GameSounds.archive(of, 2);
		if (a == null || !a.ok() || adx == null || Adx.header(adx) == null) {
			return;
		}
		String key = v + ":" + adx.length + ":" + Arrays.hashCode(adx);
		Integer done = placed.get(key);
		if (done != null) {
			if (done.intValue() != v) {
				CallnameList.set(of, player, done.intValue());
				renumbered++;
			}
			return;
		}
		if (v >= 0 && v < a.count()) {
			if (GameSounds.silent(a.size(v))) {
				a.install(v, adx, stamp);
				added++;
				placed.put(key, Integer.valueOf(v));
				return;
			}
			if (Arrays.equals(a.read(v), adx)) {
				placed.put(key, Integer.valueOf(v));
				return; // the same recording is already there
			}
		}
		// another voice at that number here: use an empty entry of the callname range
		int free = freeEntry(of, a);
		if (free < 0) {
			missing++;
			return;
		}
		a.install(free, adx, stamp);
		CallnameList.set(of, player, free);
		added++;
		renumbered++;
		placed.put(key, Integer.valueOf(free));
	}

	/** An empty recording of the callname range that no player uses, or -1. */
	static int freeEntry(OptionFile of, AfsArchive a) {
		Set<Integer> used = new HashSet<Integer>();
		for (int id = 1; id < Player.total; id++) {
			used.add(CallnameList.get(of, id));
		}
		for (int id = Player.firstEdit; id < Player.firstEdit + Player.totalEdit; id++) {
			used.add(CallnameList.get(of, id));
		}
		for (int e = RANGE_LAST; e >= RANGE_FIRST; e--) {
			if (e < a.count() && !used.contains(e) && GameSounds.silent(a.archiveSize(e)) && a.overrideFile(e) == null) {
				return e;
			}
		}
		return -1;
	}

	/** One line for a report. */
	String report() {
		if (added == 0 && missing == 0 && renumbered == 0) {
			return "";
		}
		StringBuilder b = new StringBuilder();
		b.append(added).append(" callname sound(s) added (afs2fs)");
		if (renumbered > 0) {
			b.append(", ").append(renumbered).append(" player(s) got another callname number");
		}
		if (missing > 0) {
			b.append(", ").append(missing).append(" could not be placed (no empty callname entry left)");
		}
		return b.append(".\n").toString();
	}

	/** The commentary archive of the game folder that holds file f (another patch), opened with its afs2fs files. */
	static AfsArchive openOther(File soundAfs) {
		File dat = soundAfs.getParentFile();
		File game = dat == null ? null : dat.getParentFile();
		return AfsArchive.open(soundAfs, game == null ? null : PatchConfig.afs2fsRoots(game));
	}
}
