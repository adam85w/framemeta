package net.adam85w.framemeta.metadata;

import net.adam85w.framemeta.storage.ImageFormat;
import org.apache.commons.imaging.formats.jpeg.iptc.PhotoshopApp13Data;
import org.apache.commons.imaging.formats.tiff.TiffImageMetadata;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;

/**
 * Reads and losslessly rewrites the metadata of one image format. Image data is never decoded or re-encoded.
 */
interface FormatHandler {

	/** Returns the handler for a format. */
	static FormatHandler of(ImageFormat format) {
		return switch (format) {
			case JPEG -> JpegHandler.INSTANCE;
			case PNG -> PngHandler.INSTANCE;
			case TIFF -> TiffHandler.INSTANCE;
		};
	}

	/** Returns the EXIF metadata, or {@code null} if there is none. */
	TiffImageMetadata exif(byte[] data);

	/** Returns an editable copy of the EXIF metadata (an empty set if there is none). */
	default TiffOutputSet outputSet(byte[] data) {
		return ExifSupport.outputSet(exif(data));
	}

	/** Writes an edited EXIF output set obtained from {@link #outputSet(byte[])}. */
	byte[] writeExif(byte[] data, TiffOutputSet outputSet);

	/** Removes all EXIF metadata (for TIFF: everything except the fields describing the image data). */
	byte[] removeExif(byte[] data);

	/** Replaces the EXIF metadata with metadata taken from another file of the same format. */
	default byte[] replaceExif(byte[] target, TiffOutputSet sourceExif) {
		return writeExif(target, sourceExif);
	}

	/** Returns the XMP packet, or {@code null} if there is none. */
	default String xmp(byte[] data) {
		return ExifSupport.xmp(data);
	}

	/** Replaces the XMP packet; {@code null} or blank removes it. */
	byte[] writeXmp(byte[] data, String xmpXml);

	/** Whether the format can carry IPTC data in FrameMeta (JPEG only). */
	default boolean supportsIptc() {
		return false;
	}

	/** Returns the IPTC data, or {@code null} if there is none. */
	default PhotoshopApp13Data iptc(byte[] data) {
		return null;
	}

	/** Replaces the IPTC data; {@code null} removes it. */
	default byte[] writeIptc(byte[] data, PhotoshopApp13Data iptc) {
		throw new MetadataWriteException("IPTC metadata can only be written to JPEG images.");
	}
}
