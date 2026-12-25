package net.adam85w.framemeta.metadata;

import java.awt.Dimension;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.adam85w.framemeta.storage.ImageFormat;
import net.adam85w.framemeta.storage.StoredImage;
import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants;
import org.apache.commons.imaging.formats.tiff.constants.TiffDirectoryConstants;
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants;
import org.apache.commons.imaging.formats.tiff.fieldtypes.AbstractFieldType;
import org.apache.commons.imaging.formats.tiff.taginfos.TagInfo;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputField;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;
import org.springframework.stereotype.Service;

/**
 * Replaces the metadata of a target image with the metadata of a source image of the same format.
 * The pixels of the target are not modified. The service is stateless and works purely in memory.
 */
@Service
public class MetadataTransferService {

	/**
	 * Copies the selected metadata blocks from {@code source} to {@code target} and returns the result as a new
	 * revision of the target.
	 */
	public TransferResult transfer(StoredImage source, StoredImage target, TransferOptions options) {
		if (source.format() != target.format()) {
			throw new MetadataWriteException("Metadata can only be transferred between images of the same format. The source is "
					+ source.formatName() + ", the target is " + target.formatName() + ".");
		}
		if (!options.hasAnythingToCopy()) {
			throw new MetadataWriteException("Select at least one kind of metadata to transfer (EXIF, XMP or IPTC).");
		}
		FormatHandler handler = FormatHandler.of(target.format());
		byte[] sourceData = source.data();
		byte[] result = target.data();
		List<String> actions = new ArrayList<>();

		if (options.isCopyExif()) {
			result = transferExif(handler, target.format(), sourceData, result, options, actions);
		}
		if (options.isCopyXmp()) {
			String xmp = handler.xmp(sourceData);
			result = handler.writeXmp(result, xmp);
			actions.add(xmp != null
					? "XMP packet copied (" + xmp.length() + " characters)."
					: "The source has no XMP data - XMP of the target was removed.");
		}
		if (options.isCopyIptc()) {
			if (handler.supportsIptc()) {
				var iptc = handler.iptc(sourceData);
				result = handler.writeIptc(result, iptc);
				actions.add(iptc != null
						? "IPTC data copied (" + iptc.getRecords().size() + " records)."
						: "The source has no IPTC data - IPTC of the target was removed.");
			}
			else {
				actions.add("IPTC is supported for JPEG images only - skipped.");
			}
		}
		return new TransferResult(target.newRevision(result), actions);
	}

	private byte[] transferExif(FormatHandler handler, ImageFormat format, byte[] sourceData, byte[] targetData,
			TransferOptions options, List<String> actions) {
		if (handler.exif(sourceData) == null) {
			actions.add("The source has no EXIF data - EXIF of the target was removed.");
			return handler.removeExif(targetData);
		}
		TiffOutputSet outputSet = handler.outputSet(sourceData);

		Set<Integer> excluded = new HashSet<>();
		if (options.isExcludeThumbnail() && format != ImageFormat.TIFF
				&& outputSet.findDirectory(TiffDirectoryConstants.DIRECTORY_TYPE_THUMBNAIL) != null) {
			excluded.add(TiffDirectoryConstants.DIRECTORY_TYPE_THUMBNAIL);
			actions.add("Embedded thumbnail of the source skipped.");
		}
		if (options.isExcludeGps() && outputSet.getGpsDirectory() != null) {
			excluded.add(TiffDirectoryConstants.DIRECTORY_TYPE_GPS);
			actions.add("GPS position of the source skipped.");
		}
		if (!excluded.isEmpty()) {
			outputSet = ExifSupport.without(outputSet, excluded);
		}
		if (format == ImageFormat.TIFF) {
			// The TIFF handler keeps the image structure (including orientation) of the target by design
			actions.add("Image structure, orientation and dimensions of the target kept.");
		}
		else if (options.isKeepTargetGeometry()) {
			keepTargetGeometry(handler, outputSet, targetData, actions);
		}
		actions.addFirst("EXIF copied: " + ExifSupport.fieldCount(outputSet) + " fields in "
				+ outputSet.getDirectories().size() + " directories.");
		return handler.replaceExif(targetData, outputSet);
	}

	/**
	 * Restores orientation and pixel dimensions of the target, so the copied metadata describes the target picture.
	 */
	private void keepTargetGeometry(FormatHandler handler, TiffOutputSet outputSet, byte[] targetData, List<String> actions) {
		TiffOutputField targetOrientation = handler.outputSet(targetData).findField(TiffTagConstants.TIFF_TAG_ORIENTATION);
		TiffOutputDirectory root = outputSet.getRootDirectory();
		if (root != null) {
			root.removeField(TiffTagConstants.TIFF_TAG_ORIENTATION);
			if (targetOrientation != null) {
				root.add(targetOrientation);
			}
		}
		TiffOutputDirectory exifDirectory = outputSet.getExifDirectory();
		Dimension size = imageSize(targetData);
		if (exifDirectory != null && size != null) {
			replaceDimension(exifDirectory, ExifTagConstants.EXIF_TAG_EXIF_IMAGE_WIDTH, size.width, outputSet);
			replaceDimension(exifDirectory, ExifTagConstants.EXIF_TAG_EXIF_IMAGE_LENGTH, size.height, outputSet);
		}
		actions.add("Orientation and pixel dimensions of the target kept.");
	}

	private static void replaceDimension(TiffOutputDirectory directory, TagInfo tagInfo, int value, TiffOutputSet outputSet) {
		if (directory.findField(tagInfo) == null) {
			return;
		}
		directory.removeField(tagInfo);
		directory.add(ExifValueCodec.encode(tagInfo, AbstractFieldType.LONG, Integer.toString(value), outputSet.byteOrder));
	}

	private static Dimension imageSize(byte[] data) {
		try {
			return Imaging.getImageSize(data);
		}
		catch (IOException | RuntimeException e) {
			return null;
		}
	}
}
