package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

/**
 * Checks every player in a squad who has a GDB face assigned: compares the
 * player's name against the assigned face filename using FaceChooser.matchScore
 * and lets the user remove mismatched faces whose similarity is below X%
 * (default 60%). Optionally removes GDB hair and assigns generic regional looks.
 */
final class CheckFaces {

	/** Recommended default threshold: real surname/name matches score 70-100%, wrong faces < 60%. */
	static final int DEFAULT_THRESHOLD = 60;

	static final class Row {
		final Player player;
		final String facePath;
		final String faceBase;
		final int score;

		Row(Player player, String facePath, String faceBase, int score) {
			this.player = player;
			this.facePath = facePath;
			this.faceBase = faceBase;
			this.score = score;
		}
	}

	private CheckFaces() {
	}

	/** Extracts the filename without extension from a GDB map path. */
	static String baseName(String mapPath) {
		if (mapPath == null) {
			return "";
		}
		String p = mapPath.replace('/', '\\');
		int sl = p.lastIndexOf('\\');
		String name = sl >= 0 ? p.substring(sl + 1) : p;
		int dot = name.lastIndexOf('.');
		return dot > 0 ? name.substring(0, dot) : name;
	}

	/** Evaluates all squad players that have a GDB face, sorted from lowest match % to highest. */
	static List<Row> evaluate(GdbAssets gdb, List<Player> squad) {
		List<Row> rows = new ArrayList<Row>();
		if (gdb == null || !gdb.ok()) {
			return rows;
		}
		for (Player p : squad) {
			String fp = gdb.mapped("faces", p.index);
			if (fp == null || fp.trim().length() == 0) {
				continue;
			}
			String base = baseName(fp);
			int sc = FaceChooser.matchScore(p.name, base);
			rows.add(new Row(p, fp, base, sc));
		}
		Collections.sort(rows, new Comparator<Row>() {
			public int compare(Row a, Row b) {
				if (a.score != b.score) {
					return a.score - b.score;
				}
				return a.player.name.compareToIgnoreCase(b.player.name);
			}
		});
		return rows;
	}

	static boolean show(Component parent, final OptionFile of, final List<Player> squad, String team) {
		final GdbAssets gdb = PatchConfig.get(of).gdb();
		if (gdb == null || !gdb.ok()) {
			JOptionPane.showMessageDialog(parent, "The GDB folder of this patch was not found.\n"
					+ "Set it up in Tools > Folders of this patch.", "Check faces", JOptionPane.WARNING_MESSAGE);
			return false;
		}
		final List<Row> rows = evaluate(gdb, squad);
		if (rows.isEmpty()) {
			JOptionPane.showMessageDialog(parent, "No players in " + team + " have a GDB face assigned.",
					"Check faces", JOptionPane.INFORMATION_MESSAGE);
			return false;
		}

		Window w = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
		final JDialog d = new JDialog(w, "Check faces - " + team, java.awt.Dialog.ModalityType.APPLICATION_MODAL);

		final JSpinner threshSpin = new JSpinner(new SpinnerNumberModel(DEFAULT_THRESHOLD, 0, 100, 5));
		final JLabel summaryLab = new JLabel(" ");

		final DefaultListModel<Row> model = new DefaultListModel<Row>();
		for (Row r : rows) {
			model.addElement(r);
		}
		final JList<Row> list = new JList<Row>(model);
		list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		list.setFixedCellHeight(22);
		list.setCellRenderer(new ListCellRenderer<Row>() {
			private final JLabel lbl = new JLabel();
			private final Font plain = lbl.getFont().deriveFont(Font.PLAIN, 12f);
			private final Font bold = lbl.getFont().deriveFont(Font.BOLD, 12f);

			{
				lbl.setOpaque(true);
				lbl.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
			}

			public Component getListCellRendererComponent(JList<? extends Row> l, Row r, int idx, boolean sel,
					boolean foc) {
				int thr = ((Number) threshSpin.getValue()).intValue();
				boolean low = r.score < thr;
				lbl.setText(String.format("[%3d%%]  %s   ->   %s", r.score, r.player.name, r.facePath));
				lbl.setFont(low ? bold : plain);
				if (sel) {
					lbl.setBackground(l.getSelectionBackground());
					lbl.setForeground(l.getSelectionForeground());
				} else {
					lbl.setBackground(low ? new Color(0xFD, 0xEC, 0xEC) : l.getBackground());
					lbl.setForeground(low ? new Color(0xA8, 0x18, 0x18) : new Color(0x1B, 0x5E, 0x20));
				}
				return lbl;
			}
		});

		final Runnable refreshSelection = new Runnable() {
			public void run() {
				int thr = ((Number) threshSpin.getValue()).intValue();
				List<Integer> idxs = new ArrayList<Integer>();
				for (int i = 0; i < model.size(); i++) {
					if (model.get(i).score < thr) {
						idxs.add(Integer.valueOf(i));
					}
				}
				int[] arr = new int[idxs.size()];
				for (int i = 0; i < arr.length; i++) {
					arr[i] = idxs.get(i).intValue();
				}
				list.setSelectedIndices(arr);
				list.repaint();
				summaryLab.setText(idxs.size() + " of " + model.size() + " GDB faces are below " + thr + "%");
			}
		};
		threshSpin.addChangeListener(new ChangeListener() {
			public void stateChanged(ChangeEvent e) {
				refreshSelection.run();
			}
		});
		refreshSelection.run();

		final JCheckBox cbHair = new JCheckBox("Also remove GDB hair", true);
		final JCheckBox cbGeneric = new JCheckBox("Assign generic faces (by nationality) to removed players", false);
		final boolean[] changed = { false };

		JButton removeBut = new JButton("Remove selected faces");
		removeBut.setFont(removeBut.getFont().deriveFont(Font.BOLD));
		removeBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				List<Row> sel = list.getSelectedValuesList();
				if (sel.isEmpty()) {
					JOptionPane.showMessageDialog(d, "No players selected (increase the % threshold or select rows manually).",
							"Check faces", JOptionPane.INFORMATION_MESSAGE);
					return;
				}
				List<Player> ps = new ArrayList<Player>(sel.size());
				for (Row r : sel) {
					ps.add(r.player);
				}
				String msg = "Remove the GDB face" + (cbHair.isSelected() ? " and hair" : "") + " of " + ps.size()
						+ (ps.size() == 1 ? " player" : " players") + "?"
						+ (cbGeneric.isSelected() ? "\nGeneric regional PES 6 build faces will also be assigned." : "")
						+ "\n\nThe map.txt files are backed up and no .bin/.png files are deleted.";
				if (JOptionPane.showConfirmDialog(d, msg, "Check faces", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
					return;
				}
				try {
					StringBuilder rep = new StringBuilder();
					rep.append(CleanLook.clean(of, gdb, ps, true, cbHair.isSelected(), false));
					if (cbGeneric.isSelected()) {
						rep.append("\n\n").append(GenericLook.assign(of, ps, false));
					}
					changed[0] = true;
					// Refresh remaining GDB faces in the dialog
					List<Row> rem = evaluate(gdb, squad);
					model.clear();
					for (Row r : rem) {
						model.addElement(r);
					}
					refreshSelection.run();
					JOptionPane.showMessageDialog(d, rep.toString(), "Check faces", JOptionPane.INFORMATION_MESSAGE);
					if (model.isEmpty()) {
						d.dispose();
					}
				} catch (Exception ex) {
					JOptionPane.showMessageDialog(d, "Could not remove faces: " + ex.getMessage(),
							"Check faces", JOptionPane.ERROR_MESSAGE);
				}
			}
		});
		JButton closeBut = new JButton("Close");
		closeBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				d.dispose();
			}
		});

		JPanel thrRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		thrRow.add(new JLabel("Remove if name match is below:"));
		thrRow.add(threshSpin);
		thrRow.add(new JLabel("%   (60% recommended: real matches score 70-100%)"));

		JPanel north = new JPanel(new BorderLayout());
		north.setBorder(BorderFactory.createEmptyBorder(4, 6, 2, 6));
		north.add(thrRow, BorderLayout.NORTH);
		north.add(summaryLab, BorderLayout.SOUTH);

		JScrollPane sp = new JScrollPane(list);
		sp.setPreferredSize(new Dimension(560, 340));

		JPanel opts = new JPanel(new GridLayout(0, 1, 2, 2));
		opts.setBorder(BorderFactory.createEmptyBorder(4, 8, 2, 8));
		opts.add(cbHair);
		opts.add(cbGeneric);

		JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
		btns.add(removeBut);
		btns.add(closeBut);

		JPanel south = new JPanel(new BorderLayout());
		south.add(opts, BorderLayout.CENTER);
		south.add(btns, BorderLayout.SOUTH);

		d.getContentPane().setLayout(new BorderLayout());
		d.getContentPane().add(north, BorderLayout.NORTH);
		d.getContentPane().add(sp, BorderLayout.CENTER);
		d.getContentPane().add(south, BorderLayout.SOUTH);
		d.pack();
		d.setLocationRelativeTo(parent);
		d.setVisible(true);
		return changed[0];
	}
}
