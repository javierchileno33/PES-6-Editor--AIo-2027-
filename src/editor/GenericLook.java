/*
 * PES Editor AIo - "Assign generic looks": gives players without a GDB face an
 * authentic PES 6 internal "build" face + standard hair + skin tone matching
 * their nationality / geographic region (phenotype), using real internal build
 * templates from the option file (same nationality first, then same region,
 * with built-in PES 6 fallbacks).
 *
 * Only face/head/hair/beard/skin appearance bytes are written: height, weight,
 * body physique, boots, accessories, abilities, nationality and age stay intact.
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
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

final class GenericLook {

	/** Geographic / phenotype regions for PES 6 nationalities. */
	static final String R_NORTH_EUR = "Northern / Western Europe";
	static final String R_SOUTH_EUR = "Southern Europe";
	static final String R_EAST_EUR = "Eastern / Central Europe";
	static final String R_SOUTH_CONE = "South America (Southern Cone)";
	static final String R_LATAM = "Latin America (Andean / Central)";
	static final String R_BRAZIL = "Brazil";
	static final String R_AFRICA = "Sub-Saharan Africa / Caribbean";
	static final String R_MENA = "North Africa / Middle East";
	static final String R_EAST_ASIA = "East / Southeast Asia";
	static final String R_OCEANIA_NA = "North America / Oceania";

	private static final Map<String, String> NATION_REGION = new HashMap<String, String>();
	static {
		putRegion(R_NORTH_EUR, "Austria", "Belgium", "Denmark", "England", "Finland", "France", "Germany",
				"Iceland", "Ireland", "Luxembourg", "Netherlands", "Northern Ireland", "Norway", "Scotland",
				"Sweden", "Switzerland", "Wales", "Faroe Islands", "Liechtenstein");
		putRegion(R_SOUTH_EUR, "Spain", "Portugal", "Italy", "Greece", "Cyprus", "Malta", "Andorra", "San Marino");
		putRegion(R_EAST_EUR, "Albania", "Armenia", "Azerbaijan", "Belarus", "Bosnia and Herzegovina", "Bosnia",
				"Bulgaria", "Croatia", "Czech Republic", "Estonia", "Georgia", "Hungary", "Kazakhstan", "Kosovo",
				"Latvia", "Lithuania", "Macedonia", "North Macedonia", "Moldova", "Montenegro", "Poland", "Romania",
				"Russia", "Serbia", "Serbia and Montenegro", "Slovakia", "Slovenia", "Ukraine");
		putRegion(R_SOUTH_CONE, "Argentina", "Uruguay", "Chile", "Paraguay");
		putRegion(R_LATAM, "Bolivia", "Colombia", "Costa Rica", "Cuba", "Dominican Republic", "Ecuador",
				"El Salvador", "Guatemala", "Honduras", "Mexico", "Nicaragua", "Panama", "Peru", "Puerto Rico",
				"Venezuela");
		putRegion(R_BRAZIL, "Brazil");
		putRegion(R_AFRICA, "Angola", "Benin", "Botswana", "Burkina Faso", "Burundi", "Cameroon", "Cape Verde",
				"Central African Republic", "Chad", "Comoros", "Congo", "Cote d'Ivoire", "Ivory Coast", "DR Congo",
				"Equatorial Guinea", "Eritrea", "Ethiopia", "Gabon", "Gambia", "Ghana", "Guinea", "Guinea-Bissau",
				"Haiti", "Jamaica", "Kenya", "Lesotho", "Liberia", "Madagascar", "Malawi", "Mali", "Mauritania",
				"Mauritius", "Mozambique", "Namibia", "Niger", "Nigeria", "Rwanda", "Senegal", "Sierra Leone",
				"Somalia", "South Africa", "Sudan", "Suriname", "Swaziland", "Tanzania", "Togo",
				"Trinidad and Tobago", "Uganda", "Zambia", "Zimbabwe", "Curacao", "Barbados", "Grenada", "Guyana");
		putRegion(R_MENA, "Algeria", "Bahrain", "Egypt", "Iran", "Iraq", "Israel", "Jordan", "Kuwait", "Lebanon",
				"Libya", "Morocco", "Oman", "Palestine", "Qatar", "Saudi Arabia", "Syria", "Tunisia", "Turkey",
				"UAE", "United Arab Emirates", "Uzbekistan", "Yemen");
		putRegion(R_EAST_ASIA, "China", "Chinese Taipei", "Hong Kong", "India", "Indonesia", "Japan", "North Korea",
				"South Korea", "Korea", "Malaysia", "Myanmar", "Philippines", "Singapore", "Thailand", "Vietnam");
		putRegion(R_OCEANIA_NA, "Australia", "Canada", "New Zealand", "United States", "USA");
	}

	private static void putRegion(String region, String... nations) {
		for (int i = 0; i < nations.length; i++) {
			NATION_REGION.put(nations[i].toLowerCase(), region);
		}
	}

	/** Compact snapshot of a PES 6 internal build look (skin + hair/beard/eyes + facial build). */
	static final class Template {
		final int skin; // 0..3
		final byte[] b44_48; // 5 bytes: hair style, hair colour, hair band, facial hair, eye colour
		final byte[] b67_75; // 9 bytes: head height/width, brows, eyes, nose, cheeks, mouth, jaw

		Template(int skin, byte[] b44_48, byte[] b67_75) {
			this.skin = skin;
			this.b44_48 = b44_48;
			this.b67_75 = b67_75;
		}
	}

	/** Verified clean PES 6 fallback templates per region (used only if the OF has no donors for a region). */
	private static final Map<String, Template> FALLBACK = new HashMap<String, Template>();
	static {
		FALLBACK.put(R_NORTH_EUR, tpl(0, new int[] { 0x32, 0x09, 0x36, 0x00, 0x3e },
				new int[] { 0x08, 0xaf, 0x04, 0xbc, 0x71, 0x65, 0x63, 0x07, 0x6e }));
		FALLBACK.put(R_SOUTH_EUR, tpl(0, new int[] { 0x54, 0x08, 0x07, 0x6c, 0x0a },
				new int[] { 0x50, 0x34, 0x89, 0xb8, 0x61, 0x6d, 0xdb, 0x86, 0x69 }));
		FALLBACK.put(R_EAST_EUR, tpl(0, new int[] { 0x17, 0x02, 0x93, 0x00, 0x7e },
				new int[] { 0x20, 0x4b, 0xa3, 0xac, 0xc2, 0x61, 0x79, 0x89, 0x31 }));
		FALLBACK.put(R_SOUTH_CONE, tpl(0, new int[] { 0xd9, 0x09, 0x0a, 0x5f, 0x07 },
				new int[] { 0x98, 0x96, 0xdc, 0xbc, 0x6e, 0x80, 0xa1, 0xe6, 0x65 }));
		FALLBACK.put(R_LATAM, tpl(1, new int[] { 0x58, 0x08, 0x08, 0x00, 0x3e },
				new int[] { 0x78, 0x94, 0x1c, 0xed, 0x4d, 0x89, 0xe4, 0x16, 0x4e }));
		FALLBACK.put(R_BRAZIL, tpl(2, new int[] { 0xff, 0x09, 0x0a, 0x5c, 0x0b },
				new int[] { 0x20, 0x79, 0x0a, 0xbb, 0x49, 0x85, 0xe4, 0x08, 0x6a }));
		FALLBACK.put(R_AFRICA, tpl(3, new int[] { 0x18, 0x00, 0x88, 0x00, 0x3e },
				new int[] { 0x80, 0x4f, 0xb6, 0xb1, 0x6e, 0x68, 0xa6, 0x0c, 0x6f }));
		FALLBACK.put(R_MENA, tpl(2, new int[] { 0x54, 0x08, 0x07, 0x6c, 0x0a },
				new int[] { 0x50, 0x34, 0x89, 0xb8, 0x61, 0x6d, 0xdb, 0x86, 0x69 }));
		FALLBACK.put(R_EAST_ASIA, tpl(1, new int[] { 0x2e, 0x08, 0x07, 0x00, 0x3e },
				new int[] { 0x10, 0x52, 0xda, 0xc6, 0x08, 0x68, 0x2b, 0x96, 0x6e }));
		FALLBACK.put(R_OCEANIA_NA, tpl(0, new int[] { 0x9d, 0x02, 0x8b, 0x00, 0x3e },
				new int[] { 0x40, 0x44, 0xde, 0xcc, 0xa8, 0x8b, 0x23, 0x27, 0x66 }));
	}

	private static Template tpl(int skin, int[] a, int[] b) {
		byte[] ba = new byte[5], bb = new byte[9];
		for (int i = 0; i < 5; i++) {
			ba[i] = (byte) a[i];
		}
		for (int i = 0; i < 9; i++) {
			bb[i] = (byte) b[i];
		}
		return new Template(skin, ba, bb);
	}

	private GenericLook() {
	}

	static String regionOf(String nation) {
		if (nation == null) {
			return R_SOUTH_EUR;
		}
		String r = NATION_REGION.get(nation.trim().toLowerCase());
		return r != null ? r : R_SOUTH_EUR;
	}

	private static int playerBase(int id) {
		return id >= Player.firstEdit
				? Player.startAdrE + 48 + ((id - Player.firstEdit) * 124)
				: Player.startAdr + 48 + (id * 124);
	}

	/** Extracts a player's internal build look from the option file. */
	static Template readTemplate(OptionFile of, int id) {
		int base = playerBase(id);
		int skin = Stats.getValue(of, id, Stats.skin);
		byte[] b44 = Arrays.copyOfRange(of.data, base + 44, base + 49);
		byte[] b67 = Arrays.copyOfRange(of.data, base + 67, base + 76);
		return new Template(skin, b44, b67);
	}

	/** Writes only the internal build face, hair, facial hair and (optionally) skin tone. */
	static void applyTemplate(OptionFile of, int id, Template t, boolean keepSkin) {
		int base = playerBase(id);
		if (!keepSkin) {
			Stats.setValue(of, id, Stats.skin, t.skin);
		}
		System.arraycopy(t.b44_48, 0, of.data, base + 44, 5);
		Stats.setValue(of, id, Stats.faceType, 0);
		Stats.setValue(of, id, Stats.face, 0);
		System.arraycopy(t.b67_75, 0, of.data, base + 67, 9);
	}

	/**
	 * Checks that a donor player has a real non-blank internal PES 6 build look
	 * (faceType == 0, standard hair < 1026, non-zero facial build bytes).
	 */
	private static boolean isGoodDonor(OptionFile of, int id) {
		if (Stats.getValue(of, id, Stats.faceType) != 0) {
			return false;
		}
		int hr = Stats.getValue(of, id, Stats.hair);
		if (hr <= 0 || hr >= CleanLook.SPECIAL_HAIR) {
			return false;
		}
		int base = playerBase(id);
		int nonZero = 0;
		for (int i = 67; i <= 75; i++) {
			if (of.data[base + i] != 0) {
				nonZero++;
			}
		}
		return nonZero >= 4;
	}

	/**
	 * Assigns varied, nationality/region-authentic PES 6 internal build looks
	 * to the chosen players. Returns a report.
	 */
	static String assign(OptionFile of, List<Player> players, boolean keepSkin) {
		Set<Integer> targetIds = new HashSet<Integer>();
		for (Player p : players) {
			targetIds.add(Integer.valueOf(p.index));
		}

		// Collect authentic build-face donors from the option file grouped by nationality and region
		Map<String, List<Template>> byNation = new HashMap<String, List<Template>>();
		Map<String, List<Template>> byRegion = new HashMap<String, List<Template>>();
		for (int id = 1; id < Player.firstUnused; id++) {
			if (targetIds.contains(Integer.valueOf(id))) {
				continue;
			}
			if (!isGoodDonor(of, id)) {
				continue;
			}
			String nat = Stats.getString(of, id, Stats.nationality);
			if (nat == null || nat.length() == 0 || "Free Nationality".equalsIgnoreCase(nat)) {
				continue;
			}
			Template t = readTemplate(of, id);
			String natKey = nat.toLowerCase();
			List<Template> nl = byNation.get(natKey);
			if (nl == null) {
				nl = new ArrayList<Template>();
				byNation.put(natKey, nl);
			}
			nl.add(t);
			String reg = regionOf(nat);
			List<Template> rl = byRegion.get(reg);
			if (rl == null) {
				rl = new ArrayList<Template>();
				byRegion.put(reg, rl);
			}
			rl.add(t);
		}

		Random rnd = new Random();
		for (List<Template> l : byNation.values()) {
			Collections.shuffle(l, rnd);
		}
		for (List<Template> l : byRegion.values()) {
			Collections.shuffle(l, rnd);
		}
		Map<String, Integer> natCursor = new HashMap<String, Integer>();
		Map<String, Integer> regCursor = new HashMap<String, Integer>();

		int byNatCount = 0, byRegCount = 0;
		for (Player p : players) {
			String nat = Stats.getString(of, p.index, Stats.nationality);
			String natKey = nat == null ? "" : nat.toLowerCase();
			String reg = regionOf(nat);
			Template chosen = null;

			List<Template> nl = byNation.get(natKey);
			if (nl != null && nl.size() >= 3) {
				int idx = natCursor.containsKey(natKey) ? natCursor.get(natKey).intValue() : 0;
				chosen = nl.get(idx % nl.size());
				natCursor.put(natKey, Integer.valueOf(idx + 1));
				byNatCount++;
			} else {
				List<Template> rl = byRegion.get(reg);
				if (rl != null && !rl.isEmpty()) {
					int idx = regCursor.containsKey(reg) ? regCursor.get(reg).intValue() : 0;
					chosen = rl.get(idx % rl.size());
					regCursor.put(reg, Integer.valueOf(idx + 1));
					byRegCount++;
				} else {
					chosen = FALLBACK.get(reg);
					if (chosen == null) {
						chosen = FALLBACK.get(R_SOUTH_EUR);
					}
					byRegCount++;
				}
			}
			applyTemplate(of, p.index, chosen, keepSkin);
		}

		StringBuilder rep = new StringBuilder();
		rep.append(players.size())
				.append(players.size() == 1 ? " player updated with a generic regional look.\n\n"
						: " players updated with generic regional looks.\n\n");
		rep.append("Matched by exact nationality: ").append(byNatCount).append('\n');
		if (byRegCount > 0) {
			rep.append("Matched by geographic region: ").append(byRegCount).append('\n');
		}
		rep.append("\nUpdated: PES 6 internal build face, standard hair, facial hair")
				.append(keepSkin ? " (skin colour kept)." : " and regional skin colour.")
				.append("\nHeight, weight, physique, boots, abilities, nationality and age were not changed.\n")
				.append("Remember to save the option file (File > Save).");
		return rep.toString();
	}

	/** Modal dialog: preselects every player in the squad without a GDB face. */
	static boolean show(Component parent, final OptionFile of, final List<Player> squad, String team) {
		final GdbAssets gdb = PatchConfig.get(of).gdb();
		final boolean gdbOk = gdb != null && gdb.ok();
		Window w = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
		final JDialog d = new JDialog(w, "Assign generic looks - " + team,
				java.awt.Dialog.ModalityType.APPLICATION_MODAL);

		final JList list = new JList(squad.toArray());
		list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		list.setCellRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			public Component getListCellRendererComponent(JList l, Object v, int i, boolean s, boolean f) {
				Player p = (Player) v;
				String nat = Stats.getString(of, p.index, Stats.nationality);
				String reg = regionOf(nat);
				boolean hasGdb = gdbOk && gdb.mapped("faces", p.index) != null;
				String status = hasGdb
						? "<font color='#888888'>has GDB face</font>"
						: "<font color='#0055aa'><b>no GDB face</b></font>";
				String t = "<html>" + KitsDialog.esc(p.name)
						+ "&nbsp;&nbsp;<font color='#555555'>[" + KitsDialog.esc(nat) + " &middot; "
						+ KitsDialog.esc(reg) + "]</font>&nbsp;&nbsp;" + status + "</html>";
				return super.getListCellRendererComponent(l, t, i, s, f);
			}
		});

		// Preselect all players without a GDB face
		selectWithoutGdb(list, squad, gdb, gdbOk);

		JButton selNoFace = new JButton("Select without GDB face");
		selNoFace.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				selectWithoutGdb(list, squad, gdb, gdbOk);
			}
		});
		JButton selAll = new JButton("Select all");
		selAll.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (!squad.isEmpty()) {
					list.setSelectionInterval(0, squad.size() - 1);
				}
			}
		});
		final JCheckBox keepSkin = new JCheckBox("Keep each player's current skin colour", false);
		keepSkin.setToolTipText("Unchecked: uses authentic skin tone, face build and hair for the player's nationality/region");

		JPanel top = new JPanel(new BorderLayout(4, 4));
		top.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
		top.add(new JLabel("<html><b>Assign generic PES 6 looks by nationality / region</b><br>"
				+ "Players without a GDB face are preselected. Ctrl+click or Shift+click to adjust.</html>"),
				BorderLayout.CENTER);

		JScrollPane sp = new JScrollPane(list);
		sp.setPreferredSize(new Dimension(520, 310));

		JPanel opts = new JPanel(new GridLayout(0, 1, 2, 2));
		opts.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
		JPanel selRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		selRow.add(selNoFace);
		selRow.add(selAll);
		opts.add(selRow);
		opts.add(keepSkin);

		final boolean[] ok = { false };
		JButton apply = new JButton("Assign generic looks");
		apply.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int[] idx = list.getSelectedIndices();
				if (idx.length == 0) {
					JOptionPane.showMessageDialog(d, "Choose at least one player.", "Assign generic looks",
							JOptionPane.WARNING_MESSAGE);
					return;
				}
				List<Player> chosen = new ArrayList<Player>(idx.length);
				for (int i = 0; i < idx.length; i++) {
					chosen.add(squad.get(idx[i]));
				}
				String rep = assign(of, chosen, keepSkin.isSelected());
				ok[0] = true;
				JOptionPane.showMessageDialog(d, rep, "Assign generic looks", JOptionPane.INFORMATION_MESSAGE);
				d.dispose();
			}
		});
		JButton cancel = new JButton("Cancel");
		cancel.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				d.dispose();
			}
		});

		JPanel bot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
		bot.add(apply);
		bot.add(cancel);

		JPanel south = new JPanel(new BorderLayout());
		south.add(opts, BorderLayout.CENTER);
		south.add(bot, BorderLayout.SOUTH);

		d.getContentPane().setLayout(new BorderLayout());
		d.getContentPane().add(top, BorderLayout.NORTH);
		d.getContentPane().add(sp, BorderLayout.CENTER);
		d.getContentPane().add(south, BorderLayout.SOUTH);
		d.pack();
		d.setLocationRelativeTo(w);
		d.setVisible(true);
		return ok[0];
	}

	private static void selectWithoutGdb(JList list, List<Player> squad, GdbAssets gdb, boolean gdbOk) {
		List<Integer> idxs = new ArrayList<Integer>();
		for (int i = 0; i < squad.size(); i++) {
			Player p = squad.get(i);
			if (!gdbOk || gdb.mapped("faces", p.index) == null) {
				idxs.add(Integer.valueOf(i));
			}
		}
		int[] arr = new int[idxs.size()];
		for (int i = 0; i < arr.length; i++) {
			arr[i] = idxs.get(i).intValue();
		}
		list.setSelectedIndices(arr);
	}
}
