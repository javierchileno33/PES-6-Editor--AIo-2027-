package editor;

import java.io.IOException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/**
 * CRI ADX audio, the format of the sounds in PES 6 (chants, commentary,
 * callnames): 4-bit ADPCM in 18-byte blocks, one block per channel in turn.
 * Decodes to 16-bit PCM and plays it, one sound at a time.
 */
final class Adx {

	final int channels, rate, samples, blockSize, dataStart, cutoff, encoding;
	final boolean encrypted;

	private Adx(int ch, int rate, int samples, int bs, int start, int cutoff, int enc, boolean encr) {
		channels = ch;
		this.rate = rate;
		this.samples = samples;
		blockSize = bs;
		dataStart = start;
		this.cutoff = cutoff;
		encoding = enc;
		encrypted = encr;
	}

	/** Header of an ADX file, or null if b is not one. */
	static Adx header(byte[] b) {
		if (b == null || b.length < 20 || (b[0] & 0xFF) != 0x80 || b[1] != 0) {
			return null;
		}
		int co = be16(b, 2);
		int enc = b[4] & 0xFF, bs = b[5] & 0xFF, bits = b[6] & 0xFF, ch = b[7] & 0xFF;
		int rate = be32(b, 8), n = be32(b, 12), cut = be16(b, 16);
		if (bits != 4 || bs < 3 || ch < 1 || ch > 8 || rate < 1000 || rate > 192000 || co + 4 > b.length) {
			return null;
		}
		boolean encr = b.length > 19 && (b[19] & 0xFF) == 0x08;
		return new Adx(ch, rate, n, bs, co + 4, cut, enc, encr);
	}

	/** Seconds of sound. */
	double seconds() {
		return rate == 0 ? 0 : samples / (double) rate;
	}

	/** One-line description ("stereo 24000 Hz, 1:23"). */
	String describe() {
		int s = (int) Math.round(seconds());
		return (channels == 1 ? "mono" : channels == 2 ? "stereo" : channels + " channels") + " " + rate + " Hz, "
				+ (s / 60) + ":" + String.format("%02d", s % 60);
	}

	/** Interleaved 16-bit little-endian PCM. */
	byte[] decode(byte[] b) throws IOException {
		if (encrypted) {
			throw new IOException("this ADX is encrypted and cannot be played here (the game can)");
		}
		if (encoding != 3) {
			throw new IOException("ADX type " + encoding + " is not supported for listening");
		}
		double a = Math.sqrt(2) - Math.cos(2.0 * Math.PI * cutoff / rate);
		double bb = Math.sqrt(2) - 1.0;
		double c = (a - Math.sqrt((a + bb) * (a - bb))) / bb;
		int c1 = (int) Math.round(c * 2.0 * 4096), c2 = (int) Math.round(-(c * c) * 4096);
		int per = (blockSize - 2) * 2; // samples per block
		int frames = (b.length - dataStart) / (blockSize * channels);
		int total = Math.min(samples > 0 ? samples : frames * per, frames * per);
		byte[] out = new byte[total * channels * 2];
		int[] h1 = new int[channels], h2 = new int[channels];
		for (int f = 0; f < frames; f++) {
			for (int ch = 0; ch < channels; ch++) {
				int o = dataStart + (f * channels + ch) * blockSize;
				int scale = be16(b, o);
				if ((scale & 0x8000) != 0) {
					return trim(out, f * per, channels); // end-of-stream marker
				}
				for (int k = 0; k < per; k++) {
					int idx = f * per + k;
					int by = b[o + 2 + (k >> 1)] & 0xFF;
					int nib = (k & 1) == 0 ? by >> 4 : by & 0x0F;
					if (nib >= 8) {
						nib -= 16;
					}
					int s = nib * scale + ((c1 * h1[ch] + c2 * h2[ch]) >> 12);
					if (s > 32767) {
						s = 32767;
					} else if (s < -32768) {
						s = -32768;
					}
					h2[ch] = h1[ch];
					h1[ch] = s;
					if (idx < total) {
						int p = (idx * channels + ch) * 2;
						out[p] = (byte) s;
						out[p + 1] = (byte) (s >> 8);
					}
				}
			}
		}
		return out;
	}

	private static byte[] trim(byte[] pcm, int n, int ch) {
		int len = Math.min(pcm.length, n * ch * 2);
		byte[] r = new byte[len];
		System.arraycopy(pcm, 0, r, 0, len);
		return r;
	}

	/**
	 * A short silent ADX (a quarter of a second), for a song taken out of a
	 * chant: the game still finds a valid sound there.
	 */
	static byte[] silence(int channels, int rate) {
		int per = 32; // samples per 18-byte block
		int frames = Math.max(1, rate / 4 / per);
		int samples = frames * per;
		byte[] b = new byte[36 + frames * channels * 18 + 18];
		b[0] = (byte) 0x80;
		b[3] = 0x20; // data at 0x20 + 4
		b[4] = 3; // standard ADX
		b[5] = 18; // block size
		b[6] = 4; // bits per sample
		b[7] = (byte) channels;
		put32(b, 8, rate);
		put32(b, 12, samples);
		b[16] = 0x01; // high-pass cutoff 500 Hz
		b[17] = (byte) 0xF4;
		b[18] = 3; // version
		byte[] cri = "(c)CRI".getBytes();
		System.arraycopy(cri, 0, b, 30, cri.length);
		int end = 36 + frames * channels * 18;
		b[end] = (byte) 0x80; // end of stream
		b[end + 1] = 0x01;
		b[end + 3] = 0x0E;
		return b;
	}

	private static void put32(byte[] b, int o, int v) {
		b[o] = (byte) (v >> 24);
		b[o + 1] = (byte) (v >> 16);
		b[o + 2] = (byte) (v >> 8);
		b[o + 3] = (byte) v;
	}

	// ------------------------------------------------------------ playing

	private static Thread playing;
	private static volatile boolean stop;

	/** Plays the sound in the background, stopping the one before. */
	static synchronized void play(byte[] adx) throws IOException {
		final Adx h = header(adx);
		if (h == null) {
			throw new IOException("not an ADX sound");
		}
		final byte[] pcm = h.decode(adx);
		stopPlaying();
		stop = false;
		playing = new Thread(new Runnable() {
			public void run() {
				SourceDataLine line = null;
				try {
					AudioFormat fmt = new AudioFormat(h.rate, 16, h.channels, true, false);
					line = AudioSystem.getSourceDataLine(fmt);
					line.open(fmt, Math.min(pcm.length, h.rate * h.channels * 2 / 2));
					line.start();
					int frame = h.channels * 2, chunk = Math.max(frame, (h.rate / 20) * frame);
					for (int p = 0; p < pcm.length && !stop; p += chunk) {
						line.write(pcm, p, Math.min(chunk, pcm.length - p));
					}
					if (!stop) {
						line.drain();
					}
				} catch (Exception e) {
					// no sound device: nothing to do
				} finally {
					if (line != null) {
						line.stop();
						line.close();
					}
				}
			}
		}, "adx-player");
		playing.setDaemon(true);
		playing.start();
	}

	static synchronized void stopPlaying() {
		stop = true;
		if (playing != null) {
			try {
				playing.join(500);
			} catch (InterruptedException e) {
				// ignore
			}
			playing = null;
		}
	}

	static int be16(byte[] b, int o) {
		return ((b[o] & 0xFF) << 8) | (b[o + 1] & 0xFF);
	}

	static int be32(byte[] b, int o) {
		return ((b[o] & 0xFF) << 24) | ((b[o + 1] & 0xFF) << 16) | ((b[o + 2] & 0xFF) << 8) | (b[o + 3] & 0xFF);
	}
}
