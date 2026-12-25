package net.adam85w.framemeta.storage;

import java.util.Locale;
import java.util.Set;

/**
 * Image formats supported by FrameMeta. Metadata can be read from and written to all of them.
 */
public enum ImageFormat {

	JPEG("JPEG", "image/jpeg", true),
	PNG("PNG", "image/png", true),
	TIFF("TIFF", "image/tiff", false);

	/** Camera RAW formats are TIFF based but must not be rewritten as plain TIFF files. */
	private static final Set<String> RAW_EXTENSIONS = Set.of("arw", "cr2", "dng", "nef", "nrw", "orf", "pef", "raf",
			"rw2", "rwl", "sr2", "srf", "srw", "3fr", "erf", "kdc", "mef", "mos", "iiq");

	private final String displayName;
	private final String mimeType;
	private final boolean browserPreview;

	ImageFormat(String displayName, String mimeType, boolean browserPreview) {
		this.displayName = displayName;
		this.mimeType = mimeType;
		this.browserPreview = browserPreview;
	}

	public String getDisplayName() {
		return displayName;
	}

	public String getMimeType() {
		return mimeType;
	}

	/** Whether all common browsers can display the format. */
	public boolean isBrowserPreview() {
		return browserPreview;
	}

	/**
	 * Detects the format from the file signature ("magic bytes").
	 *
	 * @throws UnsupportedImageException when the file is not a JPEG, PNG or TIFF image
	 */
	public static ImageFormat detect(byte[] data, String filename) {
		if (startsWith(data, 0xFF, 0xD8, 0xFF)) {
			return JPEG;
		}
		if (startsWith(data, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
			return PNG;
		}
		if (startsWith(data, 'I', 'I', 42, 0) || startsWith(data, 'M', 'M', 0, 42)) {
			if (isRaw(data, filename)) {
				throw new UnsupportedImageException("Camera RAW files are not supported. Please use JPEG, PNG or TIFF images.");
			}
			return TIFF;
		}
		throw new UnsupportedImageException("'" + filename + "' is not a supported image. Please use JPEG, PNG or TIFF images.");
	}

	private static boolean isRaw(byte[] data, String filename) {
		boolean canonRaw = data.length > 10 && data[8] == 'C' && data[9] == 'R';
		String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
		int dot = name.lastIndexOf('.');
		return canonRaw || (dot >= 0 && RAW_EXTENSIONS.contains(name.substring(dot + 1)));
	}

	private static boolean startsWith(byte[] data, int... signature) {
		if (data == null || data.length < signature.length) {
			return false;
		}
		for (int i = 0; i < signature.length; i++) {
			if ((data[i] & 0xFF) != signature[i]) {
				return false;
			}
		}
		return true;
	}
}
