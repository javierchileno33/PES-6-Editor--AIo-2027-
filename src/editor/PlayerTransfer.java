package editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.filechooser.FileFilter;

/**
 * One player: export to a ".pes6player" package (record + every GDB file:
 * face/hair .bin with HD png, boots, skin, gloves), import such a package
 * (replacing a player or as a new player in a free place of the squad) and
 * delete a player (out of every squad, record cleared).
 */
final class PlayerTransfer {

	static final String EXT = "pes6player";
	private static final int FORMAT = 1;

	private PlayerTransfer() {
	}

	// ------------------------------------------------------------ export

	static void export(Component parent, OptionFile of, int id, int number, String team) {
		String name = new Player(of, id, 0).name;
		JFileChooser fc = new JFileChooser(lastDir());
		fc.setDialogTitle("Export player: " + name);
		fc.setSelectedFile(new File(fc.getCurrentDirectory(), TeamTransfer.ascii(name) + "." + EXT));
		fc.setFileFilter(filter());
		if (fc.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) {
			return;
		}
		File out = fc.getSelectedFile();
		if (!out.getName().toLowerCase().endsWith("." + EXT)) {
			out = new File(out.getParentFile(), out.getName() + "." + EXT);
		}
		if (out.exists() && JOptionPane.showConfirmDialog(parent, out.getName() + " already exists. Replace it?",
				"Export player", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
			return;
		}
		saveDir(out.getParentFile());
		try {
			int files = write(of, id, number, team, out);
			JOptionPane.showMessageDialog(parent, name + " exported to\n" + out.getPath() + "\n\nIncludes the player data and "
					+ files + " GDB files (face, hair, boots, skin).", "Export player",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(parent, "Could not export: " + e.getMessage(), "Export player",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	static int write(OptionFile of, int id, int number, String team, File out) throws IOException {
		PatchConfig pc = PatchConfig.get(of);
		GdbAssets gdb = pc.gdb();
		Properties p = new Properties();
		Player pl = new Player(of, id, 0);
		p.setProperty("format", String.valueOf(FORMAT));
		p.setProperty("name", pl.name);
		p.setProperty("shirt", pl.getShirtName());
		p.setProperty("id", String.valueOf(id));
		p.setProperty("number", String.valueOf(number));
		p.setProperty("team", team == null ? "" : team);
		p.setProperty("nationality", Stats.getString(of, id, Stats.nationality));
		p.setProperty("source.optionFile", pc.optionFile() == null ? "" : pc.optionFile().getAbsolutePath());
		p.setProperty("exported", new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()));
		Map<String, byte[]> files = new LinkedHashMap<String, byte[]>();
		files.put("player.bin", Arrays.copyOfRange(of.data, TeamTransfer.playerAdr(id), TeamTransfer.playerAdr(id) + 124));
		byte[] call = CallnameSounds.recording(of, CallnameList.get(of, id));
		if (call != null) {
			files.put("callname.adx", call);
			p.setProperty("callname", String.valueOf(CallnameList.get(of, id)));
		}
		int n = 0;
		if (gdb.ok()) {
			Set<String> stored = new HashSet<String>();
			for (String cat : TeamTransfer.CATS) {
				String rel = gdb.mapped(cat, id);
				if (rel != null && TeamTransfer.storeFile(files, stored, gdb, cat, rel)) {
					p.setProperty(cat, TeamTransfer.clean(rel));
					n++;
				}
			}
			String gl = gdb.mapped2("skins", id);
			if (gl != null && TeamTransfer.storeFile(files, stored, gdb, "skins", gl)) {
				p.setProperty("gloves", TeamTransfer.clean(gl));
				n++;
			}
		}
		ByteArrayOutputStream pb = new ByteArrayOutputStream();
		p.store(pb, "PES 6 player");
		ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out));
		try {
			put(z, "player.properties", pb.toByteArray());
			for (Map.Entry<String, byte[]> e : files.entrySet()) {
				put(z, e.getKey(), e.getValue());
			}
		} finally {
			z.close();
		}
		return n;
	}

	private static void put(ZipOutputStream z, String name, byte[] d) throws IOException {
		z.putNextEntry(new ZipEntry(name));
		z.write(d);
		z.closeEntry();
	}

	// ------------------------------------------------------------ import

	static final class Package {
		Properties props = new Properties();
		byte[] record;
		Map<String, byte[]> data = new LinkedHashMap<String, byte[]>();

		String name() {
			return props.getProperty("name", "?");
		}

		static Package read(File f) throws IOException {
			Package pk = new Package();
			ZipFile z = new ZipFile(f);
			try {
				Enumeration<? extends ZipEntry> en = z.entries();
				while (en.hasMoreElements()) {
					ZipEntry e = en.nextElement();
					if (e.isDirectory() || e.getName().contains("..")) {
						continue;
					}
					InputStream in = z.getInputStream(e);
					ByteArrayOutputStream b = new ByteArrayOutputStream();
					byte[] buf = new byte[65536];
					int r;
					while ((r = in.read(buf)) > 0) {
						b.write(buf, 0, r);
					}
					in.close();
					pk.data.put(e.getName(), b.toByteArray());
				}
			} finally {
				z.close();
			}
			byte[] pr = pk.data.get("player.properties");
			if (pr == null) {
				throw new IOException("not an exported player (player.properties missing)");
			}
			pk.props.load(new ByteArrayInputStream(pr));
			pk.record = pk.data.get("player.bin");
			if (pk.record == null || pk.record.length != 124) {
				throw new IOException("the package has no player data");
			}
			return pk;
		}
	}

	/** Asks for a .pes6player file. */
	static Package choosePackage(Component parent) {
		JFileChooser fc = new JFileChooser(lastDir());
		fc.setDialogTitle("Import player (." + EXT + ")");
		fc.setFileFilter(filter());
		if (fc.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) {
			return null;
		}
		saveDir(fc.getSelectedFile().getParentFile());
		try {
			return Package.read(fc.getSelectedFile());
		} catch (IOException e) {
			JOptionPane.showMessageDialog(parent, "Could not read " + fc.getSelectedFile().getName() + ":\n"
					+ e.getMessage(), "Import player", JOptionPane.ERROR_MESSAGE);
			return null;
		}
	}

	/**
	 * Puts the package in the option file. replaceId > 0: overwrite that
	 * player (keeps his id, squad places and numbers). Otherwise a free id is
	 * used and put in slot `slot` of squad `squad` with a free number.
	 * Returns a report.
	 */
	static String apply(OptionFile of, Package pk, int replaceId, int squad, int slot, String team) throws IOException {
		int id = replaceId;
		StringBuilder rep = new StringBuilder();
		if (id <= 0) {
			id = freeId(of);
			if (id <= 0) {
				throw new IOException("no free ids left for new players");
			}
			int sa = TeamTransfer.slotAdr(squad) + slot * 2;
			of.data[sa] = (byte) (id & 0xFF);
			of.data[sa + 1] = (byte) (id >> 8);
			int num = freeNumber(of, squad, parse(pk.props.getProperty("number"), -1));
			of.data[TeamTransfer.numAdr(squad) + slot] = (byte) (num < 1 ? 0xFF : num - 1);
			rep.append(pk.name()).append(" added as a new player (id ").append(id).append(")")
					.append(num > 0 ? ", number " + num : "").append(".\n");
		} else {
			rep.append(pk.name()).append(" replaced player id ").append(id).append(".\n");
		}
		System.arraycopy(pk.record, 0, of.data, TeamTransfer.playerAdr(id), 124);
		byte[] call = pk.data.get("callname.adx");
		if (call != null && pk.props.getProperty("callname") != null) {
			CallnameSounds cs = new CallnameSounds(new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()));
			try {
				cs.bring(of, id, call, Integer.parseInt(pk.props.getProperty("callname").trim()));
				rep.append(cs.report());
			} catch (Exception e) {
				rep.append("Callname sound not added: ").append(e.getMessage()).append('\n');
			}
		}

		GdbAssets gdb = PatchConfig.get(of).gdb();
		if (gdb.ok()) {
			String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
			String folder = "Imported\\" + TeamTransfer.ascii(team);
			Set<Integer> ids = new HashSet<Integer>(Arrays.asList(id));
			int copied = 0;
			for (String cat : TeamTransfer.CATS) {
				String rel = pk.props.getProperty(cat);
				List<String> add = null;
				if (rel != null) {
					String dest = folder + "\\" + TeamTransfer.asciiPath(TeamTransfer.unnest(rel));
					if (copyWithPng(pk, "gdb/" + cat + "/" + rel, gdb.resolve(cat, dest))) {
						copied++;
						String line = id + ",\"" + dest + "\"";
						if ("skins".equals(cat)) {
							String gl = pk.props.getProperty("gloves");
							if (gl != null) {
								String gdest = folder + "\\" + TeamTransfer.asciiPath(TeamTransfer.unnest(gl));
								if (copyWithPng(pk, "gdb/skins/" + gl, gdb.resolve(cat, gdest))) {
									line = id + ", \"" + dest + "\", \"" + gdest + "\"";
								}
							}
						}
						add = new ArrayList<String>();
						add.add(line + "\t\t\t# " + TeamTransfer.ascii(pk.name()));
					}
				}
				// a replaced player's old face/boots must not stay on the new one
				TeamTransfer.editMap(gdb, cat, ids, id, add, stamp);
			}
			gdb.invalidate();
			rep.append(copied).append(" files (face/hair/boots/skin) copied to GDB\\...\\").append(folder)
					.append("\nChanged map.txt files have a .bak- backup ").append(stamp).append('\n');
		}
		rep.append("\nRemember to save the option file (File > Save).");
		return rep.toString();
	}

	private static boolean copyWithPng(Package pk, String entry, File dest) throws IOException {
		byte[] d = pk.data.get(entry);
		if (d == null || dest == null) {
			return false;
		}
		write(dest, d);
		if (entry.toLowerCase().endsWith(".bin")) {
			byte[] png = pk.data.get(TeamTransfer.pngKey(entry));
			File pf = TeamTransfer.pngFile(dest);
			if (png != null) {
				write(pf, png);
			}
		}
		return true;
	}

	private static void write(File f, byte[] d) throws IOException {
		f.getParentFile().mkdirs();
		OutputStream o = new FileOutputStream(f);
		try {
			o.write(d);
		} finally {
			o.close();
		}
	}

	/** First safe unattached player id (< 4414) that no squad uses (avoids 4784..4999 ML bug). */
	static int freeId(OptionFile of) {
		java.util.List<Integer> safe = MasterLeagueFix.findSafeFreeIds(of, 1);
		if (!safe.isEmpty()) {
			return safe.get(0).intValue();
		}
		Set<Integer> used = TeamTransfer.referenced(of, -1);
		for (int id = Player.firstUnused; id < Player.total; id++) {
			if (!used.contains(id)) {
				return id;
			}
		}
		return -1;
	}

	/** wanted if no one in the squad has it, else the first free number 1..99. */
	static int freeNumber(OptionFile of, int squad, int wanted) {
		int size = squad < 73 ? 23 : 32;
		Set<Integer> taken = new HashSet<Integer>();
		for (int k = 0; k < size; k++) {
			int sa = TeamTransfer.slotAdr(squad) + k * 2;
			if (TeamTransfer.u16(of.data, sa) != 0) {
				int n = (of.data[TeamTransfer.numAdr(squad) + k] & 0xFF);
				if (n != 0xFF) {
					taken.add(n + 1);
				}
			}
		}
		if (wanted >= 1 && wanted <= 99 && !taken.contains(wanted)) {
			return wanted;
		}
		for (int n = 1; n <= 99; n++) {
			if (!taken.contains(n)) {
				return n;
			}
		}
		return -1;
	}

	private static int parse(String s, int def) {
		try {
			return Integer.parseInt(s.trim());
		} catch (Exception e) {
			return def;
		}
	}

	// ------------------------------------------------------------ delete

	/** Teams (squad indexes) where the player is. */
	static List<Integer> squadsOf(OptionFile of, int id) {
		List<Integer> r = new ArrayList<Integer>();
		for (int s = 0; s < 221; s++) {
			int n = s < 73 ? 23 : 32;
			for (int k = 0; k < n; k++) {
				if (TeamTransfer.u16(of.data, TeamTransfer.slotAdr(s) + k * 2) == id) {
					r.add(s);
					break;
				}
			}
		}
		return r;
	}

	static String squadName(OptionFile of, int s) {
		if (s >= 73 && s - 73 < Clubs.total) {
			return Clubs.getName(of, s - 73);
		}
		if (s < 64) {
			return TeamNames.national(of, s);
		}
		return "extra team " + s;
	}

	/** Confirmation + delete. Returns true if deleted. */
	static boolean delete(Component parent, OptionFile of, int id) {
		String name = new Player(of, id, 0).name;
		List<Integer> sq = squadsOf(of, id);
		StringBuilder teams = new StringBuilder();
		for (int s : sq) {
			teams.append(teams.length() > 0 ? ", " : "").append(squadName(of, s));
		}
		JCheckBox gdbBox = new JCheckBox("Also remove the face, hair, boots and skin from the GDB (map.txt)", true);
		JPanel p = new JPanel(new BorderLayout(0, 8));
		p.add(new JLabel("<html><b>Delete " + KitsDialog.esc(name) + "?</b><br><br>"
				+ "&bull; Removed from " + (sq.isEmpty() ? "no team (the player is in none)" : "<b>"
						+ KitsDialog.esc(teams.toString()) + "</b>") + ".<br>"
				+ "&bull; If he was a starter, the best substitute for that position takes his place.<br>"
				+ "&bull; His data is cleared (name, abilities, face...).<br><br>"
				+ "To undo: close the editor <b>without saving</b> the option file.</html>"), BorderLayout.CENTER);
		p.add(gdbBox, BorderLayout.SOUTH);
		Object[] opts = { "Delete player", "Cancel" };
		int r = JOptionPane.showOptionDialog(parent, p, "Delete player", JOptionPane.DEFAULT_OPTION,
				JOptionPane.WARNING_MESSAGE, null, opts, opts[1]);
		if (r != 0) {
			return false;
		}
		for (int s = 0; s < 221; s++) {
			int n = s < 73 ? 23 : 32;
			for (int k = 0; k < n; k++) {
				int sa = TeamTransfer.slotAdr(s) + k * 2;
				if (TeamTransfer.u16(of.data, sa) != id) {
					continue;
				}
				of.data[sa] = 0;
				of.data[sa + 1] = 0;
				of.data[TeamTransfer.numAdr(s) + k] = (byte) 0xFF;
				boolean tidyable = (s >= 0 && s < 64) || (s >= 73 && s < 213);
				if (tidyable) {
					if (k >= 11) {
						Squads.tidy(of, s);
					} else {
						int t = s > 72 ? s - 9 : s;
						Squads.tidy11(of, s, k, Formations.getPos(of, t, 0, k));
					}
				}
			}
		}
		Arrays.fill(of.data, TeamTransfer.playerAdr(id), TeamTransfer.playerAdr(id) + 124, (byte) 0);
		if (gdbBox.isSelected()) {
			GdbAssets gdb = PatchConfig.get(of).gdb();
			if (gdb.ok()) {
				try {
					String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
					for (String cat : TeamTransfer.CATS) {
						if (gdb.mapped(cat, id) != null) {
							TeamTransfer.editMap(gdb, cat, new HashSet<Integer>(Arrays.asList(id)), id, null, stamp);
						}
					}
					gdb.invalidate();
				} catch (IOException e) {
					JOptionPane.showMessageDialog(parent, "The player was deleted, but map.txt could not be changed: "
							+ e.getMessage());
				}
			}
		}
		return true;
	}

	// ------------------------------------------------------------ misc

	private static FileFilter filter() {
		return new FileFilter() {
			public boolean accept(File f) {
				return f.isDirectory() || f.getName().toLowerCase().endsWith("." + EXT);
			}

			public String getDescription() {
				return "Exported player (*." + EXT + ")";
			}
		};
	}

	private static final String FILE = "PES6_teams.properties";

	private static File lastDir() {
		Properties p = load();
		String d = p.getProperty("lastDir.player", p.getProperty("lastDir"));
		return d == null ? null : new File(d);
	}

	private static void saveDir(File d) {
		if (d == null) {
			return;
		}
		Properties p = load();
		p.setProperty("lastDir.player", d.getAbsolutePath());
		try {
			FileOutputStream out = new FileOutputStream(FILE);
			try {
				p.store(out, null);
			} finally {
				out.close();
			}
		} catch (IOException e) {
			// ignore
		}
	}

	private static Properties load() {
		Properties p = new Properties();
		try {
			FileInputStream in = new FileInputStream(FILE);
			try {
				p.load(in);
			} finally {
				in.close();
			}
		} catch (IOException e) {
			// none
		}
		return p;
	}
}
