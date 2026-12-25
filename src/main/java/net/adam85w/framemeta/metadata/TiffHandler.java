package net.adam85w.framemeta.metadata;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.ImagingException;
import org.apache.commons.imaging.common.ImageMetadata;
import org.apache.commons.imaging.formats.tiff.TiffImageMetadata;
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants;
import org.apache.commons.imaging.formats.tiff.write.TiffImageWriterLossless;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputField;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;
import org.springframework.util.StringUtils;

/**
 * TIFF: the metadata shares its structure with the image itself - IFD0 describes the image data and also holds
 * descriptive tags, EXIF/GPS live in sub-directories and XMP in tag 700. Files are rewritten with the lossless
 * writer, which keeps the image strips/tiles at their original positions.
 */
final class TiffHandler implements FormatHandler {

	static final TiffHandler INSTANCE = new TiffHandler();

	/**
	 * Descriptive IFD0 tags, i.e. metadata that does not describe the image data. Only these are removed by
	 * "strip" and copied by "transfer"; all other IFD0 tags are needed to decode the image.
	 */
	static final Set<Integer> DESCRIPTIVE_ROOT_TAGS = Set.of(
			0x010D, // DocumentName
			0x010E, // ImageDescription
			0x010F, // Make
			0x0110, // Model
			0x011D, // PageName
			0x0131, // Software
			0x0132, // DateTime
			0x013B, // Artist
			0x013C, // HostComputer
			0x8298, // Copyright
			0x4746, // Rating
			0x4749, // RatingPercent
			0x9C9B, // XPTitle
			0x9C9C, // XPComment
			0x9C9D, // XPAuthor
			0x9C9E, // XPKeywords
			0x9C9F  // XPSubject
	);

	private TiffHandler() {
	}

	@Override
	public TiffImageMetadata exif(byte[] data) {
		try {
			ImageMetadata metadata = Imaging.getMetadata(data);
			return metadata instanceof TiffImageMetadata tiffMetadata ? tiffMetadata : null;
		}
		catch (IOException | RuntimeException e) {
			throw new MetadataWriteException("The TIFF metadata could not be parsed: " + e.getMessage(), e);
		}
	}

	@Override
	public byte[] writeExif(byte[] data, TiffOutputSet outputSet) {
		if (outputSet.getRootDirectory() == null) {
			throw new MetadataWriteException("The TIFF file has no main image directory.");
		}
		return ExifSupport.rewrite("TIFF", out -> new TiffImageWriterLossless(outputSet.byteOrder, data).write(out, outputSet));
	}

	@Override
	public byte[] removeExif(byte[] data) {
		TiffOutputSet outputSet = ExifSupport.without(outputSet(data), ExifSupport.METADATA_SUB_DIRECTORIES);
		removeDescriptiveRootFields(outputSet.getRootDirectory());
		return writeExif(data, outputSet);
	}

	/**
	 * Keeps the image structure of the target and takes the descriptive IFD0 tags and the EXIF, GPS and
	 * interoperability directories from the source.
	 */
	@Override
	public byte[] replaceExif(byte[] target, TiffOutputSet sourceExif) {
		TiffOutputSet result = ExifSupport.without(outputSet(target), ExifSupport.METADATA_SUB_DIRECTORIES);
		TiffOutputDirectory root = result.getRootDirectory();
		removeDescriptiveRootFields(root);
		try {
			for (TiffOutputDirectory directory : sourceExif.getDirectories()) {
				if (ExifSupport.METADATA_SUB_DIRECTORIES.contains(directory.getType())) {
					result.addDirectory(directory);
				}
			}
		}
		catch (ImagingException e) {
			throw new MetadataWriteException("The EXIF directories could not be copied: " + e.getMessage(), e);
		}
		TiffOutputDirectory sourceRoot = sourceExif.getRootDirectory();
		if (sourceRoot != null && root != null) {
			for (TiffOutputField field : sourceRoot.getFields()) {
				if (DESCRIPTIVE_ROOT_TAGS.contains(field.tag)) {
					root.add(field);
				}
			}
		}
		return writeExif(target, result);
	}

	@Override
	public byte[] writeXmp(byte[] data, String xmpXml) {
		TiffOutputSet outputSet = outputSet(data);
		TiffOutputDirectory root = outputSet.getRootDirectory();
		if (root == null) {
			throw new MetadataWriteException("The TIFF file has no main image directory.");
		}
		root.removeField(TiffTagConstants.TIFF_TAG_XMP);
		if (StringUtils.hasText(xmpXml)) {
			try {
				root.add(TiffTagConstants.TIFF_TAG_XMP, xmpXml.getBytes(StandardCharsets.UTF_8));
			}
			catch (ImagingException e) {
				throw new MetadataWriteException("The XMP data could not be written: " + e.getMessage(), e);
			}
		}
		return writeExif(data, outputSet);
	}

	private static void removeDescriptiveRootFields(TiffOutputDirectory root) {
		if (root == null) {
			return;
		}
		List<TiffOutputField> descriptive = root.getFields().stream()
				.filter(field -> DESCRIPTIVE_ROOT_TAGS.contains(field.tag))
				.toList();
		descriptive.forEach(field -> root.removeField(field.tag));
	}
}
