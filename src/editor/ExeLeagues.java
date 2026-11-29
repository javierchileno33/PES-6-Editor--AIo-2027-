package editor;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Team ranges of the team selection groups inside PES6.exe (what Rechi's
 * "PES6 Team-Position Editor" changes). Each group is a pair (first, last)
 * of team ids (national teams 0..63, clubs 64..203; -1 = disabled), stored
 * three times:
 * <ul>
 * <li>table A at file offset 0x95BEF0 (u32 pairs; index 2g, 2g+1),</li>
 * <li>table B at 0x7EE5B0 (first 40 values, same layout),</li>
 * <li>the code that copies it to the stack: "mov dword [esp+0x118+4*i], imm32"
 * (c7 84 24 disp32 imm32), nationals i=1..9 at 0x70A1A6, clubs i=16..31 at
 * 0x70A233, 11 bytes apart.</li>
 * </ul>
 * Club groups (pairs 8..15): Premier League, Ligue 1, Serie A, Eredivisie,
 * Primera División, League A, League B, League C. A patch can rename them
 * (The Den: LaLiga, Serie A, Combinado del Mundo, Brasileirão, Liga
 * Profesional = League A + B pages, Combinado Sudamericano).
 */
final class ExeLeagues {

	static final int TABLE_A = 0x95BEF0, TABLE_B = 0x7EE5B0, CODE_NAT = 0x70A1A6, CODE_CLUB = 0x70A233;
	static final int FIRST_CLUB_VALUE = 16, CLUB_VALUES = 16; // values 16..31
	static final String[] EXE_NAMES = { "Premier League", "Ligue 1", "Serie A", "Eredivisie", "Primera División",
			"League A", "League B", "League C" };

	final File exe;
	final int[] club = new int[CLUB_VALUES]; // values 16..31 (team ids, -1 = off)
	String problem;

	private ExeLeagues(File f) {
		exe = f;
	}

	/** PES6.exe of the patch of this option file, or null. */
	static File exeOf(OptionFile of) {
		File game = PatchConfig.get(of).gameDir();
		if (game == null) {
			return null;
		}
		File f = GdbAssets.childFile(game, "PES6.exe");
		return f != null && f.isFile() ? f : null;
	}

	/** Reads and checks the three copies. problem != null if this exe is not the known layout. */
	static ExeLeagues read(File f) {
		ExeLeagues e = new ExeLeagues(f);
		if (f == null || !f.isFile()) {
			e.problem = "No encontré PES6.exe en la carpeta del juego (Tools > Carpetas de este parche).";
			return e;
		}
		try {
			RandomAccessFile r = new RandomAccessFile(f, "r");
			try {
				if (r.length() < TABLE_A + 4 * 57) {
					e.problem = "Este PES6.exe es más chico de lo esperado (otra versión del juego).";
					return e;
				}
				for (int i = 0; i < CLUB_VALUES; i++) {
					int idx = FIRST_CLUB_VALUE + i;
					int a = u32(r, TABLE_A + 4 * idx), b = u32(r, TABLE_B + 4 * idx);
					int o = CODE_CLUB + 11 * i;
					byte[] ins = new byte[11];
					r.seek(o - 7);
					r.readFully(ins);
					int disp = (ins[3] & 0xFF) | ((ins[4] & 0xFF) << 8) | ((ins[5] & 0xFF) << 16) | ((ins[6] & 0xFF) << 24);
					int c = (ins[7] & 0xFF) | ((ins[8] & 0xFF) << 8) | ((ins[9] & 0xFF) << 16) | ((ins[10] & 0xFF) << 24);
					if ((ins[0] & 0xFF) != 0xC7 || (ins[1] & 0xFF) != 0x84 || (ins[2] & 0xFF) != 0x24
							|| disp != 0x118 + 4 * idx) {
						e.problem = "Este PES6.exe no tiene el código de la tabla de ligas donde lo espero "
								+ "(otra versión o exe modificado). No lo toco.";
						return e;
					}
					if (a != b || a != c) {
						e.problem = "Las tres copias de la tabla de ligas de este PES6.exe no coinciden "
								+ "(valor " + idx + ": " + a + " / " + b + " / " + c + "). No lo toco.";
						return e;
					}
					e.club[i] = a;
				}
			} finally {
				r.close();
			}
		} catch (IOException ex) {
			e.problem = "No pude leer PES6.exe: " + ex.getMessage();
		}
		return e;
	}

	boolean ok() {
		return problem == null;
	}

	/** First/last team id of club pair p (0..7), -1 when disabled. */
	int first(int p) {
		return club[2 * p];
	}

	int last(int p) {
		return club[2 * p + 1];
	}

	/**
	 * Writes the club pairs to the three places (backup PES6.exe.bak-stamp
	 * first, once per stamp).
	 */
	void write(int[] values, String stamp) throws IOException {
		if (values.length != CLUB_VALUES) {
			throw new IOException("datos inválidos");
		}
		File bak = new File(exe.getParentFile(), exe.getName() + ".bak-" + stamp);
		if (!bak.exists()) {
			KitsDialog.copy(exe, bak);
		}
		RandomAccessFile r = new RandomAccessFile(exe, "rw");
		try {
			for (int i = 0; i < CLUB_VALUES; i++) {
				int idx = FIRST_CLUB_VALUE + i;
				put(r, TABLE_A + 4 * idx, values[i]);
				put(r, TABLE_B + 4 * idx, values[i]);
				put(r, CODE_CLUB + 11 * i, values[i]);
				club[i] = values[i];
			}
		} finally {
			r.close();
		}
	}

	static String stamp() {
		return new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
	}

	private static int u32(RandomAccessFile r, long o) throws IOException {
		r.seek(o);
		int b0 = r.read(), b1 = r.read(), b2 = r.read(), b3 = r.read();
		return b0 | (b1 << 8) | (b2 << 16) | (b3 << 24);
	}

	private static void put(RandomAccessFile r, long o, int v) throws IOException {
		r.seek(o);
		r.write(new byte[] { (byte) v, (byte) (v >> 8), (byte) (v >> 16), (byte) (v >> 24) });
	}
}
