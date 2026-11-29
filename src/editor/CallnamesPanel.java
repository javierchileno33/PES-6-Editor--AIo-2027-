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
		table.setAutoCreateRowSorter(false);
		JScrollPane tsp = new JScrollPane(table);
		tsp.setPreferredSize(new Dimension(390, 380));
		left.add(tsp, BorderLayout.CENTER);
		JPanel lb = new JPanel(new GridLayout(2, 2, 3, 3));
		JButton playPlayer = new JButton("Play callname");
		JButton clear = new JButton("Clear callname");
		JButton byNumber = new JButton("Set by number...");
		JButton copyFrom = new JButton("Same as player...");
		lb.add(playPlayer);
		lb.add(clear);
		lb.add(byNumber);
		lb.add(copyFrom);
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
				if (e.getClickCount() == 2) {
					playPlayer();
				}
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
			int r = shown.indexOf(keep);
			table.setRowSelectionInterval(r, r);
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
		return r >= 0 && r < shown.size() ? shown.get(r) : -1;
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
			b.append("  (no sound)");
		}
		return b.toString();
	}

	private class PlayerModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private final String[] cols = { "Player", "Team", "Callname" };

		public int getRowCount() {
			return shown.size();
		}

		public int getColumnCount() {
			return cols.length;
		}

		public String getColumnName(int c) {
			return cols[c];
		}

		public Object getValueAt(int r, int c) {
			int id = shown.get(r);
			if (c == 0) {
				return new Player(of, id, 0).name;
			}
			if (c == 1) {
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
		int r = table.getSelectedRow();
		CallnameList.set(of, id, v);
		model.fireTableRowsUpdated(r, r);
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
