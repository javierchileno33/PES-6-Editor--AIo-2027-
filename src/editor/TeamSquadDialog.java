package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.datatransfer.DataFlavor;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.TransferHandler;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

/**
 * Right click on a team in the Team tab: squad + tactics (the normal formation
 * editor) with a player card that shows the GDB face, hair and boots and all
 * the player data. Players can be edited from here.
 */
public class TeamSquadDialog extends JDialog {

	private final OptionFile of;
	private final PlayerDialog playerDia;
	private final FormPanel formPan;
	private final byte[] original = new byte[Formations.size];

	private int formIndex; // formation index (clubs: club + 64)
	private int squadTeam; // squad index (clubs: club + 73)
	private boolean cancelled;
	private String teamTitle = "";

	private final HeadRender.View facePic = new HeadRender.View(140, 168, -18);
	private final HeadRender.View hairPic = new HeadRender.View(140, 118, 155);
	private final Picture bootPic = new Picture(176, 140);
	private final JLabel faceCap = caption();
	private final JLabel hairCap = caption();
	private final JLabel bootCap = caption();
	private final JEditorPane info = new JEditorPane();
	private final JButton editButton = new JButton("Edit player...");
	private final JButton deleteButton = new JButton("Delete player");
	private final JButton exportButton = new JButton("Export player...");
	private final JButton importButton = new JButton("Import player...");
	private final JButton cleanButton = new JButton("Clean look...");
	private final JButton genericButton = new JButton("Assign generic looks...");

	public TeamSquadDialog(Frame owner, OptionFile opf, PlayerDialog pd) {
		super(owner, "Squad and tactics", true);
		of = opf;
		playerDia = pd;
		formPan = new FormPanel(of);

		formPan.squadList.addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {
				if (!e.getValueIsAdjusting()) {
					showPlayer();
				}
			}
		});
		formPan.squadList.addMouseListener(new MouseAdapter() {
			public void mouseClicked(MouseEvent e) {
				if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 2) {
					editSelected();
				}
			}
		});
		formPan.squadList.setToolTipText("Double click: edit player");

		// player card
		JPanel pics = new JPanel(new BorderLayout(6, 0));
		JPanel left = new JPanel(new BorderLayout());
		left.add(box(facePic, faceCap, "Face"), BorderLayout.NORTH);
		left.add(box(hairPic, hairCap, "Hair"), BorderLayout.SOUTH);
		pics.add(left, BorderLayout.WEST);
		pics.add(box(bootPic, bootCap, "Boots"), BorderLayout.CENTER);
		assetEditing(facePic, "faces");
		assetEditing(hairPic, "hair");
		bootsEditing(bootPic);

		info.setContentType("text/html");
		info.setEditable(false);
		JScrollPane infoScroll = new JScrollPane(info);
		infoScroll.setPreferredSize(new Dimension(300, 300));

		editButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				editSelected();
			}
		});
		editButton.setEnabled(false);
		deleteButton.setBackground(new Color(0xC6, 0x28, 0x28));
		deleteButton.setForeground(Color.WHITE);
		deleteButton.setOpaque(true);
		deleteButton.setFont(deleteButton.getFont().deriveFont(Font.BOLD));
		deleteButton.setToolTipText("Removes the player from all his teams and clears his data (asks for confirmation)");
		deleteButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				deleteSelected();
			}
		});
		exportButton.setToolTipText("Saves the player (data + face, hair, boots and skin from the GDB) to a file ."
				+ PlayerTransfer.EXT);
		exportButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				exportSelected();
			}
		});
		importButton.setToolTipText("Brings an exported player: replaces the selected one or takes a free place");
		importButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				importPlayer();
			}
		});
		deleteButton.setEnabled(false);
		exportButton.setEnabled(false);
		cleanButton.setToolTipText("Takes away the face, hair and tattoos of the chosen players (use it after importing "
				+ "a team or a player)");
		cleanButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				cleanLook();
			}
		});
		genericButton.setToolTipText("Assigns regional PES 6 internal build faces, hair and skin tones "
				+ "based on each player's nationality (players without a GDB face preselected)");
		genericButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				assignGenericLooks();
			}
		});
		formPan.squadBottom.setBorder(BorderFactory.createEmptyBorder(4, 2, 2, 2));
		formPan.squadBottom.add(cleanButton);
		formPan.squadBottom.add(genericButton);

		JPanel editRow = new JPanel(new java.awt.GridLayout(2, 2, 4, 4));
		editRow.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
		editRow.add(editButton);
		editRow.add(deleteButton);
		editRow.add(exportButton);
		editRow.add(importButton);

		JPanel card = new JPanel(new BorderLayout(0, 4));
		card.setBorder(BorderFactory.createTitledBorder("Player"));
		card.add(pics, BorderLayout.NORTH);
		card.add(infoScroll, BorderLayout.CENTER);
		card.add(editRow, BorderLayout.SOUTH);
		card.setPreferredSize(new Dimension(360, 680));

		JButton accept = new JButton("OK");
		accept.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				cancelled = false;
				setVisible(false);
			}
		});
		JButton cancel = new JButton("Cancel tactics");
		cancel.setToolTipText("Undoes the formation/tactics changes made in this window "
				+ "(players edited with 'OK' are kept)");
		cancel.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				cancelled = true;
				setVisible(false);
			}
		});
		JPanel buttons = new JPanel();
		buttons.add(accept);
		buttons.add(cancel);

		JPanel main = new JPanel(new BorderLayout(6, 0));
		main.add(formPan, BorderLayout.CENTER);
		main.add(card, BorderLayout.EAST);
		main.add(buttons, BorderLayout.SOUTH);
		getContentPane().add(main);

		setDefaultCloseOperation(HIDE_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			public void windowClosing(WindowEvent e) {
				cancelled = false; // closing with X keeps the changes
			}
		});
		pack();
	}

	/**
	 * @param listIndex
	 *            index in the Team tab list (clubs first, then national and
	 *            extra teams)
	 * @return the squad index that was shown (for Squads.fixForm)
	 */
	public int show(int listIndex, String title) {
		if (listIndex < Clubs.total) {
			formIndex = listIndex + 64;
			squadTeam = listIndex + 73;
		} else {
			formIndex = listIndex - Clubs.total;
			squadTeam = formIndex;
		}
		String grp = PatchConfig.get(of).group(of, listIndex);
		teamTitle = title.trim();
		setTitle("Squad and tactics - " + title.trim() + (grp.length() > 0 ? "  (" + grp + ")" : ""));
		int a = Formations.startAdr + (formIndex * Formations.size);
		System.arraycopy(of.data, a, original, 0, Formations.size);
		cancelled = false;
		formPan.refresh(formIndex);
		if (formPan.squadList.getModel().getSize() > 0) {
			formPan.squadList.setSelectedIndex(0);
		}
		showPlayer();
		setLocationRelativeTo(getOwner());
		setVisible(true);
		if (cancelled) {
			System.arraycopy(original, 0, of.data, a, Formations.size);
		}
		Squads.fixForm(of, squadTeam, false);
		return squadTeam;
	}

	private Player selected() {
		Object o = formPan.squadList.getSelectedValue();
		if (o instanceof Player && ((Player) o).index != 0) {
			return (Player) o;
		}
		return null;
	}

	/** Clean look for players of this squad (the selected one comes preselected). */
	private void cleanLook() {
		java.util.List<Player> ps = new java.util.ArrayList<Player>();
		int pre = -1;
		int sel = formPan.squadList.getSelectedIndex();
		for (int k = 0; k < formPan.squadList.getModel().getSize(); k++) {
			Object o = formPan.squadList.getModel().getElementAt(k);
			if (o instanceof Player && ((Player) o).index > 0) {
				if (k == sel) {
					pre = ps.size();
				}
				ps.add((Player) o);
			}
		}
		if (ps.isEmpty()) {
			return;
		}
		if (CleanLook.show(this, of, ps, pre >= 0 ? new int[] { pre } : null, teamTitle)) {
			formPan.refresh(formIndex);
			if (sel >= 0 && sel < formPan.squadList.getModel().getSize()) {
				formPan.squadList.setSelectedIndex(sel);
			}
			showPlayer();
		}
	}

	/** Assigns regional PES 6 internal build looks to players without a GDB face. */
	private void assignGenericLooks() {
		java.util.List<Player> ps = new java.util.ArrayList<Player>();
		int sel = formPan.squadList.getSelectedIndex();
		for (int k = 0; k < formPan.squadList.getModel().getSize(); k++) {
			Object o = formPan.squadList.getModel().getElementAt(k);
			if (o instanceof Player && ((Player) o).index > 0) {
				ps.add((Player) o);
			}
		}
		if (ps.isEmpty()) {
			return;
		}
		if (GenericLook.show(this, of, ps, teamTitle)) {
			formPan.refresh(formIndex);
			if (sel >= 0 && sel < formPan.squadList.getModel().getSize()) {
				formPan.squadList.setSelectedIndex(sel);
			}
			showPlayer();
		}
	}

	private void editSelected() {
		Player p = selected();
		if (p == null || playerDia == null) {
			return;
		}
		int sel = formPan.squadList.getSelectedIndex();
		int na = numberAdr(sel);
		java.util.List<Integer> others = new java.util.ArrayList<Integer>();
		int size = squadTeam < 64 ? 23 : 32;
		for (int k = 0; k < size && na >= 0; k++) {
			int a = numberAdr(k);
			if (a >= 0 && a != na) {
				Object o = formPan.squadList.getModel().getSize() > k ? formPan.squadList.getModel().getElementAt(k) : null;
				int v = of.toInt(of.data[a]) + 1;
				if (v != 256 && o instanceof Player && ((Player) o).index != 0) {
					others.add(Integer.valueOf(v));
				}
			}
		}
		int[] on = new int[others.size()];
		for (int k = 0; k < on.length; k++) {
			on[k] = others.get(k).intValue();
		}
		playerDia.show(p, na, on);
		formPan.refresh(formIndex);
		if (sel >= 0 && sel < formPan.squadList.getModel().getSize()) {
			formPan.squadList.setSelectedIndex(sel);
		}
		showPlayer();
	}

	/**
	 * Face / hair box: double click opens the GDB browser with name-proximity
	 * recommendations (plus import from file); you can also drop a .bin/.png
	 * from Explorer or right click for more options.
	 */
	private void assetEditing(final javax.swing.JComponent pic, final String cat) {
		final String what = FaceImport.label(cat);
		pic.setToolTipText("Drag to rotate · double click: browse GDB " + what
				+ " (recommended by name) or import · you can also drop a file here · right click: more options");
		pic.addMouseListener(new MouseAdapter() {
			public void mouseClicked(MouseEvent e) {
				if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 2) {
					browseAsset(cat);
				}
			}

			public void mousePressed(MouseEvent e) {
				popup(e);
			}

			public void mouseReleased(MouseEvent e) {
				popup(e);
			}

			private void popup(MouseEvent e) {
				if (!e.isPopupTrigger() || selected() == null) {
					return;
				}
				final Player p = selected();
				JPopupMenu m = new JPopupMenu();
				JMenuItem br = new JMenuItem("Browse GDB " + what + " (recommended by name)...");
				br.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent a) {
						browseAsset(cat);
					}
				});
				m.add(br);
				JMenuItem imp = new JMenuItem("Import " + what + " from file (BIN / PNG)...");
				imp.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent a) {
						importAsset(cat, null);
					}
				});
				m.add(imp);
				JMenuItem rem = new JMenuItem("Remove " + what + " from the GDB (use the game one)");
				rem.setEnabled(PatchConfig.get(of).gdb().mapped(cat, p.index) != null);
				rem.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent a) {
						if (FaceImport.remove(TeamSquadDialog.this, of, p.index, p.name, cat)) {
							showPlayer();
						}
					}
				});
				m.add(rem);
				m.show(pic, e.getX(), e.getY());
			}
		});
		pic.setTransferHandler(new TransferHandler() {
			public boolean canImport(TransferHandler.TransferSupport t) {
				return selected() != null && t.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
			}

			@SuppressWarnings("unchecked")
			public boolean importData(TransferHandler.TransferSupport t) {
				if (!canImport(t)) {
					return false;
				}
				try {
					List<File> files = (List<File>) t.getTransferable().getTransferData(
							DataFlavor.javaFileListFlavor);
					if (files.isEmpty()) {
						return false;
					}
					final File f = files.get(0);
					javax.swing.SwingUtilities.invokeLater(new Runnable() {
						public void run() {
							importAsset(cat, f);
						}
					});
					return true;
				} catch (Exception e) {
					return false;
				}
			}
		});
	}

	/** Boots box: double click opens the picker (all boots of the patch + import). */
	private void bootsEditing(final Picture pic) {
		pic.setToolTipText("Double click: choose boots of the patch or import them from another patch. "
				+ "You can also drop a .png here");
		pic.addMouseListener(new MouseAdapter() {
			public void mouseClicked(MouseEvent e) {
				if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 2) {
					pickBoots();
				}
			}

			public void mousePressed(MouseEvent e) {
				popup(e);
			}

			public void mouseReleased(MouseEvent e) {
				popup(e);
			}

			private void popup(MouseEvent e) {
				if (!e.isPopupTrigger() || selected() == null) {
					return;
				}
				JPopupMenu m = new JPopupMenu();
				JMenuItem ch = new JMenuItem("Choose / import boots...");
				ch.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent a) {
						pickBoots();
					}
				});
				m.add(ch);
				m.show(pic, e.getX(), e.getY());
			}
		});
		pic.setTransferHandler(new TransferHandler() {
			public boolean canImport(TransferHandler.TransferSupport t) {
				return selected() != null && t.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
			}

			@SuppressWarnings("unchecked")
			public boolean importData(TransferHandler.TransferSupport t) {
				if (!canImport(t)) {
					return false;
				}
				try {
					final List<File> files = (List<File>) t.getTransferable().getTransferData(
							DataFlavor.javaFileListFlavor);
					javax.swing.SwingUtilities.invokeLater(new Runnable() {
						public void run() {
							dropBoots(files);
						}
					});
					return true;
				} catch (Exception e) {
					return false;
				}
			}
		});
	}

	private void browseAsset(String cat) {
		Player p = selected();
		if (p != null && FaceChooser.open(this, of, p.index, p.name, teamTitle, cat)) {
			showPlayer();
		}
	}

	private void pickBoots() {
		Player p = selected();
		if (p != null && BootsChooser.pick(this, of, p.index, p.name)) {
			showPlayer();
		}
	}

	/** A .png dropped from Explorer: copy it into GDB\boots and give it to the player. */
	private void dropBoots(List<File> files) {
		Player p = selected();
		GdbAssets g = PatchConfig.get(of).gdb();
		if (p == null || files.isEmpty()) {
			return;
		}
		if (!g.ok()) {
			javax.swing.JOptionPane.showMessageDialog(this, "The GDB folder of this patch was not found.");
			return;
		}
		try {
			BootsChooser.Result r = BootsChooser.importFiles(g, files.subList(0, 1));
			if (r.paths.isEmpty()) {
				javax.swing.JOptionPane.showMessageDialog(this, "Drop a boots .png file.");
				return;
			}
			String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new java.util.Date());
			java.util.List<String> add = new java.util.ArrayList<String>();
			add.add(p.index + ",\"" + r.paths.get(0) + "\"\t\t\t# " + TeamTransfer.ascii(p.name));
			TeamTransfer.editMap(g, "boots", new java.util.HashSet<Integer>(java.util.Arrays.asList(p.index)),
					p.index, add, stamp);
			g.invalidate();
			showPlayer();
		} catch (java.io.IOException e) {
			javax.swing.JOptionPane.showMessageDialog(this, "Could not import: " + e.getMessage());
		}
	}

	private void importAsset(String cat, File dropped) {
		Player p = selected();
		if (p == null) {
			return;
		}
		boolean ok = dropped == null ? FaceImport.menu(this, of, p.index, p.name, teamTitle, cat)
				: FaceImport.importFile(this, of, p.index, p.name, teamTitle, cat, dropped);
		if (ok) {
			showPlayer();
		}
	}

	// ------------------------------------------------------------ delete / export / import player

	/** Squad slot shown at row listIndex of the list (formation order). */
	private int slotOf(int listIndex) {
		return Formations.getSlot(of, formIndex, listIndex);
	}

	/** Puts the squad in plain slot order and makes "Cancel tactics" keep it. */
	private void commitSquad() {
		Squads.fixForm(of, squadTeam, false);
		System.arraycopy(of.data, Formations.startAdr + formIndex * Formations.size, original, 0, Formations.size);
	}

	private void refreshList(int select) {
		formPan.refresh(formIndex);
		int n = formPan.squadList.getModel().getSize();
		if (n > 0) {
			formPan.squadList.setSelectedIndex(Math.max(0, Math.min(select, n - 1)));
		}
		showPlayer();
	}

	private void deleteSelected() {
		Player p = selected();
		if (p == null) {
			return;
		}
		int sel = formPan.squadList.getSelectedIndex();
		commitSquad();
		if (PlayerTransfer.delete(this, of, p.index)) {
			commitSquad();
			refreshList(sel);
		} else {
			refreshList(sel);
		}
	}

	private void exportSelected() {
		Player p = selected();
		if (p != null) {
			PlayerTransfer.export(this, of, p.index, number(formPan.squadList.getSelectedIndex()), teamTitle);
		}
	}

	private void importPlayer() {
		PlayerTransfer.Package pk = PlayerTransfer.choosePackage(this);
		if (pk == null) {
			return;
		}
		int sel = formPan.squadList.getSelectedIndex();
		Player cur = selected();
		int size = squadTeam < 73 ? 23 : 32;
		commitSquad();
		int replaceId = -1, slot = -1;
		if (cur != null) {
			Object[] opts = { "Replace " + cur.name, "Add as a new player", "Cancel" };
			int r = javax.swing.JOptionPane.showOptionDialog(this, "<html>Import <b>" + KitsDialog.esc(pk.name())
					+ "</b>.<br><br><b>Replace</b>: takes the place, id and number of " + KitsDialog.esc(cur.name)
					+ " (his data and face/boots are replaced by the imported ones).<br>"
					+ "<b>Add</b>: comes in as a new player in a free place of " + KitsDialog.esc(teamTitle)
					+ ".</html>", "Import player", javax.swing.JOptionPane.DEFAULT_OPTION,
					javax.swing.JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
			if (r == 0) {
				replaceId = cur.index;
			} else if (r != 1) {
				refreshList(sel);
				return;
			}
		}
		if (replaceId <= 0) {
			// the empty row that was selected, else the first free place of the squad
			if (sel >= 0 && cur == null && sel < size) {
				slot = sel; // after commitSquad the list order is the slot order
				if (TeamTransfer.u16(of.data, TeamTransfer.slotAdr(squadTeam) + slot * 2) != 0) {
					slot = -1;
				}
			}
			for (int k = 0; slot < 0 && k < size; k++) {
				if (TeamTransfer.u16(of.data, TeamTransfer.slotAdr(squadTeam) + k * 2) == 0) {
					slot = k;
				}
			}
			if (slot < 0) {
				javax.swing.JOptionPane.showMessageDialog(this, "The squad of " + teamTitle + " is full ("
						+ size + " players).\nDelete someone or choose a player to replace.",
						"Import player", javax.swing.JOptionPane.WARNING_MESSAGE);
				refreshList(sel);
				return;
			}
		}
		try {
			String rep = PlayerTransfer.apply(of, pk, replaceId, squadTeam, slot, teamTitle);
			commitSquad();
			refreshList(replaceId > 0 ? sel : slot);
			javax.swing.JOptionPane.showMessageDialog(this, rep, "Import player",
					javax.swing.JOptionPane.INFORMATION_MESSAGE);
		} catch (java.io.IOException e) {
			refreshList(sel);
			javax.swing.JOptionPane.showMessageDialog(this, "Could not import: " + e.getMessage(),
					"Import player", javax.swing.JOptionPane.ERROR_MESSAGE);
		}
	}

	private void showPlayer() {
		Player p = selected();
		editButton.setEnabled(p != null);
		deleteButton.setEnabled(p != null);
		exportButton.setEnabled(p != null);
		if (p == null) {
			facePic.set(null, null, " ");
			hairPic.set(null, null, " ");
			bootPic.set(null, null);
			faceCap.setText(" ");
			hairCap.setText(" ");
			bootCap.setText(" ");
			info.setText("<html><body style='font-family:sans-serif;font-size:10px'>"
					+ "<p>Select a player in the list.</p>"
					+ "<p>Double click or <b>Edit player...</b> to change him.</p>"
					+ "</body></html>");
			return;
		}
		int id = p.index;
		GdbAssets G = PatchConfig.get(of).gdb();
		boolean gdb = G.ok();

		// face and hair: the 3D models of the .bin with their (HD) textures
		File fb = gdb ? G.file("faces", id) : null, hb = gdb ? G.file("hair", id) : null;
		HeadRender.Mesh fm = fb != null && fb.isFile() ? HeadRender.load(fb, G.face(id)) : null;
		HeadRender.Mesh hm = hb != null && hb.isFile() ? HeadRender.load(hb, G.hair(id)) : null;
		String noFace = !gdb ? "GDB not found" : G.mapped("faces", id) != null ? "Face file\nnot found"
				: "Game face\n(no GDB)\n\ndouble click: import";
		facePic.set(fm, hm, noFace);
		faceCap.setText(fm != null ? shortName(G.mapped("faces", id)) + (GdbAssets.companionPng(fb) != null ? " · HD" : "")
				: " ");
		hairPic.set(hm == null ? null : fm, hm, !gdb ? " " : G.mapped("hair", id) != null
				? "Hair file\nnot found" : "Game hair\n(no GDB)\ndouble click: import");
		hairCap.setText(hm != null ? shortName(G.mapped("hair", id)) + (GdbAssets.companionPng(hb) != null ? " · HD" : "") : " ");
		BufferedImage boot = gdb ? G.boots(id) : null;
		bootPic.set(boot == null ? null : BootRender.render(boot), null);
		String bootPath = gdb ? G.mapped("boots", id) : null;
		bootCap.setText(boot != null ? shortName(bootPath)
				: (bootPath != null ? "File not found" : "Game boots · double click: choose"));

		info.setText(html(p));
		info.setCaretPosition(0);
	}

	private String html(Player p) {
		int id = p.index;
		StringBuilder s = new StringBuilder();
		s.append("<html><body style='font-family:sans-serif;font-size:9px;margin:2px'>");
		s.append("<div style='font-size:12px'><b>").append(esc(p.name)).append("</b></div>");
		String shirt = p.getShirtName();
		int num = number(formPan.squadList.getSelectedIndex());
		s.append("<div>");
		if (num > 0) {
			s.append("<b>#").append(num).append("</b> &nbsp; ");
		}
		s.append(POS[Math.min(Stats.getValue(of, id, Stats.regPos), POS.length - 1)]);
		s.append(" &nbsp; ID ").append(id);
		if (shirt.length() > 0) {
			s.append(" &nbsp; Shirt: ").append(esc(shirt));
		}
		s.append("</div><table cellspacing=0 cellpadding=1>");
		row(s, "Nationality", Stats.getString(of, id, Stats.nationality));
		row(s, "Age", Stats.getString(of, id, Stats.age));
		row(s, "Height / Weight", Stats.getString(of, id, Stats.height) + " cm / "
				+ Stats.getString(of, id, Stats.weight) + " kg");
		int foot = Stats.getValue(of, id, Stats.foot);
		int side = Stats.getValue(of, id, Stats.favSide);
		row(s, "Foot / Side", (foot == 1 ? "Left" : "Right") + " / "
				+ (side == 0 ? (foot == 1 ? "L" : "R") : side == 1 ? (foot == 1 ? "R" : "L") : "Both"));
		row(s, "Weak foot (acc./freq.)", Stats.getString(of, id, Stats.wfa) + " / "
				+ Stats.getString(of, id, Stats.wff));
		row(s, "Consistency / Condition", Stats.getString(of, id, Stats.consistency) + " / "
				+ Stats.getString(of, id, Stats.condition));
		row(s, "Injury tolerance", Stats.getString(of, id, Stats.injury));
		StringBuilder pos = new StringBuilder();
		for (int i = 0; i < Stats.roles.length; i++) {
			if (i != 1 && Stats.getValue(of, id, Stats.roles[i]) == 1) {
				if (pos.length() > 0) {
					pos.append(", ");
				}
				pos.append(POS[i]);
			}
		}
		row(s, "Positions", pos.toString());
		row(s, "Face", "type " + Stats.getValue(of, id, Stats.faceType) + ", no. "
				+ Stats.getValue(of, id, Stats.face) + ", skin " + (Stats.getValue(of, id, Stats.skin) + 1));
		row(s, "Hair (game)", "no. " + Stats.getValue(of, id, Stats.hair));
		String skinGdb = PatchConfig.get(of).gdb().mapped("skins", id);
		if (skinGdb != null) {
			row(s, "GDB skin/tattoo", shortName(skinGdb));
		}
		s.append("</table>");

		s.append("<div style='margin-top:4px'><b>Abilities</b></div>");
		s.append("<table cellspacing=0 cellpadding=1>");
		for (int i = 0; i < Stats.ability99.length; i += 2) {
			s.append("<tr>");
			cell(s, Stats.ability99[i], id);
			if (i + 1 < Stats.ability99.length) {
				cell(s, Stats.ability99[i + 1], id);
			}
			s.append("</tr>");
		}
		s.append("</table>");

		StringBuilder sp = new StringBuilder();
		for (int i = 0; i < Stats.abilitySpecial.length; i++) {
			if (Stats.getValue(of, id, Stats.abilitySpecial[i]) == 1) {
				if (sp.length() > 0) {
					sp.append(", ");
				}
				sp.append(Stats.abilitySpecial[i].name);
			}
		}
		s.append("<div style='margin-top:4px'><b>Special abilities</b></div><div>")
				.append(sp.length() > 0 ? sp.toString() : "—").append("</div>");
		s.append("</body></html>");
		return s.toString();
	}

	private void cell(StringBuilder s, Stat st, int id) {
		int v = Stats.getValue(of, id, st);
		String bg = v >= 95 ? "#e03030" : v >= 90 ? "#f08020" : v >= 80 ? "#e8c820"
				: v >= 75 ? "#60c040" : "#d8d8d8";
		s.append("<td>").append(esc(st.name)).append("</td><td bgcolor='").append(bg)
				.append("' align=center width=24><b>").append(v).append("</b></td><td width=6></td>");
	}

	private static void row(StringBuilder s, String k, String v) {
		s.append("<tr><td><font color='#555555'>").append(k).append("</font></td><td><b>")
				.append(esc(v)).append("</b></td></tr>");
	}

	private int number(int listIndex) {
		int a = numberAdr(listIndex);
		if (a < 0) {
			return -1;
		}
		int n = of.toInt(of.data[a]) + 1;
		return n == 256 ? -1 : n;
	}

	/** Option file address of the shirt number of list row listIndex in this team, -1 if none. */
	private int numberAdr(int listIndex) {
		if (listIndex < 0) {
			return -1;
		}
		if (squadTeam >= 73) {
			return Squads.num32 + (squadTeam - 73) * 32 + Formations.getSlot(of, squadTeam - 9, listIndex);
		} else if (squadTeam < 64) {
			return Squads.num23 + squadTeam * 23 + Formations.getSlot(of, squadTeam, listIndex);
		}
		return -1;
	}

	private static final String[] POS = { "GK", "?", "CWP", "CB", "SB", "DMF", "WB",
			"CMF", "SMF", "AMF", "WF", "SS", "CF", "?", "?", "?" };

	private static Color skinColor(int s) {
		switch (s) {
		case 0:
			return new Color(0xF2, 0xD0, 0xB0);
		case 1:
			return new Color(0xD8, 0xA8, 0x80);
		case 2:
			return new Color(0xA8, 0x74, 0x50);
		default:
			return new Color(0x6A, 0x46, 0x30);
		}
	}

	private static String shortName(String rel) {
		if (rel == null) {
			return " ";
		}
		String n = rel.replace('/', '\\');
		int i = n.lastIndexOf('\\');
		n = i >= 0 ? n.substring(i + 1) : n;
		i = n.lastIndexOf('.');
		return i > 0 ? n.substring(0, i) : n;
	}

	private static String esc(String t) {
		if (t == null) {
			return "";
		}
		return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private static JLabel caption() {
		JLabel l = new JLabel(" ", SwingConstants.CENTER);
		l.setFont(l.getFont().deriveFont(Font.PLAIN, 10f));
		return l;
	}

	private static JPanel box(JPanel pic, JLabel cap, String title) {
		JPanel b = new JPanel(new BorderLayout());
		b.setBorder(BorderFactory.createTitledBorder(title));
		b.add(pic, BorderLayout.CENTER);
		b.add(cap, BorderLayout.SOUTH);
		return b;
	}

	/** Scaled image view; draws a simple head silhouette when there is no texture. */
	static class Picture extends JPanel {
		private BufferedImage img;
		private Color placeholder;

		Picture(int w, int h) {
			setPreferredSize(new Dimension(w, h));
			setBackground(new Color(0x30, 0x30, 0x38));
		}

		void set(BufferedImage i, Color ph) {
			img = i;
			placeholder = ph;
			repaint();
		}

		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			Graphics2D g = (Graphics2D) g0;
			int W = getWidth(), H = getHeight();
			if (img != null) {
				double k = Math.min((W - 4) / (double) img.getWidth(), (H - 4)
						/ (double) img.getHeight());
				int w = (int) (img.getWidth() * k), h = (int) (img.getHeight() * k);
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
						RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g.drawImage(img, (W - w) / 2, (H - h) / 2, w, h, null);
			} else if (placeholder != null) {
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
						RenderingHints.VALUE_ANTIALIAS_ON);
				g.setColor(placeholder);
				int fw = W / 2, fh = (int) (H * 0.62);
				g.fillOval((W - fw) / 2, (H - fh) / 2 - 6, fw, fh);
				g.fillRect(W / 2 - fw / 5, (H + fh) / 2 - 10, fw * 2 / 5, H / 5);
			}
		}
	}
}
