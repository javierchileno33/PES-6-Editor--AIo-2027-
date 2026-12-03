package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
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
 * Team tab > "Kits...": the kitserver kits (GDB/uni) of one team with the
 * in-game mini-kit preview; choose another kit folder of the patch, import
 * kits (one kit folder or a whole team folder from another patch), replace,
 * disable and enable kits.
 */
final class KitsDialog extends JDialog {

	static final String OFF = "_off_";
	private static final double THUMB = 0.5, BIG = 2.2;

	private final OptionFile of;
	private final GdbAssets gdb;
	private final int kid;
	private final String team;
	private File teamDir;

	private final DefaultListModel<Kit> model = new DefaultListModel<Kit>();
	private final JList<Kit> list = new JList<Kit>(model);
	private final JLabel folderLab = new JLabel(" ");
	private final TeamSquadDialog.Picture mini = new TeamSquadDialog.Picture((int) (KitRender.W * BIG),
			(int) (KitRender.H * BIG));
	private final TeamSquadDialog.Picture full = new TeamSquadDialog.Picture(500, 500);
	private final JEditorPane info = new JEditorPane();
	private final JButton replaceBut = new JButton("Replace this kit...");
	private final JButton toggleBut = new JButton("Disable");
	private final JButton deleteBut = new JButton("Delete kit");
	private final JButton blankBut = new JButton("Create blank kit");
	private boolean changed;

	private static final ExecutorService POOL = Executors.newFixedThreadPool(2, new ThreadFactory() {
		public Thread newThread(Runnable r) {
			Thread t = new Thread(r, "kits-preview");
			t.setDaemon(true);
			return t;
		}
	});
	private static final Map<String, ImageIcon> THUMBS = Collections.synchronizedMap(new HashMap<String, ImageIcon>());

	static final class Kit {
		final String name; // folder name
		final File dir;
		final boolean off;
		final Map<String, String> cfg;
		final boolean tex;

		Kit(File d) {
			dir = d;
			name = d.getName();
			off = name.toLowerCase().startsWith(OFF);
			cfg = KitRender.config(d);
			tex = KitRender.partFile(KitRender.partDir(d, cfg, "shirt"), "shirt") != null;
		}

		String key() {
			return off ? name.substring(OFF.length()) : name;
		}

		public String toString() {
			return key() + " (" + label(key()) + ")";
		}
	}

	private KitsDialog(Window owner, OptionFile opf, int listIndex, String teamName) {
		super(owner, "Kits - " + teamName, ModalityType.APPLICATION_MODAL);
		of = opf;
		gdb = PatchConfig.get(of).gdb();
		kid = PatchConfig.kitId(listIndex);
		team = teamName;

		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new Cell());
		list.addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {
				if (!e.getValueIsAdjusting()) {
					showSelected();
				}
			}
		});
		JScrollPane ls = new JScrollPane(list);
		ls.setPreferredSize(new Dimension(250, 560));
		ls.getVerticalScrollBar().setUnitIncrement(30);

		JButton change = new JButton("Use another kit folder of the patch...");
		change.setToolTipText("Choose any team folder of GDB\\uni (with preview) for this team");
		change.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				chooseFolder();
			}
		});
		JPanel top = new JPanel(new BorderLayout(6, 0));
		top.add(folderLab, BorderLayout.CENTER);
		top.add(change, BorderLayout.EAST);

		JTabbedPane tabs = new JTabbedPane();
		JPanel miniPan = new JPanel(new BorderLayout());
		miniPan.add(mini, BorderLayout.CENTER);
		JLabel note = new JLabel("This is how the kitserver draws it on the strip selection screen", SwingConstants.CENTER);
		note.setFont(note.getFont().deriveFont(Font.PLAIN, 10f));
		miniPan.add(note, BorderLayout.SOUTH);
		tabs.addTab("In-game view", miniPan);
		tabs.addTab("Full texture", full);

		info.setContentType("text/html");
		info.setEditable(false);
		JScrollPane is = new JScrollPane(info);
		is.setPreferredSize(new Dimension(260, 400));

		JPanel centre = new JPanel(new BorderLayout(6, 0));
		centre.add(tabs, BorderLayout.CENTER);
		centre.add(is, BorderLayout.EAST);

		JButton imp = new JButton("Import kit(s)...");
		imp.setToolTipText("Brings a kit (folder pa, pb, ga...) or a whole team folder, from another patch or a download");
		imp.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				doImport(null);
			}
		});
		replaceBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				Kit k = list.getSelectedValue();
				if (k != null) {
					doImport(k);
				}
			}
		});
		toggleBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				toggle();
			}
		});
		deleteBut.setToolTipText("Permanently deletes the selected kit folder from disk");
		deleteBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				deleteSelectedKit();
			}
		});
		blankBut.setToolTipText("Creates a new all-white blank kit (all.png + config.txt) for player or goalkeeper");
		blankBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				createBlankKit();
			}
		});
		JButton exp = new JButton("Export kit(s)...");
		exp.setToolTipText("Copies this kit or all the kits of the team to a folder or a .zip, ready to import in another patch");
		exp.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				doExport();
			}
		});
		JButton open = new JButton("Open folder");
		open.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				Kit k = list.getSelectedValue();
				File d = k != null ? k.dir : teamDir;
				if (d != null) {
					try {
						Desktop.getDesktop().open(d);
					} catch (Exception ex) {
						JOptionPane.showMessageDialog(KitsDialog.this, d.getPath());
					}
				}
			}
		});
		JButton close = new JButton("Close");
		close.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setVisible(false);
			}
		});
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
		buttons.add(imp);
		buttons.add(blankBut);
		buttons.add(exp);
		buttons.add(replaceBut);
		buttons.add(toggleBut);
		buttons.add(deleteBut);
		buttons.add(open);
		buttons.add(close);

		JPanel main = new JPanel(new BorderLayout(6, 6));
		main.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		main.add(top, BorderLayout.NORTH);
		main.add(ls, BorderLayout.WEST);
		main.add(centre, BorderLayout.CENTER);
		main.add(buttons, BorderLayout.SOUTH);
		getContentPane().add(main);
		setDefaultCloseOperation(HIDE_ON_CLOSE);
		reload(null);
		pack();
		setLocationRelativeTo(owner);
	}

	/** Opens the kits window for a team of the Team tab. Returns true if something changed in the GDB. */
	static boolean open(Component parent, OptionFile of, int listIndex, String teamName) {
		if (!PatchConfig.get(of).gdb().ok()) {
			JOptionPane.showMessageDialog(parent, "The GDB folder of this patch was not found.\n"
					+ "Set it up in Tools > Folders of this patch.", "Kits", JOptionPane.WARNING_MESSAGE);
			return false;
		}
		Window w = parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
		KitsDialog d = new KitsDialog(w, of, listIndex, teamName);
		d.setVisible(true);
		d.dispose();
		return d.changed;
	}

	// ------------------------------------------------------------ list

	private void reload(String select) {
		String rel = gdb.mapped("uni", kid);
		teamDir = rel == null ? null : gdb.resolve("uni", rel);
		if (teamDir != null && !teamDir.isDirectory()) {
			folderLab.setText("<html>uni\\" + esc(rel) + " <font color='#c00000'>(the folder does not exist)</font></html>");
			teamDir = null;
		} else if (teamDir == null) {
			folderLab.setText("<html><font color='#c00000'>This team has no kits in GDB\\uni (it uses the option file ones).</font>"
					+ " Import kits or choose a folder.</html>");
		} else {
			folderLab.setText("<html>Folder: <b>GDB\\uni\\" + esc(rel) + "</b> &nbsp; (id " + kid + ")</html>");
		}
		model.clear();
		for (Kit k : kits(teamDir)) {
			model.addElement(k);
		}
		int idx = 0;
		for (int i = 0; select != null && i < model.size(); i++) {
			if (model.get(i).name.equalsIgnoreCase(select)) {
				idx = i;
			}
		}
		if (model.size() > 0) {
			list.setSelectedIndex(idx);
			list.ensureIndexIsVisible(idx);
		}
		showSelected();
	}

	/** Kits of a team folder: players (p*), goalkeepers (g*), then disabled ones; kserv order. */
	static List<Kit> kits(File dir) {
		List<Kit> p = new ArrayList<Kit>(), g = new ArrayList<Kit>(), off = new ArrayList<Kit>();
		File[] l = dir == null ? null : dir.listFiles();
		if (l != null) {
			Arrays.sort(l); // kserv keeps them in a std::map (byte order)
			for (File f : l) {
				if (!f.isDirectory()) {
					continue;
				}
				String n = f.getName().toLowerCase();
				if (n.startsWith(OFF)) {
					off.add(new Kit(f));
				} else if (n.startsWith("p")) {
					p.add(new Kit(f));
				} else if (n.startsWith("g")) {
					g.add(new Kit(f));
				}
			}
		}
		p.addAll(g);
		p.addAll(off);
		return p;
	}

	static String label(String key) {
		String k = key.toLowerCase();
		String base = k, var = "";
		int dash = k.indexOf('-');
		if (dash > 0) {
			base = k.substring(0, dash);
			var = " (variant " + k.substring(dash + 1) + ")";
		}
		boolean gk = base.startsWith("g");
		String what;
		if (base.length() == 2) {
			char c = base.charAt(1);
			int n = c - 'a' + 1;
			what = c == 'a' ? "Home" : c == 'b' ? "Away" : n + (n == 3 ? "rd" : "th");
		} else {
			what = base;
		}
		return (gk ? "Goalkeeper " + what.toLowerCase() : what) + var;
	}

	private void showSelected() {
		final Kit k = list.getSelectedValue();
		replaceBut.setEnabled(k != null);
		toggleBut.setEnabled(k != null);
		deleteBut.setEnabled(k != null);
		if (k == null) {
			mini.set(null, null);
			full.set(null, null);
			info.setText("<html><body style='font-family:sans-serif;font-size:10px'>"
					+ (teamDir == null ? "No kit folder." : "This folder has no kits (pa, pb, ga...).")
					+ "</body></html>");
			return;
		}
		toggleBut.setText(k.off ? "Enable" : "Disable");
		mini.set(null, null);
		full.set(null, null);
		POOL.submit(new Runnable() {
			public void run() {
				final BufferedImage m = KitRender.miniKit(gdb.dir(), k.dir, BIG);
				final BufferedImage t = KitRender.fullTexture(k.dir);
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (list.getSelectedValue() == k) {
							mini.set(m, null);
							full.set(t, null);
						}
					}
				});
			}
		});
		info.setText(describe(k));
		info.setCaretPosition(0);
	}

	private String describe(Kit k) {
		Map<String, String> c = k.cfg;
		StringBuilder s = new StringBuilder("<html><body style='font-family:sans-serif;font-size:9px'>");
		s.append("<div style='font-size:12px'><b>").append(esc(k.key())).append("</b> · ").append(esc(label(k.key())))
				.append("</div>");
		if (k.off) {
			s.append("<div><font color='#c00000'>Disabled: the kitserver does not use it</font></div>");
		}
		s.append("<table cellspacing=0 cellpadding=1>");
		row(s, "Description", c.get("description"));
		int m = KitRender.model(c);
		if (m >= 0) {
			String[] g = { "wide back", "narrow back", "PES6 with logo", "PES6" };
			row(s, "Model", m + "  (" + g[KitRender.templateType(gdb.dir(), m)] + ")");
		}
		row(s, "Collar", c.get("collar"));
		swatch(s, "Color radar", c.get("radar.color"));
		swatch(s, "Shorts colour", c.get("shorts.color"));
		row(s, "Name", join(c.get("name.location"), c.get("name.shape")));
		row(s, "Shirt number", c.get("shirt.number.location"));
		row(s, "Shorts number", c.get("shorts.number.location"));
		row(s, "Logo", c.get("logo.location"));
		row(s, "Shirt from", c.get("shirt.folder"));
		row(s, "Shorts from", c.get("shorts.folder"));
		row(s, "Socks from", c.get("socks.folder"));
		row(s, "Overlay", c.get("overlay"));
		row(s, "Mask", c.get("mask"));
		File tex = KitRender.partFile(KitRender.partDir(k.dir, c, "shirt"), "shirt");
		row(s, "Texture", tex == null ? "(not found)" : tex.getParentFile().getName() + "\\" + tex.getName());
		s.append("</table>");
		s.append("<div style='margin-top:6px'><font color='#555555'>Folder: ").append(esc(k.dir.getPath()))
				.append("</font></div></body></html>");
		return s.toString();
	}

	private static String join(String a, String b) {
		if (a == null) {
			return b;
		}
		return b == null ? a : a + ", " + b;
	}

	private static void row(StringBuilder s, String k, String v) {
		if (v == null || v.length() == 0) {
			return;
		}
		s.append("<tr><td><font color='#555555'>").append(k).append("</font></td><td><b>").append(esc(v))
				.append("</b></td></tr>");
	}

	private static void swatch(StringBuilder s, String k, String v) {
		Color c = KitRender.color(v);
		if (c == null) {
			row(s, k, v);
			return;
		}
		String hex = String.format("%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
		s.append("<tr><td><font color='#555555'>").append(k).append("</font></td><td><b>").append(esc(v))
				.append("</b> <font color='#").append(hex).append("'>&#9608;&#9608;</font></td></tr>");
	}

	static String esc(String t) {
		return t == null ? "" : t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private final class Cell extends JPanel implements ListCellRenderer<Kit> {
		private final JLabel pic = new JLabel();
		private final JLabel txt = new JLabel();

		Cell() {
			super(new BorderLayout(6, 0));
			setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
			pic.setPreferredSize(new Dimension((int) (KitRender.W * THUMB), (int) (KitRender.H * THUMB)));
			add(pic, BorderLayout.WEST);
			add(txt, BorderLayout.CENTER);
		}

		public Component getListCellRendererComponent(JList<? extends Kit> l, Kit k, int index, boolean sel,
				boolean focus) {
			pic.setIcon(thumb(k.dir, gdb.dir(), l));
			String d = k.cfg.get("description");
			txt.setText("<html><b>" + esc(k.key()) + "</b><br>" + esc(label(k.key()))
					+ (d != null && d.length() > 0 ? "<br><font color='#777777'>" + esc(d) + "</font>" : "")
					+ (k.off ? "<br><font color='#c00000'>disabled</font>" : "")
					+ (!k.tex ? "<br><font color='#c00000'>no texture (all.png)</font>" : "") + "</html>");
			setBackground(sel ? l.getSelectionBackground() : l.getBackground());
			txt.setForeground(sel ? l.getSelectionForeground() : l.getForeground());
			setOpaque(true);
			return this;
		}
	}

	/** Mini-kit thumbnail, rendered in the background; repaints the component when ready. */
	static ImageIcon thumb(final File kitDir, final File gdbDir, final Component repaint) {
		final String key = kitDir.getAbsolutePath() + "|" + kitDir.lastModified();
		ImageIcon ic = THUMBS.get(key);
		if (ic != null) {
			return ic.getIconWidth() > 1 ? ic : null;
		}
		THUMBS.put(key, new ImageIcon(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)));
		POOL.submit(new Runnable() {
			public void run() {
				BufferedImage b = KitRender.miniKit(gdbDir, kitDir, THUMB);
				THUMBS.put(key, new ImageIcon(b));
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						repaint.repaint();
					}
				});
			}
		});
		return null;
	}

	static void forget(File dir) {
		synchronized (THUMBS) {
			String p = dir.getAbsolutePath();
			THUMBS.keySet().removeIf(k -> k.startsWith(p));
		}
	}

	// ------------------------------------------------------------ change folder

	private void chooseFolder() {
		String rel = FolderPicker.pick(this, gdb, gdb.mapped("uni", kid), team);
		if (rel == null) {
			return;
		}
		try {
			String stamp = stamp();
			List<String> add = new ArrayList<String>();
			add.add(kid + ",\"" + rel + "\"");
			TeamTransfer.editMap(gdb, "uni", new HashSet<Integer>(Arrays.asList(kid)), kid, add, stamp);
			gdb.invalidate();
			changed = true;
			reload(null);
		} catch (IOException e) {
			error(e);
		}
	}

	// ------------------------------------------------------------ import

	private void doImport(Kit target) {
		JFileChooser fc = new JFileChooser(lastDir());
		fc.setDialogTitle(target == null ? "Choose a kit folder (pa, pb, ga...) or a team folder"
				: "Choose the folder of the kit that will replace " + target.key());
		fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		final JLabel pv = new JLabel("", SwingConstants.CENTER);
		pv.setPreferredSize(new Dimension((int) (KitRender.W * 1.2) + 8, (int) (KitRender.H * 1.2) + 8));
		fc.setAccessory(pv);
		fc.addPropertyChangeListener(JFileChooser.SELECTED_FILE_CHANGED_PROPERTY, new PropertyChangeListener() {
			public void propertyChange(PropertyChangeEvent e) {
				File f = (File) e.getNewValue();
				pv.setIcon(null);
				if (f == null) {
					return;
				}
				File k = KitRender.isKitDir(f) ? f : null;
				if (k == null) {
					List<Kit> ks = kits(f);
					k = ks.isEmpty() ? null : ks.get(0).dir;
				}
				if (k != null) {
					pv.setIcon(new ImageIcon(KitRender.miniKit(gdb.dir(), k, 1.2)));
				}
			}
		});
		if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) {
			return;
		}
		File src = fc.getSelectedFile();
		saveDir(src.getParentFile());
		try {
			if (KitRender.isKitDir(src)) {
				importOne(src, target);
			} else {
				List<Kit> ks = kits(src);
				List<Kit> active = new ArrayList<Kit>();
				for (Kit k : ks) {
					if (!k.off && KitRender.isKitDir(k.dir)) {
						active.add(k);
					}
				}
				if (active.isEmpty()) {
					JOptionPane.showMessageDialog(this, "In " + src.getName()
							+ " there is no kit (config.txt / all.png) nor folders pa, pb, ga...",
							"Import kits", JOptionPane.WARNING_MESSAGE);
					return;
				}
				if (target != null) {
					Kit pick = (Kit) JOptionPane.showInputDialog(this, "That folder has several kits. Which one replaces "
							+ target.key() + "?", "Import kit", JOptionPane.QUESTION_MESSAGE, null,
							active.toArray(), active.get(0));
					if (pick != null) {
						importOne(pick.dir, target);
					}
					return;
				}
				importTeam(src, active);
			}
		} catch (IOException e) {
			error(e);
		}
	}

	/** One kit folder: replace a kit or add it as a new one. */
	private void importOne(File src, Kit target) throws IOException {
		String stamp = stamp();
		boolean created = ensureTeamDir(stamp);
		String name;
		if (target != null) {
			name = target.key();
		} else {
			List<String> opts = new ArrayList<String>();
			String srcName = src.getName().toLowerCase();
			boolean gk = srcName.startsWith("g") || isGk(src);
			String np = nextFree('p'), ng = nextFree('g');
			opts.add("New player kit: " + np + " (" + label(np) + ")");
			opts.add("New goalkeeper kit: " + ng + " (" + label(ng) + ")");
			String def = gk ? opts.get(1) : opts.get(0);
			for (int i = 0; i < model.size(); i++) {
				Kit k = model.get(i);
				if (!k.off) {
					String o = "Replace " + k.key() + " (" + label(k.key()) + ")";
					opts.add(o);
					if (!created && k.key().equalsIgnoreCase(srcName)) {
						def = o;
					}
				}
			}
			JComboBox<String> box = new JComboBox<String>(opts.toArray(new String[0]));
			box.setSelectedItem(def);
			JPanel right = new JPanel(new BorderLayout(0, 6));
			right.add(new JLabel("<html>Kit to import:<br><b>" + esc(src.getPath()) + "</b><br><br>Where should it go?</html>"),
					BorderLayout.NORTH);
			JPanel bx = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
			bx.add(box);
			right.add(bx, BorderLayout.CENTER);
			JPanel p = new JPanel(new BorderLayout(10, 0));
			p.add(new JLabel(new ImageIcon(KitRender.miniKit(gdb.dir(), src, 1.0))), BorderLayout.WEST);
			p.add(right, BorderLayout.CENTER);
			if (JOptionPane.showConfirmDialog(this, p, "Import kit", JOptionPane.OK_CANCEL_OPTION,
					JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
				return;
			}
			int sel = box.getSelectedIndex();
			name = sel == 0 ? np : sel == 1 ? ng : ((String) box.getSelectedItem()).split(" ")[1];
		}
		String backup = putKit(src, name, stamp, true);
		changed = true;
		reload(name);
		JOptionPane.showMessageDialog(this, "Kit imported as " + name + " (" + label(name) + ")."
				+ (backup != null ? "\nThe previous one was disabled as " + backup + " (you can enable it again)." : "")
				+ "\nNo need to save the option file.", "Import kit", JOptionPane.INFORMATION_MESSAGE);
	}

	private static boolean isGk(File kitDir) {
		String d = KitRender.config(kitDir).get("description");
		return d != null && (d.toLowerCase().contains("gk") || d.toLowerCase().contains("keeper"));
	}

	/** A whole team folder: replace every kit or add them as extra kits. */
	private void importTeam(File src, List<Kit> srcKits) throws IOException {
		StringBuilder names = new StringBuilder();
		for (Kit k : srcKits) {
			names.append(names.length() > 0 ? ", " : "").append(k.key());
		}
		String[] opts = { "Replace all kits", "Add them as extra kits", "Cancel" };
		int r = JOptionPane.showOptionDialog(this, "<html>The folder <b>" + esc(src.getName()) + "</b> has "
				+ srcKits.size() + " kits: " + esc(names.toString()) + "<br><br>"
				+ "<b>Replace all</b>: the current kits of " + esc(team) + " are disabled (backup) and the new ones are copied.<br>"
				+ "<b>Add as extra</b>: they are added as pc, pd... / gc, gd... without touching the current ones.</html>",
				"Import kits of a team", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opts,
				opts[0]);
		if (r != 0 && r != 1) {
			return;
		}
		String stamp = stamp();
		ensureTeamDir(stamp);
		int n = 0;
		if (r == 0) {
			for (Kit k : kits(teamDir)) {
				if (!k.off) {
					disable(k.dir, stamp);
				}
			}
			for (Kit k : srcKits) {
				putKit(k.dir, k.key(), stamp, false); // same names: cross references stay valid
				n++;
			}
			// files at team level (e.g. masks used by the kits)
			File[] l = src.listFiles();
			for (int i = 0; l != null && i < l.length; i++) {
				if (l[i].isFile() && !new File(teamDir, l[i].getName()).exists()) {
					copy(l[i], new File(teamDir, l[i].getName()));
				}
			}
		} else {
			for (Kit k : srcKits) {
				String name = nextFree(k.key().toLowerCase().startsWith("g") ? 'g' : 'p');
				putKit(k.dir, name, stamp, true);
				n++;
			}
		}
		changed = true;
		reload(null);
		JOptionPane.showMessageDialog(this, n + " kits imported into GDB\\uni\\" + gdb.mapped("uni", kid)
				+ (r == 0 ? "\nThe previous ones were disabled (" + OFF + "...)." : "")
				+ "\nNo need to save the option file.", "Import kits", JOptionPane.INFORMATION_MESSAGE);
	}

	/** Creates and maps a kit folder for a team without one. Returns true if created. */
	private boolean ensureTeamDir(String stamp) throws IOException {
		if (teamDir != null) {
			return false;
		}
		String rel = "Imported\\" + kid + " " + TeamTransfer.ascii(team);
		File d = gdb.resolve("uni", rel);
		if (d == null) {
			throw new IOException("GDB\\uni not found");
		}
		d.mkdirs();
		List<String> add = new ArrayList<String>();
		add.add(kid + ",\"" + rel + "\"");
		TeamTransfer.editMap(gdb, "uni", new HashSet<Integer>(Arrays.asList(kid)), kid, add, stamp);
		gdb.invalidate();
		teamDir = d;
		changed = true;
		return true;
	}

	/**
	 * Copies a kit folder into the team as "name". An existing kit of that
	 * name is disabled first (returned). With flatten, shirt/shorts/socks
	 * taken from other folders of the source team are copied in as
	 * shirt.png / shorts.png / socks.png so the kit works on its own.
	 */
	private String putKit(File src, String name, String stamp, boolean flatten) throws IOException {
		String backup = null;
		File dest = GdbAssets.child(teamDir, name);
		if (dest != null) {
			if (sameDir(dest, src)) {
				return null;
			}
			backup = disable(dest, stamp);
		}
		dest = new File(teamDir, name);
		copyTree(src, dest, 0);
		Map<String, String> cfg = KitRender.config(src);
		File cfgFile = GdbAssets.childFile(dest, "config.txt");
		if (flatten && cfgFile != null) {
			List<String> drop = new ArrayList<String>();
			for (String part : new String[] { "shirt", "shorts", "socks" }) {
				String other = cfg.get(part + ".folder");
				if (other == null || other.trim().length() == 0) {
					continue;
				}
				File pd = KitRender.partDir(src, cfg, part);
				File tex = pd.equals(src) ? null : KitRender.partFile(pd, part);
				if (tex != null) {
					String ext = tex.getName().substring(tex.getName().lastIndexOf('.'));
					copy(tex, new File(dest, part + ext.toLowerCase()));
					drop.add(part + ".folder");
				} else if (!pd.equals(src)) {
					drop.add(part + ".folder");
				}
			}
			if (!drop.isEmpty()) {
				commentOut(cfgFile, drop);
			}
		}
		String mask = cfg.get("mask");
		if (mask != null && mask.length() > 0 && GdbAssets.childFile(dest, mask) == null) {
			File masks = GdbAssets.child(gdb.categoryDir("uni"), "masks");
			File have = masks == null ? null : GdbAssets.childFile(masks, mask);
			if (have == null) {
				File srcMask = GdbAssets.childFile(src.getParentFile(), mask);
				if (srcMask == null && src.getParentFile() != null && src.getParentFile().getParentFile() != null) {
					File sm = findMasks(src);
					srcMask = sm == null ? null : GdbAssets.childFile(sm, mask);
				}
				if (srcMask != null) {
					copy(srcMask, new File(dest, srcMask.getName()));
				}
			}
		}
		ensureKitPalettes(dest, cfg);
		KitsDialog.forget(dest);
		return backup;
	}

	/** Convert 32-bit RGBA font/number PNGs to 8-bit indexed PNG with tRNS so PES 6 kserv renders transparency cleanly. */
	private static void ensureKitPalettes(File dest, Map<String, String> cfg) {
		HashSet<String> names = new HashSet<String>(Arrays.asList("font.png", "num_back.png", "num_shorts.png"));
		for (Map.Entry<String, String> e : cfg.entrySet()) {
			String k = e.getKey();
			if ("numbers".equals(k) || "font".equals(k) || k.startsWith("shorts.num-pal")) {
				String v = e.getValue().trim().replace("\"", "");
				if (v.toLowerCase().endsWith(".png")) {
					names.add(v);
				}
			}
		}
		for (String name : names) {
			File f = GdbAssets.childFile(dest, name);
			if (f != null && f.isFile()) {
				try {
					ensureIndexedPng(f);
				} catch (IOException ignored) {
				}
			}
		}
		// Kitserver 6 requires 32-bit RGBA (or 8-bit indexed) for kit textures; 24-bit RGB renders black in-game
		for (String texName : new String[] { "all.png", "shirt.png", "shorts.png", "socks.png" }) {
			File f = GdbAssets.childFile(dest, texName);
			if (f != null && f.isFile()) {
				try {
					ensureRgbaPng(f);
				} catch (IOException ignored) {
				}
			}
		}
	}

	private static void ensureRgbaPng(File f) throws IOException {
		BufferedImage src = ImageIO.read(f);
		if (src == null || src.getColorModel().hasAlpha()) {
			return;
		}
		BufferedImage rgba = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g2 = rgba.createGraphics();
		g2.drawImage(src, 0, 0, null);
		g2.dispose();
		ImageIO.write(rgba, "png", f);
	}

	private static void ensureIndexedPng(File f) throws IOException {
		BufferedImage src = ImageIO.read(f);
		if (src == null || src.getColorModel() instanceof IndexColorModel) {
			return;
		}
		int w = src.getWidth();
		int h = src.getHeight();
		// Build a 256-entry palette: index 0 = transparent (0,0,0,0), 1..255 = quantized RGBA
		Map<Integer, Integer> colorToIdx = new HashMap<Integer, Integer>();
		byte[] r = new byte[256];
		byte[] g = new byte[256];
		byte[] b = new byte[256];
		byte[] a = new byte[256];
		int nextIdx = 1;
		byte[] pixels = new byte[w * h];

		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int argb = src.getRGB(x, y);
				int al = (argb >>> 24) & 0xFF;
				if (al < 24) {
					pixels[y * w + x] = 0;
					continue;
				}
				// Quantize slightly if >255 unique colors so palette never overflows
				int cr = (argb >>> 16) & 0xF8;
				int cg = (argb >>> 8) & 0xF8;
				int cb = argb & 0xF8;
				int ca = (al >= 240) ? 255 : (al & 0xE0);
				int key = (ca << 24) | (cr << 16) | (cg << 8) | cb;
				Integer idx = colorToIdx.get(key);
				if (idx == null) {
					if (nextIdx < 256) {
						idx = nextIdx++;
						colorToIdx.put(key, idx);
						r[idx] = (byte) ((argb >>> 16) & 0xFF);
						g[idx] = (byte) ((argb >>> 8) & 0xFF);
						b[idx] = (byte) (argb & 0xFF);
						a[idx] = (byte) al;
					} else {
						// Fallback: nearest existing palette color
						int best = 1;
						int bestDist = Integer.MAX_VALUE;
						int rr = (argb >>> 16) & 0xFF;
						int gg = (argb >>> 8) & 0xFF;
						int bb = argb & 0xFF;
						for (int k = 1; k < 256; k++) {
							int dr = (r[k] & 0xFF) - rr;
							int dg = (g[k] & 0xFF) - gg;
							int db = (b[k] & 0xFF) - bb;
							int d = dr * dr + dg * dg + db * db;
							if (d < bestDist) {
								bestDist = d;
								best = k;
							}
						}
						idx = best;
					}
				}
				pixels[y * w + x] = (byte) (idx & 0xFF);
			}
		}

		IndexColorModel icm = new IndexColorModel(8, Math.max(2, nextIdx), r, g, b, a);
		BufferedImage indexed = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_INDEXED, icm);
		indexed.getRaster().setDataElements(0, 0, w, h, pixels);
		ImageIO.write(indexed, "png", f);
	}

	private static File findMasks(File kitDir) {
		for (File d = kitDir.getParentFile(); d != null; d = d.getParentFile()) {
			File m = GdbAssets.child(d, "masks");
			if (m != null) {
				return m;
			}
			if (d.getName().equalsIgnoreCase("uni")) {
				return null;
			}
		}
		return null;
	}

	private static boolean sameDir(File a, File b) {
		try {
			return a.getCanonicalFile().equals(b.getCanonicalFile());
		} catch (IOException e) {
			return false;
		}
	}

	private static void commentOut(File cfg, List<String> keys) throws IOException {
		byte[] raw = GdbAssets.readAll(cfg);
		String t = GdbAssets.decode(raw);
		StringBuilder out = new StringBuilder();
		for (String line : t.split("\r?\n", -1)) {
			String k = line.contains("=") ? line.substring(0, line.indexOf('=')).trim().toLowerCase() : "";
			if (keys.contains(k) && !line.trim().startsWith("#")) {
				out.append("# ").append(line).append("   # imported: the texture is now in this folder\r\n");
			} else {
				out.append(line).append("\r\n");
			}
		}
		String s = out.toString();
		while (s.endsWith("\r\n\r\n")) {
			s = s.substring(0, s.length() - 2);
		}
		GdbAssets.writeLike(cfg, s, raw);
	}

	/** First free kit name pX / gX (letters a..z) in the team folder. */
	private String nextFree(char type) {
		for (char c = 'a'; c <= 'z'; c++) {
			String n = "" + type + c;
			if (teamDir == null || (GdbAssets.child(teamDir, n) == null && GdbAssets.child(teamDir, OFF + n) == null)) {
				return n;
			}
		}
		return type + "z-" + System.currentTimeMillis() % 1000;
	}

	// ------------------------------------------------------------ enable / disable

	private void toggle() {
		Kit k = list.getSelectedValue();
		if (k == null) {
			return;
		}
		try {
			if (k.off) {
				String key = k.key();
				int us = key.indexOf("_20");
				if (us > 0) {
					key = key.substring(0, us); // _off_pa_20261128-...
				}
				if (GdbAssets.child(teamDir, key) != null) {
					JOptionPane.showMessageDialog(this, "There is already a kit " + key
							+ ". Disable it first or use \"Replace this kit\".", "Kits", JOptionPane.WARNING_MESSAGE);
					return;
				}
				if (!k.dir.renameTo(new File(teamDir, key))) {
					throw new IOException("could not rename " + k.dir.getName());
				}
				changed = true;
				reload(key);
			} else {
				if (k.key().equalsIgnoreCase("pa") || k.key().equalsIgnoreCase("pb") || k.key().equalsIgnoreCase("ga")
						|| k.key().equalsIgnoreCase("gb")) {
					int r = JOptionPane.showConfirmDialog(this, k.key() + " is a main kit. If you disable it, "
							+ "the game will use the option file one for that strip.\nDisable anyway?", "Kits",
							JOptionPane.YES_NO_OPTION);
					if (r != JOptionPane.YES_OPTION) {
						return;
					}
				}
				String n = disable(k.dir, stamp());
				changed = true;
				reload(n);
			}
		} catch (IOException e) {
			error(e);
		}
	}

	/** Renames a kit folder to _off_<name> (kserv only reads p* and g* folders). */
	private String disable(File dir, String stamp) throws IOException {
		String n = OFF + dir.getName();
		if (new File(dir.getParentFile(), n).exists()) {
			n = n + "_" + stamp;
		}
		if (!dir.renameTo(new File(dir.getParentFile(), n))) {
			throw new IOException("could not rename " + dir.getPath() + " (is it open in another program?)");
		}
		KitsDialog.forget(dir);
		return n;
	}

	private void deleteSelectedKit() {
		Kit k = list.getSelectedValue();
		if (k == null || teamDir == null) {
			return;
		}
		int r = JOptionPane.showConfirmDialog(
				this,
				"Delete kit '" + k.dir.getName() + "' permanently from disk?\n" + k.dir.getPath(),
				"Delete kit",
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE);
		if (r != JOptionPane.YES_OPTION) {
			return;
		}
		try {
			deleteTree(k.dir);
			KitsDialog.forget(k.dir);
			changed = true;
			reload(null);
		} catch (Exception e) {
			error(new IOException("could not delete " + k.dir.getPath() + " (is it open in another program?)"));
		}
	}

	private void createBlankKit() {
		if (teamDir == null) {
			JOptionPane.showMessageDialog(this, "No team kit folder is selected.", "Create blank kit",
					JOptionPane.WARNING_MESSAGE);
			return;
		}
		Object[] options = { "Player (p*)", "Goalkeeper (g*)", "Cancel" };
		int choice = JOptionPane.showOptionDialog(
				this,
				"Is this blank kit for a Player or a Goalkeeper?",
				"Create blank kit",
				JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE,
				null,
				options,
				options[0]);
		if (choice != 0 && choice != 1) {
			return;
		}
		boolean isGk = (choice == 1);
		String prefix = isGk ? "g" : "p";
		String code = null;
		for (char c = 'a'; c <= 'z'; c++) {
			String cand = prefix + c;
			if (GdbAssets.child(teamDir, cand) == null) {
				code = cand;
				break;
			}
		}
		if (code == null) {
			JOptionPane.showMessageDialog(this, "No free kit slot (" + prefix + "a.." + prefix + "z) left.",
					"Create blank kit", JOptionPane.WARNING_MESSAGE);
			return;
		}
		File dest = new File(teamDir, code);
		try {
			if (!dest.exists() && !dest.mkdirs()) {
				throw new IOException("could not create " + dest.getPath());
			}
			BufferedImage white = new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_ARGB);
			java.awt.Graphics2D g2 = white.createGraphics();
			g2.setColor(new Color(255, 255, 255, 255));
			g2.fillRect(0, 0, 1024, 1024);
			g2.dispose();
			ImageIO.write(white, "png", new File(dest, "all.png"));

			String desc = (isGk ? "Blank Goalkeeper (" : "Blank Player (") + code + ")";
			String cfg = "# Blank kit created by PES Editor AIo\r\n"
					+ "description = \"" + desc + "\"\r\n"
					+ "model = 33\r\n"
					+ "collar = yes\r\n"
					+ "name.location = top\r\n"
					+ "name.shape = type1\r\n"
					+ "shirt.number.location = center\r\n"
					+ "shorts.number.location = left\r\n"
					+ "radar.color = FFFFFF\r\n"
					+ "shorts.color = FFFFFF\r\n";
			FileOutputStream out = new FileOutputStream(new File(dest, "config.txt"));
			try {
				out.write(cfg.getBytes("windows-1252"));
			} finally {
				out.close();
			}
			KitsDialog.forget(dest);
			changed = true;
			reload(code);
		} catch (IOException e) {
			error(e);
		}
	}

	// ------------------------------------------------------------ export

	private static File lastExportDir;

	/** Copies the selected kit or all the active kits to a folder or a .zip (self-contained). */
	private void doExport() {
		List<Kit> all = new ArrayList<Kit>();
		for (Kit k : kits(teamDir)) {
			if (!k.off) {
				all.add(k);
			}
		}
		if (all.isEmpty()) {
			JOptionPane.showMessageDialog(this, "This team has no kits to export.", "Export kits",
					JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		Kit sel = list.getSelectedValue();
		javax.swing.JRadioButton one = new javax.swing.JRadioButton(sel == null || sel.off ? "Only the selected kit"
				: "Only this kit: " + sel.toString());
		javax.swing.JRadioButton every = new javax.swing.JRadioButton("All the kits of the team (" + all.size() + ")");
		javax.swing.ButtonGroup bg = new javax.swing.ButtonGroup();
		bg.add(one);
		bg.add(every);
		one.setEnabled(sel != null && !sel.off);
		(one.isEnabled() ? one : every).setSelected(true);
		javax.swing.JRadioButton toZip = new javax.swing.JRadioButton("As a .zip file", true);
		javax.swing.JRadioButton toDir = new javax.swing.JRadioButton("As a folder");
		javax.swing.ButtonGroup bg2 = new javax.swing.ButtonGroup();
		bg2.add(toZip);
		bg2.add(toDir);
		JPanel p = new JPanel(new java.awt.GridLayout(0, 1, 2, 2));
		p.add(new JLabel("What to export:"));
		p.add(one);
		p.add(every);
		p.add(new JLabel(" "));
		p.add(toZip);
		p.add(toDir);
		p.add(new JLabel("<html><font color='#666666'>Parts taken from other folders and the mask are copied in, "
				+ "so the export works on its own<br>(import it with Import kit(s)... in any patch).</font></html>"));
		if (JOptionPane.showConfirmDialog(this, p, "Export kits - " + team, JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		List<Kit> what = new ArrayList<Kit>();
		if (one.isSelected()) {
			what.add(sel);
		} else {
			what.addAll(all);
		}
		String base = TeamTransfer.ascii(team).replaceAll("[\\\\/:*?\"<>|]", "_").trim();
		if (one.isSelected()) {
			base += " " + sel.key();
		}
		JFileChooser fc = new JFileChooser(lastExportDir);
		fc.setDialogTitle("Where to save the kits");
		if (toZip.isSelected()) {
			fc.setSelectedFile(new File(fc.getCurrentDirectory(), base + ".zip"));
			fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Zip file (*.zip)", "zip"));
		} else {
			fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		}
		if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File target = fc.getSelectedFile();
		lastExportDir = toZip.isSelected() ? target.getParentFile() : target;
		try {
			File tmp = null;
			File out;
			if (toZip.isSelected()) {
				if (!target.getName().toLowerCase().endsWith(".zip")) {
					target = new File(target.getParentFile(), target.getName() + ".zip");
				}
				if (target.exists() && JOptionPane.showConfirmDialog(this, target.getName() + " exists. Replace it?",
						"Export kits", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
					return;
				}
				tmp = java.nio.file.Files.createTempDirectory("kits").toFile();
				out = new File(tmp, base);
			} else {
				out = new File(target, base);
				for (int n = 2; out.exists(); n++) {
					out = new File(target, base + " (" + n + ")");
				}
			}
			int count = exportTo(what, out, one.isSelected());
			String where;
			if (tmp != null) {
				zip(out, target);
				deleteTree(tmp);
				where = target.getPath();
			} else {
				where = out.getPath();
			}
			JOptionPane.showMessageDialog(this, count + (count == 1 ? " kit exported to:\n" : " kits exported to:\n")
					+ where, "Export kits", JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException ex) {
			JOptionPane.showMessageDialog(this, "Could not export: " + ex.getMessage(), "Export kits",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	/**
	 * Copies kits into out: one kit = out is the kit folder; several = out is
	 * a team folder with pa, pb, ga... Parts that come from folders that are
	 * not exported, and the mask, are copied in. Returns the number of kits.
	 */
	int exportTo(List<Kit> what, File out, boolean single) throws IOException {
		java.util.Set<File> inside = new java.util.HashSet<File>();
		if (!single) {
			for (Kit k : what) {
				inside.add(k.dir.getCanonicalFile());
			}
		}
		for (Kit k : what) {
			File dest = single ? out : new File(out, k.name);
			copyTree(k.dir, dest, 0);
			File cfgFile = GdbAssets.childFile(dest, "config.txt");
			List<String> drop = new ArrayList<String>();
			for (String part : new String[] { "shirt", "shorts", "socks" }) {
				String other = k.cfg.get(part + ".folder");
				if (other == null || other.trim().length() == 0) {
					continue;
				}
				File pd = KitRender.partDir(k.dir, k.cfg, part);
				if (pd.equals(k.dir) || inside.contains(pd.getCanonicalFile())) {
					continue; // same kit, or another kit that goes in the export too
				}
				File tex = KitRender.partFile(pd, part);
				if (tex != null) {
					String ext = tex.getName().substring(tex.getName().lastIndexOf('.'));
					copy(tex, new File(dest, part + ext.toLowerCase()));
				}
				drop.add(part + ".folder");
			}
			if (cfgFile != null && !drop.isEmpty()) {
				commentOut(cfgFile, drop);
			}
			String mask = k.cfg.get("mask");
			if (mask != null && mask.length() > 0 && GdbAssets.childFile(dest, mask) == null) {
				File m = GdbAssets.childFile(k.dir.getParentFile(), mask);
				if (m == null) {
					File masks = gdb.categoryDir("uni") == null ? null
							: GdbAssets.child(gdb.categoryDir("uni"), "masks");
					m = masks == null ? null : GdbAssets.childFile(masks, mask);
				}
				if (m == null) {
					File sm = findMasks(k.dir);
					m = sm == null ? null : GdbAssets.childFile(sm, mask);
				}
				if (m != null) {
					copy(m, new File(dest, m.getName()));
				}
			}
		}
		return what.size();
	}

	private static void zip(File dir, File zipFile) throws IOException {
		java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new FileOutputStream(zipFile));
		try {
			zipAdd(z, dir, dir.getName() + "/");
		} finally {
			z.close();
		}
	}

	private static void zipAdd(java.util.zip.ZipOutputStream z, File f, String name) throws IOException {
		if (f.isDirectory()) {
			z.putNextEntry(new java.util.zip.ZipEntry(name));
			z.closeEntry();
			File[] l = f.listFiles();
			if (l != null) {
				Arrays.sort(l);
				for (File c : l) {
					zipAdd(z, c, name + c.getName() + (c.isDirectory() ? "/" : ""));
				}
			}
			return;
		}
		z.putNextEntry(new java.util.zip.ZipEntry(name));
		InputStream in = new FileInputStream(f);
		try {
			byte[] b = new byte[65536];
			int n;
			while ((n = in.read(b)) > 0) {
				z.write(b, 0, n);
			}
		} finally {
			in.close();
		}
		z.closeEntry();
	}

	private static void deleteTree(File f) {
		File[] l = f.listFiles();
		if (l != null) {
			for (File c : l) {
				deleteTree(c);
			}
		}
		f.delete();
	}

	// ------------------------------------------------------------ files

	private static void copyTree(File src, File dest, int depth) throws IOException {
		if (depth > 4) {
			return;
		}
		dest.mkdirs();
		File[] l = src.listFiles();
		for (int i = 0; l != null && i < l.length; i++) {
			File d = new File(dest, l[i].getName());
			if (l[i].isDirectory()) {
				copyTree(l[i], d, depth + 1);
			} else {
				copy(l[i], d);
			}
		}
	}

	static void copy(File src, File dest) throws IOException {
		dest.getParentFile().mkdirs();
		InputStream in = new FileInputStream(src);
		try {
			OutputStream o = new FileOutputStream(dest);
			try {
				byte[] b = new byte[65536];
				int n;
				while ((n = in.read(b)) > 0) {
					o.write(b, 0, n);
				}
			} finally {
				o.close();
			}
		} finally {
			in.close();
		}
		dest.setLastModified(System.currentTimeMillis());
	}

	private static String stamp() {
		return new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
	}

	private void error(Exception e) {
		JOptionPane.showMessageDialog(this, "Error: " + e.getMessage(), "Kits", JOptionPane.ERROR_MESSAGE);
	}

	private static final String FILE = "PES6_teams.properties";

	private static File lastDir() {
		Properties p = load();
		String d = p.getProperty("lastDir.uni");
		return d == null ? null : new File(d);
	}

	private static void saveDir(File d) {
		if (d == null) {
			return;
		}
		Properties p = load();
		p.setProperty("lastDir.uni", d.getAbsolutePath());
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

	// ------------------------------------------------------------ folder picker

	/** Every team folder of GDB/uni with its home mini-kit; returns the chosen map path or null. */
	static final class FolderPicker extends JDialog {
		private final GdbAssets gdb;
		private final List<String[]> all = new ArrayList<String[]>(); // {rel, used-by}
		private final DefaultListModel<String[]> model = new DefaultListModel<String[]>();
		private final JList<String[]> list = new JList<String[]>(model);
		private final JTextField search = new JTextField(18);
		private String result;

		private FolderPicker(Window owner, GdbAssets g, String current, String team) {
			super(owner, "Kit folder for " + team, ModalityType.APPLICATION_MODAL);
			gdb = g;
			Map<String, List<Integer>> used = new HashMap<String, List<Integer>>();
			for (String line : g.lines("uni")) {
				java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\s*(\\d+)\\s*,\\s*\"([^\"]*)\"")
						.matcher(line);
				if (m.find()) {
					String k = GdbAssets.norm(m.group(2));
					if (!used.containsKey(k)) {
						used.put(k, new ArrayList<Integer>());
					}
					used.get(k).add(Integer.parseInt(m.group(1)));
				}
			}
			File uni = g.categoryDir("uni");
			walk(uni, "", 0, used);
			list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
			list.setVisibleRowCount(-1);
			list.setFixedCellWidth(150);
			list.setFixedCellHeight((int) (KitRender.H * THUMB) + 44);
			list.setCellRenderer(new ListCellRenderer<String[]>() {
				private final JPanel p = new JPanel(new BorderLayout());
				private final JLabel pic = new JLabel("", SwingConstants.CENTER);
				private final JLabel txt = new JLabel("", SwingConstants.CENTER);
				{
					txt.setFont(txt.getFont().deriveFont(Font.PLAIN, 10f));
					p.add(pic, BorderLayout.CENTER);
					p.add(txt, BorderLayout.SOUTH);
					p.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
				}

				public Component getListCellRendererComponent(JList<? extends String[]> l, String[] v, int i,
						boolean sel, boolean f) {
					File d = gdb.resolve("uni", v[0]);
					List<Kit> ks = kits(d);
					pic.setIcon(ks.isEmpty() ? null : thumb(ks.get(0).dir, gdb.dir(), l));
					String n = v[0].substring(v[0].lastIndexOf('\\') + 1);
					txt.setText("<html><center>" + esc(n) + (v[1].length() > 0 ? "<br><font color='#777777'>id "
							+ v[1] + "</font>" : "<br><font color='#2a8a2a'>free</font>") + "</center></html>");
					p.setToolTipText(v[0] + " · " + ks.size() + " kits");
					p.setBackground(sel ? l.getSelectionBackground() : l.getBackground());
					txt.setForeground(sel ? l.getSelectionForeground() : l.getForeground());
					return p;
				}
			});
			list.addMouseListener(new MouseAdapter() {
				public void mouseClicked(MouseEvent e) {
					if (e.getClickCount() == 2 && list.getSelectedValue() != null) {
						result = list.getSelectedValue()[0];
						setVisible(false);
					}
				}
			});
			search.getDocument().addDocumentListener(new DocumentListener() {
				public void insertUpdate(DocumentEvent e) {
					filter(null);
				}

				public void removeUpdate(DocumentEvent e) {
					filter(null);
				}

				public void changedUpdate(DocumentEvent e) {
					filter(null);
				}
			});
			JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
			top.add(new JLabel("Search:"));
			top.add(search);
			top.add(new JLabel(all.size() + " team folders in GDB\\uni"));
			JScrollPane sc = new JScrollPane(list);
			sc.setPreferredSize(new Dimension(780, 520));
			sc.getVerticalScrollBar().setUnitIncrement(40);
			JButton ok = new JButton("Use this folder");
			ok.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					if (list.getSelectedValue() != null) {
						result = list.getSelectedValue()[0];
						setVisible(false);
					}
				}
			});
			JButton cancel = new JButton("Cancel");
			cancel.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					setVisible(false);
				}
			});
			JPanel bottom = new JPanel(new GridLayout(1, 0, 6, 0));
			JLabel hint = new JLabel("<html><font color='#555555'>If you choose a folder used by another team, "
					+ "both will share the same kits.</font></html>");
			JPanel bp = new JPanel(new FlowLayout(FlowLayout.RIGHT));
			bp.add(ok);
			bp.add(cancel);
			bottom.add(hint);
			bottom.add(bp);
			JPanel main = new JPanel(new BorderLayout(4, 4));
			main.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
			main.add(top, BorderLayout.NORTH);
			main.add(sc, BorderLayout.CENTER);
			main.add(bottom, BorderLayout.SOUTH);
			getContentPane().add(main);
			filter(current);
			pack();
			setLocationRelativeTo(owner);
		}

		private void walk(File dir, String rel, int depth, Map<String, List<Integer>> used) {
			File[] l = dir == null ? null : dir.listFiles();
			if (l == null || depth > 3) {
				return;
			}
			Arrays.sort(l);
			for (File f : l) {
				if (!f.isDirectory() || f.getName().equalsIgnoreCase("masks")) {
					continue;
				}
				String r = rel.length() == 0 ? f.getName() : rel + "\\" + f.getName();
				boolean team = false;
				for (Kit k : kits(f)) {
					if (!k.off && KitRender.isKitDir(k.dir)) {
						team = true;
						break;
					}
				}
				if (team) {
					List<Integer> u = used.get(GdbAssets.norm(r));
					StringBuilder s = new StringBuilder();
					for (int i = 0; u != null && i < u.size(); i++) {
						s.append(i > 0 ? ", " : "").append(u.get(i));
					}
					all.add(new String[] { r, s.toString() });
				} else {
					walk(f, r, depth + 1, used);
				}
			}
		}

		private void filter(String select) {
			String q = plain(search.getText());
			String keep = select != null ? select : (list.getSelectedValue() == null ? null : list.getSelectedValue()[0]);
			model.clear();
			int idx = -1;
			for (String[] v : all) {
				String p = plain(v[0] + " " + v[1]);
				boolean ok = true;
				for (String w : q.split("\\s+")) {
					if (w.length() > 0 && !p.contains(w)) {
						ok = false;
					}
				}
				if (ok) {
					if (keep != null && GdbAssets.norm(v[0]).equals(GdbAssets.norm(keep))) {
						idx = model.size();
					}
					model.addElement(v);
				}
			}
			if (idx >= 0) {
				list.setSelectedIndex(idx);
				final int fi = idx;
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						list.ensureIndexIsVisible(fi);
					}
				});
			}
		}

		private static String plain(String s) {
			return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
					.toLowerCase().replace('\\', ' ');
		}

		static String pick(Component parent, GdbAssets g, String current, String team) {
			Window w = parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
			FolderPicker d = new FolderPicker(w, g, current, team);
			d.setVisible(true);
			d.dispose();
			return d.result;
		}
	}
}
