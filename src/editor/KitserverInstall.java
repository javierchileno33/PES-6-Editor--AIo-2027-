package editor;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Tools &gt; Install core modules: puts the base modules of Kitserver 6 in a
 * game folder (for example a clean PES 6), taking the files from a folder
 * that has them (the kitserver folder of another patch, or an unzipped
 * Kitserver 6.8.x). Kitserver is (c) Juce and Robbie; its license allows
 * copying the unmodified binaries with the license notice, which is copied
 * too. PES6.exe itself is not touched: kitserver's own setup.exe does that.
 */
final class KitserverInstall {

	/** Base modules, in the order kload.cfg loads them. */
	static final String[] MODULES = { "zlib1.dll", "libpng13.dll", "afs2fs.dll", "kserv.dll", "bserv.dll",
			"fserv.dll", "lodmixer.dll", "dxtools.dll", "stadium.dll", "bootserv.dll", "clock.dll", "psc.dll",
			"speeder.dll", "gloves.dll", "skins.dll", "refksrv.dll" };
	static final String[] REQUIRED = { "kload.dll", "setup.exe" };
	static final String[] EXTRA = { "keyconf.exe", "lodcfg.exe", "kserv.cfg", "bserv.cfg", "fserv.cfg",
			"bootserv.cfg", "speeder.cfg", "refkserv.cfg", "bcanvas.png", "blight.png", "igloves.png" };
	static final String[] DOCS = { "license.txt", "manual.html", "history.txt" };
	/** GDB folders of the base modules (kitserver\GDB\...). */
	static final String[] GDB = { "uni", "balls", "faces", "hair", "boots", "gloves", "skins", "stadiums",
			"referee kits" };

	private KitserverInstall() {
	}

	// ------------------------------------------------------------ built-in copy

	/** Kitserver 6.8.2 files that come inside the editor's jar (editor/kitserver/). */
	static List<String> builtInFiles() {
		List<String> l = new ArrayList<String>();
		try {
			java.io.InputStream in = KitserverInstall.class.getResourceAsStream("kitserver/files.txt");
			if (in == null) {
				return l;
			}
			try {
				java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in, "US-ASCII"));
				String line;
				while ((line = r.readLine()) != null) {
					if (line.trim().length() > 0) {
						l.add(line.trim());
					}
				}
			} finally {
				in.close();
			}
		} catch (IOException e) {
			l.clear();
		}
		return l;
	}

	private static File builtInDir;

	/** The built-in files unpacked to a temporary folder (once per run). */
	static synchronized File builtIn() throws IOException {
		if (builtInDir != null && find(builtInDir, "kload.dll") != null) {
			return builtInDir;
		}
		List<String> files = builtInFiles();
		if (files.isEmpty()) {
			throw new IOException("this editor was built without the kitserver files");
		}
		File root = File.createTempFile("pes-editor-kitserver", "");
		root.delete();
		File dir = new File(root, "kitserver");
		if (!dir.mkdirs()) {
			throw new IOException("could not create " + dir.getPath());
		}
		for (String f : files) {
			java.io.InputStream in = KitserverInstall.class.getResourceAsStream("kitserver/" + f);
			if (in == null) {
				throw new IOException("missing inside the editor: kitserver/" + f);
			}
			File out = new File(dir, f.replace('/', File.separatorChar));
			out.getParentFile().mkdirs();
			try {
				OutputStream o = new FileOutputStream(out);
				try {
					byte[] buf = new byte[1 << 16];
					int n;
					while ((n = in.read(buf)) > 0) {
						o.write(buf, 0, n);
					}
				} finally {
					o.close();
				}
			} finally {
				in.close();
			}
			out.deleteOnExit();
		}
		dir.deleteOnExit();
		root.deleteOnExit();
		builtInDir = dir;
		return dir;
	}

	// ------------------------------------------------------------ checks

	/** True when PES6.exe already loads kitserver (setup.exe was run). */
	static boolean hooked(File exe) {
		if (exe == null || !exe.isFile()) {
			return false;
		}
		try {
			byte[] b = GdbAssets.readAll(exe);
			byte[] k = "kitserver\\kload".getBytes("US-ASCII"); // loader stub: LoadLibrary("Kitserver\\kload")
			outer: for (int i = 0; i + k.length <= b.length; i++) {
				for (int j = 0; j < k.length; j++) {
					int c = b[i + j];
					if (c >= 'A' && c <= 'Z') {
						c += 32;
					}
					if (c != k[j]) {
						continue outer;
					}
				}
				return true;
			}
		} catch (IOException e) {
			// unreadable: treat as not hooked
		}
		return false;
	}

	// ------------------------------------------------------------ hooking PES6.exe

	/*
	 * What kitserver's setup.exe changes in PES 6 v1.0 (the exe of The Den, PECH
	 * and a clean install), found by comparing a clean PES6.exe before and
	 * after setup.exe: the entry point goes to a small piece of code that does
	 * LoadLibraryA("kitserver\kload") and jumps to the original entry point
	 * (which is kept next to the text, so setup.exe can still remove it).
	 */
	private static final int EP_AT = 0xA8, STUB_AT = 0x77C2E0, DATA_AT = 0x7C3260;
	private static final byte[] EP_OLD = { (byte) 0xCE, (byte) 0xA3, 0x01, 0x00 };
	private static final byte[] EP_NEW = { (byte) 0xE0, (byte) 0xCE, 0x77, 0x00 };
	private static final byte[] STUB = { 0x68, 0x68, 0x32, (byte) 0xBC, 0x00, (byte) 0xFF, 0x15, 0x28, (byte) 0xD1,
			(byte) 0xB7, 0x00, (byte) 0xE9, (byte) 0xDE, (byte) 0xD4, (byte) 0x89, (byte) 0xFF };
	private static final int[][] HEADER = { { 0x188, 0xCE, 0x00 }, { 0x189, 0xBE, 0xBF }, { 0x1B0, 0x2D, 0x80 } };

	/** Null if PES6.exe can be hooked here (clean v1.0 layout), else why not. */
	static String cannotHook(File exe) {
		if (exe == null || !exe.isFile()) {
			return "PES6.exe not found";
		}
		try {
			byte[] b = GdbAssets.readAll(exe);
			if (b.length != 21880832) {
				return "this PES6.exe is not the version the editor knows (size " + b.length + ")";
			}
			for (int i = 0; i < 4; i++) {
				if (b[EP_AT + i] != EP_OLD[i]) {
					return "the entry point of this PES6.exe was already changed by another tool";
				}
			}
			for (int[] h : HEADER) {
				if ((b[h[0]] & 0xFF) != h[1]) {
					return "the header of this PES6.exe is not the one the editor knows";
				}
			}
			for (int i = 0; i < STUB.length; i++) {
				if (b[STUB_AT + i] != 0) {
					return "the free space kitserver uses in PES6.exe is already taken";
				}
			}
			for (int i = 0; i < 24; i++) {
				if (b[DATA_AT + i] != 0) {
					return "the free space kitserver uses in PES6.exe is already taken";
				}
			}
			// the stub calls LoadLibraryA through the import table entry at 0xB7D128
			if (indexOf(b, "LoadLibraryA".getBytes("US-ASCII")) < 0) {
				return "this PES6.exe does not import LoadLibraryA";
			}
		} catch (IOException e) {
			return "could not read PES6.exe: " + e.getMessage();
		}
		return null;
	}

	/**
	 * Makes PES6.exe load kitserver, the same change setup.exe makes (backup
	 * PES6.exe.bak-stamp first). Returns a line for the report.
	 */
	static String hook(File exe, String stamp) throws IOException {
		String why = cannotHook(exe);
		if (why != null) {
			throw new IOException(why);
		}
		File bak = new File(exe.getParentFile(), exe.getName() + ".bak-" + stamp);
		if (!bak.exists()) {
			AfsArchive.copy(exe, bak);
		}
		byte[] text = "kitserver\\kload".getBytes("US-ASCII");
		java.io.RandomAccessFile r;
		try {
			r = new java.io.RandomAccessFile(exe, "rw");
		} catch (IOException e) {
			throw new IOException("PES6.exe cannot be changed (is the game running, or does this folder need "
					+ "administrator rights?): " + e.getMessage());
		}
		try {
			r.seek(EP_AT);
			r.write(EP_NEW);
			for (int[] h : HEADER) {
				r.seek(h[0]);
				r.write(h[2]);
			}
			r.seek(STUB_AT);
			r.write(STUB);
			r.seek(DATA_AT);
			r.write(EP_OLD); // original entry point, for setup.exe's Remove
			r.seek(DATA_AT + 8);
			r.write(text);
		} finally {
			r.close();
		}
		if (!hooked(exe)) {
			throw new IOException("PES6.exe did not take the change");
		}
		return "PES6.exe now loads kitserver (backup " + bak.getName() + ").\n";
	}

	private static int indexOf(byte[] b, byte[] k) {
		outer: for (int i = 0; i + k.length <= b.length; i++) {
			for (int j = 0; j < k.length; j++) {
				if (b[i + j] != k[j]) {
					continue outer;
				}
			}
			return i;
		}
		return -1;
	}

	/** File named n (any case) in dir, or null. */
	static File find(File dir, String n) {
		File f = GdbAssets.childFile(dir, n);
		return f != null && f.isFile() ? f : null;
	}

	/** The kitserver folder of a game folder (or the folder itself if it holds kload.dll). */
	static File kitserverOf(File dir) {
		if (dir == null) {
			return null;
		}
		if (find(dir, "kload.dll") != null) {
			return dir;
		}
		File k = GdbAssets.child(dir, "kitserver");
		return k != null && find(k, "kload.dll") != null ? k : null;
	}

	/** What would be installed: lines for the dialog, and problems. */
	static String plan(File game, File src, List<String> problems) {
		StringBuilder b = new StringBuilder();
		File exe = find(game, "PES6.exe");
		if (exe == null) {
			problems.add("There is no PES6.exe in " + game.getPath());
		}
		File ks = kitserverOf(src);
		if (ks == null) {
			problems.add("No kload.dll in " + src.getPath() + " (choose a patch folder or its kitserver folder)");
			return b.toString();
		}
		File target = targetDir(game);
		if (ks.getAbsoluteFile().equals(target.getAbsoluteFile())) {
			problems.add("The source and the game are the same folder");
		}
		for (String r : REQUIRED) {
			if (find(ks, r) == null) {
				problems.add(r + " is not in " + ks.getPath());
			}
		}
		b.append("From: ").append(ks.equals(builtInDir) ? "Kitserver 6.8.2 inside the editor" : ks.getPath()).append('\n');
		b.append("To:   ").append(target.getPath()).append("\n\n");
		for (String m : MODULES) {
			File s = find(ks, m), t = find(target, m);
			b.append(String.format("  %-14s %s%n", m, s == null ? (ks.equals(builtInDir)
					? "not included in the editor (separate module; take it from a patch)" : "NOT IN THE SOURCE (skipped)")
					: t != null ? "already there" : "copy"));
		}
		b.append("\n  + kload.dll, setup.exe, keyconf.exe, lodcfg.exe, their .cfg files and license\n");
		b.append("  + kload.cfg with the modules above, afs2fs.cfg, kitserver\\dat and GDB folders\n\n");
		if (exe != null) {
			String why = hooked(exe) ? null : cannotHook(exe);
			b.append(hooked(exe) ? "PES6.exe already loads kitserver.\n" : why == null
					? "PES6.exe does not load kitserver yet: the editor can do it (option below), or run kitserver\\setup.exe.\n"
					: "PES6.exe does not load kitserver yet and the editor cannot change it (" + why
							+ "): run kitserver\\setup.exe after copying.\n");
		}
		return b.toString();
	}

	static File targetDir(File game) {
		File k = GdbAssets.child(game, "kitserver");
		return k != null ? k : new File(game, "kitserver");
	}

	// ------------------------------------------------------------ install

	static String install(File game, File src, boolean replace) throws IOException {
		File ks = kitserverOf(src);
		File target = targetDir(game);
		if (!target.isDirectory() && !target.mkdirs()) {
			throw new IOException("could not create " + target.getPath());
		}
		String stamp = ExeLeagues.stamp();
		StringBuilder rep = new StringBuilder();
		int copied = 0, kept = 0;
		List<String> names = new ArrayList<String>();
		for (String r : REQUIRED) {
			names.add(r);
		}
		for (String m : MODULES) {
			names.add(m);
		}
		for (String e : EXTRA) {
			names.add(e);
		}
		List<String> loaded = new ArrayList<String>();
		for (String n : names) {
			File s = find(ks, n);
			if (s == null) {
				continue;
			}
			File t = find(target, n);
			if (t != null && !replace) {
				kept++;
			} else {
				if (t != null) {
					AfsArchive.copy(t, new File(target, t.getName() + ".bak-" + stamp));
				} else {
					t = new File(target, s.getName());
				}
				AfsArchive.copy(s, t);
				copied++;
			}
		}
		for (String m : MODULES) {
			if (find(target, m) != null) {
				loaded.add(m);
			}
		}
		// license and manual
		File sd = GdbAssets.child(ks, "docs");
		File td = GdbAssets.child(target, "docs");
		if (td == null) {
			td = new File(target, "docs");
		}
		for (String d : DOCS) {
			File s = sd == null ? null : find(sd, d);
			if (s == null) {
				s = find(ks, d);
			}
			if (s != null && find(td, d) == null) {
				td.mkdirs();
				AfsArchive.copy(s, new File(td, s.getName()));
			}
		}
		rep.append(copied).append(" files copied to ").append(target.getPath())
				.append(kept > 0 ? " (" + kept + " already there, kept)" : "").append(".\n");

		// kload.cfg
		rep.append(writeKload(target, loaded, stamp));

		// afs2fs: loose AFS files in kitserver\dat
		File dat = GdbAssets.child(target, "dat");
		if (dat == null) {
			dat = new File(target, "dat");
			dat.mkdirs();
		}
		if (find(target, "afs2fs.cfg") == null) {
			write(new File(target, "afs2fs.cfg"), "# AFS2FS configuration\r\nafs.root = \"dat\"\r\n");
			rep.append("afs2fs.cfg written (loose AFS files go in kitserver\\dat).\n");
		}

		// GDB folders, each with an empty map.txt
		File gdb = GdbAssets.child(target, "GDB");
		if (gdb == null) {
			gdb = new File(target, "GDB");
		}
		int made = 0;
		for (String g : GDB) {
			File d = GdbAssets.child(gdb, g);
			if (d == null) {
				d = new File(gdb, g);
				if (d.mkdirs()) {
					made++;
				}
			}
			if (!"referee kits".equals(g) && find(d, "map.txt") == null) {
				write(new File(d, "map.txt"), "# " + g + " map (kitserver). One line per id: <id>,\"<folder or file>\"\r\n");
			}
		}
		if (made > 0) {
			rep.append(made).append(" GDB folders created in ").append(gdb.getPath()).append(".\n");
		}
		return rep.toString();
	}

	private static final Pattern DLL = Pattern.compile("^\\s*DLL\\.(\\d+)\\s*=\\s*\"([^\"]*)\"(.*)$",
			Pattern.CASE_INSENSITIVE);
	private static final Pattern NUM = Pattern.compile("^\\s*DLL\\.num\\s*=.*$", Pattern.CASE_INSENSITIVE);

	/**
	 * Writes kload.cfg: a new one, or the existing one with the missing base
	 * modules added after its own (backup kload.cfg.bak-stamp).
	 */
	static String writeKload(File target, List<String> modules, String stamp) throws IOException {
		File cfg = find(target, "kload.cfg");
		if (cfg == null) {
			StringBuilder b = new StringBuilder();
			b.append("# Loader configuration file (written by PES Editor AIo: Install core modules)\r\n");
			b.append("#############################\r\n\r\n");
			b.append("debug = 0\r\ngdb.dir = \".\\\"\r\nReservedMemory=300000000\r\n\r\n");
			b.append("DLL.num = ").append(modules.size()).append("\r\n");
			for (int i = 0; i < modules.size(); i++) {
				b.append("DLL.").append(i).append(" = \"kitserver\\").append(modules.get(i)).append("\"\r\n");
			}
			b.append("\r\n# DirectX options\r\ndx.force-SW-TnL = 0\r\ndx.emulate-HW-TnL = 0\r\n");
			b.append("dx.fullscreen.width = 0\r\ndx.fullscreen.height = 0\r\n");
			b.append("internal.resolution.width = 0\r\ninternal.resolution.height = 0\r\n");
			write(new File(target, "kload.cfg"), b.toString());
			return "kload.cfg written with " + modules.size() + " modules.\n";
		}
		String text = GdbAssets.decode(GdbAssets.readAll(cfg));
		String[] lines = text.split("\r?\n", -1);
		Map<Integer, String> dlls = new java.util.TreeMap<Integer, String>();
		Map<Integer, String> tails = new LinkedHashMap<Integer, String>();
		int firstDll = -1, numLine = -1;
		List<String> other = new ArrayList<String>();
		for (int i = 0; i < lines.length; i++) {
			Matcher m = DLL.matcher(lines[i]);
			if (m.find()) {
				dlls.put(Integer.parseInt(m.group(1)), m.group(2));
				tails.put(Integer.parseInt(m.group(1)), m.group(3));
				if (firstDll < 0) {
					firstDll = other.size();
				}
				continue;
			}
			if (NUM.matcher(lines[i]).matches()) {
				numLine = other.size();
				if (firstDll < 0) {
					firstDll = other.size() + 1;
				}
				continue;
			}
			other.add(lines[i]);
		}
		List<String> order = new ArrayList<String>(dlls.values());
		List<String> tailList = new ArrayList<String>(tails.values());
		List<String> added = new ArrayList<String>();
		for (String m : modules) {
			boolean has = false;
			for (String d : order) {
				String n = d.replace('/', '\\');
				n = n.substring(n.lastIndexOf('\\') + 1);
				if (n.equalsIgnoreCase(m)) {
					has = true;
				}
			}
			if (!has) {
				order.add("kitserver\\" + m);
				tailList.add("");
				added.add(m);
			}
		}
		if (added.isEmpty()) {
			return "kload.cfg already loads every base module.\n";
		}
		AfsArchive.copy(cfg, new File(target, cfg.getName() + ".bak-" + stamp));
		List<String> block = new ArrayList<String>();
		block.add("DLL.num = " + order.size());
		for (int i = 0; i < order.size(); i++) {
			block.add("DLL." + i + " = \"" + order.get(i) + "\"" + tailList.get(i));
		}
		int at = firstDll >= 0 ? Math.min(firstDll, other.size()) : other.size();
		if (numLine >= 0) {
			at = Math.min(at, numLine);
		}
		other.addAll(at, block);
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < other.size(); i++) {
			b.append(other.get(i));
			if (i + 1 < other.size()) {
				b.append("\r\n");
			}
		}
		write(cfg, b.toString());
		return "kload.cfg: added " + added + " (backup kload.cfg.bak-" + stamp + ").\n";
	}

	private static void write(File f, String s) throws IOException {
		OutputStream o = new FileOutputStream(f);
		try {
			o.write(s.getBytes("ISO-8859-1"));
		} finally {
			o.close();
		}
	}

	// ------------------------------------------------------------ dialog

	static void showDialog(final Component parent, OptionFile of) {
		File game0 = of == null ? null : PatchConfig.get(of).gameDir();
		final JTextField gameField = new JTextField(game0 == null ? "" : game0.getPath(), 36);
		final JTextField srcField = new JTextField(guessSource(game0), 36);
		final boolean hasBuiltIn = !builtInFiles().isEmpty();
		final JCheckBox useBuiltIn = new JCheckBox("Use the Kitserver 6.8.2 that comes with the editor", hasBuiltIn);
		useBuiltIn.setEnabled(hasBuiltIn);
		srcField.setEnabled(!hasBuiltIn);
		final JCheckBox replace = new JCheckBox("Replace files that are already there (backup .bak-<date>)");
		final JCheckBox hookBox = new JCheckBox("Make PES6.exe load kitserver (the change kitserver's setup.exe makes; backup)", true);
		final JTextArea planArea = new JTextArea(16, 62);
		planArea.setEditable(false);
		planArea.setFont(new java.awt.Font("Monospaced", java.awt.Font.PLAIN, 11));
		final List<String> problems = new ArrayList<String>();
		final Runnable refresh = new Runnable() {
			public void run() {
				problems.clear();
				File g = new File(gameField.getText().trim()), s = new File(srcField.getText().trim());
				if (gameField.getText().trim().length() == 0 || !g.isDirectory()) {
					planArea.setText("Choose the game folder (the one with PES6.exe).");
					problems.add("no game folder");
					return;
				}
				if (useBuiltIn.isSelected()) {
					try {
						s = builtIn();
					} catch (IOException e) {
						planArea.setText("The built-in kitserver files could not be unpacked: " + e.getMessage());
						problems.add("built-in files");
						return;
					}
				} else if (srcField.getText().trim().length() == 0 || !s.isDirectory()) {
					planArea.setText("Choose where the kitserver files come from: the folder of another patch\n"
							+ "(for example D:\\PECH PATCH 2026) or its kitserver folder, or an unzipped Kitserver 6.8.x.");
					problems.add("no source");
					return;
				}
				String p = plan(g, s, problems);
				StringBuilder b = new StringBuilder();
				for (String x : problems) {
					b.append("PROBLEM: ").append(x).append('\n');
				}
				planArea.setText(b.append(b.length() > 0 ? "\n" : "").append(p).toString());
				planArea.setCaretPosition(0);
			}
		};
		JPanel p = new JPanel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(3, 3, 3, 3);
		c.anchor = GridBagConstraints.WEST;
		c.gridx = 0;
		c.gridy = 0;
		p.add(new JLabel("Game folder (PES6.exe):"), c);
		c.gridx = 1;
		p.add(gameField, c);
		c.gridx = 2;
		JButton gb = new JButton("Choose...");
		p.add(gb, c);
		c.gridy = 1;
		c.gridx = 0;
		p.add(new JLabel("Take the files from:"), c);
		c.gridx = 1;
		p.add(srcField, c);
		c.gridx = 2;
		JButton sb = new JButton("Choose...");
		p.add(sb, c);
		c.gridy = 2;
		c.gridx = 1;
		p.add(useBuiltIn, c);
		c.gridy = 3;
		p.add(replace, c);
		c.gridy = 4;
		p.add(hookBox, c);
		c.gridy = 5;
		c.gridx = 0;
		c.gridwidth = 3;
		c.fill = GridBagConstraints.BOTH;
		JScrollPane sp = new JScrollPane(planArea);
		sp.setPreferredSize(new Dimension(640, 300));
		p.add(sp, c);
		c.gridy = 6;
		p.add(new JLabel("<html><font color='#666666'>Base modules of Kitserver 6 (kits, balls, faces/hair, boots, gloves, "
				+ "skins, stadiums, afs2fs, lodmixer, dxtools, speeder, clock, psc; referee kits only from a patch).<br>"
				+ "Kitserver is by Juce and Robbie; its license is copied to kitserver\\docs.</font></html>"), c);
		useBuiltIn.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				srcField.setEnabled(!useBuiltIn.isSelected());
				sb.setEnabled(!useBuiltIn.isSelected());
				refresh.run();
			}
		});
		sb.setEnabled(!useBuiltIn.isSelected());
		gb.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				File f = chooseDir(parent, "Game folder (with PES6.exe)", gameField.getText());
				if (f != null) {
					gameField.setText(f.getPath());
					refresh.run();
				}
			}
		});
		sb.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				File f = chooseDir(parent, "Folder with the kitserver files (another patch or Kitserver 6)",
						srcField.getText());
				if (f != null) {
					srcField.setText(f.getPath());
					refresh.run();
				}
			}
		});
		javax.swing.event.DocumentListener dl = new javax.swing.event.DocumentListener() {
			public void insertUpdate(javax.swing.event.DocumentEvent e) {
				refresh.run();
			}

			public void removeUpdate(javax.swing.event.DocumentEvent e) {
				refresh.run();
			}

			public void changedUpdate(javax.swing.event.DocumentEvent e) {
				refresh.run();
			}
		};
		gameField.getDocument().addDocumentListener(dl);
		srcField.getDocument().addDocumentListener(dl);
		refresh.run();
		while (true) {
			int r = JOptionPane.showOptionDialog(parent, p, "Install core modules (Kitserver 6)",
					JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null, new Object[] { "Install",
							"Cancel" }, "Install");
			if (r != 0) {
				return;
			}
			if (!problems.isEmpty()) {
				JOptionPane.showMessageDialog(parent, "Fix this first:\n" + String.join("\n", problems),
						"Install core modules", JOptionPane.WARNING_MESSAGE);
				continue;
			}
			break;
		}
		File game = new File(gameField.getText().trim());
		try {
			File src = useBuiltIn.isSelected() ? builtIn() : new File(srcField.getText().trim());
			String rep = install(game, src, replace.isSelected());
			File exe = find(game, "PES6.exe");
			String hookProblem = null;
			if (hookBox.isSelected() && exe != null && !hooked(exe)) {
				try {
					rep += hook(exe, ExeLeagues.stamp());
				} catch (IOException e) {
					hookProblem = e.getMessage();
				}
			}
			boolean hooked = hooked(exe);
			File setup = find(targetDir(game), "setup.exe");
			if (hooked) {
				JOptionPane.showMessageDialog(parent, rep + "\nPES6.exe loads kitserver: the modules work "
						+ "the next time you start the game.", "Core modules installed",
						JOptionPane.INFORMATION_MESSAGE);
				return;
			}
			String msg = rep + (hookProblem != null ? "\nThe editor could not change PES6.exe: " + hookProblem + "\n" : "")
					+ "\nLast step (once): make PES6.exe load kitserver.\n"
					+ "1. Run " + (setup != null ? setup.getPath() : "kitserver\\setup.exe") + "\n"
					+ "2. In the list choose PES6.exe and press \"Install\".\n"
					+ "3. Close setup and start the game.\n"
					+ "(setup.exe keeps a way back: its \"Remove\" button.)";
			boolean win = AdminRestart.windows();
			boolean offerAdmin = win && hookProblem != null && AdminRestart.jar() != null && !AdminRestart.elevated();
			List<Object> o = new ArrayList<Object>();
			if (win && setup != null) {
				o.add("Open setup.exe now");
			}
			if (offerAdmin) {
				o.add("Restart the editor as administrator");
			}
			o.add("Close");
			Object[] opts = o.toArray();
			int a = JOptionPane.showOptionDialog(parent, msg, "Core modules installed", JOptionPane.DEFAULT_OPTION,
					JOptionPane.INFORMATION_MESSAGE, null, opts, opts[0]);
			Object chosen = a >= 0 ? opts[a] : null;
			if ("Open setup.exe now".equals(chosen)) {
				new ProcessBuilder(setup.getAbsolutePath()).directory(setup.getParentFile()).start();
			} else if ("Restart the editor as administrator".equals(chosen) && parent instanceof Editor) {
				((Editor) parent).restartAsAdmin();
			}
		} catch (IOException e) {
			JOptionPane.showMessageDialog(parent, "Could not install:\n" + e.getMessage(), "Install core modules",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private static File chooseDir(Component parent, String title, String start) {
		JFileChooser ch = new JFileChooser(start == null || start.length() == 0 ? null : new File(start));
		ch.setDialogTitle(title);
		ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		return ch.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION ? ch.getSelectedFile() : null;
	}

	/** Another patch folder this editor knows that has kitserver, or "". */
	private static String guessSource(File game) {
		for (File g : PatchConfig.knownGameDirs()) {
			if (game != null && g.getAbsoluteFile().equals(game.getAbsoluteFile())) {
				continue;
			}
			if (kitserverOf(g) != null) {
				return g.getPath();
			}
		}
		return "";
	}
}
