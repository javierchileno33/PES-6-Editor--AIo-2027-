package editor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.Inflater;

/**
 * The list of callnames the game shows in Edit Mode (name -> commentary
 * recording), one per language in 0_text.afs, entries 485 to 492 (The Den:
 * #491). Each is a compressed block (32-byte header, then zlib) whose data
 * holds records of 48 bytes from offset 8: the name (UTF-8, 40 bytes) and
 * the recording, a sound reference (2 &lt;&lt; 16 | entry of the language
 * sound archive). The record layout is detected, not assumed, so a list
 * written by another tool still reads.
 */
final class CallnameList {

	static final int FIRST_ENTRY = 485, LAST_ENTRY = 492;
	static final int NONE = 0xCDCD; // a player without callname
	static final int CALLNAME_AT = 48; // u16 in the 124-byte player record

	static final class Entry implements Comparable<Entry> {
		final String name;
		final int sound; // entry of the language sound archive

		Entry(String n, int s) {
			name = n;
			sound = s;
		}

		public int compareTo(Entry o) {
			int c = name.compareToIgnoreCase(o.name);
			return c != 0 ? c : sound - o.sound;
		}

		public String toString() {
			return name + "   #" + sound;
		}
	}

	final int afsEntry;
	final List<Entry> entries = new ArrayList<Entry>();
	String problem;

	private CallnameList(int e) {
		afsEntry = e;
	}

	/** Unpacks a PES 6 compressed block (or returns it as it is). */
	static byte[] unpack(byte[] b) throws IOException {
		if (b.length > 32 && (AfsArchive.u32(b, 0) & 0xFFFF00FF) == 0x00010000) {
			int cs = AfsArchive.u32(b, 4), us = AfsArchive.u32(b, 8);
			if (us <= 0 || us > (64 << 20)) {
				throw new IOException("the block header does not match its data");
			}
			Inflater inf = new Inflater();
			try {
				inf.setInput(b, 32, Math.min(cs, b.length - 32));
				byte[] out = new byte[us];
				int got = 0;
				while (got < us && !inf.finished()) {
					int k = inf.inflate(out, got, us - got);
					if (k == 0 && (inf.needsInput() || inf.needsDictionary())) {
						break;
					}
					got += k;
				}
				if (got != us) {
					throw new IOException("the compressed data is cut short");
				}
				return out;
			} catch (java.util.zip.DataFormatException e) {
				throw new IOException("damaged compressed data");
			} finally {
				inf.end();
			}
		}
		return b;
	}

	/** Reads list number e of 0_text.afs (afs2fs file first). */
	static CallnameList read(AfsArchive text, int e, int soundCount) {
		CallnameList l = new CallnameList(e);
		try {
			if (text == null || !text.ok()) {
				throw new IOException(text == null ? "0_text.afs not found" : text.error());
			}
			if (e >= text.count() || GameSounds.silent(text.size(e))) {
				throw new IOException("entry " + e + " is empty");
			}
			l.parse(unpack(text.read(e)), soundCount);
		} catch (IOException ex) {
			l.problem = ex.getMessage();
		}
		return l;
	}

	private void parse(byte[] p, int soundCount) throws IOException {
		final int first = 8, rec = 48, name = 40;
		int max = (p.length - first) / rec;
		if (max < 1) {
			throw new IOException("too short for a callname list (" + p.length + " bytes)");
		}
		// how many records: the u16 at 0 when it is sane, else up to the first empty name
		int n = (p[0] & 0xFF) | ((p[1] & 0xFF) << 8);
		if (n < 1 || n > max) {
			n = 0;
			while (n < max && p[first + n * rec] != 0) {
				n++;
			}
		}
		if (n == 0) {
			throw new IOException("no names in it");
		}
		// which field holds the recording: the one whose values look like sound references
		int best = -1, bestScore = -1;
		boolean bestRef = false;
		int[][] cands = { { 40, 4 }, { 44, 4 }, { 40, 2 }, { 42, 2 }, { 44, 2 }, { 46, 2 } };
		for (int[] c : cands) {
			int score = 0;
			boolean ref = c[1] == 4;
			for (int i = 0; i < n; i++) {
				int v = val(p, first + i * rec + c[0], c[1]);
				int s = ref ? (GameSounds.archiveOf(v) == 2 ? GameSounds.entryOf(v) : -1) : v;
				if (s > 0 && (soundCount <= 0 || s < soundCount) && s != NONE) {
					score++;
				}
			}
			if (score > bestScore) {
				bestScore = score;
				best = c[0] * 10 + c[1];
				bestRef = ref;
			}
		}
		if (bestScore < n / 2) {
			throw new IOException("its records do not point at recordings (" + bestScore + " of " + n + ")");
		}
		int off = best / 10, size = best % 10;
		for (int i = 0; i < n; i++) {
			int a = first + i * rec;
			int e = 0;
			while (e < name && p[a + e] != 0) {
				e++;
			}
			String nm = new String(p, a, e, "UTF-8").trim();
			int v = val(p, a + off, size);
			int s = bestRef ? (GameSounds.archiveOf(v) == 2 ? GameSounds.entryOf(v) : -1) : v;
			if (nm.length() > 0 && s > 0) {
				entries.add(new Entry(nm, s));
			}
		}
		Collections.sort(entries);
	}

	private static int val(byte[] p, int a, int size) {
		return size == 4 ? AfsArchive.u32(p, a) : (p[a] & 0xFF) | ((p[a + 1] & 0xFF) << 8);
	}

	boolean ok() {
		return problem == null && !entries.isEmpty();
	}

	/** Names given to a recording (several names can share one). */
	List<Entry> bySound(int sound) {
		List<Entry> l = new ArrayList<Entry>();
		for (Entry e : entries) {
			if (e.sound == sound) {
				l.add(e);
			}
		}
		return l;
	}

	// ------------------------------------------------------------ players

	static int adr(int player) {
		return TeamTransfer.playerAdr(player) + CALLNAME_AT;
	}

	static int get(OptionFile of, int player) {
		int a = adr(player);
		return (of.data[a] & 0xFF) | ((of.data[a + 1] & 0xFF) << 8);
	}

	static void set(OptionFile of, int player, int sound) {
		int a = adr(player);
		of.data[a] = (byte) sound;
		of.data[a + 1] = (byte) (sound >> 8);
	}
}
