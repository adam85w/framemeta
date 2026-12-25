package net.adam85w.framemeta.metadata;

import java.io.StringReader;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import net.adam85w.framemeta.storage.StoredImage;
import org.apache.commons.imaging.ImagingException;
import org.apache.commons.imaging.formats.tiff.TiffField;
import org.apache.commons.imaging.formats.tiff.TiffImageMetadata;
import org.apache.commons.imaging.formats.tiff.constants.TiffDirectoryConstants;
import org.apache.commons.imaging.formats.tiff.taginfos.TagInfo;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputField;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;
import org.springframework.stereotype.Service;
import org.xml.sax.InputSource;

/**
 * Edits the metadata of JPEG, PNG and TIFF images: EXIF fields, GPS position, the XMP packet, and removal of
 * metadata blocks.
 * <p>
 * Every change returns a new revision of the image; the original is left untouched. The service is stateless and
 * works purely in memory.
 */
@Service
public class MetadataEditorService {

	private static final DateTimeFormatter EXIF_DATE_TIME = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss");
	private static final List<DateTimeFormatter> ACCEPTED_DATE_TIMES = List.of(
			EXIF_DATE_TIME,
			DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
			DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
			DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));

	/** Loads the editable metadata of an image. */
	public EditorDocument load(StoredImage image) {
		FormatHandler handler = FormatHandler.of(image.format());
		byte[] data = image.data();
		TiffImageMetadata exif = handler.exif(data);

		List<ExifDirectoryView> directories = new ArrayList<>();
		GpsCoordinates gps = null;
		if (exif != null) {
			int index = 0;
			for (Object item : exif.getDirectories()) {
				if (item instanceof TiffImageMetadata.Directory directory) {
					ExifDirectoryView view = directoryView(directory, index);
					index += view.fields().size();
					directories.add(view);
				}
			}
			gps = gps(exif);
		}
		return new EditorDocument(directories, handler.xmp(data), handler.iptc(data) != null, gps);
	}

	/**
	 * Applies changes of existing EXIF fields. Fields whose value did not change are left untouched.
	 */
	public EditResult applyFieldEdits(StoredImage image, List<FieldEdit> edits) {
		FormatHandler handler = FormatHandler.of(image.format());
		byte[] data = image.data();
		TiffImageMetadata exif = handler.exif(data);
		if (exif == null || edits == null || edits.isEmpty()) {
			return new EditResult(image, 0);
		}
		Map<String, TiffField> fields = editableFields(exif);
		TiffOutputSet outputSet = handler.outputSet(data);

		int changes = 0;
		for (FieldEdit edit : edits) {
			TiffField field = edit == null ? null : fields.get(edit.getKey());
			if (field == null) {
				continue;
			}
			TiffOutputDirectory directory = outputSet.findDirectory(field.getDirectoryType());
			if (directory == null) {
				continue;
			}
			if (edit.isDelete()) {
				directory.removeField(field.getTag());
				changes++;
			}
			else if (ExifValueCodec.isEditable(field)
					&& !ExifValueCodec.normalize(edit.getValue()).equals(ExifValueCodec.normalize(ExifValueCodec.format(field)))) {
				TiffOutputField replacement = ExifValueCodec.encode(field.getTagInfo(), field.getFieldType(), edit.getValue(), outputSet.byteOrder);
				directory.removeField(field.getTag());
				directory.add(replacement);
				changes++;
			}
		}
		if (changes == 0) {
			return new EditResult(image, 0);
		}
		return new EditResult(image.newRevision(handler.writeExif(data, outputSet)), changes);
	}

	/** Adds a frequently used tag or replaces its current value. */
	public EditResult setTag(StoredImage image, CommonTag tag, String value) {
		if (tag == null) {
			throw new MetadataWriteException("Please choose a tag.");
		}
		String text = ExifValueCodec.normalize(value);
		if (text.isEmpty()) {
			throw new MetadataWriteException("Please enter a value for '" + tag.getLabel() + "'.");
		}
		if (tag.getKind() == CommonTag.Kind.DATE_TIME) {
			text = toExifDateTime(text);
		}
		FormatHandler handler = FormatHandler.of(image.format());
		byte[] data = image.data();
		TiffOutputSet outputSet = handler.outputSet(data);
		TagInfo tagInfo = tag.getTagInfo();
		TiffOutputField field = ExifValueCodec.encode(tagInfo, tagInfo.dataTypes.getFirst(), text, outputSet.byteOrder);
		try {
			TiffOutputDirectory directory = tag.getDirectoryType() == TiffDirectoryConstants.DIRECTORY_TYPE_EXIF
					? outputSet.getOrCreateExifDirectory()
					: outputSet.getOrCreateRootDirectory();
			directory.removeField(tagInfo);
			directory.add(field);
		}
		catch (ImagingException e) {
			throw new MetadataWriteException("The tag could not be added: " + e.getMessage(), e);
		}
		return new EditResult(image.newRevision(handler.writeExif(data, outputSet)), 1);
	}

	/** Sets the GPS position (decimal degrees). */
	public EditResult setGps(StoredImage image, double latitude, double longitude) {
		if (Double.isNaN(latitude) || latitude < -90 || latitude > 90) {
			throw new MetadataWriteException("Latitude must be between -90 and 90 degrees.");
		}
		if (Double.isNaN(longitude) || longitude < -180 || longitude > 180) {
			throw new MetadataWriteException("Longitude must be between -180 and 180 degrees.");
		}
		FormatHandler handler = FormatHandler.of(image.format());
		byte[] data = image.data();
		TiffOutputSet outputSet = handler.outputSet(data);
		try {
			outputSet.setGpsInDegrees(longitude, latitude);
		}
		catch (ImagingException e) {
			throw new MetadataWriteException("The GPS position could not be set: " + e.getMessage(), e);
		}
		return new EditResult(image.newRevision(handler.writeExif(data, outputSet)), 1);
	}

	/** Removes the whole GPS directory. */
	public EditResult removeGps(StoredImage image) {
		FormatHandler handler = FormatHandler.of(image.format());
		byte[] data = image.data();
		TiffOutputSet outputSet = handler.outputSet(data);
		if (outputSet.getGpsDirectory() == null) {
			return new EditResult(image, 0);
		}
		TiffOutputSet withoutGps = ExifSupport.without(outputSet, Set.of(TiffDirectoryConstants.DIRECTORY_TYPE_GPS));
		return new EditResult(image.newRevision(handler.writeExif(data, withoutGps)), 1);
	}

	/** Replaces the XMP packet; a blank value removes XMP. */
	public EditResult updateXmp(StoredImage image, String xmpXml) {
		String xml = xmpXml == null ? "" : xmpXml.strip();
		if (!xml.isEmpty()) {
			validateXml(xml);
		}
		FormatHandler handler = FormatHandler.of(image.format());
		String current = handler.xmp(image.data());
		if (xml.equals(current == null ? "" : current.strip())) {
			return new EditResult(image, 0);
		}
		return new EditResult(image.newRevision(handler.writeXmp(image.data(), xml)), 1);
	}

	/** Removes the selected metadata blocks. IPTC is ignored for formats other than JPEG. */
	public EditResult strip(StoredImage image, boolean exif, boolean xmp, boolean iptc) {
		if (!exif && !xmp && !iptc) {
			throw new MetadataWriteException("Select at least one kind of metadata to remove.");
		}
		FormatHandler handler = FormatHandler.of(image.format());
		byte[] data = image.data();
		int changes = 0;
		if (exif && handler.exif(data) != null) {
			data = handler.removeExif(data);
			changes++;
		}
		if (xmp && handler.xmp(data) != null) {
			data = handler.writeXmp(data, null);
			changes++;
		}
		if (iptc && handler.supportsIptc() && handler.iptc(data) != null) {
			data = handler.writeIptc(data, null);
			changes++;
		}
		return changes == 0 ? new EditResult(image, 0) : new EditResult(image.newRevision(data), changes);
	}

	private ExifDirectoryView directoryView(TiffImageMetadata.Directory directory, int firstIndex) {
		boolean thumbnail = directory.type == TiffDirectoryConstants.DIRECTORY_TYPE_THUMBNAIL;
		List<ExifField> fields = new ArrayList<>();
		for (TiffField field : directory.getAllFields()) {
			boolean structural = ExifValueCodec.isStructural(field);
			boolean editable = !thumbnail && ExifValueCodec.isEditable(field);
			String value = editable ? ExifValueCodec.format(field) : "";
			fields.add(new ExifField(
					firstIndex + fields.size(),
					key(directory.type, field.getTag()),
					String.format("0x%04x", field.getTag()),
					field.getTagName(),
					field.getFieldTypeName(),
					value,
					describe(field),
					editable,
					!thumbnail && !structural,
					value.length() > 60 || value.contains("\n")));
		}
		String note = thumbnail ? "Describes the embedded preview or the second image of the file. Shown for reference only." : null;
		return new ExifDirectoryView(directory.type, ExifSupport.directoryName(directory.type), note, fields);
	}

	private static Map<String, TiffField> editableFields(TiffImageMetadata exif) {
		Map<String, TiffField> fields = new LinkedHashMap<>();
		for (Object item : exif.getDirectories()) {
			if (item instanceof TiffImageMetadata.Directory directory
					&& directory.type != TiffDirectoryConstants.DIRECTORY_TYPE_THUMBNAIL) {
				for (TiffField field : directory.getAllFields()) {
					if (!ExifValueCodec.isStructural(field)) {
						fields.putIfAbsent(key(directory.type, field.getTag()), field);
					}
				}
			}
		}
		return fields;
	}

	private static GpsCoordinates gps(TiffImageMetadata exif) {
		try {
			TiffImageMetadata.GpsInfo info = exif.getGpsInfo();
			return info == null ? null : new GpsCoordinates(info.getLatitudeAsDegreesNorth(), info.getLongitudeAsDegreesEast());
		}
		catch (ImagingException | RuntimeException e) {
			return null;
		}
	}

	private static String describe(TiffField field) {
		try {
			String description = field.getValueDescription();
			if (description == null) {
				return "";
			}
			return description.length() > 300 ? description.substring(0, 300) + " …" : description;
		}
		catch (RuntimeException e) {
			return "";
		}
	}

	private static String key(int directoryType, int tag) {
		return directoryType + ":" + tag;
	}

	private static String toExifDateTime(String text) {
		for (DateTimeFormatter formatter : ACCEPTED_DATE_TIMES) {
			try {
				return LocalDateTime.parse(text, formatter).format(EXIF_DATE_TIME);
			}
			catch (DateTimeParseException ignored) {
				// try the next accepted pattern
			}
		}
		throw new MetadataWriteException("'" + text + "' is not a valid date and time. Use the format YYYY:MM:DD HH:MM:SS.");
	}

	/** Checks that the XMP packet is well-formed XML; external entities are never resolved. */
	private static void validateXml(String xml) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			factory.setExpandEntityReferences(false);
			var builder = factory.newDocumentBuilder();
			builder.setErrorHandler(null);
			builder.parse(new InputSource(new StringReader(xml)));
		}
		catch (Exception e) {
			throw new MetadataWriteException("The XMP data is not well-formed XML: " + e.getMessage(), e);
		}
	}
}
