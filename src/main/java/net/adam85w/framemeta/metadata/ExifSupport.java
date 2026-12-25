package net.adam85w.framemeta.metadata;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;

import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.ImagingException;
import org.apache.commons.imaging.formats.tiff.TiffImageMetadata;
import org.apache.commons.imaging.formats.tiff.constants.TiffDirectoryConstants;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;
import org.springframework.util.StringUtils;

/**
 * Format independent helpers for working with EXIF data through
 * <a href="https://commons.apache.org/proper/commons-imaging/">Apache Commons Imaging</a>.
 */
final class ExifSupport {

	/** Sub-directories that hold camera / capture metadata (as opposed to image data). */
	static final Set<Integer> METADATA_SUB_DIRECTORIES = Set.of(
			TiffDirectoryConstants.DIRECTORY_TYPE_EXIF,
			TiffDirectoryConstants.DIRECTORY_TYPE_GPS,
			TiffDirectoryConstants.DIRECTORY_TYPE_INTEROPERABILITY);

	private ExifSupport() {
	}

	/** Returns an editable copy of EXIF metadata, or an empty set if there is none. */
	static TiffOutputSet outputSet(TiffImageMetadata exif) {
		if (exif == null) {
			return new TiffOutputSet();
		}
		try {
			return exif.getOutputSet();
		}
		catch (ImagingException | RuntimeException e) {
			throw new MetadataWriteException("The EXIF metadata could not be prepared for writing: " + e.getMessage(), e);
		}
	}

	/** Returns the XMP packet of a file, or {@code null} if it has none. */
	static String xmp(byte[] data) {
		try {
			String xml = Imaging.getXmpXml(data);
			return StringUtils.hasText(xml) ? xml : null;
		}
		catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/** Returns a copy of the output set without the given directory types (e.g. GPS or the thumbnail). */
	static TiffOutputSet without(TiffOutputSet source, Set<Integer> directoryTypes) {
		TiffOutputSet result = new TiffOutputSet(source.byteOrder);
		try {
			for (TiffOutputDirectory directory : source.getDirectories()) {
				if (!directoryTypes.contains(directory.getType())) {
					result.addDirectory(directory);
				}
			}
			// A sub-directory cannot exist without the main (IFD0) directory
			if (!result.getDirectories().isEmpty() && result.getRootDirectory() == null) {
				result.addRootDirectory();
			}
		}
		catch (ImagingException e) {
			throw new MetadataWriteException("The EXIF directories could not be copied: " + e.getMessage(), e);
		}
		return result;
	}

	/** Total number of fields in an output set. */
	static int fieldCount(TiffOutputSet outputSet) {
		return outputSet.getDirectories().stream().mapToInt(directory -> directory.getFields().size()).sum();
	}

	/** Human readable name of an EXIF directory type. */
	static String directoryName(int type) {
		return switch (type) {
			case TiffDirectoryConstants.DIRECTORY_TYPE_ROOT -> "IFD0 · Main image";
			case TiffDirectoryConstants.DIRECTORY_TYPE_THUMBNAIL -> "IFD1 · Thumbnail / second image";
			case TiffDirectoryConstants.DIRECTORY_TYPE_EXIF -> "EXIF SubIFD · Capture settings";
			case TiffDirectoryConstants.DIRECTORY_TYPE_GPS -> "GPS";
			case TiffDirectoryConstants.DIRECTORY_TYPE_INTEROPERABILITY -> "Interoperability";
			case TiffDirectoryConstants.DIRECTORY_TYPE_MAKER_NOTES -> "Maker notes";
			default -> "IFD" + type;
		};
	}

	/** Runs a rewrite into a byte array, turning library errors into user friendly messages. */
	static byte[] rewrite(String what, Rewrite rewrite) {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			rewrite.apply(out);
			return out.toByteArray();
		}
		catch (MetadataWriteException e) {
			throw e;
		}
		catch (IOException | RuntimeException e) {
			throw new MetadataWriteException("The " + what + " metadata could not be written: " + e.getMessage(), e);
		}
	}

	@FunctionalInterface
	interface Rewrite {
		void apply(ByteArrayOutputStream out) throws IOException;
	}
}
