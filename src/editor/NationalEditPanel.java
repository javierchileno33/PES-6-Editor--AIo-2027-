package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Right-hand panel of the Team tab when a national team (0..63) is selected:
 * edit its in-game name, 3-letter acronym and flag slot (in PES6.exe, backed
 * up), load a custom PNG flag (in 0_text.afs #535/#536 via afs2fs), open its
 * kitserver kits and open its squad/tactics.
 */
final class NationalEditPanel extends JPanel {

	private final OptionFile of;
	private final TeamPanel teamPan;

	private int natIndex = -1; // 0..63
	private int currentFlag = -1;

	private final JTextField nameField = new JTextField(16);
	private final JTextField abvField = new JTextField(4);
	private final JButton saveNameBut = new JButton("Save");
	private final JButton saveAbvBut = new JButton("Save");
	private final JButton flagBut = new JButton();
	private final JButton chooseFlagBut = new JButton("Choose flag...");
	private final JButton pngFlagBut = new JButton("Load flag (PNG)...");
	private final JButton kitsBut = new JButton("Kits...");
	private final JButton squadBut = new JButton("Squad and tactics...");
	private final JLabel statusLabel = new JLabel(" ");

	private static File lastPngDir;

	NationalEditPanel(OptionFile opf, TeamPanel tp) {
		of = opf;
		teamPan = tp;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

		nameField.setToolTipText("In-game national team name (stored in PES6.exe)");
		abvField.setToolTipText("3-letter acronym (stored in PES6.exe)");
		ActionListener saveNameAct = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				saveNameAndAbv(true);
			}
		};
		ActionListener saveAbvAct = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				saveNameAndAbv(false);
			}
		};
		nameField.addActionListener(saveNameAct);
		saveNameBut.addActionListener(saveNameAct);
		abvField.addActionListener(saveAbvAct);
		saveAbvBut.addActionListener(saveAbvAct);

		JPanel nameRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 2));
		nameRow.add(new JLabel("Name:"));
		nameRow.add(nameField);
		nameRow.add(saveNameBut);

		JPanel abvRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 2));
		abvRow.add(new JLabel("Short name:"));
		abvRow.add(abvField);
		abvRow.add(saveAbvBut);

		JLabel flagLab = new JLabel("Flag");
		flagLab.setAlignmentX(CENTER_ALIGNMENT);
		flagBut.setAlignmentX(CENTER_ALIGNMENT);
		flagBut.setPreferredSize(new Dimension(76, 76));
		flagBut.setMaximumSize(new Dimension(76, 76));
		flagBut.setBackground(new Color(204, 204, 204));
		flagBut.setToolTipText("Click to choose one of the patch's flags (PES6.exe)");
		ActionListener pickFlagAct = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				chooseFlag();
			}
		};
		flagBut.addActionListener(pickFlagAct);
		chooseFlagBut.addActionListener(pickFlagAct);

		pngFlagBut.setToolTipText("Replace this flag image in 0_text.afs #535/#536 via Kitserver afs2fs");
		pngFlagBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				loadFlagPng();
			}
		});
		JPanel flagBtns = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 2));
		flagBtns.add(chooseFlagBut);
		flagBtns.add(pngFlagBut);

		kitsBut.setToolTipText("Kitserver kits (GDB\\uni) of this national team");
		kitsBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (natIndex >= 0) {
					int listIdx = Clubs.total + natIndex;
					KitsDialog.open(NationalEditPanel.this, of, listIdx, teamPan.teamTitle(listIdx).trim());
				}
			}
		});
		squadBut.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (natIndex >= 0) {
					teamPan.openSquad(Clubs.total + natIndex);
				}
			}
		});
		JPanel actBtns = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
		actBtns.add(kitsBut);
		actBtns.add(squadBut);

		statusLabel.setAlignmentX(CENTER_ALIGNMENT);
		statusLabel.setFont(statusLabel.getFont().deriveFont(10.5f));
		statusLabel.setForeground(new Color(0x55, 0x55, 0x55));

		add(nameRow);
		add(abvRow);
		add(Box.createRigidArea(new Dimension(0, 10)));
		add(flagLab);
		add(Box.createRigidArea(new Dimension(0, 4)));
		add(flagBut);
		add(Box.createRigidArea(new Dimension(0, 4)));
		add(flagBtns);
		add(Box.createRigidArea(new Dimension(0, 16)));
		add(actBtns);
		add(Box.createRigidArea(new Dimension(0, 12)));
		add(statusLabel);
	}

	void showTeam(int n) {
		natIndex = n;
		NationalTeamExe ex = NationalTeamExe.of(of);
		boolean exeOk = ex != null && ex.ok();
		if (exeOk) {
			nameField.setText(ex.names[n]);
			abvField.setText(ex.abvs[n]);
			currentFlag = ex.flags[n];
			statusLabel.setText("<html><center>Name, short name and flag slot are saved directly in PES6.exe (backed up).<br>"
					+ "Custom PNG flags go in kitserver\\dat\\0_text.afs (afs2fs). Close the game before saving.</center></html>");
		} else {
			nameField.setText(TeamNames.national(of, n));
			abvField.setText("");
			currentFlag = n < 57 ? n : -1;
			statusLabel.setText("<html><center><font color='#a04000'>"
					+ (ex != null && ex.problem != null ? ex.problem : "PES6.exe not configured")
					+ "</font><br>Kits and squad still work; set up Tools &gt; Folders of this patch to edit name/flag.</center></html>");
		}
		nameField.setEnabled(exeOk);
		abvField.setEnabled(exeOk);
		saveNameBut.setEnabled(exeOk);
		saveAbvBut.setEnabled(exeOk);
		chooseFlagBut.setEnabled(exeOk);
		flagBut.setEnabled(exeOk);
		pngFlagBut.setEnabled(currentFlag >= 0 && GameEmblems.canSwapInAfs2fs(of));
		refreshFlagIcon();
	}

	private void refreshFlagIcon() {
		BufferedImage img = currentFlag >= 0 ? PatchConfig.get(of).emblem(currentFlag) : null;
		if (img != null) {
			flagBut.setIcon(new ImageIcon(img));
			flagBut.setText("");
		} else {
			flagBut.setIcon(null);
			flagBut.setText(currentFlag >= 0 ? "#" + currentFlag : "?");
		}
	}

	private void saveNameAndAbv(boolean fromName) {
		if (natIndex < 0) {
			return;
		}
		NationalTeamExe ex = NationalTeamExe.read(ExeLeagues.exeOf(of));
		if (!ex.ok()) {
			JOptionPane.showMessageDialog(this, ex.problem, "National team", JOptionPane.WARNING_MESSAGE);
			return;
		}
		String newName = nameField.getText().trim();
		String newAbv = abvField.getText().trim().toUpperCase();
		boolean nameOk = newName.length() > 0 && newName.length() <= 32;
		boolean abvOk = newAbv.length() == 3;
		if (fromName && !nameOk) {
			JOptionPane.showMessageDialog(this, "National team name must be 1 to 32 characters.",
					"National team", JOptionPane.WARNING_MESSAGE);
			return;
		}
		if (!fromName && !abvOk) {
			JOptionPane.showMessageDialog(this, "Short name (acronym) must be exactly 3 characters.",
					"National team", JOptionPane.WARNING_MESSAGE);
			return;
		}
		try {
			String stamp = ExeLeagues.stamp();
			ex.saveTeam(natIndex, nameOk ? newName : null, abvOk ? newAbv : null, -1, stamp);
			NationalTeamExe.forget();
			int keep = Clubs.total + natIndex;
			teamPan.refresh();
			teamPan.selectTeam(keep);
			JOptionPane.showMessageDialog(this, "Saved to PES6.exe (backup: " + ex.exe.getName() + ".bak-" + stamp + ").",
					"National team", JOptionPane.INFORMATION_MESSAGE);
		} catch (Exception e) {
			JOptionPane.showMessageDialog(this, "Could not save to PES6.exe:\n" + e.getMessage(),
					"National team", JOptionPane.ERROR_MESSAGE);
		}
	}

	private void chooseFlag() {
		if (natIndex < 0) {
			return;
		}
		NationalTeamExe ex = NationalTeamExe.read(ExeLeagues.exeOf(of));
		if (!ex.ok()) {
			JOptionPane.showMessageDialog(this, ex.problem, "Choose flag", JOptionPane.WARNING_MESSAGE);
			return;
		}
		GameEmblems ge = PatchConfig.get(of).emblems();
		if (ge == null || !ge.ok()) {
			JOptionPane.showMessageDialog(this, "Could not read the game flags (0_text.afs).\n"
					+ "Set up Tools > Folders of this patch first.", "Choose flag", JOptionPane.WARNING_MESSAGE);
			return;
		}
		int flagCount = Math.min(Clubs.firstDefEmblem, ge.total());
		Window owner = SwingUtilities.getWindowAncestor(this);
		final JDialog dlg = new JDialog(owner, "Choose flag for " + ex.names[natIndex],
				JDialog.ModalityType.APPLICATION_MODAL);
		final int[] chosen = { -1 };
		JPanel grid = new JPanel(new GridLayout(0, 10, 4, 4));
		grid.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		for (int i = 0; i < flagCount; i++) {
			final int fid = i;
			BufferedImage img = ge.get(i);
			JButton b = new JButton(img != null ? new ImageIcon(img) : null);
			if (img == null) {
				b.setText("#" + i);
			}
			b.setPreferredSize(new Dimension(56, 56));
			b.setToolTipText("Flag #" + i + (i < Stats.nation.length ? " (" + Stats.nation[i] + ")" : ""));
			if (i == currentFlag) {
				b.setBorder(BorderFactory.createLineBorder(new Color(0x00, 0x70, 0xCC), 3));
			}
			b.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					chosen[0] = fid;
					dlg.dispose();
				}
			});
			grid.add(b);
		}
		JScrollPane sp = new JScrollPane(grid);
		sp.setPreferredSize(new Dimension(640, 440));
		dlg.getContentPane().setLayout(new BorderLayout());
		dlg.getContentPane().add(new JLabel("  Click a flag to assign it to " + ex.names[natIndex] + " (writes PES6.exe):"),
				BorderLayout.NORTH);
		dlg.getContentPane().add(sp, BorderLayout.CENTER);
		dlg.pack();
		dlg.setLocationRelativeTo(owner);
		dlg.setVisible(true);

		if (chosen[0] >= 0 && chosen[0] != currentFlag) {
			try {
				String stamp = ExeLeagues.stamp();
				ex.saveTeam(natIndex, null, null, chosen[0], stamp);
				NationalTeamExe.forget();
				currentFlag = chosen[0];
				refreshFlagIcon();
				JOptionPane.showMessageDialog(this, "Flag #" + currentFlag + " assigned in PES6.exe (backup: "
						+ ex.exe.getName() + ".bak-" + stamp + ").", "Choose flag", JOptionPane.INFORMATION_MESSAGE);
			} catch (Exception e) {
				JOptionPane.showMessageDialog(this, "Could not save to PES6.exe:\n" + e.getMessage(),
						"Choose flag", JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	private void loadFlagPng() {
		if (natIndex < 0 || currentFlag < 0) {
			return;
		}
		JFileChooser ch = new JFileChooser(TeamTransfer.loadDirPref("lastDir.teamPng", "lastDir.leaguePng"));
		ch.setDialogTitle("Flag image for " + nameField.getText().trim() + " (replaces flag #" + currentFlag + ")");
		ch.setFileFilter(new FileNameExtensionFilter("Images (PNG, JPG, GIF, BMP)", "png", "jpg", "jpeg", "gif", "bmp"));
		if (ch.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		TeamTransfer.saveDirPref("lastDir.teamPng", ch.getSelectedFile().getParentFile());
		try {
			BufferedImage img = ImageIO.read(ch.getSelectedFile());
			if (img == null) {
				throw new Exception("File is not a readable image.");
			}
			img = ImageTools.askBackground(this, img, "Flag for " + nameField.getText().trim());
			if (img == null) {
				return;
			}
			String stamp = ExeLeagues.stamp();
			String rep = GameEmblems.replaceInAfs2fs(of, currentFlag, img, stamp);
			refreshFlagIcon();
			JOptionPane.showMessageDialog(this, rep + "\nNo need to save the option file: the flag is in afs2fs.",
					"Load flag", JOptionPane.INFORMATION_MESSAGE);
		} catch (Exception e) {
			JOptionPane.showMessageDialog(this, "Could not load flag:\n" + e.getMessage(),
					"Load flag", JOptionPane.ERROR_MESSAGE);
		}
	}
}
