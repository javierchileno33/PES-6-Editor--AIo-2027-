package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Shown in the Team tab when a league / group title is selected: its name and
 * the logos the game shows for it (league logo and team selection button).
 */
public class LeagueEditPanel extends JPanel {

	private final OptionFile of;
	private final TeamPanel owner;
	private final JLabel title = new JLabel(" ");
	private final JLabel subtitle = new JLabel(" ");
	private final JTextField nameField = new JTextField(28);
	private final JButton saveName = new JButton("Save name");
	private final JLabel gameNameLabel = new JLabel(" ");
	private final JPanel logos = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 6));
	private final JTextArea status = new JTextArea(4, 50);
	private LeagueGroups.Group group;
	private static File lastDir;

	public LeagueEditPanel(OptionFile opf, TeamPanel tp) {
		super(new BorderLayout(4, 4));
		of = opf;
		owner = tp;
		title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
		title.setAlignmentX(CENTER_ALIGNMENT);
		subtitle.setAlignmentX(CENTER_ALIGNMENT);
		saveName.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				rename();
			}
		});
		nameField.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				rename();
			}
		});
		JPanel head = new JPanel();
		head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
		head.add(title);
		head.add(subtitle);
		JPanel nameRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 2));
		nameRow.add(new JLabel("Name:"));
		nameRow.add(nameField);
		nameRow.add(saveName);
		head.add(nameRow);
		gameNameLabel.setAlignmentX(CENTER_ALIGNMENT);
		gameNameLabel.setFont(gameNameLabel.getFont().deriveFont(Font.PLAIN, 11f));
		head.add(gameNameLabel);
		status.setEditable(false);
		status.setLineWrap(true);
		status.setWrapStyleWord(true);
		status.setOpaque(false);
		status.setFont(status.getFont().deriveFont(11f));
		add(head, BorderLayout.NORTH);
		add(logos, BorderLayout.CENTER);
		add(status, BorderLayout.SOUTH);
	}

	void show(LeagueGroups.Group g) {
		group = g;
		String name = LeagueGroups.name(of, g);
		title.setText(name);
		subtitle.setText(g.size() + (g.national ? " national teams" : " clubs") + "  -  slots set by PES6.exe");
		String inGame = LeagueGroups.gameName(of, g);
		nameField.setText(inGame != null ? inGame : name);
		boolean canRename = !g.national;
		nameField.setEnabled(canRename);
		saveName.setEnabled(canRename);
		if (g.leagueSlot >= 0) {
			String own = GameStrings.leagueText(of, g.leagueSlot);
			gameNameLabel.setText("Name in the game League mode: " + (inGame != null ? inGame
					: own != null ? own + " (the patch's own text)" : "(the game default)"));
		} else {
			gameNameLabel.setText(g.national ? "Region names are set by the game."
					: "This group has no league of its own in the game: the name only changes in the kitserver/editor.");
		}
		logos.removeAll();
		GameTexts tx = PatchConfig.get(of).texts();
		StringBuilder st = new StringBuilder();
		if (!tx.ok()) {
			st.append("League logos not found: ").append(tx.error())
					.append(".\nCheck Tools > Folders of this patch > Auto search.");
		} else {
			// the competition logo is edited in the League/Cup tab; here only the
			// team selector buttons of this group
			for (int i = 0; i < g.menu.length; i++) {
				List<String> m = new ArrayList<String>();
				m.add(g.menu[i]);
				m = present(tx, m);
				if (!m.isEmpty()) {
					logos.add(box(g.menuLabel[i], m, tx));
				}
			}
			st.append("Logos are read from and saved to ").append(tx.file().getAbsolutePath())
					.append(" (or its afs2fs loose file if the patch uses one). A .bak backup is made before changing them.");
			if (logos.getComponentCount() == 0) {
				st.append("\nThis group has no team selector button of its own in the game.");
			}
			if (g.leagueSlot >= 0) {
				st.append("\nThe league logo is in the League/Cup tab (#").append(g.leagueSlot).append(").");
			}
		}
		status.setText(st.toString());
		revalidate();
		repaint();
	}

	private static List<String> present(GameTexts tx, List<String> names) {
		List<String> l = new ArrayList<String>();
		for (String n : names) {
			if (tx.has(n)) {
				l.add(n);
			}
		}
		return l;
	}

	private JPanel box(String label, final List<String> names, final GameTexts tx) {
		JPanel b = new JPanel(new BorderLayout(2, 2));
		b.setBorder(BorderFactory.createTitledBorder(label));
		final BufferedImage img = tx.image(names.get(0));
		JPanel pic = new JPanel() {
			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				// checkerboard so transparency is visible
				for (int y = 0; y < getHeight(); y += 8) {
					for (int x = 0; x < getWidth(); x += 8) {
						g.setColor(((x + y) / 8) % 2 == 0 ? new Color(210, 210, 210) : new Color(240, 240, 240));
						g.fillRect(x, y, 8, 8);
					}
				}
				if (img != null) {
					double k = Math.min((getWidth() - 4) / (double) img.getWidth(), (getHeight() - 4)
							/ (double) img.getHeight());
					int w = (int) (img.getWidth() * k), h = (int) (img.getHeight() * k);
					g.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
				}
			}
		};
		pic.setPreferredSize(new Dimension(150, 150));
		JButton change = new JButton("Change image...");
		change.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				change(names);
			}
		});
		JButton export = new JButton("Save PNG...");
		export.setEnabled(img != null);
		export.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				export(img, names.get(0));
			}
		});
		JPanel bt = new JPanel(new GridLayout(0, 1, 2, 2));
		bt.add(change);
		bt.add(export);
		b.add(pic, BorderLayout.CENTER);
		b.add(bt, BorderLayout.SOUTH);
		return b;
	}

	private void change(List<String> names) {
		JFileChooser ch = new JFileChooser(TeamTransfer.loadDirPref("lastDir.leaguePng", "lastDir.teamPng"));
		ch.setDialogTitle("Image for " + LeagueGroups.name(of, group) + " (PNG with transparency)");
		ch.setFileFilter(new FileNameExtensionFilter("Images (PNG, JPG, GIF, BMP)", "png", "jpg", "jpeg",
				"gif", "bmp"));
		if (ch.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		TeamTransfer.saveDirPref("lastDir.leaguePng", ch.getSelectedFile().getParentFile());
		try {
			BufferedImage src = ImageIO.read(ch.getSelectedFile());
			if (src == null) {
				throw new Exception("is not an image");
			}
			src = ImageTools.askBackground(this, src, "Change logo");
			if (src == null) {
				return;
			}
			if (JOptionPane.showConfirmDialog(this, "This image will be changed in the game files ("
					+ PatchConfig.get(of).texts().file().getName() + ").\nClose PES 6 before continuing."
					+ "\nA .bak backup is saved the first time. Continue?", "Change logo",
					JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
				return;
			}
			String rep = PatchConfig.get(of).texts().replace(names, src);
			PatchConfig.get(of).reloadTexts();
			show(group);
			owner.repaint();
			JOptionPane.showMessageDialog(this, "Logo changed in:\n" + rep, "Change logo",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (Exception ex) {
			ex.printStackTrace();
			JOptionPane.showMessageDialog(this, "Could not change the logo:\n" + ex.getMessage()
					+ "\n(Is the game running?)", "Change logo", JOptionPane.ERROR_MESSAGE);
		}
	}

	private void export(BufferedImage img, String name) {
		JFileChooser ch = new JFileChooser(lastDir);
		ch.setSelectedFile(new File(ch.getCurrentDirectory(), TeamTransfer.ascii(LeagueGroups.name(of, group))
				+ " - " + name + ".png"));
		if (ch.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		lastDir = ch.getSelectedFile().getParentFile();
		try {
			File f = ch.getSelectedFile();
			if (!f.getName().toLowerCase().endsWith(".png")) {
				f = new File(f.getParentFile(), f.getName() + ".png");
			}
			ImageIO.write(img, "png", f);
		} catch (Exception ex) {
			JOptionPane.showMessageDialog(this, "Could not save:\n" + ex.getMessage());
		}
	}

	private void rename() {
		if (group == null || group.national) {
			return;
		}
		String n = nameField.getText().trim();
		if (n.length() == 0) {
			return;
		}
		try {
			String rep = LeagueGroups.rename(of, group, n);
			owner.refreshKeepSelection();
			JOptionPane.showMessageDialog(this, rep.length() > 0 ? rep : "No changes.", "League name",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (Exception ex) {
			JOptionPane.showMessageDialog(this, "Could not change the name:\n" + ex.getMessage(),
					"League name", JOptionPane.ERROR_MESSAGE);
		}
	}
}
