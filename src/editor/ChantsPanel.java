package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Chants tab: which crowd songs each team has (a table in PES6.exe), listen
 * to them, give a team the chant of another, import new ones (ADX, put in
 * as afs2fs files) and take imported ones away again.
 */
public class ChantsPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private final OptionFile of;
	private final JList list = new JList();
	private final List<Object> rows = new ArrayList<Object>();
	private final java.util.Map<LeagueGroups.Group, String> groupNames = new java.util.HashMap<LeagueGroups.Group, String>();
	private final JLabel status = new JLabel(" ");
	private final JLabel title = new JLabel(" ");
	private final JLabel info = new JLabel(" ");
	private final JPanel partsBox = new JPanel(new GridBagLayout());
	private final JButton copyBut = new JButton("Use the chant of another team...");
	private final JButton importBut = new JButton("Import chant (ADX)...");
	private final JButton exportBut = new JButton("Save chant as ADX...");
	private final JButton restoreBut = new JButton("Remove imported sounds");
	private final JButton stopBut = new JButton("Stop");
	private ChantTable table;
	private String[] clubs = new String[0];
	private boolean loading;

	public ChantsPanel(OptionFile of) {
		super(new BorderLayout(6, 6));
		this.of = of;
		setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			public Component getListCellRendererComponent(JList l, Object v, int idx, boolean sel, boolean foc) {
				if (v instanceof LeagueGroups.Group) {
					String n = groupNames.get(v);
					JLabel c = (JLabel) super.getListCellRendererComponent(l, " " + (n == null ? "" : n), idx, sel,
							foc);
					c.setFont(c.getFont().deriveFont(Font.BOLD));
					if (!sel) {
						c.setBackground(new Color(0x2E, 0x4A, 0x7A));
						c.setForeground(Color.WHITE);
					}
					return c;
				}
				int t = ((Integer) v).intValue();
				return super.getListCellRendererComponent(l, "     " + rowText(t), idx, sel, foc);
			}
		});
		list.addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {
				if (!e.getValueIsAdjusting() && !loading) {
					showTeam();
				}
			}
		});
		JScrollPane sp = new JScrollPane(list);
		sp.setPreferredSize(new Dimension(255, 500));
		add(sp, BorderLayout.WEST);

		JPanel right = new JPanel(new BorderLayout(4, 8));
		JPanel head = new JPanel(new BorderLayout());
		title.setFont(title.getFont().deriveFont(Font.BOLD, 15f));
		head.add(title, BorderLayout.NORTH);
		head.add(info, BorderLayout.CENTER);
		right.add(head, BorderLayout.NORTH);
		partsBox.setBorder(BorderFactory.createTitledBorder("Sounds of the chant"));
		right.add(partsBox, BorderLayout.CENTER);

		JPanel buttons = new JPanel(new java.awt.GridLayout(0, 1, 4, 4));
		buttons.add(copyBut);
		buttons.add(importBut);
		buttons.add(exportBut);
		buttons.add(restoreBut);
		JLabel note = new JLabel("<html><div style='width:420px'><font color='#666666'>Changes are written to PES6.exe and to the afs2fs folder"
				+ " right away (with backups). Close the game first. The option file is not involved.</font></div></html>");
		buttons.add(note);
		right.add(buttons, BorderLayout.SOUTH);
		add(right, BorderLayout.CENTER);
		add(status, BorderLayout.SOUTH);
		setPreferredSize(new Dimension(780, 560));

		copyBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				copyFromTeam();
			}
		});
		importBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				importAdx();
			}
		});
		exportBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				exportAdx();
			}
		});
		restoreBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				restore();
			}
		});
		stopBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				Adx.stopPlaying();
			}
		});
		// PES6.exe may have changed in another tab (club swaps): read it again when shown
		addHierarchyListener(new HierarchyListener() {
			public void hierarchyChanged(HierarchyEvent e) {
				if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
					if (isShowing()) {
						refresh();
					} else {
						Adx.stopPlaying();
					}
				}
			}
		});
		showTeam();
	}

	/** Reads PES6.exe and the archives again and rebuilds the list. */
	public void refresh() {
		if (of.fileName == null) {
			return;
		}
		Object keep = list.getSelectedValue();
		loading = true;
		try {
			table = ChantTable.of(of);
			GameSounds.forget();
			clubs = Clubs.getNames(of);
			rows.clear();
			groupNames.clear();
			for (LeagueGroups.Group g : LeagueGroups.all(of)) {
				rows.add(g);
				groupNames.put(g, LeagueGroups.name(of, g));
				for (int t = g.from; t <= g.to; t++) {
					rows.add(Integer.valueOf(t));
				}
			}
			list.setListData(rows.toArray());
			if (keep != null && rows.contains(keep)) {
				list.setSelectedValue(keep, true);
			}
		} finally {
			loading = false;
		}
		if (!table.ok()) {
			status.setText(table.problem);
		} else {
			StringBuilder b = new StringBuilder("Chant table: ").append(table.exe.getName());
			for (int n = 0; n <= 2; n += 2) {
				AfsArchive a = GameSounds.archive(of, n);
				b.append("   ·   ").append(a != null && a.ok() ? a.file.getName() + " (" + a.count() + " sounds)"
						: (n == 0 ? "0_sound.afs" : "language sound archive") + " not found");
			}
			status.setText(b.toString());
		}
		showTeam();
	}

	private String teamName(int t) {
		if (t < Clubs.total) {
			return t < clubs.length ? clubs[t] : "?";
		}
		return TeamNames.national(of, t - Clubs.total);
	}

	private String rowText(int t) {
		String n = teamName(t);
		if (table == null || !table.ok()) {
			return n;
		}
		int r = table.get(PatchConfig.kitId(t));
		if (!ChantTable.plausible(r)) {
			return n + "   (no chant)";
		}
		int users = table.users(r).size();
		return n + "   " + shortRef(r) + (users > 1 ? "  ×" + users : "");
	}

	private String shortRef(int r) {
		String d = GameSounds.describe(of, r);
		return d.replace(".afs", "");
	}

	private int selectedTeam() {
		Object v = list.getSelectedValue();
		return v instanceof Integer ? ((Integer) v).intValue() : -1;
	}

	private void showTeam() {
		partsBox.removeAll();
		int t = selectedTeam();
		boolean ok = table != null && table.ok() && t >= 0;
		copyBut.setEnabled(ok);
		importBut.setEnabled(ok);
		exportBut.setEnabled(false);
		restoreBut.setEnabled(false);
		if (!ok) {
			title.setText(table != null && !table.ok() ? "Chants" : "Choose a team");
			info.setText(table != null && !table.ok() ? "<html><div style='width:420px'>" + KitsDialog.esc(table.problem) + "</div></html>"
					: "<html>Each team has a chant: five crowd songs the game plays during the match.<br>"
							+ "Which one is a table in PES6.exe; the sounds are in the AFS archives.</html>");
			partsBox.revalidate();
			partsBox.repaint();
			return;
		}
		int id = PatchConfig.kitId(t);
		int r = table.get(id);
		title.setText(teamName(t));
		if (!ChantTable.plausible(r)) {
			info.setText("This team has no chant (value " + r + " in PES6.exe).");
			partsBox.revalidate();
			partsBox.repaint();
			return;
		}
		StringBuilder h = new StringBuilder("<html><div style='width:420px'>Chant <b>").append(KitsDialog.esc(GameSounds.describe(of, r)))
				.append("</b> to #").append(GameSounds.entryOf(r) + ChantTable.PARTS - 1).append("<br>");
		String others = Chants.teamNames(of, table, r, id, 8);
		h.append(others.length() == 0 ? "Only this team uses it."
				: "Shared with: " + KitsDialog.esc(others) + ".");
		boolean repl = Chants.replaced(of, r);
		if (repl) {
			h.append("<br><font color='#a05000'>Has imported sounds (afs2fs files).</font>");
		}
		info.setText(h.append("</div></html>").toString());
		restoreBut.setEnabled(repl);

		AfsArchive a = GameSounds.archive(of, GameSounds.archiveOf(r));
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(2, 4, 2, 4);
		c.anchor = GridBagConstraints.WEST;
		int playable = 0;
		for (int i = 0; i < ChantTable.PARTS; i++) {
			final int entry = GameSounds.entryOf(r) + i;
			c.gridy = i;
			c.gridx = 0;
			partsBox.add(new JLabel("Song " + (i + 1)), c);
			c.gridx = 1;
			JButton play = new JButton("Play");
			JButton exp = new JButton("Export...");
			JButton imp = new JButton("Import...");
			JButton del = new JButton("Delete");
			exp.setToolTipText("Save this song as an ADX file");
			for (JButton b : new JButton[] { play, exp, imp, del }) {
				b.setMargin(new Insets(2, 6, 2, 6));
			}
			imp.setToolTipText("Replace this song with an ADX file");
			partsBox.add(play, c);
			c.gridx = 2;
			partsBox.add(exp, c);
			c.gridx = 3;
			partsBox.add(imp, c);
			c.gridx = 4;
			partsBox.add(del, c);
			c.gridx = 5;
			final int song = i;
			imp.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					replaceSong(song);
				}
			});
			del.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					deleteSong(song);
				}
			});
			exp.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					exportSong(song);
				}
			});
			boolean archiveOk = a != null && a.ok() && entry < a.count();
			imp.setEnabled(archiveOk);
			del.setEnabled(false);
			String what;
			if (a == null || !a.ok()) {
				what = "archive not found";
				play.setEnabled(false);
			} else if (entry >= a.count()) {
				what = "not in " + a.file.getName();
				play.setEnabled(false);
			} else if (GameSounds.silent(a.size(entry))) {
				what = "no sound (empty entry)";
				play.setEnabled(false);
			} else {
				what = "#" + entry;
				try {
					Adx x = Adx.header(head(a, entry));
					what += x == null ? "  (not ADX)" : x.seconds() < 0.5 ? "  silenced" : "  "
							+ x.describe().replace(" Hz", "Hz");
					play.setEnabled(x != null);
					if (x != null) {
						playable++;
					}
				} catch (IOException e) {
					what += "  (" + e.getMessage() + ")";
					play.setEnabled(false);
				}
				if (a.overrideFile(entry) != null) {
					what += "  [imported]";
				}
			}
			exp.setEnabled(play.isEnabled());
			if (archiveOk) {
				boolean imported = a.overrideFile(entry) != null;
				del.setEnabled(play.isEnabled() || imported);
				del.setToolTipText(imported ? "Take the imported song away (the patch's own one plays again)"
						: "Silence this song");
			}
			final AfsArchive fa = a;
			play.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					try {
						Adx.play(fa.read(entry));
					} catch (IOException ex) {
						JOptionPane.showMessageDialog(ChantsPanel.this, ex.getMessage(), "Play",
								JOptionPane.WARNING_MESSAGE);
					}
				}
			});
			partsBox.add(new JLabel(what), c);
		}
		c.gridy = ChantTable.PARTS;
		c.gridx = 1;
		partsBox.add(stopBut, c);
		c.gridy = ChantTable.PARTS + 1;
		c.gridx = 6;
		c.weightx = 1;
		c.weighty = 1;
		partsBox.add(new JLabel(""), c);
		exportBut.setEnabled(playable > 0);
		partsBox.revalidate();
		partsBox.repaint();
	}

	private static byte[] head(AfsArchive a, int entry) throws IOException {
		return a.readHead(entry, 64);
	}

	// ------------------------------------------------------------ actions

	private void copyFromTeam() {
		final int t = selectedTeam();
		if (t < 0) {
			return;
		}
		List<String> labels = new ArrayList<String>();
		final List<Integer> teams = new ArrayList<Integer>();
		for (Object o : rows) {
			if (o instanceof Integer && ((Integer) o).intValue() != t) {
				int u = ((Integer) o).intValue();
				int r = table.get(PatchConfig.kitId(u));
				if (ChantTable.plausible(r)) {
					teams.add(Integer.valueOf(u));
					labels.add(teamName(u) + "   (" + shortRef(r) + ")");
				}
			}
		}
		final JList pick = new JList(labels.toArray());
		pick.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		JScrollPane sp = new JScrollPane(pick);
		sp.setPreferredSize(new Dimension(360, 360));
		JButton listen = new JButton("Listen to its first song");
		listen.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int i = pick.getSelectedIndex();
				if (i >= 0) {
					byte[][] p = Chants.read(of, table.get(PatchConfig.kitId(teams.get(i))));
					for (byte[] b : p) {
						if (b != null) {
							try {
								Adx.play(b);
							} catch (IOException ex) {
								// nothing to play
							}
							return;
						}
					}
				}
			}
		});
		JPanel p = new JPanel(new BorderLayout(4, 4));
		p.add(new JLabel("<html>" + KitsDialog.esc(teamName(t))
				+ " will use the same chant as the team you choose<br>(nothing is copied: both point at the same sounds).</html>"),
				BorderLayout.NORTH);
		p.add(sp, BorderLayout.CENTER);
		JPanel s = new JPanel(new FlowLayout(FlowLayout.LEFT));
		s.add(listen);
		p.add(s, BorderLayout.SOUTH);
		int r = JOptionPane.showConfirmDialog(this, p, "Use the chant of another team", JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.PLAIN_MESSAGE);
		Adx.stopPlaying();
		int i = pick.getSelectedIndex();
		if (r != JOptionPane.OK_OPTION || i < 0) {
			return;
		}
		try {
			table.set(PatchConfig.kitId(t), table.get(PatchConfig.kitId(teams.get(i))));
			String stamp = ExeLeagues.stamp();
			table.write(stamp);
			status.setText(teamName(t) + " now uses the chant of " + teamName(teams.get(i))
					+ " (PES6.exe backup: PES6.exe.bak-" + stamp + ").");
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "Could not change PES6.exe:\n" + e.getMessage(), "Chants",
					JOptionPane.ERROR_MESSAGE);
		}
		refresh();
	}

	private void importAdx() {
		int t = selectedTeam();
		if (t < 0) {
			return;
		}
		JFileChooser ch = new JFileChooser();
		ch.setDialogTitle("Chant for " + teamName(t) + ": choose 1 to 5 ADX files (in song order)");
		ch.setMultiSelectionEnabled(true);
		ch.setFileFilter(new FileNameExtensionFilter("ADX sounds (*.adx)", "adx"));
		if (ch.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File[] fs = ch.getSelectedFiles();
		if (fs == null || fs.length == 0) {
			return;
		}
		if (fs.length > ChantTable.PARTS) {
			JOptionPane.showMessageDialog(this, "A chant has " + ChantTable.PARTS + " songs: choose up to "
					+ ChantTable.PARTS + " files.", "Import chant", JOptionPane.WARNING_MESSAGE);
			return;
		}
		Arrays.sort(fs);
		byte[][] parts = new byte[ChantTable.PARTS][];
		StringBuilder order = new StringBuilder();
		try {
			for (int i = 0; i < fs.length; i++) {
				parts[i] = GdbAssets.readAll(fs[i]);
				if (Adx.header(parts[i]) == null) {
					throw new IOException(fs[i].getName() + " is not an ADX sound");
				}
				order.append("Song ").append(i + 1).append(": ").append(fs[i].getName()).append('\n');
			}
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage(), "Import chant", JOptionPane.ERROR_MESSAGE);
			return;
		}
		int target = chooseTarget(t, "Import chant");
		if (target < 0) {
			return;
		}
		if (JOptionPane.showConfirmDialog(this, order + "\ninto " + GameSounds.describe(of, target) + " for "
				+ teamName(t) + "?", "Import chant", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			String rep = Chants.install(of, table, PatchConfig.kitId(t), parts, target, ExeLeagues.stamp());
			JOptionPane.showMessageDialog(this, rep, "Chant imported", JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "Could not import the chant:\n" + e.getMessage(), "Import chant",
					JOptionPane.ERROR_MESSAGE);
		}
		refresh();
	}

	/** Chant number the new sounds go to: the team's own, or (asking) a free one / the shared one. -1 = cancel. */
	private int chooseTarget(int t, String what) {
		int id = PatchConfig.kitId(t);
		int cur = table.get(id);
		if (ChantTable.plausible(cur) && table.users(cur).size() <= 1) {
			return cur;
		}
		int free = Chants.freeRef(of, table, ChantTable.plausible(cur) ? GameSounds.archiveOf(cur) : 2);
		List<String> opts = new ArrayList<String>();
		if (free >= 0) {
			opts.add("Give it its own chant: " + GameSounds.describe(of, free) + " (no team uses it)");
		}
		if (ChantTable.plausible(cur)) {
			opts.add("Replace the shared chant " + GameSounds.describe(of, cur));
		}
		if (opts.isEmpty()) {
			JOptionPane.showMessageDialog(this, "No free chant number found in this patch.", what,
					JOptionPane.WARNING_MESSAGE);
			return -1;
		}
		String others = ChantTable.plausible(cur) ? Chants.teamNames(of, table, cur, id, 8) : "";
		Object c = JOptionPane.showInputDialog(this, "<html>" + KitsDialog.esc(teamName(t))
				+ " shares its chant" + (others.length() > 0 ? " with " + KitsDialog.esc(others) : "")
				+ ".<br>Replacing it changes it for those teams too.</html>", what, JOptionPane.QUESTION_MESSAGE,
				null, opts.toArray(), opts.get(0));
		if (c == null) {
			return -1;
		}
		return c.toString().startsWith("Give") ? free : cur;
	}

	/**
	 * Chant number where a single song of the team's chant can be changed:
	 * its own chant, or, when shared, (asking) a free chant number that gets a
	 * copy of the other songs first, or the shared one. -1 = cancel.
	 */
	private int refForSongEdit(int t, String what) throws IOException {
		int id = PatchConfig.kitId(t);
		int cur = table.get(id);
		if (table.users(cur).size() <= 1) {
			return cur;
		}
		int target = chooseTarget(t, what);
		if (target < 0 || target == cur) {
			return target;
		}
		// own chant: start from a copy of the current five songs
		byte[][] parts = Chants.read(of, cur);
		Chants.install(of, table, id, parts, target, ExeLeagues.stamp());
		return target;
	}

	private void exportSong(int song) {
		int t = selectedTeam();
		if (t < 0) {
			return;
		}
		int r = table.get(PatchConfig.kitId(t));
		AfsArchive a = GameSounds.archive(of, GameSounds.archiveOf(r));
		try {
			byte[] b = a.read(GameSounds.entryOf(r) + song);
			if (Adx.header(b) == null) {
				throw new IOException("that song is not an ADX sound");
			}
			JFileChooser ch = new JFileChooser();
			ch.setDialogTitle("Save song " + (song + 1) + " of the chant of " + teamName(t));
			ch.setFileFilter(new FileNameExtensionFilter("ADX sounds (*.adx)", "adx"));
			ch.setSelectedFile(new File(TeamTransfer.ascii(teamName(t)).replaceAll("[\\\\/:*?\"<>|]", "_")
					+ " chant " + (song + 1) + ".adx"));
			if (ch.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
				return;
			}
			File f = ch.getSelectedFile();
			if (!f.getName().toLowerCase().endsWith(".adx")) {
				f = new File(f.getParentFile(), f.getName() + ".adx");
			}
			if (f.exists() && JOptionPane.showConfirmDialog(this, f.getName() + " exists. Replace it?",
					"Export song", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
				return;
			}
			OutputStream o = new FileOutputStream(f);
			try {
				o.write(b);
			} finally {
				o.close();
			}
			status.setText("Song " + (song + 1) + " of " + teamName(t) + " saved: " + f.getPath());
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "Could not save the song:\n" + e.getMessage(), "Export song",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private void replaceSong(int song) {
		int t = selectedTeam();
		if (t < 0) {
			return;
		}
		JFileChooser ch = new JFileChooser();
		ch.setDialogTitle("Song " + (song + 1) + " of the chant of " + teamName(t) + ": choose an ADX file");
		ch.setFileFilter(new FileNameExtensionFilter("ADX sounds (*.adx)", "adx"));
		if (ch.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		try {
			byte[] b = GdbAssets.readAll(ch.getSelectedFile());
			Adx h = Adx.header(b);
			if (h == null) {
				throw new IOException(ch.getSelectedFile().getName() + " is not an ADX sound");
			}
			int ref = refForSongEdit(t, "Replace song " + (song + 1));
			if (ref < 0) {
				return;
			}
			byte[][] parts = new byte[ChantTable.PARTS][];
			parts[song] = b;
			Chants.install(of, table, PatchConfig.kitId(t), parts, ref, ExeLeagues.stamp());
			status.setText("Song " + (song + 1) + " of " + teamName(t) + " is now " + ch.getSelectedFile().getName()
					+ " (" + h.describe() + ").");
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "Could not replace the song:\n" + e.getMessage(), "Chants",
					JOptionPane.ERROR_MESSAGE);
		}
		refresh();
	}

	private void deleteSong(int song) {
		int t = selectedTeam();
		if (t < 0) {
			return;
		}
		try {
			int cur = table.get(PatchConfig.kitId(t));
			AfsArchive a = GameSounds.archive(of, GameSounds.archiveOf(cur));
			int entry = GameSounds.entryOf(cur) + song;
			boolean imported = a.overrideFile(entry) != null;
			boolean ownEmpty = GameSounds.silent(a.archiveSize(entry));
			if (imported) {
				String q = "Take away the imported song " + (song + 1) + " of " + teamName(t) + "?\n"
						+ (ownEmpty ? "There is no song of the patch under it, so this song will be silent.\n"
								: "The patch's own song plays again.\n");
				int users = table.users(cur).size();
				if (users > 1) {
					q += "This chant is shared by " + users + " teams: it changes for all of them.\n";
				}
				q += "The file is renamed (.off-<date>), not deleted.";
				if (JOptionPane.showConfirmDialog(this, q, "Delete song", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
					return;
				}
				a.restore(entry, ExeLeagues.stamp());
				GameSounds.forget();
				status.setText("Imported song " + (song + 1) + " of " + teamName(t) + " taken away.");
			} else {
				if (JOptionPane.showConfirmDialog(this, "Silence song " + (song + 1) + " of " + teamName(t)
						+ "?\nA silent sound is put in its place (an afs2fs file); the patch's own song stays in the "
						+ "archive and comes back with Delete again.", "Delete song", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
					return;
				}
				int ref = refForSongEdit(t, "Delete song " + (song + 1));
				if (ref < 0) {
					return;
				}
				Adx h = Adx.header(a.readHead(entry, 64));
				byte[][] parts = new byte[ChantTable.PARTS][];
				parts[song] = Adx.silence(h != null ? h.channels : 2, h != null ? h.rate : 24000);
				Chants.install(of, table, PatchConfig.kitId(t), parts, ref, ExeLeagues.stamp());
				status.setText("Song " + (song + 1) + " of " + teamName(t) + " silenced.");
			}
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "Could not delete the song:\n" + e.getMessage(), "Chants",
					JOptionPane.ERROR_MESSAGE);
		}
		refresh();
	}

	private void exportAdx() {
		int t = selectedTeam();
		if (t < 0) {
			return;
		}
		int r = table.get(PatchConfig.kitId(t));
		byte[][] parts = Chants.read(of, r);
		JFileChooser ch = new JFileChooser();
		ch.setDialogTitle("Folder to save the chant of " + teamName(t));
		ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		if (ch.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File dir = ch.getSelectedFile();
		int n = 0;
		try {
			String base = TeamTransfer.ascii(teamName(t)).replaceAll("[\\\\/:*?\"<>|]", "_");
			for (int i = 0; i < parts.length; i++) {
				if (parts[i] == null) {
					continue;
				}
				File f = new File(dir, base + " chant " + (i + 1) + ".adx");
				OutputStream o = new FileOutputStream(f);
				try {
					o.write(parts[i]);
				} finally {
					o.close();
				}
				n++;
			}
			JOptionPane.showMessageDialog(this, n + " ADX files saved in\n" + dir.getPath(), "Save chant",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "Could not save:\n" + e.getMessage(), "Save chant",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private void restore() {
		int t = selectedTeam();
		if (t < 0) {
			return;
		}
		int r = table.get(PatchConfig.kitId(t));
		AfsArchive a = GameSounds.archive(of, GameSounds.archiveOf(r));
		boolean empty = true;
		for (int i = 0; a != null && i < ChantTable.PARTS; i++) {
			empty &= GameSounds.silent(a.archiveSize(GameSounds.entryOf(r) + i));
		}
		String q = "Take away the imported sounds of " + GameSounds.describe(of, r) + "?\n"
				+ (empty ? "That chant number has no sounds of its own in the archive, so the team will have a silent chant.\n"
						: "The archive's own sounds will play again.\n")
				+ "The files are renamed (.off-<date>), not deleted.";
		if (JOptionPane.showConfirmDialog(this, q, "Remove imported sounds", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			int n = Chants.restore(of, r, ExeLeagues.stamp());
			status.setText(n + " imported sound(s) taken away.");
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage(), "Remove imported sounds", JOptionPane.ERROR_MESSAGE);
		}
		refresh();
	}
}
