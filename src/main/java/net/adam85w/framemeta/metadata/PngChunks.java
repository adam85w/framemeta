package net.adam85w.framemeta.metadata;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.zip.CRC32;
import java.util.zip.InflaterInputStream;

/**
 * Minimal reader and writer of PNG chunks (see the PNG specification, section 5).
 * Used to replace metadata chunks while copying all other chunks - including the image data - byte for byte.
 */
final class PngChunks {

	static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

	/** Keyword of the iTXt chunk that carries the XMP packet. */
	static final String XMP_KEYWORD = "XML:com.adobe.xmp";

	/** A single chunk. */
	record Chunk(String type, byte[] data) {

		/** Whether this is an iTXt chunk carrying XMP. */
		boolean isXmp() {
			return type.equals("iTXt") && keyword().equals(XMP_KEYWORD);
		}

		/** The keyword of a text chunk (the bytes up to the first NUL). */
		String keyword() {
			int end = indexOf(data, (byte) 0, 0);
			return new String(data, 0, end < 0 ? data.length : end, StandardCharsets.ISO_8859_1);
		}
	}

	private PngChunks() {
	}

	/** Splits a PNG file into its chunks. */
	static List<Chunk> read(byte[] png) {
		if (png.length < SIGNATURE.length || !Arrays.equals(Arrays.copyOf(png, SIGNATURE.length), SIGNATURE)) {
			throw new MetadataWriteException("The file is not a valid PNG image.");
		}
		List<Chunk> chunks = new ArrayList<>();
		ByteBuffer buffer = ByteBuffer.wrap(png, SIGNATURE.length, png.length - SIGNATURE.length);
		while (buffer.remaining() >= 12) {
			int length = buffer.getInt();
			if (length < 0 || length > buffer.remaining() - 8) {
				throw new MetadataWriteException("The PNG file is damaged (invalid chunk length).");
			}
			byte[] type = new byte[4];
			buffer.get(type);
			byte[] data = new byte[length];
			buffer.get(data);
			buffer.getInt(); // CRC, recalculated on write
			Chunk chunk = new Chunk(new String(type, StandardCharsets.ISO_8859_1), data);
			chunks.add(chunk);
			if (chunk.type().equals("IEND")) {
				break;
			}
		}
		return chunks;
	}

	/** Assembles chunks into a PNG file. */
	static byte[] write(List<Chunk> chunks) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.writeBytes(SIGNATURE);
		for (Chunk chunk : chunks) {
			byte[] type = chunk.type().getBytes(StandardCharsets.ISO_8859_1);
			CRC32 crc = new CRC32();
			crc.update(type);
			crc.update(chunk.data());
			out.writeBytes(ByteBuffer.allocate(4).putInt(chunk.data().length).array());
			out.writeBytes(type);
			out.writeBytes(chunk.data());
			out.writeBytes(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
		}
		return out.toByteArray();
	}

	/**
	 * Removes all chunks matching {@code remove} and, if {@code replacement} is not {@code null}, inserts it at the
	 * position required by the specification: metadata chunks must precede the image data (IDAT).
	 * eXIf is placed right after IHDR, other chunks right before the first IDAT.
	 */
	static byte[] replace(byte[] png, Predicate<Chunk> remove, Chunk replacement) {
		List<Chunk> chunks = new ArrayList<>(read(png));
		chunks.removeIf(remove);
		if (replacement != null) {
			int position;
			if (replacement.type().equals("eXIf")) {
				position = 1; // directly after IHDR
			}
			else {
				position = indexOfType(chunks, "IDAT");
				if (position < 0) {
					position = chunks.size() - 1; // before IEND
				}
			}
			chunks.add(Math.max(1, position), replacement);
		}
		return write(chunks);
	}

	/** Builds an uncompressed international text (iTXt) chunk. */
	static Chunk itxt(String keyword, String text) {
		ByteArrayOutputStream data = new ByteArrayOutputStream();
		data.writeBytes(keyword.getBytes(StandardCharsets.ISO_8859_1));
		data.write(0); // keyword terminator
		data.write(0); // compression flag: uncompressed
		data.write(0); // compression method
		data.write(0); // empty language tag
		data.write(0); // empty translated keyword
		data.writeBytes(text.getBytes(StandardCharsets.UTF_8));
		return new Chunk("iTXt", data.toByteArray());
	}

	/** Returns the text of an iTXt chunk, decompressing it if necessary. */
	static String itxtText(Chunk chunk) {
		byte[] data = chunk.data();
		int keywordEnd = indexOf(data, (byte) 0, 0);
		if (keywordEnd < 0 || keywordEnd + 3 > data.length) {
			return null;
		}
		boolean compressed = data[keywordEnd + 1] == 1;
		int languageEnd = indexOf(data, (byte) 0, keywordEnd + 3);
		int translatedEnd = languageEnd < 0 ? -1 : indexOf(data, (byte) 0, languageEnd + 1);
		if (translatedEnd < 0) {
			return null;
		}
		byte[] text = Arrays.copyOfRange(data, translatedEnd + 1, data.length);
		if (compressed) {
			try (InflaterInputStream in = new InflaterInputStream(new java.io.ByteArrayInputStream(text))) {
				text = in.readAllBytes();
			}
			catch (IOException e) {
				return null;
			}
		}
		return new String(text, StandardCharsets.UTF_8);
	}

	private static int indexOfType(List<Chunk> chunks, String type) {
		for (int i = 0; i < chunks.size(); i++) {
			if (chunks.get(i).type().equals(type)) {
				return i;
			}
		}
		return -1;
	}

	private static int indexOf(byte[] data, byte value, int from) {
		for (int i = from; i < data.length; i++) {
			if (data[i] == value) {
				return i;
			}
		}
		return -1;
	}
}
