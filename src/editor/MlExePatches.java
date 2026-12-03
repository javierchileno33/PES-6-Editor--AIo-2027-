package editor;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Verified PES6.exe v1.0 machine-code patches from Conocimiento-PES6:
 *
 * 1. ML League-Structure selector fix (ml_selector_fix): rewrites
 *    page_slot_to_team (0x6DCAC0) and team_to_page_slot (0x6DCB30) to read
 *    club league ranges dynamically from Table A (VA 0x00D5BF30 = file
 *    0x95BF30, pairs 8..15) instead of hardcoded original PES 6 ranges.
 *
 * 2. ML 4784-4999 patch (ml5000): lets player IDs 4784-4999 live natively in
 *    Master League (Option File base stats via 0x67F5EB, neutral-10 salary/price
 *    fallback in cA at 0x6AFB30, age/decline, AI transfers, ML/League save &
 *    load persistence, transfer search UI + bounds guards, and blank guard).
 */
final class MlExePatches {

	static final int STATUS_UNPATCHED = 0;
	static final int STATUS_PATCHED = 1;
	static final int STATUS_UNKNOWN = -1;

	private static final int VA_TO_FILE = 0x400C00;
	private static final int CAVE_VA = 0x4835E0;
	private static final int CAVE_MAX = 1024;

	private MlExePatches() {
	}

	private static int f2(int va) {
		return va - VA_TO_FILE;
	}

	private static byte[] hex(String s) {
		String c = s.replaceAll("\\s+", "");
		byte[] out = new byte[c.length() / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = (byte) Integer.parseInt(c.substring(2 * i, 2 * i + 2), 16);
		}
		return out;
	}

	private static byte[] rel5(int opcode, int srcVa, int dstVa) {
		int rel = dstVa - srcVa - 5;
		return new byte[] { (byte) opcode, (byte) rel, (byte) (rel >> 8), (byte) (rel >> 16), (byte) (rel >> 24) };
	}

	private static byte[] concat(byte[] a, byte[] b) {
		byte[] r = new byte[a.length + b.length];
		System.arraycopy(a, 0, r, 0, a.length);
		System.arraycopy(b, 0, r, a.length, b.length);
		return r;
	}

	private static final class Patch {
		final int va;
		final byte[] oldBytes;
		final byte[] newBytes;
		final boolean checkPrefixOnly; // for full-function replacements (ml_selector_fix)
		final boolean optional;        // skip if neither old nor new (e.g. PECH-specific stub)

		Patch(int va, byte[] oldBytes, byte[] newBytes, boolean checkPrefixOnly) {
			this(va, oldBytes, newBytes, checkPrefixOnly, false);
		}

		Patch(int va, byte[] oldBytes, byte[] newBytes, boolean checkPrefixOnly, boolean optional) {
			this.va = va;
			this.oldBytes = oldBytes;
			this.newBytes = newBytes;
			this.checkPrefixOnly = checkPrefixOnly;
			this.optional = optional;
		}
	}

	private static final class AsmBuilder {
		final int base;
		final ByteArrayOutputStream buf = new ByteArrayOutputStream();
		final Map<String, Integer> labels = new HashMap<String, Integer>();
		final List<Object[]> fixups = new ArrayList<Object[]>(); // [off, size(1 or 4), String label or Integer va]

		AsmBuilder(int base) {
			this.base = base;
		}

		void label(String name) {
			labels.put(name, Integer.valueOf(base + buf.size()));
		}

		void raw(String hexStr) {
			byte[] b = hex(hexStr);
			buf.write(b, 0, b.length);
		}

		void jcc8(int opcode, String target) {
			buf.write(opcode);
			fixups.add(new Object[] { Integer.valueOf(buf.size()), Integer.valueOf(1), target });
			buf.write(0);
		}

		void call(int targetVa) {
			buf.write(0xE8);
			fixups.add(new Object[] { Integer.valueOf(buf.size()), Integer.valueOf(4), Integer.valueOf(targetVa) });
			buf.write(0);
			buf.write(0);
			buf.write(0);
			buf.write(0);
		}

		void jmp32(int targetVa) {
			buf.write(0xE9);
			fixups.add(new Object[] { Integer.valueOf(buf.size()), Integer.valueOf(4), Integer.valueOf(targetVa) });
			buf.write(0);
			buf.write(0);
			buf.write(0);
			buf.write(0);
		}

		byte[] build(int padToSize) {
			byte[] out = buf.toByteArray();
			for (Object[] fx : fixups) {
				int off = ((Integer) fx[0]).intValue();
				int size = ((Integer) fx[1]).intValue();
				int dst = fx[2] instanceof String ? labels.get(fx[2]).intValue() : ((Integer) fx[2]).intValue();
				int rel = dst - (base + off + size);
				if (size == 1) {
					if (rel < -128 || rel > 127) {
						throw new IllegalStateException("short branch out of range: " + rel);
					}
					out[off] = (byte) rel;
				} else {
					out[off] = (byte) rel;
					out[off + 1] = (byte) (rel >> 8);
					out[off + 2] = (byte) (rel >> 16);
					out[off + 3] = (byte) (rel >> 24);
				}
			}
			if (padToSize > 0) {
				if (out.length > padToSize) {
					throw new IllegalStateException("code overflow: " + out.length + " > " + padToSize);
				}
				byte[] padded = new byte[padToSize];
				System.arraycopy(out, 0, padded, 0, out.length);
				Arrays.fill(padded, out.length, padToSize, (byte) 0xCC);
				return padded;
			}
			return out;
		}
	}

	// ============================================================ 1. ML selector fix

	private static List<Patch> mlSelectorPatches() {
		// 1) 0x006DCAC0 (0x6E bytes): uint16 page_slot_to_team(uint8 page, uint8 slot)
		AsmBuilder b1 = new AsmBuilder(0x6DCAC0);
		b1.raw("0fb6442404");                     // movzx eax, byte ptr [esp+4]   ; page
		b1.raw("83f808");                         // cmp eax, 8
		b1.jcc8(0x73, "invalid");                 // jae invalid
		b1.raw("0fb6542408");                     // movzx edx, byte ptr [esp+8]   ; slot
		b1.raw("83fa14");                         // cmp edx, 20
		b1.jcc8(0x73, "invalid");                 // jae invalid
		b1.raw("8b0cc530bfd500");                 // mov ecx, dword ptr [eax*8+0xd5bf30] ; Table A first
		b1.raw("85c9");                           // test ecx, ecx
		b1.jcc8(0x78, "invalid");                 // js invalid
		b1.raw("01ca");                           // add edx, ecx                  ; team = first + slot
		b1.raw("3b14c534bfd500");                 // cmp edx, dword ptr [eax*8+0xd5bf34] ; Table A last
		b1.jcc8(0x7f, "invalid");                 // jg invalid
		b1.raw("89d0 c3");                        // mov eax, edx; ret
		b1.label("invalid");
		b1.raw("b8ffff0000 c3");                  // mov eax, 0xffff; ret
		byte[] code1 = b1.build(0x6E);

		// 2) 0x006DCB30 (0xE8 bytes): void team_to_page_slot(uint16 team_id, uint8 *out_p, uint8 *out_s)
		AsmBuilder b2 = new AsmBuilder(0x6DCB30);
		b2.raw("53");                             // push ebx
		b2.raw("0fb7442408");                     // movzx eax, word ptr [esp+8]   ; team_id
		b2.raw("31c9");                           // xor ecx, ecx                  ; page = 0
		b2.label("loop");
		b2.raw("8b14cd30bfd500");                 // mov edx, dword ptr [ecx*8+0xd5bf30] ; first
		b2.raw("85d2");                           // test edx, edx
		b2.jcc8(0x78, "next");                    // js next
		b2.raw("39d0");                           // cmp eax, edx
		b2.jcc8(0x7c, "next");                    // jl next
		b2.raw("3b04cd34bfd500");                 // cmp eax, dword ptr [ecx*8+0xd5bf34] ; last
		b2.jcc8(0x7f, "next");                    // jg next
		b2.raw("29d0");                           // sub eax, edx                  ; slot = team_id - first
		b2.raw("8b5c240c 880b");                  // mov ebx, [esp+0xc]; mov [ebx], cl
		b2.raw("8b5c2410 8803");                  // mov ebx, [esp+0x10]; mov [ebx], al
		b2.raw("5b c3");                          // pop ebx; ret
		b2.label("next");
		b2.raw("41 83f908");                      // inc ecx; cmp ecx, 8
		b2.jcc8(0x72, "loop");                    // jb loop
		b2.raw("8b5c240c c60300");                // mov ebx, [esp+0xc]; mov byte ptr [ebx], 0
		b2.raw("8b5c2410 c60300");                // mov ebx, [esp+0x10]; mov byte ptr [ebx], 0
		b2.raw("5b c3");                          // pop ebx; ret
		byte[] code2 = b2.build(0xE8);

		List<Patch> list = new ArrayList<Patch>();
		list.add(new Patch(0x6DCAC0, hex("8a442404b114f6e902442408"), code1, true));
		list.add(new Patch(0x6DCB30, hex("668b442404663d40007221"), code2, true));
		return list;
	}

	static int statusMlSelector(File exe) {
		return checkStatus(exe, mlSelectorPatches());
	}

	static void applyMlSelector(File exe, String stamp) throws IOException {
		applyPatches(exe, mlSelectorPatches(), stamp, "Master League selector fix");
	}

	// ============================================================ 2. ML5000 patch

	private static final int[] SITES_16 = {
			0x68E2C6, 0x6ABEA3, 0x6AC3A7, 0x69098A, 0x6BE173, 0x68B961,
			0x6AC5EE, 0x6AC6FA, 0x68D06A, 0x6A99B3, 0x6A99D1, 0x6A9A5B,
			0x6AB18B, 0x6AB328, 0x47EC63, 0x69CCE6, 0x69CD0E, 0x69CF20
	};
	private static final int[] SITES_16_JBE = {
			0x6890E3, 0x68BBA7,
			0x6F49F3, 0x6F5CEA, 0x6F5DB8, 0x6F5E43, 0x6F5F97,
			0x6F6148, 0x6F6907, 0x6F6A04, 0x6F6B73, 0x6F6E03, 0x6F7083
	};
	private static final int[] SITES_32 = {
			0x6AB963, 0x6AB25C, 0x6AB3D5, 0x6A9984, 0x6AB136, 0x6AE66D,
			0x6E2102, 0xB35C40, 0xB35DF8, 0xB361E0, 0xB36398
	};
	private static final int[] SAVE_LOAD_CALLS = { 0xB35C21, 0xB35DE1, 0xB361C1, 0xB36381 };

	private static List<Patch> ml5000Patches() {
		List<Patch> list = new ArrayList<Patch>();
		byte[] b12b0 = hex("b012"), b1388 = hex("8813"), b1387 = hex("8713");
		byte[] b12b0_32 = hex("b0120000"), b1388_32 = hex("88130000");

		for (int va : SITES_16) {
			list.add(new Patch(va, b12b0, b1388, false, va == 0x47EC63));
		}
		for (int va : SITES_16_JBE) {
			list.add(new Patch(va, b12b0, b1387, false));
		}
		for (int va : SITES_32) {
			list.add(new Patch(va, b12b0_32, b1388_32, false));
		}

		// Build code cave at 0x4835E0
		AsmBuilder cb = new AsmBuilder(CAVE_VA);

		// cA: 3-byte table getter A (+0, bits 0..6) with neutral 10 fallback for 0 entries
		cb.label("cA");
		cb.raw("0fb7442404 3db0120000");
		cb.jcc8(0x73, "xA");
		cb.raw("8a8440c86f0501 c3");
		cb.label("xA");
		cb.raw("3d88130000");
		cb.jcc8(0x73, "dA");
		cb.raw("51 52 50");
		cb.call(0x68AEA0);
		cb.raw("83c404 5a 59 85c0");
		cb.jcc8(0x74, "dA");
		cb.raw("8a00 247f");
		cb.jcc8(0x74, "dA");
		cb.raw("c3");
		cb.label("dA");
		cb.raw("b00a c3");

		// cB: 3-byte table getter B (+1, bits 7..8)
		cb.label("cB");
		cb.raw("0fb7c0 3db0120000");
		cb.jcc8(0x73, "xB");
		cb.raw("8a8440c96f0501 c3");
		cb.label("xB");
		cb.raw("3d88130000");
		cb.jcc8(0x73, "dB");
		cb.raw("51 52 50");
		cb.call(0x68AEA0);
		cb.raw("83c404 5a 59 85c0");
		cb.jcc8(0x74, "dB");
		cb.raw("8b00 c1e807 2403 c3");
		cb.label("dB");
		cb.raw("0cff c3");

		// cC: 3-byte table getter C (+2)
		cb.label("cC");
		cb.raw("0fb7442404 3db0120000");
		cb.jcc8(0x73, "xC");
		cb.raw("8a8440ca6f0501 c3");
		cb.label("xC");
		cb.raw("3d88130000");
		cb.jcc8(0x73, "dC");
		cb.raw("51 52 50");
		cb.call(0x67F490);
		cb.raw("83c404 85c0");
		cb.jcc8(0x74, "pC");
		cb.raw("50");
		cb.call(0x6A90E0);
		cb.raw("83c404 5a 59 c3");
		cb.label("pC");
		cb.raw("5a 59");
		cb.label("dC");
		cb.raw("0cff c3");

		// blank_guard: 0x6A44E0 returns NULL for blank 4784-4999 records (empty name)
		cb.label("blank_guard");
		cb.raw("663db012");
		cb.jcc8(0x72, "bg_ok");
		cb.raw("0fb7c8 6bc97c 030df41f1301");
		cb.raw("66833900");
		cb.jcc8(0x75, "bg_ok");
		cb.raw("31c0 c3");
		cb.label("bg_ok");
		cb.raw("8b0d7c7cbd00");
		cb.jmp32(0x6A44FD);

		// raw_state: NULL-safe 32-byte ML player state getter for Save/Load loops
		cb.label("raw_state");
		cb.raw("0fb7442404 c1e005 03057c7cbd00 05702d0600 c3");

		// Bounds-checked writers for transfer search buffer 0x3BECCA0
		cb.label("st_edi_si");
		cb.raw("81ffb0f3be03 7306 668937 83c702 c3");
		cb.label("st_ebx_si");
		cb.raw("81fb88130000 7309 6689345da0ccbe03 43 c3");
		cb.label("st_eax_si");
		cb.raw("3d88130000 7309 66893445a0ccbe03 40 c3");
		cb.label("st_eax_di");
		cb.raw("3d88130000 7309 66893c45a0ccbe03 40 c3");
		cb.label("st_esi_di");
		cb.raw("81fe88130000 7309 66893c75a0ccbe03 46 c3");
		cb.label("st_eax_dx");
		cb.raw("3d88130000 7309 66891445a0ccbe03 40 c3");

		// base_stats_4784: return Option File base stats for 4784-4999
		cb.label("base_stats_4784");
		cb.raw("0fb7442404 3db0120000");
		cb.jcc8(0x72, "bs_default");
		cb.raw("3d88130000");
		cb.jcc8(0x73, "bs_default");
		cb.raw("6bc07c 0305f41f1301 83c034 c3");
		cb.label("bs_default");
		cb.jmp32(0x862440);

		byte[] cave = cb.build(0);
		if (cave.length > CAVE_MAX) {
			throw new IllegalStateException("ml5000 cave overflow: " + cave.length);
		}
		byte[] ccFill = new byte[cave.length];
		Arrays.fill(ccFill, (byte) 0xCC);
		list.add(new Patch(CAVE_VA, ccFill, cave, false));

		// Hooks
		list.add(new Patch(0x6AFB30, hex("668b442404"), rel5(0xE9, 0x6AFB30, cb.labels.get("cA").intValue()), false));
		list.add(new Patch(0x6AFB55, hex("663dad1376"), rel5(0xE9, 0x6AFB55, cb.labels.get("cB").intValue()), false));
		list.add(new Patch(0x6AFBA0, hex("668b442404"), rel5(0xE9, 0x6AFBA0, cb.labels.get("cC").intValue()), false));
		list.add(new Patch(0x6A44F7, hex("8b0d7c7cbd00"),
				concat(rel5(0xE9, 0x6A44F7, cb.labels.get("blank_guard").intValue()), hex("90")), false));
		list.add(new Patch(0x67F5EB, rel5(0xE8, 0x67F5EB, 0x862440),
				rel5(0xE8, 0x67F5EB, cb.labels.get("base_stats_4784").intValue()), false));
		// Fix 3-point salary fallback at 0x68B355 when player growth-curve byte (+0x22) is 0
		list.add(new Patch(0x68B355, hex("0f84d0010000"), hex("7502b0019090"), false));
		for (int va : SAVE_LOAD_CALLS) {
			list.add(new Patch(va, rel5(0xE8, va, 0x6A44E0),
					rel5(0xE8, va, cb.labels.get("raw_state").intValue()), false));
		}

		// 14 Transfer-search bounds guards
		list.add(new Patch(0x6F4A67, hex("66893783c702"),
				concat(rel5(0xE8, 0x6F4A67, cb.labels.get("st_edi_si").intValue()), hex("90")), false));
		Object[][] guards = {
				{ 0x6F5D53, "6689345da0ccbe0343", "st_ebx_si" },
				{ 0x6F5E1A, "66893445a0ccbe0340", "st_eax_si" },
				{ 0x6F5EC6, "66893445a0ccbe0340", "st_eax_si" },
				{ 0x6F5F14, "66893445a0ccbe0340", "st_eax_si" },
				{ 0x6F5F6F, "66893445a0ccbe0340", "st_eax_si" },
				{ 0x6F5FEC, "66893445a0ccbe0340", "st_eax_si" },
				{ 0x6F6077, "66893445a0ccbe0340", "st_eax_si" },
				{ 0x6F6689, "66893c45a0ccbe0340", "st_eax_di" },
				{ 0x6F6990, "66893c45a0ccbe0340", "st_eax_di" },
				{ 0x6F6ADB, "66893c75a0ccbe0346", "st_esi_di" },
				{ 0x6F6D6D, "66891445a0ccbe0340", "st_eax_dx" },
				{ 0x6F6FED, "66891445a0ccbe0340", "st_eax_dx" },
				{ 0x6F72D8, "66891445a0ccbe0340", "st_eax_dx" }
		};
		byte[] nops4 = hex("90909090");
		for (Object[] g : guards) {
			int va = ((Integer) g[0]).intValue();
			String oldH = (String) g[1];
			String helper = (String) g[2];
			list.add(new Patch(va, hex(oldH), concat(rel5(0xE8, va, cb.labels.get(helper).intValue()), nops4), false));
		}
		return list;
	}

	static int statusMl5000(File exe) {
		return checkStatus(exe, ml5000Patches());
	}

	static void applyMl5000(File exe, String stamp) throws IOException {
		applyPatches(exe, ml5000Patches(), stamp, "Master League 4784-4999 patch (ml5000)");
	}

	// ============================================================ common engine

	private static int checkStatus(File exe, List<Patch> patches) {
		if (exe == null || !exe.isFile()) {
			return STATUS_UNKNOWN;
		}
		try {
			RandomAccessFile r = new RandomAccessFile(exe, "r");
			try {
				long len = r.length();
				int patched = 0, applicable = 0;
				for (Patch p : patches) {
					int off = f2(p.va);
					if (off < 0 || off + p.newBytes.length > len) {
						if (p.optional) {
							continue;
						}
						return STATUS_UNKNOWN;
					}
					byte[] cur = new byte[p.newBytes.length];
					r.seek(off);
					r.readFully(cur);
					if (Arrays.equals(cur, p.newBytes)) {
						applicable++;
						patched++;
					} else if (matchesOld(cur, p)) {
						applicable++;
					} else if (!p.optional) {
						return STATUS_UNKNOWN;
					}
				}
				if (applicable > 0 && patched == applicable) {
					return STATUS_PATCHED;
				}
				return STATUS_UNPATCHED;
			} finally {
				r.close();
			}
		} catch (IOException e) {
			return STATUS_UNKNOWN;
		}
	}

	private static boolean matchesOld(byte[] cur, Patch p) {
		if (p.checkPrefixOnly) {
			if (cur.length < p.oldBytes.length) {
				return false;
			}
			for (int i = 0; i < p.oldBytes.length; i++) {
				if (cur[i] != p.oldBytes[i]) {
					return false;
				}
			}
			return true;
		}
		return Arrays.equals(cur, p.oldBytes);
	}

	private static void applyPatches(File exe, List<Patch> patches, String stamp, String label) throws IOException {
		int st = checkStatus(exe, patches);
		if (st == STATUS_PATCHED) {
			return;
		}
		if (st == STATUS_UNKNOWN) {
			throw new IOException(label + ": this PES6.exe does not match the expected PES 6 v1.0 code bytes (left untouched).");
		}
		File bak = new File(exe.getParentFile(), exe.getName() + ".bak-" + stamp);
		if (!bak.exists()) {
			AfsArchive.copy(exe, bak);
		}
		RandomAccessFile r;
		try {
			r = new RandomAccessFile(exe, "rw");
		} catch (IOException e) {
			throw new IOException("PES6.exe cannot be written (is the game running?): " + e.getMessage());
		}
		try {
			long len = r.length();
			for (Patch p : patches) {
				int off = f2(p.va);
				if (p.optional) {
					if (off < 0 || off + p.newBytes.length > len) {
						continue;
					}
					byte[] cur = new byte[p.newBytes.length];
					r.seek(off);
					r.readFully(cur);
					if (!matchesOld(cur, p) && !Arrays.equals(cur, p.newBytes)) {
						continue;
					}
				}
				r.seek(off);
				r.write(p.newBytes);
			}
		} finally {
			r.close();
		}
		if (checkStatus(exe, patches) != STATUS_PATCHED) {
			throw new IOException(label + ": verification failed after writing PES6.exe.");
		}
	}
}
