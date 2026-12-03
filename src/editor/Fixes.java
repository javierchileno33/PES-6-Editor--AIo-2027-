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

	/** Fixes > Master League: team selector pages + dynamic League-Structure selector. */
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
		int dynStatus = MlExePatches.statusMlSelector(ex.exe);
		boolean needDyn = dynStatus == MlExePatches.STATUS_UNPATCHED;
		if (diff.isEmpty() && !needDyn) {
			JOptionPane.showMessageDialog(parent,
					"The Master League team selector pages and League-Structure selector (0x6DCAC0/0x6DCB30)\n"
							+ "already match PES6.exe. All good.",
					SELECTOR_TITLE, JOptionPane.INFORMATION_MESSAGE);
			return false;
		}
		StringBuilder b = new StringBuilder();
		if (!diff.isEmpty()) {
			b.append("1) PES6.exe's second page table (Master League team selection) has mismatched ranges:\n");
			for (String d : diff) {
				b.append("  ").append(d).append('\n');
			}
			b.append('\n');
		}
		if (needDyn) {
			b.append("2) Master League League-Structure selector (0x6DCAC0 / 0x6DCB30) uses hardcoded\n")
					.append("   original PES 6 league ranges. Patching it makes it read Table A dynamically\n")
					.append("   so custom league sizes (e.g. PECH) never jump into unused slots.\n\n");
		}
		b.append("Apply now? (backup PES6.exe.bak-<date>; close the game first)");
		if (JOptionPane.showConfirmDialog(parent, scroll(b.toString()), SELECTOR_TITLE, JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
			return false;
		}
		try {
			String stamp = ExeLeagues.stamp();
			StringBuilder rep = new StringBuilder();
			if (!diff.isEmpty()) {
				sp.write(want, stamp);
				rep.append("Updated ").append(diff.size()).append(" selector pages.\n");
			}
			if (needDyn) {
				MlExePatches.applyMlSelector(ex.exe, stamp);
				rep.append("Patched League-Structure selector (0x6DCAC0 / 0x6DCB30) to read Table A dynamically.\n");
			}
			rep.append("Backup: PES6.exe.bak-").append(stamp).append(".\nStart a new Master League to see the change.");
			JOptionPane.showMessageDialog(parent, rep.toString(), SELECTOR_TITLE, JOptionPane.INFORMATION_MESSAGE);
			return true;
		} catch (Exception e) {
			JOptionPane.showMessageDialog(parent, "Failed: " + e.getMessage(), SELECTOR_TITLE, JOptionPane.ERROR_MESSAGE);
			return false;
		}
	}

	/** Fixes > Master League: allow unused IDs 4784-4999 in PES6.exe (ml5000). */
	static boolean ml5000Dialog(Component parent, OptionFile of) {
		final String title = "Master League 4784-4999 patch (ml5000)";
		ExeLeagues ex = ExeLeagues.read(ExeLeagues.exeOf(of));
		if (!ex.ok()) {
			JOptionPane.showMessageDialog(parent, ex.problem, title, JOptionPane.WARNING_MESSAGE);
			return false;
		}
		int st = MlExePatches.statusMl5000(ex.exe);
		if (st == MlExePatches.STATUS_PATCHED) {
			JOptionPane.showMessageDialog(parent,
					"PES6.exe already has the latest ml5000 patch (including Option File base stats and\n"
							+ "neutral-10 salary/price fix for player IDs 4784-4999).",
					title, JOptionPane.INFORMATION_MESSAGE);
			return false;
		}
		if (st == MlExePatches.STATUS_UNKNOWN) {
			JOptionPane.showMessageDialog(parent,
					"This PES6.exe does not match the expected PES 6 v1.0 code bytes (or has an older\n"
							+ "incompatible patch at those addresses). Left untouched.",
					title, JOptionPane.WARNING_MESSAGE);
			return false;
		}
		String msg = "Patch PES6.exe (ml5000) so player IDs 4784-4999 work natively in Master League?\n\n"
				+ "Includes:\n"
				+ "  - Option File base stats for IDs 4784-4999 (fixes stats = 1 bug)\n"
				+ "  - Neutral-10 salary/price fallback in 0x6AFB30 (fixes 2-point salary/price bug)\n"
				+ "  - Growth-curve-0 fallback to standard curve 1 in 0x68B355 (fixes 3-point salary bug)\n"
				+ "  - Age/decline, AI transfers, Transfer Search UI + buffer bounds guards\n"
				+ "  - Master League & League save/load persistence and blank-record guard\n\n"
				+ "PES6.exe is backed up first (PES6.exe.bak-<date>). Close the game before accepting.";
		if (JOptionPane.showConfirmDialog(parent, msg, title, JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
			return false;
		}
		try {
			String stamp = ExeLeagues.stamp();
			MlExePatches.applyMl5000(ex.exe, stamp);
			JOptionPane.showMessageDialog(parent,
					"ml5000 patch applied to PES6.exe (backup: PES6.exe.bak-" + stamp + ").\n"
							+ "Player IDs 4784-4999 now work natively in Master League.",
					title, JOptionPane.INFORMATION_MESSAGE);
			return true;
		} catch (Exception e) {
			JOptionPane.showMessageDialog(parent, "Failed: " + e.getMessage(), title, JOptionPane.ERROR_MESSAGE);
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

		// 1. selector pages + dynamic League-Structure selector (0x6DCAC0/0x6DCB30)
		ExeLeagues ex = ExeLeagues.read(ExeLeagues.exeOf(of));
		SelectorPages sp = null;
		int[][] want = null;
		boolean needDynSel = false;
		b.append("1. Master League team selector (PES6.exe): ");
		if (!ex.ok()) {
			b.append("not checked - ").append(ex.problem).append('\n');
		} else {
			sp = SelectorPages.read(ex.exe);
			needDynSel = MlExePatches.statusMlSelector(ex.exe) == MlExePatches.STATUS_UNPATCHED;
			if (!sp.ok()) {
				b.append("not checked - ").append(sp.problem).append('\n');
				sp = null;
			} else {
				want = SelectorPages.expected(ex);
				List<String> d = sp.differences(want);
				if (d.isEmpty() && !needDynSel) {
					b.append("OK\n");
					sp = null;
				} else {
					if (!d.isEmpty()) {
						b.append(d.size()).append(" pages to fix");
					}
					if (needDynSel) {
						b.append(!d.isEmpty() ? " + " : "").append("League-Structure selector (0x6DCAC0/0x6DCB30) to patch");
					}
					b.append('\n');
					for (String s : d) {
						b.append("     ").append(s).append('\n');
					}
					if (d.isEmpty()) {
						sp = null;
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
			if (needDynSel) {
				MlExePatches.applyMlSelector(ex.exe, stamp);
				rep.append("League-Structure selector (0x6DCAC0/0x6DCB30) patched (backup PES6.exe.bak-")
						.append(stamp).append(").\n\n");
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
