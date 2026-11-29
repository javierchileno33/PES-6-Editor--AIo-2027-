package editor;

import java.awt.Component;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;

import javax.swing.JOptionPane;

/**
 * Windows: start the editor again with administrator rights (the UAC
 * prompt), for game folders that need them (for example under
 * C:\Program Files). The new editor starts in the same folder, so it finds
 * the same settings (PES6_patches.properties).
 */
final class AdminRestart {

	private AdminRestart() {
	}

	static boolean windows() {
		return System.getProperty("os.name", "").toLowerCase().contains("win");
	}

	/** The jar the editor runs from, or null (running from classes). */
	static File jar() {
		try {
			File f = new File(Editor.class.getProtectionDomain().getCodeSource().getLocation().toURI());
			return f.isFile() && f.getName().toLowerCase().endsWith(".jar") ? f : null;
		} catch (Exception e) {
			return null;
		}
	}

	/** True if this editor already runs as administrator (Windows "High" integrity level). */
	static boolean elevated() {
		if (!windows()) {
			return false;
		}
		try {
			Process p = new ProcessBuilder("whoami", "/groups").redirectErrorStream(true).start();
			InputStream in = p.getInputStream();
			ByteArrayOutputStream b = new ByteArrayOutputStream();
			byte[] buf = new byte[4096];
			int n;
			while ((n = in.read(buf)) > 0) {
				b.write(buf, 0, n);
			}
			p.waitFor();
			return b.toString().contains("S-1-16-12288") || b.toString().contains("S-1-16-16384");
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * Asks Windows to start the editor as administrator. Returns true if it
	 * started (then this one should close).
	 */
	static boolean restart(Component parent) {
		File jar = jar();
		if (!windows() || jar == null) {
			JOptionPane.showMessageDialog(parent, "This only works on Windows, running the editor from its .jar.");
			return false;
		}
		File javaw = new File(System.getProperty("java.home"), "bin" + File.separator + "javaw.exe");
		String exe = javaw.isFile() ? javaw.getAbsolutePath() : "javaw.exe";
		String dir = new File(System.getProperty("user.dir")).getAbsolutePath();
		String cmd = "Start-Process -FilePath '" + ps(exe) + "' -ArgumentList '-jar \"" + ps(jar.getAbsolutePath())
				+ "\"' -WorkingDirectory '" + ps(dir) + "' -Verb RunAs";
		try {
			Process p = new ProcessBuilder("powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", cmd)
					.redirectErrorStream(true).start();
			InputStream in = p.getInputStream();
			while (in.read() >= 0) {
				// drain
			}
			return p.waitFor() == 0;
		} catch (Exception e) {
			JOptionPane.showMessageDialog(parent, "Could not restart as administrator:\n" + e.getMessage());
			return false;
		}
	}

	/** Quotes for a single-quoted PowerShell string. */
	private static String ps(String s) {
		return s.replace("'", "''");
	}
}
