package editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;

import javax.imageio.ImageIO;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileFilter;

/**
 * Brings a face or hair into the GDB of the open patch and assigns it to one
 * player in faces/map.txt or hair/map.txt (old line commented out, backup
 * made). fserv needs the .bin (model + base texture, REQUIRED); the .png
 * with the same name next to it is the optional HD texture.
 */
final class FaceImport {

	private FaceImport() {
	}

	static String label(String cat) {
		return "faces".equals(cat) ? "cara" : "pelo";
	}

	private static String The(String cat) {
		return "faces".equals(cat) ? "La cara" : "El pelo";
	}

	/** Double click on the face / hair box: Importar BIN (obligatorio) / PNG / BIN + PNG. */
	static boolean menu(Component parent, OptionFile of, int id, String player, String team, String cat) {
		String w = label(cat);
		String[] opts = { "Importar BIN (obligatorio)", "Importar PNG (opcional, HD)", "Importar BIN + PNG",
				"Cancelar" };
		GdbAssets gdb = PatchConfig.get(of).gdb();
		String cur = gdb.ok() ? gdb.mapped(cat, id) : null;
		String msg = "<html><b>" + esc(The(cat)) + " de " + esc(player) + "</b><br><br>"
				+ "&bull; <b>BIN</b> = modelo 3D + textura base. <font color='#c00000'><b>Obligatorio</b></font>: "
				+ "sin el .bin el kitserver no carga la " + w + ".<br>"
				+ "&bull; <b>PNG</b> = textura HD que va al lado del .bin (mismo nombre). Opcional, pero si el .bin<br>"
				+ "&nbsp;&nbsp;&nbsp;trae una textura genérica, sin su PNG se ve rara en el juego.<br><br>"
				+ (cur != null ? "Actual: GDB\\" + cat + "\\" + esc(cur) : "Ahora usa la " + w + " del juego (sin GDB).")
				+ "</html>";
		int r = JOptionPane.showOptionDialog(parent, msg, "Importar " + w, JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, opts, opts[2]);
		if (r == 0) {
			File bin = pick(parent, cat, "Elige el .bin de la " + w + " (obligatorio)", true);
			if (bin == null) {
				return false;
			}
			File png = GdbAssets.companionPng(bin);
			if (png != null) {
				int k = JOptionPane.showConfirmDialog(parent, "Junto a " + bin.getName() + " está su PNG HD ("
						+ png.getName() + ").\n¿Lo traigo también? (recomendado: sin él puede verse raro)",
						"Importar " + w, JOptionPane.YES_NO_OPTION);
				if (k != JOptionPane.YES_OPTION) {
					png = null;
				}
			}
			return importPair(parent, of, id, player, team, cat, bin, png, true);
		}
		if (r == 1) {
			File bin = gdb.ok() ? gdb.file(cat, id) : null;
			if (bin == null || !bin.isFile()) {
				int k = JOptionPane.showConfirmDialog(parent, player + " no tiene un .bin de " + w
						+ " en el GDB, y el BIN es obligatorio (el PNG solo va encima).\n¿Eliges ahora el .bin?",
						"Importar PNG", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
				if (k != JOptionPane.YES_OPTION) {
					return false;
				}
				bin = pick(parent, cat, "Elige el .bin de la " + w + " (obligatorio)", true);
				if (bin == null) {
					return false;
				}
			}
			File png = pick(parent, cat, "Elige el PNG HD de la " + w, false);
			if (png == null) {
				return false;
			}
			return importPair(parent, of, id, player, team, cat, bin, png, false);
		}
		if (r == 2) {
			File bin = pick(parent, cat, "Paso 1 de 2: elige el .bin de la " + w + " (obligatorio)", true);
			if (bin == null) {
				return false;
			}
			File png = GdbAssets.companionPng(bin);
			if (png == null) {
				png = pick(parent, cat, "Paso 2 de 2: elige el PNG HD de la " + w, false);
				if (png == null) {
					return false;
				}
			}
			return importPair(parent, of, id, player, team, cat, bin, png, true);
		}
		return false;
	}

	/** File chooser for .bin or .png with a 3D / texture preview. */
	private static File pick(Component parent, String cat, String title, final boolean bin) {
		JFileChooser fc = new JFileChooser(lastDir(cat));
		fc.setDialogTitle(title);
		fc.setFileFilter(new FileFilter() {
			public boolean accept(File f) {
				String n = f.getName().toLowerCase();
				return f.isDirectory() || n.endsWith(bin ? ".bin" : ".png");
			}

			public String getDescription() {
				return bin ? "Modelo de cara / pelo PES 6 (*.bin)" : "Textura HD (*.png)";
			}
		});
		final Preview pv = new Preview(cat);
		fc.setAccessory(pv);
		fc.addPropertyChangeListener(JFileChooser.SELECTED_FILE_CHANGED_PROPERTY, new PropertyChangeListener() {
			public void propertyChange(PropertyChangeEvent e) {
				pv.show((File) e.getNewValue());
			}
		});
		if (fc.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) {
			return null;
		}
		File f = fc.getSelectedFile();
		saveDir(cat, f.getParentFile());
		return f;
	}

	/** A file dropped from Explorer: its .bin (and the .png beside it). */
	static boolean importFile(Component parent, OptionFile of, int id, String player, String team, String cat,
			File picked) {
		File bin = binFor(picked);
		if (bin == null) {
			JOptionPane.showMessageDialog(parent, "Soltaste " + picked.getName()
					+ ", pero no hay un .bin con el mismo nombre al lado.\n\n"
					+ "El .bin es obligatorio (modelo + textura); el .png es solo la textura HD.\n"
					+ "Para poner un PNG sobre el .bin actual usa doble clic > Importar PNG.",
					"Importar " + label(cat), JOptionPane.WARNING_MESSAGE);
			return false;
		}
		return importPair(parent, of, id, player, team, cat, bin, GdbAssets.companionPng(bin), true);
	}

	/** Copies bin (+ png as its HD texture) and assigns them; asks about the matching hair/face. */
	static boolean importPair(Component parent, OptionFile of, int id, String player, String team, String cat,
			File bin, File png, boolean askPartner) {
		GdbAssets gdb = PatchConfig.get(of).gdb();
		if (!gdb.ok()) {
			JOptionPane.showMessageDialog(parent, "No encuentro la carpeta GDB de este parche.\n"
					+ "Configúrala en Tools > Carpetas de este parche.", "Importar " + label(cat),
					JOptionPane.WARNING_MESSAGE);
			return false;
		}
		HeadRender.Mesh test = null;
		try {
			test = HeadRender.parse(GdbAssets.readAll(bin));
		} catch (Exception e) {
			test = null;
		}
		if (test == null) {
			int r = JOptionPane.showConfirmDialog(parent, bin.getName()
					+ " no parece un modelo de PES 6 (no pude leer su malla).\n¿Importarlo igual?",
					"Importar " + label(cat), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
			if (r != JOptionPane.YES_OPTION) {
				return false;
			}
		}
		File partner = askPartner ? partner(bin, cat) : null;
		boolean both = false;
		if (partner != null) {
			String other = "faces".equals(cat) ? "hair" : "faces";
			int r = JOptionPane.showConfirmDialog(parent, "Junto a esta " + label(cat) + " está también el "
					+ label(other) + ":\n" + partner.getPath() + "\n\n¿Importarlo también para " + player + "?",
					"Importar " + label(cat), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
			both = r == JOptionPane.YES_OPTION;
		}
		try {
			String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
			StringBuilder rep = new StringBuilder();
			rep.append(assign(gdb, id, player, team, cat, bin, png, stamp));
			if (both) {
				String other = "faces".equals(cat) ? "hair" : "faces";
				rep.append('\n').append(assign(gdb, id, player, team, other, partner,
						GdbAssets.companionPng(partner), stamp));
			}
			gdb.invalidate();
			rep.append("\n\nmap.txt anterior respaldado como map.txt.bak-").append(stamp)
					.append("\nNo hace falta guardar el option file: el cambio queda en el GDB.");
			JOptionPane.showMessageDialog(parent, rep.toString(), "Importar " + label(cat),
					JOptionPane.INFORMATION_MESSAGE);
			return true;
		} catch (IOException e) {
			JOptionPane.showMessageDialog(parent, "No se pudo importar: " + e.getMessage(), "Importar "
					+ label(cat), JOptionPane.ERROR_MESSAGE);
			return false;
		}
	}

	/** Comments out the player's line in <cat>/map.txt (back to the game's face/hair). */
	static boolean remove(Component parent, OptionFile of, int id, String player, String cat) {
		GdbAssets gdb = PatchConfig.get(of).gdb();
		if (!gdb.ok() || gdb.mapped(cat, id) == null) {
			return false;
		}
		int r = JOptionPane.showConfirmDialog(parent, "¿Quitar la " + label(cat) + " del GDB a " + player
				+ "?\nVolverá a usar la del juego. El archivo no se borra y map.txt queda respaldado.",
				"Quitar " + label(cat), JOptionPane.YES_NO_OPTION);
		if (r != JOptionPane.YES_OPTION) {
			return false;
		}
		try {
			String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
			TeamTransfer.editMap(gdb, cat, new HashSet<Integer>(Arrays.asList(id)), id, null, stamp);
			gdb.invalidate();
			return true;
		} catch (IOException e) {
			JOptionPane.showMessageDialog(parent, "No se pudo cambiar map.txt: " + e.getMessage());
			return false;
		}
	}

	// ------------------------------------------------------------ work

	/**
	 * Copies bin and png (as "<same name>.png") to
	 * GDB/<cat>/Importados/<team>/<player>.bin unless that exact pair is
	 * already in this GDB, and writes the map line.
	 */
	static String assign(GdbAssets gdb, int id, String player, String team, String cat, File bin, File png,
			String stamp) throws IOException {
		File catDir = gdb.categoryDir(cat);
		if (catDir == null) {
			catDir = new File(gdb.dir(), cat);
			catDir.mkdirs();
		}
		File comp = GdbAssets.companionPng(bin);
		boolean pngIsComp = png != null && comp != null && comp.getCanonicalFile().equals(png.getCanonicalFile());
		String rel = inside(catDir, bin);
		String what;
		if (rel != null && (png == null ? comp == null : pngIsComp)) {
			what = "ya estaba en el GDB de este parche, solo se asignó";
		} else {
			String base = "Importados\\" + TeamTransfer.ascii(team) + "\\" + TeamTransfer.ascii(player);
			byte[] b = GdbAssets.readAll(bin);
			byte[] p = png == null ? null : GdbAssets.readAll(png);
			rel = null;
			for (int n = 1; n < 100 && rel == null; n++) {
				String cand = base + (n == 1 ? "" : " (" + n + ")");
				File db = gdb.resolve(cat, cand + ".bin");
				File dp = TeamTransfer.pngFile(db);
				if (!db.exists() && !dp.exists()) {
					write(db, b);
					if (p != null) {
						write(dp, p);
					}
					rel = cand + ".bin";
				} else if (db.isFile() && Arrays.equals(GdbAssets.readAll(db), b)
						&& (p == null ? !dp.exists() : dp.isFile() && Arrays.equals(GdbAssets.readAll(dp), p))) {
					rel = cand + ".bin"; // same files already copied before
				}
			}
			if (rel == null) {
				throw new IOException("demasiadas copias con el mismo nombre en " + base);
			}
			what = p != null ? "BIN + PNG copiados" : "solo BIN copiado";
		}
		List<String> add = new ArrayList<String>();
		add.add(id + ",\"" + rel + "\"\t\t\t# " + TeamTransfer.ascii(player));
		TeamTransfer.editMap(gdb, cat, new HashSet<Integer>(Arrays.asList(id)), id, add, stamp);
		String C = "faces".equals(cat) ? "Cara" : "Pelo";
		return C + ": GDB\\" + catDir.getName() + "\\" + rel + "  (" + what + ")";
	}

	/** Map path of f relative to the category folder, or null if f is elsewhere. */
	static String inside(File catDir, File f) {
		try {
			String c = catDir.getCanonicalPath();
			String p = f.getCanonicalPath();
			if (p.length() > c.length() + 1 && p.regionMatches(true, 0, c, 0, c.length())
					&& (p.charAt(c.length()) == File.separatorChar)) {
				return p.substring(c.length() + 1).replace(File.separatorChar, '\\');
			}
		} catch (IOException e) {
			// ignore
		}
		return null;
	}

	/** The .bin for a picked .bin or .png (same name, same folder). */
	static File binFor(File f) {
		if (f == null || !f.isFile()) {
			return null;
		}
		String n = f.getName();
		String low = n.toLowerCase();
		if (low.endsWith(".bin")) {
			return f;
		}
		if (low.endsWith(".png")) {
			String base = n.substring(0, n.length() - 4);
			File dir = f.getParentFile();
			String[] l = dir == null ? null : dir.list();
			for (int i = 0; l != null && i < l.length; i++) {
				if (l[i].equalsIgnoreCase(base + ".bin") && new File(dir, l[i]).isFile()) {
					return new File(dir, l[i]);
				}
			}
		}
		return null;
	}

	/**
	 * The matching hair for a face (or face for a hair): GDB\faces\X\n.bin ->
	 * GDB\hair\X\n.bin, or "face" -> "hair" in the file name of a download.
	 */
	static File partner(File bin, String cat) {
		boolean face = "faces".equals(cat);
		String p = bin.getAbsolutePath();
		String sep = File.separator;
		List<String> cands = new ArrayList<String>();
		String from = sep + (face ? "faces" : "hair") + sep, to = sep + (face ? "hair" : "faces") + sep;
		int k = p.toLowerCase().lastIndexOf(from);
		if (k >= 0) {
			cands.add(p.substring(0, k) + to + p.substring(k + from.length()));
		}
		String name = bin.getName();
		String a = face ? "face" : "hair", b = face ? "hair" : "face";
		int j = name.toLowerCase().indexOf(a);
		if (j >= 0) {
			cands.add(new File(bin.getParentFile(), name.substring(0, j) + b + name.substring(j + 4)).getPath());
		}
		for (String c : cands) {
			File f = existing(new File(c));
			if (f != null && !f.equals(bin)) {
				return f;
			}
		}
		return null;
	}

	/** Same file ignoring the case of the name (Windows-made folders on any OS). */
	private static File existing(File f) {
		if (f.isFile()) {
			return f;
		}
		File dir = f.getParentFile();
		String[] l = dir == null ? null : dir.list();
		for (int i = 0; l != null && i < l.length; i++) {
			if (l[i].equalsIgnoreCase(f.getName()) && new File(dir, l[i]).isFile()) {
				return new File(dir, l[i]);
			}
		}
		return null;
	}

	/** Texture of a .bin (its HD png if any) or of a .png. */
	static BufferedImage texture(File f) {
		if (f == null || !f.isFile()) {
			return null;
		}
		try {
			if (f.getName().toLowerCase().endsWith(".png")) {
				return ImageIO.read(f);
			}
			File png = GdbAssets.companionPng(f);
			if (png != null) {
				BufferedImage i = ImageIO.read(png);
				if (i != null) {
					return i;
				}
			}
			if (f.length() > 8 * 1024 * 1024) {
				return null;
			}
			return GdbAssets.decodeBin(GdbAssets.readAll(f));
		} catch (Exception e) {
			return null;
		}
	}

	/** Kept for older callers: texture preview. */
	static BufferedImage preview(File f) {
		return texture(f);
	}

	private static void write(File f, byte[] d) throws IOException {
		f.getParentFile().mkdirs();
		OutputStream o = new FileOutputStream(f);
		try {
			o.write(d);
		} finally {
			o.close();
		}
	}

	private static String esc(String t) {
		return t == null ? "" : t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	/** Preview beside the file chooser: the 3D model for a .bin, the texture for a .png. */
	static final class Preview extends JPanel {
		private final TeamSquadDialog.Picture pic = new TeamSquadDialog.Picture(150, 170);
		private final JLabel cap = new JLabel(" ", SwingConstants.CENTER);

		Preview() {
			this(null);
		}

		Preview(String cat) {
			super(new BorderLayout());
			setPreferredSize(new Dimension(160, 195));
			add(pic, BorderLayout.CENTER);
			add(cap, BorderLayout.SOUTH);
		}

		void show(File f) {
			BufferedImage i = null;
			String c = " ";
			if (f != null && f.isFile()) {
				String n = f.getName().toLowerCase();
				File bin = n.endsWith(".bin") ? f : (n.endsWith(".png") ? binFor(f) : null);
				if (bin != null && !n.endsWith(".png")) {
					HeadRender.Mesh m = HeadRender.load(bin, texture(bin));
					if (m != null) {
						boolean hair = looksLikeHair(bin);
						i = HeadRender.render(hair ? null : m, hair ? m : null, -20, 150, 170, null);
						c = "modelo 3D" + (GdbAssets.companionPng(bin) != null ? " + PNG HD" : " (sin PNG)");
					}
				}
				if (i == null) {
					i = texture(f);
					c = i == null ? "sin vista previa" : "textura " + i.getWidth() + "x" + i.getHeight();
				}
			}
			pic.set(i, null);
			cap.setText(f == null ? " " : c);
			cap.setForeground(i == null ? Color.GRAY : Color.BLACK);
		}

		private static boolean looksLikeHair(File bin) {
			String p = bin.getAbsolutePath().toLowerCase();
			return p.contains(File.separator + "hair" + File.separator) || bin.getName().toLowerCase().contains("hair");
		}
	}

	// ------------------------------------------------------------ last folder

	private static final String FILE = "PES6_teams.properties";

	private static File lastDir(String cat) {
		Properties p = load();
		String d = p.getProperty("lastDir." + cat, p.getProperty("lastDir.faces"));
		return d == null ? null : new File(d);
	}

	private static void saveDir(String cat, File d) {
		if (d == null) {
			return;
		}
		Properties p = load();
		p.setProperty("lastDir." + cat, d.getAbsolutePath());
		try {
			FileOutputStream out = new FileOutputStream(FILE);
			try {
				p.store(out, null);
			} finally {
				out.close();
			}
		} catch (IOException e) {
			// ignore
		}
	}

	private static Properties load() {
		Properties p = new Properties();
		try {
			FileInputStream in = new FileInputStream(FILE);
			try {
				p.load(in);
			} finally {
				in.close();
			}
		} catch (IOException e) {
			// none yet
		}
		return p;
	}
}
