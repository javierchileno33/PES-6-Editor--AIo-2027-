package editor;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * The AFS archives the game reads by number. A sound or text reference in
 * PES6.exe and in the option file is (archive &lt;&lt; 16) | entry, with
 * archive 0 = 0_sound.afs, 1 = 0_text.afs, 2 = the language sound archive
 * (e_sound.afs, s_sound.afs ...) and 3 = the language text archive.
 */
final class GameSounds {

	static final String[] KIND = { "0_sound", "0_text", "x_sound", "x_text" };

	private static final Map<String, AfsArchive> CACHE = new HashMap<String, AfsArchive>();

	private GameSounds() {
	}

	/** Archive number n (0..3) of the patch of this option file, or null. */
	static synchronized AfsArchive archive(OptionFile of, int n) {
		File f = file(of, n);
		if (f == null) {
			return null;
		}
		String key = f.getAbsolutePath() + "|" + f.lastModified() + "|" + f.length();
		AfsArchive a = CACHE.get(key);
		if (a == null) {
			a = AfsArchive.open(f, PatchConfig.afs2fsRoots(PatchConfig.get(of).gameDir()));
			CACHE.put(key, a);
		}
		return a;
	}

	static synchronized void forget() {
		CACHE.clear();
	}

	/** File of archive n, or null when it is not there. */
	static File file(OptionFile of, int n) {
		File game = PatchConfig.get(of).gameDir();
		File dat = GdbAssets.child(game, "dat");
		if (dat == null) {
			return null;
		}
		if (n == 0 || n == 1) {
			File f = GdbAssets.childFile(dat, n == 0 ? "0_sound.afs" : "0_text.afs");
			return f != null && f.isFile() ? f : null;
		}
		if (n != 2 && n != 3) {
			return null;
		}
		String kind = n == 2 ? "_sound.afs" : "_text.afs";
		// the language of the text archive the patch uses decides the sound one too
		File text = PatchConfig.autoTextFile(game);
		if (text != null) {
			String letter = text.getName().substring(0, 1);
			File f = GdbAssets.childFile(dat, letter + kind);
			if (f != null && f.isFile()) {
				return f;
			}
		}
		File best = null;
		String[] l = dat.list();
		for (int i = 0; l != null && i < l.length; i++) {
			if (l[i].toLowerCase().matches("^[a-z]" + kind.replace(".", "\\.") + "$")) {
				File f = new File(dat, l[i]);
				if (f.isFile() && (best == null || f.length() > best.length())) {
					best = f;
				}
			}
		}
		return best;
	}

	static int archiveOf(int ref) {
		return ref >>> 16;
	}

	static int entryOf(int ref) {
		return ref & 0xFFFF;
	}

	static int ref(int archive, int entry) {
		return (archive << 16) | entry;
	}

	/** "s_sound.afs #5280" for a reference. */
	static String describe(OptionFile of, int ref) {
		AfsArchive a = archive(of, archiveOf(ref));
		String n = a != null ? a.file.getName() : archiveOf(ref) < KIND.length ? KIND[archiveOf(ref)] + ".afs" : "archive " + archiveOf(ref);
		return n + " #" + entryOf(ref);
	}

	/** Size an entry has when it holds no real sound (Konami leaves 72-byte stubs). */
	static boolean silent(long size) {
		return size >= 0 && size <= 96;
	}
}
