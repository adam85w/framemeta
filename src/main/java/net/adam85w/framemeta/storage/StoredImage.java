package net.adam85w.framemeta.storage;

import java.time.Instant;
import java.util.UUID;

import org.springframework.util.StringUtils;

/**
 * An image held in memory while the user works with it.
 *
 * @param id               random identifier used in URLs
 * @param originalFilename file name as uploaded by the user
 * @param format           detected file format
 * @param data             file content
 * @param createdAt        when the image was created
 * @param revision         1 for an uploaded file, incremented every time the metadata is rewritten
 */
public record StoredImage(
		String id,
		String originalFilename,
		ImageFormat format,
		byte[] data,
		Instant createdAt,
		int revision) {

	/**
	 * Creates an image from file content.
	 *
	 * @throws UnsupportedImageException when the content is not a supported image
	 */
	public static StoredImage create(byte[] data, String filename, int revision) {
		if (data == null || data.length == 0) {
			throw new UnsupportedImageException("Please choose an image file to upload.");
		}
		ImageFormat format = ImageFormat.detect(data, filename);
		return new StoredImage(UUID.randomUUID().toString(), sanitizeFilename(filename, format), format, data,
				Instant.now(), revision);
	}

	/** Creates the next revision of this image with new file content. */
	public StoredImage newRevision(byte[] newData) {
		return create(newData, originalFilename, revision + 1);
	}

	public boolean isJpeg() {
		return format == ImageFormat.JPEG;
	}

	public String formatName() {
		return format.getDisplayName();
	}

	public String mimeType() {
		return format.getMimeType();
	}

	/** Whether the browser can display the image directly. */
	public boolean isPreviewable() {
		return format.isBrowserPreview();
	}

	public long size() {
		return data.length;
	}

	/** Human readable file size. */
	public String readableSize() {
		if (data.length < 1024) {
			return data.length + " B";
		}
		if (data.length < 1024 * 1024) {
			return String.format("%.1f KB", data.length / 1024.0);
		}
		return String.format("%.2f MB", data.length / (1024.0 * 1024.0));
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof StoredImage image && image.id.equals(id);
	}

	@Override
	public int hashCode() {
		return id.hashCode();
	}

	@Override
	public String toString() {
		return "StoredImage[" + id + ", " + originalFilename + ", " + format + ", revision " + revision + "]";
	}

	/** Strips any directory part and control characters from a user supplied file name. */
	static String sanitizeFilename(String filename, ImageFormat format) {
		String name = StringUtils.getFilename(StringUtils.cleanPath(filename == null ? "" : filename.replace('\\', '/')));
		if (name != null) {
			name = name.replaceAll("[\\p{Cntrl}\"]", "").trim();
		}
		return StringUtils.hasText(name) ? name : "image." + format.name().toLowerCase();
	}
}
