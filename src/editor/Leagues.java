/*
 * Copyright 2008-9 Compulsion
 * <pes_compulsion@yahoo.co.uk>
 * <http://www.purplehaze.eclipse.co.uk/>
 * <http://uk.geocities.com/pes_compulsion/>
 *
 * This file is part of PES Editor.
 *
 * PES Editor is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * PES Editor is distributed in the hope that it will be useful, * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with PES Editor.  If not, see <http://www.gnu.org/licenses/>.
 */
package editor;

import java.io.UnsupportedEncodingException;

public class Leagues {
	static final byte total = 29;

	static final int nameAdr = 11859;

	static final byte maxLen = 61;

	static final byte fieldLen = 84;

	/*
	 * Each slot is 84 bytes: a short name (20 bytes + 0) followed by the long
	 * name (61 bytes + 0) and a flag. nameAdr points at the long name of slot
	 * 0, so the short name of slot l starts shortLen bytes before the long one.
	 * The game shows the long name, and only when the flag is 1; with the flag
	 * at 0 it uses its own text (what the patch put in the game files).
	 * Checked in PES6.exe (default table at 0x88E1B0) and in game with The Den.
	 */
	static final int shortLen = 21;

	static int recordAdr(int l) {
		return nameAdr - shortLen + l * fieldLen;
	}

	static boolean edited(OptionFile of, int l) {
		return of.data[nameAdr + l * fieldLen + maxLen + 1] != 0;
	}

	/** The name the game shows from the option file, or null when it uses its own text. */
	static String custom(OptionFile of, int l) {
		if (!edited(of, l) || of.data[nameAdr + l * fieldLen] == 0) {
			return null;
		}
		return get(of, l);
	}

	static String getShort(OptionFile of, int l) {
		int a = recordAdr(l), n = 0;
		while (n < shortLen - 1 && of.data[a + n] != 0) {
			n++;
		}
		try {
			return new String(of.data, a, n, "UTF-8");
		} catch (UnsupportedEncodingException e) {
			return "";
		}
	}

	/** Writes the short name: at most 20 bytes, cut on a whole UTF-8 letter. */
	static void setShort(OptionFile of, int l, String name) {
		byte[] sb;
		try {
			sb = name.getBytes("UTF-8");
		} catch (UnsupportedEncodingException e) {
			sb = new byte[0];
		}
		int n = Math.min(sb.length, shortLen - 1);
		while (n > 0 && n < sb.length && (sb[n] & 0xC0) == 0x80) {
			n--;
		}
		int a = recordAdr(l);
		for (int k = 0; k < shortLen; k++) {
			of.data[a + k] = k < n ? sb[k] : 0;
		}
	}

	/** Writes both names and the flag (on = the game shows this name). */
	static void setBoth(OptionFile of, int l, String name, boolean on) {
		byte[] sb;
		try {
			sb = name.getBytes("UTF-8");
		} catch (UnsupportedEncodingException e) {
			sb = new byte[0];
		}
		int a = nameAdr + l * fieldLen;
		for (int k = 0; k < maxLen + 2; k++) {
			of.data[a + k] = k < Math.min(sb.length, maxLen) ? sb[k] : 0;
		}
		of.data[a + maxLen + 1] = (byte) (on ? 1 : 0);
		setShort(of, l, name);
	}

	static final String[] def = { "ISS", "England", "French", "German", "Italian",
			"Netherlands", "Spanish", "International", "European", "African",
			"American", "Asia-Oceanian", "Konami", "D2", "D1", "European Masters",
			"European Championship", "Product Placement Cup" };

	static String get(OptionFile of, int l) {
		byte len;
		int a;
		String name;
		a = nameAdr + (l * fieldLen);
		len = 0;
		if (of.data[a] != 0) {
			for (byte i = 0; len == 0 && i < maxLen + 1; i++) {
				if (len == 0 && of.data[a + i] == 0) {
					len = i;
				}
			}
			try {
				name = new String(of.data, a, len, "UTF-8");
				// System.out.println(len);
			} catch (UnsupportedEncodingException e) {
				name = "<" + String.valueOf(l) + ">";
			}
		} else {
			if (l > 10) {
				name = def[l - 11];
				if (l < 27) {
					name = name + " Cup";
				}
			} else {
				name = "<" + String.valueOf(l) + ">";
			}
		}
		//System.out.println(l + "=" + name);
		return name;
	}

	static String[] get(OptionFile of) {
		String[] leagues = new String[total];
		for (byte l = 0; l < total; l++) {
			leagues[l] = get(of, l);
		}
		return leagues;
	}

	static void set(OptionFile of, int ln, String name) {
		if (name.length() <= maxLen && name.length() > 0) {
			int a = nameAdr + (ln * fieldLen);
			byte[] tb = new byte[maxLen + 2];
			byte[] sb;
			try {
				sb = name.getBytes("UTF-8");
			} catch (UnsupportedEncodingException e) {
				sb = new byte[maxLen];
			}
			if (sb.length <= maxLen) {
				System.arraycopy(sb, 0, tb, 0, sb.length);
			} else {
				System.arraycopy(sb, 0, tb, 0, maxLen);
			}
			tb[maxLen + 1] = 1;
			// System.out.println(a);
			System.arraycopy(tb, 0, of.data, a, maxLen + 2);
			setShort(of, ln, name);
		}
	}
	
	static void importData(OptionFile ofs, OptionFile ofd) {
		// whole records, from the short name of slot 0 (the old code started at the
		// long name and copied 21 bytes past the last slot)
		System.arraycopy(ofs.data, recordAdr(0), ofd.data, recordAdr(0), fieldLen * total);
	}

}
