package editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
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
import java.io.OutputStream;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.LinkedBlockingDeque;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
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
import javax.swing.filechooser.FileFilter;

/**
 * Boots picker for one player: every PNG in GDB\boots of the open patch with
 * thumbnails, brand filter and search, plus import of boots from another
 * patch (files or whole folders). Writes boots\map.txt (old line commented
 * out, backup made).
 */
final class BootsChooser extends JDialog {

	private static final int TW = 128, TH = 100;

	private final OptionFile of;
	private final GdbAssets gdb;
	private final int playerId;
	private final String player;

	private final List<String> all = new ArrayList<String>(); // map paths (backslashes)
	private Map<String, Integer> usage = new HashMap<String, Integer>();
	private final DefaultListModel<String> model = new DefaultListModel<String>();
	private final JList<String> list = new JList<String>(model);
	private final JTextField search = new JTextField(16);
	private final JComboBox<String> brand = new JComboBox<String>();
	private final TeamSquadDialog.Picture big = new TeamSquadDialog.Picture(320, 250);
	private final JLabel bigCap = new JLabel(" ", SwingConstants.CENTER);
	private final JLabel count = new JLabel(" ");
	private final JButton assign = new JButton("Asignar al jugador");
	private boolean changed;
	private boolean filling;

	private final Map<String, ImageIcon> thumbs = Collections.synchronizedMap(new HashMap<String, ImageIcon>());
	private final Set<String> queued = Collections.synchronizedSet(new HashSet<String>());
	private final LinkedBlockingDeque<String> queue = new LinkedBlockingDeque<String>();
	private volatile boolean open = true;

	private BootsChooser(Window owner, OptionFile opf, int id, String name) {
		super(owner, "Botines de " + name, ModalityType.APPLICATION_MODAL);
		of = opf;
		gdb = PatchConfig.get(of).gdb();
		playerId = id;
		player = name;

		list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
		list.setVisibleRowCount(-1);
		list.setFixedCellWidth(TW + 22);
		list.setFixedCellHeight(TH + 34);
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new Cell());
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
		JScrollPane sc = new JScrollPane(list);
		sc.setPreferredSize(new Dimension(660, 520));
		sc.getVerticalScrollBar().setUnitIncrement(TH / 2);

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
		brand.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (!filling) {
					filter(null);
				}
			}
		});
		JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		top.add(new JLabel("Marca / carpeta:"));
		top.add(brand);
		top.add(new JLabel("Buscar:"));
		top.add(search);
		top.add(count);

		bigCap.setFont(bigCap.getFont().deriveFont(Font.PLAIN, 11f));
		JPanel right = new JPanel(new BorderLayout(0, 4));
		right.setBorder(BorderFactory.createTitledBorder("Seleccionado"));
		right.add(big, BorderLayout.CENTER);
		right.add(bigCap, BorderLayout.SOUTH);
		right.setPreferredSize(new Dimension(340, 330));

		assign.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				doAssign();
			}
		});
		JButton imp = new JButton("Importar de otro parche...");
		imp.setToolTipText("Copia botines (.png) de otro parche o de una descarga a GDB\\boots de este parche. "
				+ "Puedes elegir varios archivos o carpetas enteras.");
		imp.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				doImport();
			}
		});
		JButton none = new JButton("Sin botines GDB");
		none.setToolTipText("Quita la línea del jugador en boots\\map.txt: usará los botines del juego");
		none.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				doRemove();
			}
		});
		JButton close = new JButton("Cerrar");
		close.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setVisible(false);
			}
		});
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
		buttons.add(imp);
		buttons.add(none);
		buttons.add(assign);
		buttons.add(close);

		JPanel main = new JPanel(new BorderLayout(6, 6));
		main.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
		main.add(top, BorderLayout.NORTH);
		main.add(sc, BorderLayout.CENTER);
		main.add(right, BorderLayout.EAST);
		main.add(buttons, BorderLayout.SOUTH);
		getContentPane().add(main);
		setDefaultCloseOperation(HIDE_ON_CLOSE);

		Thread t = new Thread(new Runnable() {
			public void run() {
				loader();
			}
		}, "boots-thumbs");
		t.setDaemon(true);
		t.start();

		scan();
		filter(gdb.mapped("boots", playerId));
		pack();
		setLocationRelativeTo(owner);
	}

	/** Opens the picker. Returns true if the player's boots changed. */
	static boolean pick(Component parent, OptionFile of, int id, String name) {
		GdbAssets g = PatchConfig.get(of).gdb();
		if (!g.ok()) {
			JOptionPane.showMessageDialog(parent, "No encuentro la carpeta GDB de este parche.\n"
					+ "Configúrala en Tools > Carpetas de este parche.", "Botines", JOptionPane.WARNING_MESSAGE);
			return false;
		}
		Window w = parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
		BootsChooser d = new BootsChooser(w, of, id, name);
		d.setVisible(true);
		d.open = false;
		d.queue.clear();
		d.queue.offerFirst("");
		d.dispose();
		return d.changed;
	}

	// ------------------------------------------------------------ list

	private void scan() {
		all.clear();
		File dir = gdb.categoryDir("boots");
		if (dir != null) {
			walk(dir, "", 0);
		}
		Collections.sort(all, new Comparator<String>() {
			public int compare(String a, String b) {
				return a.compareToIgnoreCase(b);
			}
		});
		usage = gdb.usage("boots");
		Set<String> brands = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
		for (String r : all) {
			int i = r.indexOf('\\');
			brands.add(i > 0 ? r.substring(0, i) : "(sueltos)");
		}
		Object sel = brand.getSelectedItem();
		filling = true;
		brand.removeAllItems();
		brand.addItem("Todas (" + all.size() + ")");
		for (String b : brands) {
			brand.addItem(b);
		}
		if (sel != null && !sel.toString().startsWith("Todas")) {
			brand.setSelectedItem(sel);
		}
		filling = false;
	}

	private void walk(File dir, String rel, int depth) {
		String[] l = dir.list();
		if (l == null || depth > 8) {
			return;
		}
		Arrays.sort(l, String.CASE_INSENSITIVE_ORDER);
		for (String n : l) {
			File f = new File(dir, n);
			String r = rel.length() == 0 ? n : rel + "\\" + n;
			if (f.isDirectory()) {
				walk(f, r, depth + 1);
			} else if (n.toLowerCase().endsWith(".png")) {
				all.add(r);
			}
		}
	}

	/** Re-filters the list and selects keep (a map path) if given, else the current selection. */
	private void filter(String keep) {
		String want = keep != null ? keep : list.getSelectedValue();
		String q = plain(search.getText());
		String b = brand.getSelectedIndex() <= 0 ? null : (String) brand.getSelectedItem();
		queue.clear();
		queued.clear();
		model.clear();
		List<String> show = new ArrayList<String>();
		for (String r : all) {
			if (b != null) {
				int i = r.indexOf('\\');
				String rb = i > 0 ? r.substring(0, i) : "(sueltos)";
				if (!rb.equalsIgnoreCase(b)) {
					continue;
				}
			}
			if (q.length() > 0) {
				String p = plain(r);
				boolean ok = true;
				for (String w : q.split("\\s+")) {
					if (w.length() > 0 && !p.contains(w)) {
						ok = false;
						break;
					}
				}
				if (!ok) {
					continue;
				}
			}
			show.add(r);
		}
		for (String r : show) {
			model.addElement(r);
		}
		count.setText(show.size() + " botines");
		int idx = -1;
		if (want != null) {
			String nw = GdbAssets.norm(want);
			for (int i = 0; i < show.size(); i++) {
				if (GdbAssets.norm(show.get(i)).equals(nw)) {
					idx = i;
					break;
				}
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
		} else {
			list.clearSelection();
		}
		showSelected();
	}

	private static String plain(String s) {
		String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		return n.toLowerCase().replace('\\', ' ').trim();
	}

	private void showSelected() {
		String r = list.getSelectedValue();
		String cur = gdb.mapped("boots", playerId);
		assign.setEnabled(r != null);
		if (r == null) {
			big.set(null, null);
			bigCap.setText("<html><center>Actual: " + (cur == null ? "botines del juego" : esc(cur))
					+ "</center></html>");
			return;
		}
		BufferedImage img = null;
		try {
			img = ImageIO.read(gdb.resolve("boots", r));
		} catch (Exception e) {
			img = null;
		}
		big.set(img == null ? null : BootRender.render(img), null);
		Integer u = usage.get(GdbAssets.norm(r));
		boolean mine = cur != null && GdbAssets.norm(cur).equals(GdbAssets.norm(r));
		bigCap.setText("<html><center>" + esc(r) + "<br>" + (img == null ? "(no se pudo leer) " : img.getWidth() + "x"
				+ img.getHeight() + " &nbsp; ") + "usado por " + (u == null ? 0 : u) + " jugador(es)"
				+ (mine ? "<br><b>(los que usa ahora)</b>" : "") + "</center></html>");
	}

	private static String esc(String t) {
		return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	// ------------------------------------------------------------ actions

	private void doAssign() {
		String r = list.getSelectedValue();
		if (r == null) {
			return;
		}
		try {
			String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
			List<String> add = new ArrayList<String>();
			add.add(playerId + ",\"" + r + "\"\t\t\t# " + TeamTransfer.ascii(player));
			TeamTransfer.editMap(gdb, "boots", new HashSet<Integer>(Arrays.asList(playerId)), playerId, add, stamp);
			gdb.invalidate();
			changed = true;
			setVisible(false);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "No se pudo escribir boots\\map.txt: " + e.getMessage(), "Botines",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private void doRemove() {
		if (gdb.mapped("boots", playerId) == null) {
			JOptionPane.showMessageDialog(this, player + " ya usa los botines del juego.", "Botines",
					JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		try {
			String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
			TeamTransfer.editMap(gdb, "boots", new HashSet<Integer>(Arrays.asList(playerId)), playerId, null, stamp);
			gdb.invalidate();
			changed = true;
			setVisible(false);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "No se pudo escribir boots\\map.txt: " + e.getMessage(), "Botines",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private void doImport() {
		JFileChooser fc = new JFileChooser(lastDir());
		fc.setDialogTitle("Importar botines de otro parche (archivos .png o carpetas)");
		fc.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
		fc.setMultiSelectionEnabled(true);
		fc.setFileFilter(new FileFilter() {
			public boolean accept(File f) {
				return f.isDirectory() || f.getName().toLowerCase().endsWith(".png");
			}

			public String getDescription() {
				return "Botines (*.png) y carpetas";
			}
		});
		final FaceImport.Preview pv = new FaceImport.Preview();
		fc.setAccessory(pv);
		fc.addPropertyChangeListener(JFileChooser.SELECTED_FILE_CHANGED_PROPERTY,
				new java.beans.PropertyChangeListener() {
					public void propertyChange(java.beans.PropertyChangeEvent e) {
						pv.show((File) e.getNewValue());
					}
				});
		if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File[] sel = fc.getSelectedFiles();
		if (sel == null || sel.length == 0) {
			sel = fc.getSelectedFile() == null ? new File[0] : new File[] { fc.getSelectedFile() };
		}
		if (sel.length == 0) {
			return;
		}
		saveDir(sel[0].isDirectory() ? sel[0] : sel[0].getParentFile());
		try {
			Result res = importFiles(gdb, Arrays.asList(sel));
			scan();
			if (res.paths.isEmpty()) {
				JOptionPane.showMessageDialog(this, "No encontré archivos .png en lo que elegiste.", "Botines",
						JOptionPane.WARNING_MESSAGE);
				return;
			}
			search.setText("");
			brand.setSelectedIndex(0);
			filter(res.paths.get(0));
			JOptionPane.showMessageDialog(this, res.copied + " botines copiados, " + res.same
					+ " ya estaban en este parche.\n" + "Quedan en GDB\\boots\\" + firstFolder(res.paths.get(0))
					+ "\n\nAhora elige uno y pulsa \"Asignar al jugador\".", "Botines",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "Error al copiar: " + e.getMessage(), "Botines",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private static String firstFolder(String rel) {
		int i = rel.lastIndexOf('\\');
		return i > 0 ? rel.substring(0, i) : "";
	}

	static final class Result {
		final List<String> paths = new ArrayList<String>();
		int copied, same;
	}

	/**
	 * Copies the PNGs (folders are walked) into GDB\boots. The path below an
	 * other patch's "boots" folder is kept (brand\model\name.png); loose files
	 * go to Importados\. Identical files already present are reused.
	 */
	static Result importFiles(GdbAssets gdb, List<File> picked) throws IOException {
		Result res = new Result();
		File catDir = gdb.categoryDir("boots");
		if (catDir == null) {
			catDir = new File(gdb.dir(), "boots");
			catDir.mkdirs();
		}
		Set<File> files = new LinkedHashSet<File>();
		for (File f : picked) {
			collect(f, files, 0);
		}
		for (File f : files) {
			String in = FaceImport.inside(catDir, f);
			if (in != null) { // already in this patch
				res.paths.add(in);
				res.same++;
				continue;
			}
			String rel = relBelowBoots(f);
			byte[] data = GdbAssets.readAll(f);
			String done = null;
			File same = gdb.resolve("boots", rel);
			if (same.isFile() && Arrays.equals(GdbAssets.readAll(same), data)) {
				done = rel;
				res.same++;
			} else {
				String safe = TeamTransfer.asciiPath(rel.replace('\\', '/'));
				String base = safe.substring(0, safe.length() - 4);
				for (int n = 1; n < 100 && done == null; n++) {
					String cand = base + (n == 1 ? "" : " (" + n + ")") + ".png";
					File d = gdb.resolve("boots", cand);
					if (!d.exists()) {
						d.getParentFile().mkdirs();
						OutputStream o = new FileOutputStream(d);
						try {
							o.write(data);
						} finally {
							o.close();
						}
						done = cand;
						res.copied++;
					} else if (d.isFile() && Arrays.equals(GdbAssets.readAll(d), data)) {
						done = cand;
						res.same++;
					}
				}
				if (done == null) {
					throw new IOException("demasiadas copias de " + rel);
				}
			}
			res.paths.add(done);
		}
		return res;
	}

	private static void collect(File f, Set<File> out, int depth) {
		if (f.isDirectory()) {
			if (depth > 8) {
				return;
			}
			File[] l = f.listFiles();
			if (l == null) {
				return;
			}
			Arrays.sort(l);
			for (File k : l) {
				collect(k, out, depth + 1);
			}
		} else if (f.isFile() && f.getName().toLowerCase().endsWith(".png")) {
			out.add(f);
		}
	}

	/** "Nike\Mercurial\x.png" for ...\GDB\boots\Nike\Mercurial\x.png, else "Importados\x.png". */
	static String relBelowBoots(File f) {
		String p = f.getAbsolutePath().replace('/', '\\');
		int k = p.toLowerCase().lastIndexOf("\\boots\\");
		if (k >= 0) {
			return p.substring(k + 7);
		}
		File parent = f.getParentFile();
		String folder = parent == null ? "" : parent.getName();
		return "Importados\\" + (folder.length() > 0 ? folder + "\\" : "") + f.getName();
	}

	// ------------------------------------------------------------ thumbnails

	private void loader() {
		while (open) {
			String r;
			try {
				r = queue.takeFirst();
			} catch (InterruptedException e) {
				return;
			}
			if (!open) {
				return;
			}
			if (r.length() == 0 || thumbs.containsKey(r)) {
				continue;
			}
			ImageIcon ic = null;
			try {
				BufferedImage src = ImageIO.read(gdb.resolve("boots", r));
				if (src != null) {
					ic = new ImageIcon(scale(BootRender.render(src), TW, TH));
				}
			} catch (Exception e) {
				ic = null;
			}
			thumbs.put(r, ic == null ? new ImageIcon(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)) : ic);
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					list.repaint();
				}
			});
		}
	}

	static BufferedImage scale(BufferedImage src, int w, int h) {
		double k = Math.min(w / (double) src.getWidth(), h / (double) src.getHeight());
		int sw = Math.max(1, (int) (src.getWidth() * k)), sh = Math.max(1, (int) (src.getHeight() * k));
		BufferedImage out = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(src.getScaledInstance(sw, sh, Image.SCALE_SMOOTH), 0, 0, null);
		g.dispose();
		return out;
	}

	private ImageIcon thumb(String r) {
		ImageIcon ic = thumbs.get(r);
		if (ic == null && queued.add(r)) {
			queue.offerFirst(r); // last painted first: the visible cells load first
		}
		return ic;
	}

	private final class Cell extends JPanel implements ListCellRenderer<String> {
		private final JLabel pic = new JLabel("", SwingConstants.CENTER);
		private final JLabel txt = new JLabel("", SwingConstants.CENTER);

		Cell() {
			super(new BorderLayout());
			setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
			pic.setPreferredSize(new Dimension(TW, TH));
			txt.setFont(txt.getFont().deriveFont(Font.PLAIN, 10f));
			add(pic, BorderLayout.CENTER);
			add(txt, BorderLayout.SOUTH);
		}

		public Component getListCellRendererComponent(JList<? extends String> l, String r, int index,
				boolean selected, boolean focus) {
			ImageIcon ic = thumb(r);
			pic.setIcon(ic);
			pic.setText(ic == null ? "..." : "");
			String n = r.substring(r.lastIndexOf('\\') + 1);
			n = n.substring(0, n.length() - 4);
			txt.setText("<html><center>" + esc(n.length() > 34 ? n.substring(0, 32) + "…" : n) + "</center></html>");
			Integer u = usage.get(GdbAssets.norm(r));
			setToolTipText(r + "  ·  usado por " + (u == null ? 0 : u) + " jugador(es)");
			setBackground(selected ? l.getSelectionBackground() : l.getBackground());
			txt.setForeground(selected ? l.getSelectionForeground() : l.getForeground());
			setOpaque(true);
			return this;
		}
	}

	// ------------------------------------------------------------ last folder

	private static final String FILE = "PES6_teams.properties";

	private static File lastDir() {
		Properties p = new Properties();
		try {
			FileInputStream in = new FileInputStream(FILE);
			try {
				p.load(in);
			} finally {
				in.close();
			}
		} catch (IOException e) {
			return null;
		}
		String d = p.getProperty("lastDir.boots");
		return d == null ? null : new File(d);
	}

	private static void saveDir(File d) {
		if (d == null) {
			return;
		}
		Properties p = new Properties();
		try {
			FileInputStream in = new FileInputStream(FILE);
			try {
				p.load(in);
			} finally {
				in.close();
			}
		} catch (IOException e) {
			// none yet
		}
		p.setProperty("lastDir.boots", d.getAbsolutePath());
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
}
