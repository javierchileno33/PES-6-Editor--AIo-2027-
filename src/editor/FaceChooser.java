package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

/**
 * GDB face / hair browser for one player: scans all .bin models in GDB/faces
 * (or GDB/hair), recommends the closest matches by player name proximity,
 * shows a live rotatable 3D preview (face + matching hair when available), and
 * assigns directly in map.txt without duplicating files already in the GDB.
 */
final class FaceChooser extends JDialog {

	private static final int MIN_REC_SCORE = 55;
	private static final Set<String> NOISE_TOKENS = new HashSet<String>();
	static {
		String[] n = { "face", "hair", "hd", "bin", "new", "fix", "fixed", "pes6", "pes",
				"v1", "v2", "v3", "v4", "2023", "2024", "2025", "2026", "2027" };
		for (int i = 0; i < n.length; i++) {
			NOISE_TOKENS.add(n[i]);
		}
	}

	static final class Entry {
		final String rel; // path relative to category folder, using backslashes
		final String folder; // top-level folder or "(root)"
		final String baseName; // filename without .bin
		final String normName; // normalized for matching
		final String searchText; // lowercased normalized rel + baseName
		final File file;
		final int score; // 0..100 proximity to player name

		Entry(String rel, String folder, String baseName, String normName, File file, int score) {
			this.rel = rel;
			this.folder = folder;
			this.baseName = baseName;
			this.normName = normName;
			this.searchText = normalize(rel).toLowerCase();
			this.file = file;
			this.score = score;
		}
	}

	private final OptionFile of;
	private final GdbAssets gdb;
	private final int playerId;
	private final String player;
	private final String team;
	private final String cat; // "faces" or "hair"
	private final String otherCat; // "hair" or "faces"

	private final List<Entry> all = new ArrayList<Entry>();
	private Map<String, Integer> usage = new HashMap<String, Integer>();
	private String currentMapped;
	private File externalCatDir; // non-null when browsing another patch's GDB / folder
	private File externalOtherDir; // matching hair/faces folder in that external GDB, if any

	private final DefaultListModel<Entry> model = new DefaultListModel<Entry>();
	private final JList<Entry> list = new JList<Entry>(model);
	private final JTextField search = new JTextField(16);
	private final JComboBox<String> folderBox = new JComboBox<String>();
	private final JCheckBox recFirst = new JCheckBox("Recommended first", true);
	private final JLabel sourceLabel = new JLabel(" ");
	private final JButton backGdbBut = new JButton("This patch's GDB");
	private final JLabel count = new JLabel(" ");

	private final HeadRender.View preview = new HeadRender.View(230, 230, 12);
	private final JLabel info = new JLabel(" ", SwingConstants.CENTER);
	private final JCheckBox withPartner = new JCheckBox();
	private final JButton assignBut = new JButton("Assign to player");
	private boolean changed;
	private boolean filling;

	private FaceChooser(Window owner, OptionFile opf, int id, String playerName, String teamName, String category) {
		super(owner, ("faces".equals(category) ? "GDB faces" : "GDB hair") + " for " + playerName,
				ModalityType.APPLICATION_MODAL);
		of = opf;
		gdb = PatchConfig.get(of).gdb();
		playerId = id;
		player = playerName;
		team = teamName;
		cat = category;
		otherCat = "faces".equals(cat) ? "hair" : "faces";

		withPartner.setText("Also assign matching " + FaceImport.label(otherCat));
		withPartner.setSelected(true);
		withPartner.setEnabled(false);

		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new Cell());
		list.setFixedCellHeight(24);
		list.addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {
				if (!e.getValueIsAdjusting()) {
					showSelected();
				}
			}
		});
		list.addMouseListener(new MouseAdapter() {
			public void mouseClicked(MouseEvent e) {
				if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 2 && list.getSelectedValue() != null) {
					doAssign();
				}
			}
		});

		search.setToolTipText("Filter by player name or folder");
		search.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) {
				refilter();
			}

			public void removeUpdate(DocumentEvent e) {
				refilter();
			}

			public void changedUpdate(DocumentEvent e) {
				refilter();
			}
		});
		folderBox.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (!filling) {
					refilter();
				}
			}
		});
		recFirst.setToolTipText("Put the closest name matches for " + player + " at the top");
		recFirst.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				refilter();
			}
		});

		JButton otherGdbBut = new JButton("Other GDB...");
		otherGdbBut.setToolTipText("Scan faces/hair from another patch's GDB (or any folder) and copy them into this patch's GDB");
		otherGdbBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				pickExternalGdb();
			}
		});
		backGdbBut.setToolTipText("Return to this patch's own GDB");
		backGdbBut.setEnabled(false);
		backGdbBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				externalCatDir = null;
				externalOtherDir = null;
				saveUseExt(false);
				scan();
				refilter();
			}
		});

		JPanel srcBar = new JPanel(new BorderLayout(6, 0));
		srcBar.setBorder(BorderFactory.createEmptyBorder(4, 8, 0, 8));
		sourceLabel.setFont(sourceLabel.getFont().deriveFont(11f));
		srcBar.add(sourceLabel, BorderLayout.CENTER);
		JPanel srcBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		srcBtns.add(otherGdbBut);
		srcBtns.add(backGdbBut);
		srcBar.add(srcBtns, BorderLayout.EAST);

		JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		top.add(new JLabel("Search:"));
		top.add(search);
		top.add(new JLabel("Folder:"));
		top.add(folderBox);
		top.add(recFirst);

		JPanel north = new JPanel(new BorderLayout());
		north.add(srcBar, BorderLayout.NORTH);
		north.add(top, BorderLayout.SOUTH);

		JScrollPane sp = new JScrollPane(list);
		sp.setPreferredSize(new Dimension(470, 420));

		preview.setBorder(BorderFactory.createLineBorder(new Color(0x55, 0x55, 0x60)));
		info.setFont(info.getFont().deriveFont(11f));

		JPanel prevWrap = new JPanel(new BorderLayout(0, 6));
		prevWrap.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
		JLabel dragHint = new JLabel("Drag 3D preview to rotate", SwingConstants.CENTER);
		dragHint.setFont(dragHint.getFont().deriveFont(Font.ITALIC, 10f));
		dragHint.setForeground(Color.GRAY);
		prevWrap.add(dragHint, BorderLayout.NORTH);
		prevWrap.add(preview, BorderLayout.CENTER);

		JPanel rightInfo = new JPanel(new BorderLayout(0, 6));
		rightInfo.add(info, BorderLayout.NORTH);
		rightInfo.add(withPartner, BorderLayout.CENTER);
		prevWrap.add(rightInfo, BorderLayout.SOUTH);

		assignBut.setEnabled(false);
		assignBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				doAssign();
			}
		});
		JButton impBut = new JButton("Import BIN / PNG from file...");
		impBut.setToolTipText("Import a face or hair .bin / .png from outside this patch's GDB");
		impBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (FaceImport.menu(FaceChooser.this, of, playerId, player, team, cat)) {
					changed = true;
					dispose();
				}
			}
		});
		JButton closeBut = new JButton("Close");
		closeBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				dispose();
			}
		});

		JPanel bot = new JPanel(new BorderLayout());
		bot.setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));
		count.setFont(count.getFont().deriveFont(11f));
		bot.add(count, BorderLayout.WEST);
		JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		btns.add(impBut);
		btns.add(assignBut);
		btns.add(closeBut);
		bot.add(btns, BorderLayout.EAST);

		getContentPane().setLayout(new BorderLayout(4, 4));
		getContentPane().add(north, BorderLayout.NORTH);
		getContentPane().add(sp, BorderLayout.CENTER);
		getContentPane().add(prevWrap, BorderLayout.EAST);
		getContentPane().add(bot, BorderLayout.SOUTH);

		if (useExtPref()) {
			File prev = lastExtDir();
			if (prev != null) {
				File[] res = resolveExternalDirs(prev, cat, otherCat);
				if (res != null && res[0] != null && res[0].isDirectory()) {
					externalCatDir = res[0];
					externalOtherDir = res[1];
				}
			}
		}
		scan();
		refilter();
		pack();
		setMinimumSize(new Dimension(740, 480));
		setLocationRelativeTo(owner);
	}

	/** Opens the GDB face / hair chooser for one player. Returns true if assigned. */
	static boolean open(Component parent, OptionFile of, int id, String player, String team, String cat) {
		GdbAssets gdb = PatchConfig.get(of).gdb();
		if (!gdb.ok()) {
			JOptionPane.showMessageDialog(parent, "The GDB folder of this patch was not found.\n"
					+ "Set it up in Tools > Folders of this patch.",
					"Browse GDB " + FaceImport.label(cat), JOptionPane.WARNING_MESSAGE);
			return false;
		}
		Window w = parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
		FaceChooser d = new FaceChooser(w, of, id, player, team, cat);
		d.setVisible(true);
		return d.changed;
	}

	// ------------------------------------------------------------ GDB scan

	private boolean isExternal() {
		return externalCatDir != null;
	}

	private void pickExternalGdb() {
		JFileChooser fc = new JFileChooser(lastExtDir());
		fc.setDialogTitle("Choose another patch's game folder, GDB folder, or " + cat + " folder");
		fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) {
			return;
		}
		File picked = fc.getSelectedFile();
		File[] resolved = resolveExternalDirs(picked, cat, otherCat);
		if (resolved == null || resolved[0] == null || !resolved[0].isDirectory()) {
			JOptionPane.showMessageDialog(this, "Could not find a valid folder at:\n" + picked.getPath(),
					"Other GDB", JOptionPane.WARNING_MESSAGE);
			return;
		}
		saveExtDir(picked);
		saveUseExt(true);
		externalCatDir = resolved[0];
		externalOtherDir = resolved[1];
		scan();
		refilter();
	}

	/**
	 * Resolves a user-picked folder (game folder, kitserver folder, GDB folder,
	 * or a faces/hair folder directly) to [catDir, otherCatDir].
	 */
	static File[] resolveExternalDirs(File picked, String cat, String otherCat) {
		if (picked == null || !picked.isDirectory()) {
			return null;
		}
		// 1. Game folder -> kitserver/GDB/<cat>
		File ks = GdbAssets.child(picked, "kitserver");
		File gdbDir = ks != null ? GdbAssets.child(ks, "GDB") : GdbAssets.child(picked, "GDB");
		if (gdbDir != null) {
			File c = GdbAssets.child(gdbDir, cat);
			if (c != null) {
				return new File[] { c, GdbAssets.child(gdbDir, otherCat) };
			}
		}
		// 2. GDB folder directly -> <cat>
		File direct = GdbAssets.child(picked, cat);
		if (direct != null) {
			return new File[] { direct, GdbAssets.child(picked, otherCat) };
		}
		// 3. faces/hair folder or arbitrary facepack folder
		File parent = picked.getParentFile();
		File sib = parent != null ? GdbAssets.child(parent, otherCat) : null;
		return new File[] { picked, sib };
	}

	private static final String PREFS = "PES6_teams.properties";

	private static Properties loadPrefs() {
		Properties p = new Properties();
		File f = new File(PREFS);
		if (f.isFile()) {
			try {
				FileInputStream in = new FileInputStream(f);
				try {
					p.load(in);
				} finally {
					in.close();
				}
			} catch (IOException e) {
				// ignore
			}
		}
		return p;
	}

	private static void savePrefs(Properties p) {
		try {
			FileOutputStream out = new FileOutputStream(new File(PREFS));
			try {
				p.store(out, null);
			} finally {
				out.close();
			}
		} catch (IOException e) {
			// ignore
		}
	}

	private static File lastExtDir() {
		String d = loadPrefs().getProperty("facechooser.extgdb");
		return d != null && new File(d).isDirectory() ? new File(d) : null;
	}

	private static void saveExtDir(File dir) {
		if (dir == null) {
			return;
		}
		Properties p = loadPrefs();
		p.setProperty("facechooser.extgdb", dir.getAbsolutePath());
		savePrefs(p);
	}

	private static boolean useExtPref() {
		return "true".equalsIgnoreCase(loadPrefs().getProperty("facechooser.useext"));
	}

	private static void saveUseExt(boolean useExt) {
		Properties p = loadPrefs();
		p.setProperty("facechooser.useext", useExt ? "true" : "false");
		savePrefs(p);
	}

	private void scan() {
		all.clear();
		boolean ext = isExternal();
		usage = ext ? new HashMap<String, Integer>() : gdb.usage(cat);
		currentMapped = ext ? null : gdb.mapped(cat, playerId);
		File dir = ext ? externalCatDir : gdb.categoryDir(cat);
		if (dir != null && dir.isDirectory()) {
			walk(dir, "");
		}
		backGdbBut.setEnabled(ext);
		assignBut.setText(ext ? "Copy to this GDB & assign" : "Assign to player");
		if (ext) {
			sourceLabel.setText("<html><b>External GDB:</b> " + esc(dir.getAbsolutePath())
					+ " <font color='#0055aa'>(will copy into this patch's GDB)</font></html>");
		} else {
			sourceLabel.setText("<html><b>Source:</b> This patch's GDB ("
					+ esc(dir == null ? "-" : dir.getAbsolutePath()) + ")</html>");
		}
		TreeSet<String> folders = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
		int recCount = 0;
		for (Entry e : all) {
			folders.add(e.folder);
			if (e.score >= MIN_REC_SCORE) {
				recCount++;
			}
		}
		filling = true;
		folderBox.removeAllItems();
		folderBox.addItem("All folders (" + all.size() + ")");
		folderBox.addItem("Recommended for " + player + " (" + recCount + ")");
		folderBox.addItem(ext ? "All folders (external)" : "Unused only");
		for (String f : folders) {
			folderBox.addItem(f);
		}
		folderBox.setSelectedIndex(0);
		filling = false;
	}

	private void walk(File dir, String prefix) {
		File[] kids = dir.listFiles();
		if (kids == null) {
			return;
		}
		for (int i = 0; i < kids.length; i++) {
			File f = kids[i];
			String name = f.getName();
			if (f.isDirectory()) {
				walk(f, prefix.length() == 0 ? name : prefix + "\\" + name);
			} else if (name.toLowerCase().endsWith(".bin") && !name.toLowerCase().contains(".bak-")) {
				String rel = prefix.length() == 0 ? name : prefix + "\\" + name;
				String topFolder = prefix.length() == 0 ? "(root)"
						: (prefix.indexOf('\\') >= 0 ? prefix.substring(0, prefix.indexOf('\\')) : prefix);
				String base = name.substring(0, name.length() - 4);
				String norm = cleanCandidate(base);
				int sc = matchScore(player, base);
				all.add(new Entry(rel, topFolder, base, norm, f, sc));
			}
		}
	}

	private void refilter() {
		String q = normalize(search.getText());
		String[] qToks = q.length() == 0 ? new String[0] : q.split(" ");
		int mode = folderBox.getSelectedIndex();
		String selFolder = mode >= 3 ? (String) folderBox.getSelectedItem() : null;

		List<Entry> shown = new ArrayList<Entry>();
		for (Entry e : all) {
			if (mode == 1 && e.score < MIN_REC_SCORE) {
				continue;
			}
			if (mode == 2 && !isExternal() && usageCount(e) > 0) {
				continue;
			}
			if (selFolder != null && !e.folder.equals(selFolder)) {
				continue;
			}
			if (qToks.length > 0) {
				boolean ok = true;
				for (int i = 0; i < qToks.length; i++) {
					if (e.searchText.indexOf(qToks[i]) < 0) {
						ok = false;
						break;
					}
				}
				if (!ok) {
					continue;
				}
			}
			shown.add(e);
		}

		final boolean byRec = recFirst.isSelected();
		Collections.sort(shown, new Comparator<Entry>() {
			public int compare(Entry a, Entry b) {
				if (byRec && a.score != b.score) {
					return b.score - a.score;
				}
				int c = a.baseName.compareToIgnoreCase(b.baseName);
				return c != 0 ? c : a.rel.compareToIgnoreCase(b.rel);
			}
		});

		Entry prevSel = list.getSelectedValue();
		model.clear();
		int recShown = 0;
		for (Entry e : shown) {
			model.addElement(e);
			if (e.score >= MIN_REC_SCORE) {
				recShown++;
			}
		}
		count.setText(shown.size() + " of " + all.size() + " in GDB\\" + cat
				+ (recShown > 0 ? "  (" + recShown + " recommended for " + player + ")" : ""));

		if (prevSel != null && shown.contains(prevSel)) {
			list.setSelectedValue(prevSel, true);
		} else if (!shown.isEmpty()) {
			// Auto-select top recommendation if available, otherwise current mapped entry, otherwise first
			Entry pick = shown.get(0);
			if (pick.score < MIN_REC_SCORE && currentMapped != null) {
				String curNorm = GdbAssets.norm(currentMapped);
				for (Entry e : shown) {
					if (GdbAssets.norm(e.rel).equals(curNorm)) {
						pick = e;
						break;
					}
				}
			}
			list.setSelectedValue(pick, true);
		} else {
			showSelected();
		}
	}

	private int usageCount(Entry e) {
		Integer n = usage.get(GdbAssets.norm(e.rel));
		return n == null ? 0 : n.intValue();
	}

	/** Matching hair (for a face) or face (for a hair) in the active source GDB, or null. */
	private File partnerFile(Entry e) {
		File otherDir = isExternal() ? externalOtherDir : gdb.categoryDir(otherCat);
		if (otherDir != null) {
			File direct = GdbAssets.childFile(otherDir, e.rel);
			if (direct != null && direct.isFile()) {
				return direct;
			}
		}
		return FaceImport.partner(e.file, cat);
	}

	private void showSelected() {
		Entry e = list.getSelectedValue();
		if (e == null) {
			preview.set(null, null, "Select a " + FaceImport.label(cat));
			info.setText(" ");
			withPartner.setEnabled(false);
			assignBut.setEnabled(false);
			return;
		}
		assignBut.setEnabled(true);
		File png = GdbAssets.companionPng(e.file);
		File part = partnerFile(e);
		withPartner.setEnabled(part != null);
		withPartner.setSelected(part != null);

		HeadRender.Mesh mainMesh = loadMesh(e.file, png);
		HeadRender.Mesh partMesh = part != null ? loadMesh(part, GdbAssets.companionPng(part)) : null;
		if ("faces".equals(cat)) {
			preview.set(mainMesh, partMesh, "Could not render 3D model");
		} else {
			preview.set(partMesh, mainMesh, "Could not render 3D model");
		}

		int u = usageCount(e);
		String curMark = !isExternal() && currentMapped != null && GdbAssets.norm(currentMapped).equals(GdbAssets.norm(e.rel))
				? "  <font color='#007000'><b>(current)</b></font>" : "";
		String matchTag = e.score >= MIN_REC_SCORE
				? "<font color='#007000'><b>" + e.score + "% name match</b></font><br>" : "";
		String tail = isExternal()
				? "external GDB &middot; copies to this patch"
				: (u == 0 ? "unused" : "used by " + u);
		info.setText("<html><center><b>" + esc(e.baseName) + "</b>" + curMark + "<br>"
				+ matchTag
				+ esc(e.folder) + " &middot; " + (png != null ? "HD PNG" : "BIN only") + "<br>"
				+ (part != null ? "Matching " + FaceImport.label(otherCat) + " found" : "No matching " + FaceImport.label(otherCat))
				+ " &middot; " + tail
				+ "</center></html>");
	}

	private static HeadRender.Mesh loadMesh(File bin, File png) {
		BufferedImage tex = null;
		if (png != null && png.isFile()) {
			try {
				tex = ImageIO.read(png);
			} catch (Exception ex) {
				tex = null;
			}
		}
		return HeadRender.load(bin, tex);
	}

	private void doAssign() {
		Entry e = list.getSelectedValue();
		if (e == null) {
			return;
		}
		File png = GdbAssets.companionPng(e.file);
		File part = withPartner.isEnabled() && withPartner.isSelected() ? partnerFile(e) : null;
		try {
			String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
			StringBuilder rep = new StringBuilder();
			rep.append(FaceImport.assign(gdb, playerId, player, team, cat, e.file, png, stamp));
			if (part != null) {
				rep.append('\n').append(FaceImport.assign(gdb, playerId, player, team, otherCat, part,
						GdbAssets.companionPng(part), stamp));
			}
			gdb.invalidate();
			changed = true;
			rep.append("\n\nPrevious map.txt backed up as map.txt.bak-").append(stamp)
					.append("\nNo need to save the option file: the change is in the GDB.");
			JOptionPane.showMessageDialog(this, rep.toString(), "Assigned " + FaceImport.label(cat),
					JOptionPane.INFORMATION_MESSAGE);
			dispose();
		} catch (IOException ex) {
			JOptionPane.showMessageDialog(this, "Could not assign: " + ex.getMessage(),
					"Assign " + FaceImport.label(cat), JOptionPane.ERROR_MESSAGE);
		}
	}

	// ------------------------------------------------------------ name matching

	/** Lowercase, accents removed, punctuation turned into single spaces. */
	static String normalize(String s) {
		if (s == null) {
			return "";
		}
		String n = Normalizer.normalize(s, Normalizer.Form.NFD);
		StringBuilder sb = new StringBuilder(n.length());
		boolean sp = true;
		for (int i = 0; i < n.length(); i++) {
			char c = n.charAt(i);
			if (Character.getType(c) == Character.NON_SPACING_MARK) {
				continue;
			}
			if (Character.isLetterOrDigit(c)) {
				sb.append(Character.toLowerCase(c));
				sp = false;
			} else if (!sp) {
				sb.append(' ');
				sp = true;
			}
		}
		int len = sb.length();
		while (len > 0 && sb.charAt(len - 1) == ' ') {
			len--;
		}
		return sb.substring(0, len);
	}

	/** Normalized candidate filename with common noise tokens (face, hair, hd, v2...) stripped. */
	static String cleanCandidate(String baseName) {
		String n = normalize(baseName);
		if (n.length() == 0) {
			return "";
		}
		String[] raw = n.split(" ");
		List<String> kept = new ArrayList<String>(raw.length);
		for (int i = 0; i < raw.length; i++) {
			String t = raw[i];
			if (t.length() > 0 && !NOISE_TOKENS.contains(t) && !t.matches("^\\d+$")) {
				kept.add(t);
			}
		}
		if (kept.isEmpty()) {
			return n;
		}
		return String.join(" ", kept);
	}

	/**
	 * Name proximity score in 0..100 between an option file player name
	 * (e.g. "T. HERNANDEZ", "L. MESSI", "N. KANTE", "RODRIGO DE PAUL")
	 * and a GDB face/hair filename (e.g. "Theo Hernandez", "Messi", "Kante").
	 */
	static int matchScore(String playerName, String candidateBaseName) {
		String p = normalize(playerName).replaceAll("\\bjr\\b", "junior");
		String c = cleanCandidate(candidateBaseName).replaceAll("\\bjr\\b", "junior");
		if (p.length() == 0 || c.length() == 0) {
			return 0;
		}
		if (p.equals(c)) {
			return 100;
		}
		String[] pt = p.split(" ");
		String[] ct = c.split(" ");
		String pLast = pt[pt.length - 1];
		String cLast = ct[ct.length - 1];
		char pInit = pt.length > 1 ? pt[0].charAt(0) : 0;
		char cInit = ct.length > 1 ? ct[0].charAt(0) : 0;
		boolean initMatch = pInit != 0 && cInit != 0 && pInit == cInit;
		boolean initConflict = pInit != 0 && cInit != 0 && pInit != cInit;

		int best = 0;

		// 1. Exact surname / last-token match
		if (pLast.length() >= 3 && pLast.equals(cLast)) {
			if (initMatch) {
				best = Math.max(best, 96);
			} else if (initConflict) {
				best = Math.max(best, 78);
			} else {
				best = Math.max(best, 94);
			}
		}

		// 2. All significant tokens of one appear in the other (e.g. "De Paul" in "Rodrigo De Paul",
		//    or "Vinicius Jr" vs "Vinicius Junior")
		int pSig = 0, pHit = 0;
		for (int i = 0; i < pt.length; i++) {
			if (pt[i].length() >= 2) {
				pSig++;
				for (int j = 0; j < ct.length; j++) {
					if (pt[i].equals(ct[j])) {
						pHit++;
						break;
					}
				}
			}
		}
		int cSig = 0, cHit = 0;
		for (int j = 0; j < ct.length; j++) {
			if (ct[j].length() >= 2) {
				cSig++;
				for (int i = 0; i < pt.length; i++) {
					if (ct[j].equals(pt[i])) {
						cHit++;
						break;
					}
				}
			}
		}
		if (pSig > 0 && pHit == pSig) {
			best = Math.max(best, initConflict ? 82 : (initMatch ? 95 : 92));
		}
		if (cSig > 0 && cHit == cSig) {
			best = Math.max(best, initConflict ? 80 : (initMatch ? 94 : 91));
		}
		if (pHit > 0 && pSig > 1) {
			int partScore = 62 + (24 * pHit) / pSig + (initMatch ? 6 : 0);
			best = Math.max(best, Math.min(92, partScore));
		}

		// 3. Direct substring containment (for mononyms / compound names >= 4 chars)
		if (p.length() >= 4 && c.indexOf(p) >= 0) {
			best = Math.max(best, 88);
		} else if (c.length() >= 4 && p.indexOf(c) >= 0) {
			best = Math.max(best, 86);
		}

		// 4. Fuzzy Levenshtein similarity on full names and on last token vs candidate tokens
		double fullSim = similarity(p, c);
		if (fullSim >= 0.60) {
			best = Math.max(best, (int) Math.round(fullSim * 88.0));
		}
		if (pLast.length() >= 4) {
			double bestTok = 0.0;
			for (int j = 0; j < ct.length; j++) {
				if (ct[j].length() >= 4) {
					double s = similarity(pLast, ct[j]);
					if (s > bestTok) {
						bestTok = s;
					}
				}
			}
			if (bestTok >= 0.68) {
				int sc = (int) Math.round(bestTok * 84.0) + (initMatch ? 6 : 0) - (initConflict ? 8 : 0);
				best = Math.max(best, Math.min(89, sc));
			}
		}

		return Math.max(0, Math.min(100, best));
	}

	private static double similarity(String a, String b) {
		int max = Math.max(a.length(), b.length());
		if (max == 0) {
			return 1.0;
		}
		return 1.0 - ((double) levenshtein(a, b) / (double) max);
	}

	private static int levenshtein(String a, String b) {
		int la = a.length(), lb = b.length();
		int[] prev = new int[lb + 1];
		int[] cur = new int[lb + 1];
		for (int j = 0; j <= lb; j++) {
			prev[j] = j;
		}
		for (int i = 1; i <= la; i++) {
			cur[0] = i;
			char ca = a.charAt(i - 1);
			for (int j = 1; j <= lb; j++) {
				int cost = ca == b.charAt(j - 1) ? 0 : 1;
				int del = prev[j] + 1;
				int ins = cur[j - 1] + 1;
				int sub = prev[j - 1] + cost;
				cur[j] = Math.min(Math.min(del, ins), sub);
			}
			int[] t = prev;
			prev = cur;
			cur = t;
		}
		return prev[lb];
	}

	private static String esc(String s) {
		return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	// ------------------------------------------------------------ renderer

	private final class Cell extends JLabel implements ListCellRenderer<Entry> {
		private final Font plain = getFont().deriveFont(Font.PLAIN, 12f);
		private final Font bold = getFont().deriveFont(Font.BOLD, 12f);

		Cell() {
			setOpaque(true);
			setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
		}

		public Component getListCellRendererComponent(JList<? extends Entry> l, Entry e, int idx, boolean sel,
				boolean foc) {
			if (e == null) {
				setText("");
				return this;
			}
			boolean isRec = e.score >= MIN_REC_SCORE;
			boolean isCur = currentMapped != null && GdbAssets.norm(currentMapped).equals(GdbAssets.norm(e.rel));
			String prefix = isRec ? String.format("[%3d%%]  ", e.score) : "         ";
			String suffix = "   (" + e.folder + ")" + (isCur ? "  [current]" : "");
			setText(prefix + e.baseName + suffix);
			setFont(isRec || isCur ? bold : plain);
			if (sel) {
				setBackground(l.getSelectionBackground());
				setForeground(l.getSelectionForeground());
			} else {
				setBackground(isRec ? new Color(0xEC, 0xF8, 0xEC) : l.getBackground());
				setForeground(isRec ? new Color(0x0B, 0x5E, 0x1E) : l.getForeground());
			}
			return this;
		}
	}
}
