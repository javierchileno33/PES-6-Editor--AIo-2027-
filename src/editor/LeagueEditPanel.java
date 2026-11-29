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
	private final JButton saveName = new JButton("Guardar nombre");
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
		nameRow.add(new JLabel("Nombre:"));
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
		subtitle.setText(g.size() + (g.national ? " selecciones" : " clubes") + "  -  cupos fijos del juego");
		String inGame = LeagueGroups.gameName(of, g);
		nameField.setText(inGame != null ? inGame : name);
		boolean canRename = !g.national;
		nameField.setEnabled(canRename);
		saveName.setEnabled(canRename);
		if (g.leagueSlot >= 0) {
			gameNameLabel.setText("Nombre en el modo Liga del juego: " + (inGame != null ? inGame : "(el del juego)"));
		} else {
			gameNameLabel.setText(g.national ? "Los nombres de las regiones los fija el juego."
					: "Este grupo no tiene liga propia en el juego: el nombre solo cambia en el kitserver/editor.");
		}
		logos.removeAll();
		GameTexts tx = PatchConfig.get(of).texts();
		StringBuilder st = new StringBuilder();
		if (!tx.ok()) {
			st.append("No encontré los logos de ligas: ").append(tx.error())
					.append(".\nRevisa Tools > Carpetas de este parche > Búsqueda automática.");
		} else {
			List<String> comp = present(tx, g.compTextures());
			if (!comp.isEmpty()) {
				logos.add(box("Logo de la liga", comp, tx));
			}
			for (int i = 0; i < g.menu.length; i++) {
				List<String> m = new ArrayList<String>();
				m.add(g.menu[i]);
				m = present(tx, m);
				if (!m.isEmpty()) {
					logos.add(box(g.menuLabel[i], m, tx));
				}
			}
			st.append("Los logos se leen y se guardan en ").append(tx.file().getAbsolutePath())
					.append(" (o en su archivo suelto de afs2fs si el parche usa uno). Antes de cambiarlos se hace un respaldo .bak.");
			if (logos.getComponentCount() == 0) {
				st.append("\nEste grupo no tiene logos propios en el juego.");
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
		JButton change = new JButton("Cambiar imagen...");
		change.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				change(names);
			}
		});
		JButton export = new JButton("Guardar PNG...");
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
		JFileChooser ch = new JFileChooser(lastDir);
		ch.setDialogTitle("Imagen para " + LeagueGroups.name(of, group) + " (PNG con transparencia)");
		ch.setFileFilter(new FileNameExtensionFilter("Imágenes (PNG, JPG, GIF, BMP)", "png", "jpg", "jpeg",
				"gif", "bmp"));
		if (ch.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		lastDir = ch.getSelectedFile().getParentFile();
		try {
			BufferedImage src = ImageIO.read(ch.getSelectedFile());
			if (src == null) {
				throw new Exception("no es una imagen");
			}
			if (JOptionPane.showConfirmDialog(this, "Se va a cambiar esta imagen en los archivos del juego ("
					+ PatchConfig.get(of).texts().file().getName() + ").\nCierra el PES 6 antes de continuar."
					+ "\nSe guarda un respaldo .bak la primera vez. ¿Continuar?", "Cambiar logo",
					JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
				return;
			}
			String rep = PatchConfig.get(of).texts().replace(names, src);
			PatchConfig.get(of).reloadTexts();
			show(group);
			owner.repaint();
			JOptionPane.showMessageDialog(this, "Logo cambiado en:\n" + rep, "Cambiar logo",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (Exception ex) {
			ex.printStackTrace();
			JOptionPane.showMessageDialog(this, "No se pudo cambiar el logo:\n" + ex.getMessage()
					+ "\n(¿El juego está abierto?)", "Cambiar logo", JOptionPane.ERROR_MESSAGE);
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
			JOptionPane.showMessageDialog(this, "No se pudo guardar:\n" + ex.getMessage());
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
			JOptionPane.showMessageDialog(this, rep.length() > 0 ? rep : "Sin cambios.", "Nombre de la liga",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (Exception ex) {
			JOptionPane.showMessageDialog(this, "No se pudo cambiar el nombre:\n" + ex.getMessage(),
					"Nombre de la liga", JOptionPane.ERROR_MESSAGE);
		}
	}
}
