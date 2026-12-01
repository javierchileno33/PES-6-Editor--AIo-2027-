/*
 * PES Editor AIo - "Clean look": takes away the face, hair and tattoos (skin
 * texture) a player brought from another patch, so he gets a plain look of
 * this game. Height, weight, skin colour and abilities are not touched.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;

final class CleanLook {

	/**
	 * Hair ids from 1026 up are the special hairs of the game (they change from
	 * one PES version or patch to another; PES Editor's converter only maps
	 * those). Below that are the standard styles; 0 is the most common one
	 * (656 players in a clean PES 6 option file).
	 */
	static final int SPECIAL_HAIR = 1026, PLAIN_HAIR = 0;

	private CleanLook() {
	}

	/** What the player has that "clean look" would take away (empty = already plain). */
	static List<String> what(OptionFile of, GdbAssets gdb, int id) {
		List<String> l = new ArrayList<String>();
		if (gdb != null && gdb.ok()) {
			if (gdb.mapped("faces", id) != null) {
				l.add("face (GDB)");
			}
			if (gdb.mapped("hair", id) != null) {
				l.add("hair (GDB)");
			}
			if (gdb.mapped("skins", id) != null) {
				l.add("tattoos (GDB)");
			}
		}
		if (Stats.getValue(of, id, Stats.faceType) != 0) {
			l.add("special face");
		}
		if (Stats.getValue(of, id, Stats.hair) >= SPECIAL_HAIR) {
			l.add("special hair");
		}
		return l;
	}

	/**
	 * Cleans the players: GDB faces / hair / skins lines commented out (map.txt
	 * backed up) and, in the option file, face type "build" and a plain hair
	 * when the hair was a special one. Returns a report.
	 */
	static String clean(OptionFile of, GdbAssets gdb, List<Player> players, boolean face, boolean hair,
			boolean tattoos) throws java.io.IOException {
		String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
		int nFace = 0, nHair = 0, nSkin = 0, nGloves = 0, nOf = 0;
		String[] cats = { "faces", "hair", "skins" };
		boolean[] on = { face, hair, tattoos };
		boolean gdbOk = gdb != null && gdb.ok();
		for (int c = 0; c < cats.length && gdbOk; c++) {
			if (!on[c]) {
				continue;
			}
			Set<Integer> ids = new HashSet<Integer>();
			for (Player p : players) {
				if (gdb.mapped(cats[c], p.index) != null) {
					ids.add(Integer.valueOf(p.index));
					if (c == 2 && gdb.mapped2("skins", p.index) != null) {
						nGloves++;
					}
				}
			}
			if (!ids.isEmpty()) {
				TeamTransfer.editMap(gdb, cats[c], ids, -1, null, stamp, "clean look");
				if (c == 0) {
					nFace = ids.size();
				} else if (c == 1) {
					nHair = ids.size();
				} else {
					nSkin = ids.size();
				}
			}
		}
		for (Player p : players) {
			boolean ch = false;
			if (face && Stats.getValue(of, p.index, Stats.faceType) != 0) {
				Stats.setValue(of, p.index, Stats.faceType, 0);
				Stats.setValue(of, p.index, Stats.face, 0);
				ch = true;
			}
			if (hair && Stats.getValue(of, p.index, Stats.hair) >= SPECIAL_HAIR) {
				Stats.setValue(of, p.index, Stats.hair, PLAIN_HAIR);
				ch = true;
			}
			if (ch) {
				nOf++;
			}
		}
		if (gdbOk) {
			gdb.invalidate();
		}
		StringBuilder r = new StringBuilder();
		r.append(players.size()).append(players.size() == 1 ? " player cleaned.\n\n" : " players cleaned.\n\n");
		if (gdbOk) {
			r.append("GDB: ").append(nFace).append(" faces, ").append(nHair).append(" hair, ").append(nSkin)
					.append(" tattoos taken away");
			if (nFace + nHair + nSkin > 0) {
				r.append("\n(the lines are commented out in map.txt, backup map.txt.bak-").append(stamp)
						.append("; the files are not deleted)");
			}
			r.append('\n');
			if (nGloves > 0) {
				r.append(nGloves).append(" of them also had gloves on the same tattoos line: the gloves go too.\n");
			}
		} else {
			r.append("The GDB of this patch was not found: only the option file was changed.\n");
		}
		r.append("Option file: ").append(nOf).append(" players with a special face or hair now have a plain one ")
				.append("(remember File > Save).\nHeight, weight, skin colour and abilities were not changed.");
		return r.toString();
	}

	/** The window: the squad with multiple selection (Ctrl+A, Ctrl+click, Shift+click). */
	static boolean show(Component parent, final OptionFile of, final List<Player> squad, int[] preselect,
			String team) {
		final GdbAssets gdb = PatchConfig.get(of).gdb();
		Window w = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
		final JDialog d = new JDialog(w, "Clean look - " + team, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
		final JList list = new JList(squad.toArray());
		list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		list.setCellRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			public Component getListCellRendererComponent(JList l, Object v, int i, boolean s, boolean f) {
				Player p = (Player) v;
				List<String> has = what(of, gdb, p.index);
				String t = "<html>" + KitsDialog.esc(p.name) + (has.isEmpty() ? "&nbsp;&nbsp;<font color='#888888'>(plain)</font>"
						: "&nbsp;&nbsp;<font color='#b05000'>" + KitsDialog.esc(String.join(", ", has)) + "</font>") + "</html>";
				return super.getListCellRendererComponent(l, t, i, s, f);
			}
		});
		if (preselect != null) {
			list.setSelectedIndices(preselect);
		}
		JScrollPane sp = new JScrollPane(list);
		sp.setPreferredSize(new Dimension(420, 380));

		final JCheckBox cbFace = new JCheckBox("Face", true);
		final JCheckBox cbHair = new JCheckBox("Hair", true);
		final JCheckBox cbSkin = new JCheckBox("Tattoos (skin texture)", true);
		final JCheckBox cbGeneric = new JCheckBox("Assign generic faces (by nationality)", false);
		cbGeneric.setToolTipText("Gives each chosen player a regional PES 6 internal build face, standard hair and skin tone based on nationality");
		final JCheckBox cbKeepSkin = new JCheckBox("Keep current skin colour", false);
		cbKeepSkin.setEnabled(false);
		cbGeneric.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				cbKeepSkin.setEnabled(cbGeneric.isSelected());
			}
		});
		JButton all = new JButton("Select all (Ctrl+A)");
		all.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				list.setSelectionInterval(0, list.getModel().getSize() - 1);
				list.requestFocusInWindow();
			}
		});
		JButton noGdb = new JButton("Select without GDB face");
		noGdb.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				boolean gdbOk = gdb != null && gdb.ok();
				List<Integer> idxs = new ArrayList<Integer>();
				for (int i = 0; i < squad.size(); i++) {
					if (!gdbOk || gdb.mapped("faces", squad.get(i).index) == null) {
						idxs.add(Integer.valueOf(i));
					}
				}
				int[] arr = new int[idxs.size()];
				for (int i = 0; i < arr.length; i++) {
					arr[i] = idxs.get(i).intValue();
				}
				list.setSelectedIndices(arr);
				list.requestFocusInWindow();
			}
		});
		final JButton go = new JButton("Clean look");
		go.setFont(go.getFont().deriveFont(java.awt.Font.BOLD));
		JButton close = new JButton("Close");
		final boolean[] changed = { false };
		close.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				d.setVisible(false);
			}
		});
		go.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				Object[] sel = list.getSelectedValues();
				if (sel.length == 0) {
					JOptionPane.showMessageDialog(d, "Choose the players first (Ctrl+A for the whole squad, "
							+ "Ctrl+click to add one).", "Clean look", JOptionPane.INFORMATION_MESSAGE);
					return;
				}
				boolean doClean = cbFace.isSelected() || cbHair.isSelected() || cbSkin.isSelected();
				boolean doGen = cbGeneric.isSelected();
				if (!doClean && !doGen) {
					return;
				}
				List<Player> ps = new ArrayList<Player>();
				for (Object o : sel) {
					ps.add((Player) o);
				}
				StringBuilder msg = new StringBuilder();
				if (doClean) {
					String parts = (cbFace.isSelected() ? "face, " : "") + (cbHair.isSelected() ? "hair, " : "")
							+ (cbSkin.isSelected() ? "tattoos, " : "");
					parts = parts.substring(0, parts.length() - 2);
					msg.append("Take away the ").append(parts).append(" of ").append(ps.size())
							.append(ps.size() == 1 ? " player" : " players").append("?\n");
				}
				if (doGen) {
					msg.append("Assign generic regional PES 6 build faces (by nationality) to ").append(ps.size())
							.append(ps.size() == 1 ? " player" : " players").append("?\n");
				}
				msg.append("\nHeight, weight and abilities stay as they are.");
				if (doClean) {
					msg.append("\nThe GDB map.txt files are backed up and no file is deleted.");
				}
				if (JOptionPane.showConfirmDialog(d, msg.toString(), "Clean look", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
					return;
				}
				try {
					StringBuilder rep = new StringBuilder();
					if (doClean) {
						rep.append(clean(of, gdb, ps, cbFace.isSelected(), cbHair.isSelected(), cbSkin.isSelected()));
					}
					if (doGen) {
						if (rep.length() > 0) {
							rep.append("\n\n");
						}
						rep.append(GenericLook.assign(of, ps, cbKeepSkin.isSelected()));
					}
					changed[0] = true;
					list.repaint();
					JOptionPane.showMessageDialog(d, rep.toString(), "Clean look", JOptionPane.INFORMATION_MESSAGE);
				} catch (Exception ex) {
					JOptionPane.showMessageDialog(d, "Could not clean: " + ex.getMessage()
							+ "\n(Is a map.txt open in another program?)", "Clean look", JOptionPane.ERROR_MESSAGE);
				}
			}
		});

		JPanel north = new JPanel(new BorderLayout());
		north.setBorder(BorderFactory.createEmptyBorder(6, 6, 2, 6));
		north.add(new JLabel("<html>Use it after importing a team or a player from another patch: his face, hair "
				+ "and tattoos go back to a plain look of this game, or assign generic regional faces.<br>"
				+ "Choose the players: <b>Ctrl+A</b> all, <b>Ctrl+click</b> one more, <b>Shift+click</b> a range.</html>"),
				BorderLayout.CENTER);
		JPanel opts = new JPanel(new GridLayout(0, 1, 2, 2));
		opts.setBorder(BorderFactory.createTitledBorder("Take away"));
		opts.add(cbFace);
		opts.add(cbHair);
		opts.add(cbSkin);
		opts.add(all);
		opts.add(noGdb);
		JPanel genOpts = new JPanel(new GridLayout(0, 1, 2, 2));
		genOpts.setBorder(BorderFactory.createTitledBorder("Generic faces"));
		genOpts.add(cbGeneric);
		genOpts.add(cbKeepSkin);
		JPanel east = new JPanel(new BorderLayout(0, 6));
		east.add(opts, BorderLayout.NORTH);
		east.add(genOpts, BorderLayout.CENTER);
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
		buttons.add(go);
		buttons.add(close);
		JPanel main = new JPanel(new BorderLayout(6, 6));
		main.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
		main.add(north, BorderLayout.NORTH);
		main.add(sp, BorderLayout.CENTER);
		main.add(east, BorderLayout.EAST);
		main.add(buttons, BorderLayout.SOUTH);
		d.getContentPane().add(main);
		d.getRootPane().setDefaultButton(go);
		d.pack();
		d.setLocationRelativeTo(parent);
		d.setVisible(true);
		return changed[0];
	}
}
