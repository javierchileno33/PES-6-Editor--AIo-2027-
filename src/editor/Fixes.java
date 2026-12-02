package editor;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * Fixes menu: known game bugs that the editor can check and repair.
 *
 * 1. Master League team selector pages (SelectorPages): a second page table in PES6.exe that
 *    keeps the original league ranges when the league sizes change.
 * 2. Master League players in unused IDs 4784-4999 (MasterLeagueFix): they lose their stats.
 * 3. League mode sizes (LeagueSizes): kitserver leagues_size.dat out of step with PES6.exe.
 */
final class Fixes {

	private Fixes() {
	}

	static final String SELECTOR_TITLE = "Master League team selector";

	/** Fixes > Master League: team selector pages. Returns true if the exe was changed. */
	static boolean selectorDialog(Component parent, OptionFile of) {
		ExeLeagues ex = ExeLeagues.read(ExeLeagues.exeOf(of));
		if (!ex.ok()) {
			JOptionPane.showMessageDialog(parent, ex.problem, SELECTOR_TITLE, JOptionPane.WARNING_MESSAGE);
			return false;
		}
		SelectorPages sp = SelectorPages.read(ex.exe);
		if (!sp.ok()) {
			JOptionPane.showMessageDialog(parent, sp.problem, SELECTOR_TITLE, JOptionPane.WARNING_MESSAGE);
			return false;
		}
		int[][] want = SelectorPages.expected(ex);
		List<String> diff = sp.differences(want);
		if (diff.isEmpty()) {
			JOptionPane.showMessageDialog(parent, "The Master League team selector pages match the leagues of PES6.exe.\nAll good.",
					SELECTOR_TITLE, JOptionPane.INFORMATION_MESSAGE);
			return false;
		}
		StringBuilder b = new StringBuilder();
		b.append("PES6.exe has a second table of team selector pages (the Master League team selection\n")
				.append("reads it). It still has other league ranges, so some pages are cut and continue\n")
				.append("with teams of the next league or hidden \"Edited\" slots:\n\n");
		for (String d : diff) {
			b.append("  ").append(d).append('\n');
		}
		b.append("\nWrite the league ranges into that table now? (backup PES6.exe.bak-<date>; close the game first)");
		if (JOptionPane.showConfirmDialog(parent, scroll(b.toString()), SELECTOR_TITLE, JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
			return false;
		}
		try {
			String stamp = ExeLeagues.stamp();
			sp.write(want, stamp);
			JOptionPane.showMessageDialog(parent, "Done (" + diff.size() + " pages; backup PES6.exe.bak-" + stamp + ").\n"
					+ "Start a new Master League to see the change.", SELECTOR_TITLE, JOptionPane.INFORMATION_MESSAGE);
			return true;
		} catch (Exception e) {
			JOptionPane.showMessageDialog(parent, "Failed: " + e.getMessage(), SELECTOR_TITLE, JOptionPane.ERROR_MESSAGE);
			return false;
		}
	}

	/**
	 * Fixes > Check everything: one report, then fix what can be fixed. Returns true if the
	 * option file changed (the caller refreshes the panels).
	 */
	static boolean checkAll(Component parent, OptionFile of) {
		final String title = "Fixes: check everything";
		StringBuilder b = new StringBuilder();
		List<String> todo = new ArrayList<String>();

		// 1. selector pages
		ExeLeagues ex = ExeLeagues.read(ExeLeagues.exeOf(of));
		SelectorPages sp = null;
		int[][] want = null;
		b.append("1. Master League team selector pages (PES6.exe): ");
		if (!ex.ok()) {
			b.append("not checked - ").append(ex.problem).append('\n');
		} else {
			sp = SelectorPages.read(ex.exe);
			if (!sp.ok()) {
				b.append("not checked - ").append(sp.problem).append('\n');
				sp = null;
			} else {
				want = SelectorPages.expected(ex);
				List<String> d = sp.differences(want);
				if (d.isEmpty()) {
					b.append("OK\n");
					sp = null;
				} else {
					b.append(d.size()).append(" pages to fix\n");
					for (String s : d) {
						b.append("     ").append(s).append('\n');
					}
					todo.add("selector");
				}
			}
		}

		// 2. players in unused ids
		List<Integer> bad = MasterLeagueFix.findUnusedInSquads(of);
		List<Integer> free = MasterLeagueFix.findSafeFreeIds(of, bad.size());
		b.append("2. Master League players in unused IDs 4784-4999 (option file): ");
		if (bad.isEmpty()) {
			b.append("OK\n");
		} else if (free.size() < bad.size()) {
			b.append(bad.size()).append(" players, but only ").append(free.size())
					.append(" safe slots: use Fixes > Master League players to see the details\n");
		} else {
			List<String> gone = MasterLeagueFix.overwritten(of, free);
			b.append(bad.size()).append(" players to move");
			{
				b.append(" (").append(free.size() - gone.size()).append(" to empty/duplicate slots, ").append(gone.size())
						.append(" replacing weak free agents)");
			}
			b.append('\n');
			todo.add("players");
		}

		// 3. League mode sizes
		LeagueSizes.Check lc = null;
		b.append("3. League mode sizes (kitserver leagues_size.dat): ");
		if (!ex.ok()) {
			b.append("not checked\n");
		} else {
			lc = LeagueSizes.check(of, ex.club);
			if (lc.lines.isEmpty()) {
				b.append("OK\n");
				lc = null;
			} else {
				b.append(lc.datChanges ? "to fix\n" : "see Fixes > League mode sizes\n");
				b.append("     ").append(lc.text().replace("\n", "\n     ")).append('\n');
				if (lc.datChanges) {
					todo.add("sizes");
				} else {
					lc = null;
				}
			}
		}

		if (todo.isEmpty()) {
			JOptionPane.showMessageDialog(parent, scroll(b + "\nNothing to fix."), title, JOptionPane.INFORMATION_MESSAGE);
			return false;
		}
		b.append("\nFix all of this now? Backups are kept (PES6.exe.bak-, map.txt.bak-, leagues_size.dat.bak-).\n")
				.append("Close the game first. Afterwards save the option file and start a NEW Master League.");
		if (JOptionPane.showConfirmDialog(parent, scroll(b.toString()), title, JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
			return false;
		}
		String stamp = ExeLeagues.stamp();
		StringBuilder rep = new StringBuilder();
		boolean ofChanged = false;
		try {
			if (sp != null) {
				sp.write(want, stamp);
				rep.append("Selector pages fixed (backup PES6.exe.bak-").append(stamp).append(").\n\n");
			}
			if (todo.contains("players")) {
				rep.append(MasterLeagueFix.fix(of)).append("\n\n");
				ofChanged = true;
			}
			if (lc != null) {
				LeagueSizes.write(lc, stamp);
				rep.append("leagues_size.dat updated (backup leagues_size.dat.bak-").append(stamp).append(").\n");
			}
			JOptionPane.showMessageDialog(parent, scroll(rep.toString().trim()), title, JOptionPane.INFORMATION_MESSAGE);
		} catch (Exception e) {
			JOptionPane.showMessageDialog(parent, scroll(rep + "Failed: " + e.getMessage()), title, JOptionPane.ERROR_MESSAGE);
		}
		return ofChanged;
	}

	private static Object scroll(String text) {
		JTextArea t = new JTextArea(text);
		t.setEditable(false);
		t.setOpaque(false);
		t.setFont(new javax.swing.JLabel().getFont());
		int lines = text.split("\n", -1).length;
		if (lines <= 22) {
			return t;
		}
		JScrollPane s = new JScrollPane(t);
		s.setPreferredSize(new java.awt.Dimension(640, 420));
		return s;
	}
}
