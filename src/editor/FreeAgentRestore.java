package editor;

import java.awt.Component;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * Brings back free agents (players in no squad, ids below 4414) that were overwritten by
 * imports or by the Master League fix, taking them from an older copy of the option file.
 *
 * Only slots that cost nothing are used: empty slots and duplicate free agents (copies of a
 * player already in a squad, see MasterLeagueFix.duplicates). The best lost players come back
 * first. Their face, hair, boots and skin lines are taken from the commented lines that the
 * import / fix left in the GDB map.txt files ("# id,... # replaced ...").
 */
final class FreeAgentRestore {

	private FreeAgentRestore() {
	}

	private static final String[] CATS = { "faces", "hair", "boots", "skins" };
	private static final Pattern COMMENTED = Pattern.compile("^\\s*#\\s*(\\d+)\\s*,(.*)$");
	private static final Pattern ACTIVE = Pattern.compile("^(\\s*)(\\d+)(\\s*,.*)$");

	static final class Item {
		int oldId, newId, average;
		String name;
	}

	static final class Plan {
		final List<Item> items = new ArrayList<Item>();
		int lost; // lost free agents found
		int slots; // free slots that cost nothing
	}

	/** Lost free agents of old (best first) placed in the no-loss slots of of. */
	static Plan plan(OptionFile of, OptionFile old) {
		Plan p = new Plan();
		Set<Integer> usedOld = TeamTransfer.referenced(old, -1);
		// names present anywhere in the current option file (so nobody comes back twice)
		Set<String> present = new HashSet<String>();
		for (int id = 1; id < Player.total; id++) {
			present.add(MasterLeagueFix.norm(new Player(of, id, 0).name));
		}
		for (int id = Player.firstEdit; id < Player.firstEdit + Player.totalEdit; id++) {
			present.add(MasterLeagueFix.norm(new Player(of, id, 0).name));
		}
		final List<Item> lost = new ArrayList<Item>();
		for (int id = 1; id < Player.firstML; id++) {
			if (usedOld.contains(Integer.valueOf(id)) || MasterLeagueFix.isEmpty(old, id)) {
				continue;
			}
			String n = new Player(old, id, 0).name;
			String k = MasterLeagueFix.norm(n);
			if (k.length() < 3 || present.contains(k)) {
				continue;
			}
			Item it = new Item();
			it.oldId = id;
			it.name = n;
			it.average = MasterLeagueFix.average(old, id);
			lost.add(it);
		}
		Collections.sort(lost, new Comparator<Item>() {
			public int compare(Item a, Item b) {
				return b.average - a.average;
			}
		});
		p.lost = lost.size();
		// no-loss slots: empty and duplicates only
		Set<Integer> used = TeamTransfer.referenced(of, -1);
		Set<Integer> dup = MasterLeagueFix.duplicates(of, used);
		List<Integer> slots = new ArrayList<Integer>();
		for (int id = Player.firstML - 1; id >= 1; id--) {
			if (!used.contains(Integer.valueOf(id)) && MasterLeagueFix.isEmpty(of, id)) {
				slots.add(Integer.valueOf(id));
			}
		}
		List<Integer> d = new ArrayList<Integer>(dup);
		final OptionFile f = of;
		Collections.sort(d, new Comparator<Integer>() {
			public int compare(Integer a, Integer b) {
				return MasterLeagueFix.average(f, a.intValue()) - MasterLeagueFix.average(f, b.intValue());
			}
		});
		slots.addAll(d);
		p.slots = slots.size();
		// the same lost player id may be free again (its slot is a duplicate now): keep it there
		Set<Integer> taken = new HashSet<Integer>();
		for (int i = 0; i < lost.size() && taken.size() < slots.size(); i++) {
			Item it = lost.get(i);
			Integer target = slots.contains(Integer.valueOf(it.oldId)) && !taken.contains(Integer.valueOf(it.oldId))
					? Integer.valueOf(it.oldId) : null;
			if (target == null) {
				for (Integer s : slots) {
					if (!taken.contains(s)) {
						target = s;
						break;
					}
				}
			}
			if (target == null) {
				break;
			}
			taken.add(target);
			it.newId = target.intValue();
			p.items.add(it);
		}
		return p;
	}

	/** Writes the players and their GDB lines. Returns a report. */
	static String apply(OptionFile of, OptionFile old, Plan p, GdbAssets gdb, String stamp) throws IOException {
		for (Item it : p.items) {
			int src = Player.startAdr + it.oldId * 124, dst = Player.startAdr + it.newId * 124;
			System.arraycopy(old.data, src, of.data, dst, 124);
		}
		StringBuilder rep = new StringBuilder();
		rep.append("Brought back ").append(p.items.size()).append(" free agents (best first): ");
		for (int i = 0; i < p.items.size(); i++) {
			if (i == 12) {
				rep.append(" ...");
				break;
			}
			rep.append(i > 0 ? ", " : "").append(p.items.get(i).name);
		}
		rep.append(".\n");
		if (p.lost > p.items.size()) {
			rep.append(p.lost - p.items.size()).append(" more lost free agents did not fit: there are no more empty or duplicate slots ")
					.append("(bringing them back would replace other players).\n");
		}
		if (gdb != null && gdb.ok()) {
			int found = 0;
			List<String> done = new ArrayList<String>();
			for (String cat : CATS) {
				int n = restoreLines(gdb, cat, p, stamp);
				if (n >= 0) {
					done.add(cat);
					found += n;
				}
			}
			gdb.invalidate();
			rep.append("GDB lines brought back: ").append(found).append(" (").append(done).append(", backup map.txt.bak-")
					.append(stamp).append(").\n");
		} else {
			rep.append("No GDB folder for this patch: faces, hair and boots were not brought back.\n");
		}
		rep.append("Save the option file (File > Save).");
		return rep.toString();
	}

	/** Returns how many lines were brought back, or -1 if this category has no map.txt. */
	static int restoreLines(GdbAssets gdb, String cat, Plan p, String stamp) throws IOException {
		File mf = gdb.mapFile(cat);
		if (mf == null || !mf.isFile()) {
			return -1;
		}
		byte[] raw = GdbAssets.readAll(mf);
		List<String> lines = new ArrayList<String>();
		Collections.addAll(lines, GdbAssets.decode(raw).split("\r?\n", -1));
		Map<Integer, Item> byNew = new HashMap<Integer, Item>();
		for (Item it : p.items) {
			byNew.put(Integer.valueOf(it.newId), it);
		}
		// 1. comment the current lines of the target slots (the duplicate's own look)
		for (int i = 0; i < lines.size(); i++) {
			Matcher m = ACTIVE.matcher(lines.get(i));
			if (m.find()) {
				Item it = byNew.get(Integer.valueOf(Integer.parseInt(m.group(2))));
				if (it != null) {
					lines.set(i, "# " + lines.get(i) + " # replaced by free agent restore " + stamp);
				}
			}
		}
		// 2. find the commented line of each restored player (last one with his name)
		int found = 0;
		List<String> add = new ArrayList<String>();
		for (Item it : p.items) {
			String key = MasterLeagueFix.norm(it.name);
			String body = null;
			for (int i = lines.size() - 1; i >= 0; i--) {
				Matcher m = COMMENTED.matcher(lines.get(i));
				if (!m.find() || Integer.parseInt(m.group(1)) != it.oldId) {
					continue;
				}
				String rest = m.group(2);
				String names = rest.indexOf('#') >= 0 ? rest.substring(rest.indexOf('#')) : rest;
				if (MasterLeagueFix.norm(names).contains(key) || MasterLeagueFix.norm(rest).contains(key)) {
					body = rest.replaceAll("\\s*#\\s*replaced (by ML fix|on import|by free agent restore).*$", "");
					break;
				}
			}
			if (body != null) {
				add.add(it.newId + "," + body + "   # restored " + stamp);
				found++;
			}
		}
		if (add.isEmpty() && byNew.isEmpty()) {
			return 0;
		}
		// insert before the trailing empty line, if any
		int at = lines.size();
		while (at > 0 && lines.get(at - 1).trim().length() == 0) {
			at--;
		}
		lines.addAll(at, add);
		File bak = new File(mf.getParentFile(), "map.txt.bak-" + stamp);
		if (!bak.exists()) {
			OutputStream o = new FileOutputStream(bak);
			try {
				o.write(raw);
			} finally {
				o.close();
			}
		}
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < lines.size(); i++) {
			sb.append(lines.get(i));
			if (i + 1 < lines.size()) {
				sb.append("\r\n");
			}
		}
		GdbAssets.writeLike(mf, sb.toString(), raw);
		return found;
	}

	/** Fixes > Master League: restore lost free agents... Returns true if the option file changed. */
	static boolean runDialog(Component parent, OptionFile of) {
		final String title = "Restore lost free agents";
		JFileChooser ch = new JFileChooser(of.fileName != null ? new File(of.fileName).getParentFile() : null);
		ch.setDialogTitle("Older copy of this option file (before the players were lost)");
		if (ch.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
			return false;
		}
		OptionFile old = new OptionFile();
		if (!old.readXPS(ch.getSelectedFile())) {
			JOptionPane.showMessageDialog(parent, "Could not read that option file.", title, JOptionPane.ERROR_MESSAGE);
			return false;
		}
		Plan p = plan(of, old);
		if (p.items.isEmpty()) {
			JOptionPane.showMessageDialog(parent, p.lost == 0 ? "No lost free agents: every free agent of the older file is still here."
					: p.lost + " lost free agents, but there are no empty or duplicate slots to bring them back without replacing other players.",
					title, JOptionPane.INFORMATION_MESSAGE);
			return false;
		}
		StringBuilder b = new StringBuilder();
		b.append(p.lost).append(" free agents of the older file are no longer in this one.\n")
				.append(p.items.size()).append(" can come back without losing anyone (empty slots and duplicate copies of squad players), best first:\n\n");
		for (Item it : p.items) {
			b.append("  ").append(it.name).append("  (average ").append(it.average).append(", id ").append(it.newId).append(")\n");
		}
		b.append("\nBring them back? Their faces, hair, boots and skins come back too when the GDB still has their lines.\n")
				.append("Backups map.txt.bak-<date> are kept; save the option file afterwards.");
		JTextArea t = new JTextArea(b.toString(), 22, 70);
		t.setEditable(false);
		if (JOptionPane.showConfirmDialog(parent, new JScrollPane(t), title, JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
			return false;
		}
		try {
			String rep = apply(of, old, p, PatchConfig.get(of).gdb(), ExeLeagues.stamp());
			JOptionPane.showMessageDialog(parent, rep, title, JOptionPane.INFORMATION_MESSAGE);
			return true;
		} catch (Exception e) {
			JOptionPane.showMessageDialog(parent, "Failed: " + e.getMessage(), title, JOptionPane.ERROR_MESSAGE);
			return false;
		}
	}
}
