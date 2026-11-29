package editor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;

/**
 * Callnames tab: the name the commentator says for each player. A player
 * holds the number of a recording of the commentary archive (s_sound.afs,
 * e_sound.afs ...); the Edit Mode list in 0_text.afs gives those recordings
 * their names. Here a player gets a callname by name or by number, the
 * recordings can be heard, and a recording can be replaced by an ADX file
 * (put in as an afs2fs file).
 */
public class CallnamesPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private final OptionFile of;
	private final JComboBox teamBox = new JComboBox();
	private final JTextField playerSearch = new JTextField(10);
	private final JCheckBox withoutOnly = new JCheckBox("Without callname only");
	private final PlayerModel model = new PlayerModel();
	private final JTable table = new JTable(model);
	private final JTextField nameSearch = new JTextField(10);
	private final JCheckBox autoSearch = new JCheckBox("Search the player's name", true);
	private final JList names = new JList();
	private final JComboBox listBox = new JComboBox();
	private final JLabel status = new JLabel(" ");
	private final JLabel listInfo = new JLabel(" ");

	private AfsArchive sound;
	private CallnameList list;
	private final List<Integer> teamIds = new ArrayList<Integer>(); // -1 = all players
	private final Map<Integer, String> teamOf = new LinkedHashMap<Integer, String>();
	private final List<Integer> allPlayers = new ArrayList<Integer>();
	private boolean loading;

	public CallnamesPanel(OptionFile of) {
		super(new BorderLayout(6, 4));
		this.of = of;
		setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

		// ---- players
		JPanel left = new JPanel(new BorderLayout(2, 2));
		left.setBorder(BorderFactory.createTitledBorder("Players"));
		JPanel lf = new JPanel(new GridLayout(2, 1));
		JPanel lf1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
		teamBox.setPreferredSize(new Dimension(250, teamBox.getPreferredSize().height));
		lf1.add(teamBox);
		JPanel lf2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
		lf2.add(new JLabel("Find"));
		lf2.add(playerSearch);
		lf2.add(withoutOnly);
		lf.add(lf1);
		lf.add(lf2);
		left.add(lf, BorderLayout.NORTH);
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		sorter = new javax.swing.table.TableRowSorter<PlayerModel>(model);
		sorter.setComparator(0, new java.util.Comparator<Integer>() {
			public int compare(Integer a, Integer b) {
				return a.compareTo(b);
			}
		});
		java.util.Comparator<String> byText = new java.util.Comparator<String>() {
			public int compare(String a, String b) {
				int c = fold(a).compareTo(fold(b));
				return c != 0 ? c : a.compareTo(b);
			}
		};
		sorter.setComparator(1, byText);
		sorter.setComparator(2, byText);
		sorter.setComparator(3, byText);
		sorter.setSortKeys(java.util.Arrays.asList(new javax.swing.RowSorter.SortKey(1,
				javax.swing.SortOrder.ASCENDING)));
		table.setRowSorter(sorter);
		table.getColumnModel().getColumn(0).setPreferredWidth(42);
		table.getColumnModel().getColumn(1).setPreferredWidth(120);
		table.getColumnModel().getColumn(2).setPreferredWidth(95);
		table.getColumnModel().getColumn(3).setPreferredWidth(130);
		JScrollPane tsp = new JScrollPane(table);
		tsp.setPreferredSize(new Dimension(390, 380));
		left.add(tsp, BorderLayout.CENTER);
		JPanel lb = new JPanel(new GridLayout(3, 2, 3, 3));
		JButton playPlayer = new JButton("Play callname");
		JButton clear = new JButton("Clear callname");
		JButton byNumber = new JButton("Set by number...");
		JButton copyFrom = new JButton("Same as player...");
		JButton share = new JButton("Share callname...");
		JButton bring = new JButton("Bring sounds...");
		share.setToolTipText("Give this player's callname to another player, by his ID");
		bring.setToolTipText("Callnames with no sound here: copy their recordings from another patch");
		lb.add(playPlayer);
		lb.add(clear);
		lb.add(byNumber);
		lb.add(copyFrom);
		lb.add(share);
		lb.add(bring);
		share.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				share();
			}
		});
		bring.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				bringFromPatch();
			}
		});
		left.add(lb, BorderLayout.SOUTH);

		// ---- names
		JPanel right = new JPanel(new BorderLayout(2, 2));
		right.setBorder(BorderFactory.createTitledBorder("Callnames"));
		JPanel rf = new JPanel(new GridLayout(2, 1));
		JPanel rf1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
		rf1.add(new JLabel("List"));
		listBox.setPreferredSize(new Dimension(250, listBox.getPreferredSize().height));
		rf1.add(listBox);
		JPanel rf2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
		rf2.add(new JLabel("Find"));
		rf2.add(nameSearch);
		rf2.add(autoSearch);
		rf.add(rf1);
		rf.add(rf2);
		right.add(rf, BorderLayout.NORTH);
		names.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		JScrollPane nsp = new JScrollPane(names);
		nsp.setPreferredSize(new Dimension(330, 380));
		right.add(nsp, BorderLayout.CENTER);
		JPanel rb = new JPanel(new GridLayout(3, 2, 3, 3));
		JButton playName = new JButton("Play");
		JButton assign = new JButton("Give to player");
		JButton importRec = new JButton("Replace recording (ADX)...");
		JButton exportLists = new JButton("Save lists for help...");
		JButton stop = new JButton("Stop");
		rb.add(playName);
		rb.add(assign);
		rb.add(importRec);
		rb.add(stop);
		rb.add(exportLists);
		rb.add(listInfo);
		right.add(rb, BorderLayout.SOUTH);

		JPanel center = new JPanel(new BorderLayout(6, 0));
		center.add(left, BorderLayout.CENTER);
		center.add(right, BorderLayout.EAST);
		add(center, BorderLayout.CENTER);
		add(status, BorderLayout.SOUTH);
		setPreferredSize(new Dimension(780, 560));

		// ---- events
		teamBox.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (!loading) {
					filterPlayers();
				}
			}
		});
		withoutOnly.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				filterPlayers();
			}
		});
		playerSearch.getDocument().addDocumentListener(new Changed() {
			void changed() {
				filterPlayers();
			}
		});
		nameSearch.getDocument().addDocumentListener(new Changed() {
			void changed() {
				filterNames();
			}
		});
		listBox.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (!loading) {
					loadList(listBox.getSelectedIndex() >= 0 ? (Integer) listEntries.get(listBox.getSelectedIndex()) : -1);
				}
			}
		});
		table.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {
				if (!e.getValueIsAdjusting()) {
					playerPicked();
				}
			}
		});
		table.addMouseListener(new MouseAdapter() {
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2 && !e.isPopupTrigger()) {
					playPlayer();
				}
			}

			public void mousePressed(MouseEvent e) {
				popup(e);
			}

			public void mouseReleased(MouseEvent e) {
				popup(e);
			}
		});
		names.addMouseListener(new MouseAdapter() {
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					assign();
				}
			}
		});
		playPlayer.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				playPlayer();
			}
		});
		clear.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCallname(CallnameList.NONE);
			}
		});
		byNumber.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				byNumber();
			}
		});
		copyFrom.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				copyFrom();
			}
		});
		playName.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				CallnameList.Entry en = (CallnameList.Entry) names.getSelectedValue();
				if (en != null) {
					play(en.sound);
				}
			}
		});
		assign.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				assign();
			}
		});
		importRec.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				importRecording();
			}
		});
		exportLists.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				exportLists();
			}
		});
		stop.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				Adx.stopPlaying();
			}
		});
		addHierarchyListener(new HierarchyListener() {
			public void hierarchyChanged(HierarchyEvent e) {
				if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
					if (!isShowing()) {
						Adx.stopPlaying();
					} else if (of.fileName != null && !allPlayers.isEmpty()) {
						refreshPlayers();
						filterPlayers();
					}
				}
			}
		});
	}

	private abstract static class Changed implements DocumentListener {
		abstract void changed();

		public void insertUpdate(DocumentEvent e) {
			changed();
		}

		public void removeUpdate(DocumentEvent e) {
			changed();
		}

		public void changedUpdate(DocumentEvent e) {
			changed();
		}
	}

	// ------------------------------------------------------------ loading

	private final List<Integer> listEntries = new ArrayList<Integer>();

	/** Reads the option file's players and the patch's archives again. */
	public void refresh() {
		if (of.fileName == null) {
			return;
		}
		loading = true;
		try {
			GameSounds.forget();
			sound = GameSounds.archive(of, 2);
			refreshPlayers();
			// callname lists
			listEntries.clear();
			listBox.removeAllItems();
			AfsArchive text = GameSounds.archive(of, 1);
			int best = -1, bestScore = -1;
			List<CallnameList> found = new ArrayList<CallnameList>();
			for (int e = CallnameList.FIRST_ENTRY; e <= CallnameList.LAST_ENTRY; e++) {
				CallnameList l = CallnameList.read(text, e, sound == null ? 0 : sound.count());
				if (l.ok()) {
					found.add(l);
					int score = 0;
					java.util.Set<Integer> s = new java.util.HashSet<Integer>();
					for (CallnameList.Entry en : l.entries) {
						s.add(en.sound);
					}
					for (int id : allPlayers) {
						if (s.contains(CallnameList.get(of, id))) {
							score++;
						}
					}
					if (score > bestScore) {
						bestScore = score;
						best = e;
					}
				}
			}
			for (CallnameList l : found) {
				listEntries.add(l.afsEntry);
				listBox.addItem("0_text.afs #" + l.afsEntry + "  (" + l.entries.size() + " names)");
			}
			if (best >= 0) {
				listBox.setSelectedIndex(listEntries.indexOf(best));
			}
		} finally {
			loading = false;
		}
		loadList(best(listEntries));
		filterPlayers();
	}

	/** Teams and players again (they change in other tabs); keeps the team chosen. */
	private void refreshPlayers() {
		int keepTeam = teamBox.getSelectedIndex();
		boolean was = loading;
		loading = true;
		try {
			teamOf.clear();
			teamIds.clear();
			teamBox.removeAllItems();
			teamBox.addItem("All players");
			teamIds.add(Integer.valueOf(-1));
			String[] clubs = Clubs.getNames(of);
			for (LeagueGroups.Group g : LeagueGroups.all(of)) {
				for (int t = g.from; t <= g.to; t++) {
					String n = t < Clubs.total ? clubs[t] : TeamNames.national(of, t - Clubs.total);
					teamBox.addItem(n);
					teamIds.add(Integer.valueOf(t));
					for (int id : squad(t)) {
						if (!teamOf.containsKey(id)) {
							teamOf.put(id, n);
						}
					}
				}
			}
			allPlayers.clear();
			for (int id = 1; id < Player.total; id++) {
				if (named(id)) {
					allPlayers.add(id);
				}
			}
			for (int id = Player.firstEdit; id < Player.firstEdit + Player.totalEdit; id++) {
				if (named(id)) {
					allPlayers.add(id);
				}
			}
			if (keepTeam > 0 && keepTeam < teamBox.getItemCount()) {
				teamBox.setSelectedIndex(keepTeam);
			}
		} finally {
			loading = was;
		}
	}

	private int best(List<Integer> l) {
		int i = listBox.getSelectedIndex();
		return i >= 0 && i < l.size() ? l.get(i) : -1;
	}

	private boolean named(int id) {
		try {
			String n = new Player(of, id, 0).name;
			return n != null && n.length() > 0 && !n.startsWith("<");
		} catch (Exception e) {
			return false;
		}
	}

	private List<Integer> squad(int t) {
		List<Integer> l = new ArrayList<Integer>();
		int s = TeamTransfer.squadIndex(t);
		for (int k = 0; k < TeamTransfer.squadSize(t); k++) {
			int id = TeamTransfer.u16(of.data, TeamTransfer.slotAdr(s) + k * 2);
			if (TeamTransfer.validId(id)) {
				l.add(id);
			}
		}
		return l;
	}

	private void loadList(int entry) {
		list = null;
		if (entry >= 0) {
			list = CallnameList.read(GameSounds.archive(of, 1), entry, sound == null ? 0 : sound.count());
		}
		StringBuilder b = new StringBuilder();
		b.append(sound != null && sound.ok() ? "Commentary: " + sound.file.getName() + " (" + sound.count()
				+ " recordings)" : "Commentary archive (e_sound.afs, s_sound.afs ...) not found");
		if (list != null && list.ok()) {
			b.append("   ·   Names: 0_text.afs #").append(list.afsEntry);
			listInfo.setText(list.entries.size() + " names");
		} else {
			AfsArchive text = GameSounds.archive(of, 1);
			b.append("   ·   No names list could be read")
					.append(text == null ? " (0_text.afs not found)" : "")
					.append(": callnames are shown by number.");
			listInfo.setText("no names list");
		}
		status.setText(b.toString());
		filterNames();
		model.fireTableDataChanged();
	}

	// ------------------------------------------------------------ filters

	private final List<Integer> shown = new ArrayList<Integer>();
	private javax.swing.table.TableRowSorter<PlayerModel> sorter;

	private void filterPlayers() {
		Integer keep = selectedPlayer() >= 0 ? Integer.valueOf(selectedPlayer()) : null;
		shown.clear();
		int ti = teamBox.getSelectedIndex();
		int team = ti >= 0 && ti < teamIds.size() ? teamIds.get(ti) : -1;
		List<Integer> src = team < 0 ? allPlayers : squad(team);
		String q = fold(playerSearch.getText());
		for (int id : src) {
			if (withoutOnly.isSelected() && CallnameList.get(of, id) != CallnameList.NONE) {
				continue;
			}
			if (q.length() > 0 && !fold(new Player(of, id, 0).name).contains(q)) {
				continue;
			}
			shown.add(id);
		}
		model.fireTableDataChanged();
		if (keep != null && shown.contains(keep)) {
			int r = table.convertRowIndexToView(shown.indexOf(keep));
			if (r >= 0) {
				table.setRowSelectionInterval(r, r);
				table.scrollRectToVisible(table.getCellRect(r, 0, true));
			}
		}
		silentCount();
	}

	/** Tells how many players of the list have a callname without sound here. */
	private void silentCount() {
		if (sound == null || !sound.ok()) {
			return;
		}
		int n = 0;
		for (int id : shown) {
			int v = CallnameList.get(of, id);
			if (v != CallnameList.NONE && !CallnameSounds.audible(of, v)) {
				n++;
			}
		}
		if (n > 0) {
			status.setText(n + " of these players have a callname with no sound in " + sound.file.getName()
					+ ". \"Bring sounds...\" can copy them from another patch.");
		}
	}

	private void filterNames() {
		List<CallnameList.Entry> l = new ArrayList<CallnameList.Entry>();
		if (list != null && list.ok()) {
			String q = fold(nameSearch.getText());
			for (CallnameList.Entry e : list.entries) {
				if (q.length() == 0 || fold(e.name).contains(q)) {
					l.add(e);
				}
			}
		}
		names.setListData(l.toArray());
		if (l.size() == 1) {
			names.setSelectedIndex(0);
		}
	}

	static String fold(String s) {
		if (s == null) {
			return "";
		}
		return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
	}

	private int selectedPlayer() {
		int r = table.getSelectedRow();
		if (r < 0) {
			return -1;
		}
		r = table.convertRowIndexToModel(r);
		return r >= 0 && r < shown.size() ? shown.get(r) : -1;
	}

	private void popup(MouseEvent e) {
		if (!e.isPopupTrigger()) {
			return;
		}
		int r = table.rowAtPoint(e.getPoint());
		if (r < 0) {
			return;
		}
		table.setRowSelectionInterval(r, r);
		int id = selectedPlayer();
		boolean has = id >= 0 && CallnameList.get(of, id) != CallnameList.NONE;
		javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
		javax.swing.JMenuItem sh = new javax.swing.JMenuItem("Share callname (give it to player ID)...");
		javax.swing.JMenuItem pl = new javax.swing.JMenuItem("Play callname");
		javax.swing.JMenuItem cl = new javax.swing.JMenuItem("Clear callname");
		sh.setEnabled(has);
		pl.setEnabled(has);
		cl.setEnabled(has);
		sh.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ev) {
				share();
			}
		});
		pl.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ev) {
				playPlayer();
			}
		});
		cl.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ev) {
				setCallname(CallnameList.NONE);
			}
		});
		m.add(sh);
		m.add(pl);
		m.addSeparator();
		m.add(cl);
		m.show(table, e.getX(), e.getY());
	}

	/** Gives the selected player's callname to the player with the ID typed in. */
	private void share() {
		int from = selectedPlayer();
		if (from < 0) {
			JOptionPane.showMessageDialog(this, "Choose the player whose callname you want to share.");
			return;
		}
		int v = CallnameList.get(of, from);
		if (v == CallnameList.NONE) {
			JOptionPane.showMessageDialog(this, new Player(of, from, 0).name + " has no callname to share.");
			return;
		}
		String fromName = new Player(of, from, 0).name;
		String s = JOptionPane.showInputDialog(this, "<html>Callname of <b>" + KitsDialog.esc(fromName) + "</b> ("
				+ KitsDialog.esc(callnameText(v)) + ").<br>Paste the ID of the player who gets it:</html>",
				"Share callname", JOptionPane.QUESTION_MESSAGE);
		if (s == null || s.trim().length() == 0) {
			return;
		}
		int to;
		try {
			to = Integer.parseInt(s.trim());
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(this, "\"" + s.trim() + "\" is not a player ID.", "Share callname",
					JOptionPane.WARNING_MESSAGE);
			return;
		}
		if (!TeamTransfer.validId(to) || !named(to)) {
			JOptionPane.showMessageDialog(this, "There is no player with ID " + to + ".", "Share callname",
					JOptionPane.WARNING_MESSAGE);
			return;
		}
		if (to == from) {
			return;
		}
		String toName = new Player(of, to, 0).name;
		int old = CallnameList.get(of, to);
		if (JOptionPane.showConfirmDialog(this, "Give " + toName + " (ID " + to + ")" + (teamOf.get(to) != null ? ", "
				+ teamOf.get(to) : "") + "\nthe callname of " + fromName + ": " + callnameText(v) + "?\n\n"
				+ "(" + toName + " has now: " + callnameText(old) + ")", "Share callname",
				JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
			return;
		}
		CallnameList.set(of, to, v);
		model.fireTableDataChanged();
		status.setText(toName + " (ID " + to + ") now has the callname of " + fromName + " (" + callnameText(v)
				+ "). Remember to save the option file (File > Save).");
	}

	/** Copies, from another patch, the recordings of callnames that have no sound here. */
	private void bringFromPatch() {
		if (sound == null || !sound.ok()) {
			JOptionPane.showMessageDialog(this, "The commentary archive of this patch was not found.");
			return;
		}
		List<Integer> silent = new ArrayList<Integer>();
		for (int id : allPlayers) {
			int v = CallnameList.get(of, id);
			if (v != CallnameList.NONE && !CallnameSounds.audible(of, v)) {
				silent.add(id);
			}
		}
		if (silent.isEmpty()) {
			JOptionPane.showMessageDialog(this, "Every callname in use has a sound in " + sound.file.getName() + ".");
			return;
		}
		JFileChooser ch = new JFileChooser();
		ch.setDialogTitle("Commentary archive of the other patch (its dat\\" + sound.file.getName() + ")");
		ch.setFileFilter(new FileNameExtensionFilter("Commentary archive (?_sound.afs)", "afs"));
		if (ch.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File f = ch.getSelectedFile();
		if (f.getAbsoluteFile().equals(sound.file.getAbsoluteFile())) {
			JOptionPane.showMessageDialog(this, "That is the archive of this patch: choose the one of the other patch.");
			return;
		}
		AfsArchive other = CallnameSounds.openOther(f);
		if (!other.ok()) {
			JOptionPane.showMessageDialog(this, other.error(), "Bring sounds", JOptionPane.ERROR_MESSAGE);
			return;
		}
		int found = 0;
		java.util.Set<Integer> nums = new java.util.HashSet<Integer>();
		for (int id : silent) {
			int v = CallnameList.get(of, id);
			if (CallnameSounds.recording(other, v) != null) {
				found++;
				nums.add(v);
			}
		}
		if (found == 0) {
			JOptionPane.showMessageDialog(this, silent.size() + " players have a callname with no sound here, but "
					+ f.getName() + " has no sound for those numbers either.", "Bring sounds",
					JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		if (JOptionPane.showConfirmDialog(this, silent.size() + " players have a callname with no sound in "
				+ sound.file.getName() + ".\n" + f.getPath() + " has the sound for " + found + " of them ("
				+ nums.size() + " recordings).\n\nCopy them into this patch? They go in as afs2fs files "
				+ "(kitserver\\dat\\" + sound.file.getName() + "\\); the archive is not changed.", "Bring sounds",
				JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
			return;
		}
		CallnameSounds cs = new CallnameSounds(ExeLeagues.stamp());
		try {
			for (int id : silent) {
				int v = CallnameList.get(of, id);
				byte[] b = CallnameSounds.recording(other, v);
				if (b != null) {
					cs.bring(of, id, b, v);
				}
			}
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, "Stopped: " + e.getMessage(), "Bring sounds",
					JOptionPane.ERROR_MESSAGE);
		}
		GameSounds.forget();
		sound = GameSounds.archive(of, 2);
		model.fireTableDataChanged();
		String r = cs.report();
		JOptionPane.showMessageDialog(this, r.length() > 0 ? r + (cs.renumbered > 0
				? "Save the option file (File > Save) to keep the new numbers." : "") : "Nothing was copied.",
				"Bring sounds", JOptionPane.INFORMATION_MESSAGE);
		status.setText(r.trim());
	}

	private void playerPicked() {
		int id = selectedPlayer();
		if (id < 0) {
			return;
		}
		if (autoSearch.isSelected() && list != null && list.ok()) {
			String n = new Player(of, id, 0).name.trim();
			String last = n.contains(" ") ? n.substring(n.lastIndexOf(' ') + 1) : n;
			int cur = CallnameList.get(of, id);
			List<CallnameList.Entry> own = cur == CallnameList.NONE ? new ArrayList<CallnameList.Entry>() : list
					.bySound(cur);
			nameSearch.setText(own.isEmpty() ? last : own.get(0).name);
			if (!own.isEmpty()) {
				names.setSelectedValue(own.get(0), true);
			}
		}
	}

	/** Text for a callname number. */
	private String callnameText(int v) {
		if (v == CallnameList.NONE) {
			return "-";
		}
		StringBuilder b = new StringBuilder();
		if (list != null && list.ok()) {
			List<CallnameList.Entry> l = list.bySound(v);
			for (int i = 0; i < l.size() && i < 2; i++) {
				b.append(i > 0 ? " / " : "").append(l.get(i).name);
			}
		}
		b.append(b.length() > 0 ? "  " : "").append('#').append(v);
		if (sound != null && sound.ok() && (v >= sound.count() || GameSounds.silent(sound.size(v)))) {
			b.append("  (no sound here)");
		}
		return b.toString();
	}

	private class PlayerModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private final String[] cols = { "ID", "Player", "Team", "Callname" };

		public int getRowCount() {
			return shown.size();
		}

		public int getColumnCount() {
			return cols.length;
		}

		public String getColumnName(int c) {
			return cols[c];
		}

		public Class<?> getColumnClass(int c) {
			return c == 0 ? Integer.class : String.class;
		}

		public Object getValueAt(int r, int c) {
			int id = shown.get(r);
			if (c == 0) {
				return Integer.valueOf(id);
			}
			if (c == 1) {
				return new Player(of, id, 0).name;
			}
			if (c == 2) {
				String t = teamOf.get(id);
				return t == null ? "" : t;
			}
			return callnameText(CallnameList.get(of, id));
		}
	}

	// ------------------------------------------------------------ actions

	private void play(int v) {
		try {
			if (sound == null || !sound.ok()) {
				throw new IOException("the commentary archive was not found");
			}
			if (v == CallnameList.NONE || v >= sound.count()) {
				throw new IOException("no recording #" + v);
			}
			if (GameSounds.silent(sound.size(v))) {
				throw new IOException("recording #" + v + " has no sound in " + sound.file.getName());
			}
			Adx.play(sound.read(v));
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage(), "Play", JOptionPane.INFORMATION_MESSAGE);
		}
	}

	private void playPlayer() {
		int id = selectedPlayer();
		if (id >= 0) {
			play(CallnameList.get(of, id));
		}
	}

	private void setCallname(int v) {
		int id = selectedPlayer();
		if (id < 0) {
			JOptionPane.showMessageDialog(this, "Choose a player first.");
			return;
		}
		CallnameList.set(of, id, v);
		int r = shown.indexOf(id);
		if (r >= 0) {
			model.fireTableRowsUpdated(r, r);
		}
		status.setText(new Player(of, id, 0).name + ": callname " + callnameText(v)
				+ ". Remember to save the option file (File > Save).");
	}

	private void assign() {
		CallnameList.Entry e = (CallnameList.Entry) names.getSelectedValue();
		if (e == null) {
			JOptionPane.showMessageDialog(this, "Choose a callname in the list on the right.");
			return;
		}
		setCallname(e.sound);
	}

	private void byNumber() {
		if (selectedPlayer() < 0) {
			JOptionPane.showMessageDialog(this, "Choose a player first.");
			return;
		}
		String s = JOptionPane.showInputDialog(this, "Recording number of " + (sound != null ? sound.file.getName()
				: "the commentary archive") + ":", Integer.toString(CallnameList.get(of, selectedPlayer())));
		if (s == null) {
			return;
		}
		try {
			int v = Integer.parseInt(s.trim());
			if (v < 0 || v > 0xFFFF || (sound != null && sound.ok() && v >= sound.count() && v != CallnameList.NONE)) {
				throw new NumberFormatException();
			}
			setCallname(v);
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(this, "Not a recording number" + (sound != null && sound.ok() ? " (0 to "
					+ (sound.count() - 1) + ")" : "") + ".", "Callname", JOptionPane.WARNING_MESSAGE);
		}
	}

	private void copyFrom() {
		if (selectedPlayer() < 0) {
			JOptionPane.showMessageDialog(this, "Choose a player first.");
			return;
		}
		String q = JOptionPane.showInputDialog(this, "Name of the player whose callname to use:");
		if (q == null || fold(q).length() == 0) {
			return;
		}
		List<String> labels = new ArrayList<String>();
		List<Integer> vals = new ArrayList<Integer>();
		for (int id : allPlayers) {
			int v = CallnameList.get(of, id);
			if (v != CallnameList.NONE && fold(new Player(of, id, 0).name).contains(fold(q))) {
				String t = teamOf.get(id);
				labels.add(new Player(of, id, 0).name + (t != null ? " (" + t + ")" : "") + "  ->  " + callnameText(v));
				vals.add(v);
			}
		}
		if (labels.isEmpty()) {
			JOptionPane.showMessageDialog(this, "No player with a callname matches \"" + q + "\".");
			return;
		}
		Object c = JOptionPane.showInputDialog(this, "Use the callname of:", "Same as player",
				JOptionPane.QUESTION_MESSAGE, null, labels.toArray(), labels.get(0));
		if (c != null) {
			setCallname(vals.get(labels.indexOf(c)));
		}
	}

	private void importRecording() {
		CallnameList.Entry e = (CallnameList.Entry) names.getSelectedValue();
		int v = e != null ? e.sound : selectedPlayer() >= 0 ? CallnameList.get(of, selectedPlayer()) : -1;
		if (v < 0 || v == CallnameList.NONE) {
			JOptionPane.showMessageDialog(this, "Choose a callname (or a player that has one) first.");
			return;
		}
		if (sound == null || !sound.ok()) {
			JOptionPane.showMessageDialog(this, "The commentary archive was not found.");
			return;
		}
		JFileChooser ch = new JFileChooser();
		ch.setDialogTitle("New recording for #" + v + (e != null ? " (" + e.name + ")" : ""));
		ch.setFileFilter(new FileNameExtensionFilter("ADX sound (*.adx)", "adx"));
		if (ch.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		try {
			byte[] b = GdbAssets.readAll(ch.getSelectedFile());
			if (Adx.header(b) == null) {
				throw new IOException(ch.getSelectedFile().getName() + " is not an ADX sound");
			}
			int users = 0;
			for (int id : allPlayers) {
				if (CallnameList.get(of, id) == v) {
					users++;
				}
			}
			if (JOptionPane.showConfirmDialog(this, "Recording #" + v + " of " + sound.file.getName()
					+ " will be replaced by\n" + ch.getSelectedFile().getName() + " (" + Adx.header(b).describe()
					+ ").\n" + users + " player(s) use it. It goes in as an afs2fs file; the archive is not changed.",
					"Replace recording", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
				return;
			}
			File f = sound.install(v, b, ExeLeagues.stamp());
			GameSounds.forget();
			sound = GameSounds.archive(of, 2);
			model.fireTableDataChanged();
			status.setText("Recording #" + v + " replaced: " + f.getPath());
		} catch (IOException ex) {
			JOptionPane.showMessageDialog(this, "Could not replace the recording:\n" + ex.getMessage(),
					"Replace recording", JOptionPane.ERROR_MESSAGE);
		}
	}

	/** Saves the raw callname lists, so someone can look at them when they do not read. */
	private void exportLists() {
		AfsArchive text = GameSounds.archive(of, 1);
		if (text == null || !text.ok()) {
			JOptionPane.showMessageDialog(this, "0_text.afs was not found in the dat folder of this patch.");
			return;
		}
		JFileChooser ch = new JFileChooser();
		ch.setDialogTitle("Folder to save the callname lists (0_text.afs #485 to #492)");
		ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		if (ch.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		int n = 0;
		StringBuilder rep = new StringBuilder();
		for (int e = CallnameList.FIRST_ENTRY; e <= CallnameList.LAST_ENTRY; e++) {
			try {
				byte[] b = text.read(e);
				OutputStream o = new FileOutputStream(new File(ch.getSelectedFile(), text.name(e)));
				try {
					o.write(b);
				} finally {
					o.close();
				}
				n++;
				CallnameList l = CallnameList.read(text, e, sound == null ? 0 : sound.count());
				rep.append(text.name(e)).append(": ").append(l.ok() ? l.entries.size() + " names" : l.problem)
						.append('\n');
			} catch (IOException ex) {
				rep.append("#").append(e).append(": ").append(ex.getMessage()).append('\n');
			}
		}
		JOptionPane.showMessageDialog(this, n + " files saved in " + ch.getSelectedFile().getPath() + "\n\n" + rep,
				"Save lists", JOptionPane.INFORMATION_MESSAGE);
	}
}
