package net.adam85w.framemeta.metadata;

import java.awt.Dimension;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.drew.imaging.ImageMetadataReader;
import com.drew.lang.GeoLocation;
import com.drew.metadata.Directory;
import com.drew.metadata.Metadata;
import com.drew.metadata.Tag;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.exif.GpsDirectory;
import com.drew.metadata.xmp.XmpDirectory;
import net.adam85w.framemeta.storage.StoredImage;
import org.apache.commons.imaging.Imaging;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Reads all metadata stored in an image file.
 * <p>
 * Uses <a href="https://github.com/drewnoakes/metadata-extractor">metadata-extractor</a>, which understands
 * EXIF, IPTC, XMP, ICC profiles, JFIF, PNG text chunks, maker notes of most camera vendors and more.
 */
@Service
public class MetadataReaderService {

	private static final Logger log = LoggerFactory.getLogger(MetadataReaderService.class);

	/** Longest value displayed in full; longer ones (usually binary blobs) are shortened. */
	private static final int MAX_VALUE_LENGTH = 2000;

	/** Reads all metadata of a stored image. */
	public MetadataReport read(StoredImage image) {
		byte[] data = image.data();
		List<String> errors = new ArrayList<>();
		List<MetadataGroup> groups = new ArrayList<>();
		groups.add(fileGroup(image, data));

		Metadata metadata = null;
		try {
			metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(data), data.length);
		}
		catch (Exception e) {
			log.debug("Could not read metadata of {}", image.originalFilename(), e);
			errors.add("The metadata could not be read: " + e.getMessage());
		}

		List<SummaryItem> summary = new ArrayList<>();
		GpsCoordinates location = null;
		if (metadata != null) {
			groups.addAll(directoryGroups(metadata));
			summary.addAll(summary(metadata));
			location = location(metadata);
		}
		Dimension size = imageSize(data);
		if (size != null) {
			summary.addFirst(new SummaryItem("Dimensions", size.width + " × " + size.height + " px"));
		}
		summary.addFirst(new SummaryItem("Format", image.formatName() + " (" + image.readableSize() + ")"));
		if (location != null) {
			summary.add(new SummaryItem("Location", location.display()));
		}
		return new MetadataReport(summary, location, groups, xmpXml(image), errors);
	}

	private MetadataGroup fileGroup(StoredImage image, byte[] data) {
		List<MetadataEntry> entries = new ArrayList<>();
		entries.add(new MetadataEntry("", "File Name", image.originalFilename()));
		entries.add(new MetadataEntry("", "File Size", image.readableSize() + " (" + data.length + " bytes)"));
		entries.add(new MetadataEntry("", "Detected Format", image.formatName()));
		entries.add(new MetadataEntry("", "MIME Type", image.mimeType()));
		if (image.revision() > 1) {
			entries.add(new MetadataEntry("", "Revision", "Edited " + (image.revision() - 1) + " time(s) in FrameMeta"));
		}
		return new MetadataGroup("File", "group-file", entries, List.of());
	}

	private List<MetadataGroup> directoryGroups(Metadata metadata) {
		List<MetadataGroup> groups = new ArrayList<>();
		Map<String, Integer> anchorCounts = new HashMap<>();
		for (Directory directory : metadata.getDirectories()) {
			List<MetadataEntry> entries = new ArrayList<>();
			for (Tag tag : directory.getTags()) {
				entries.add(new MetadataEntry(tag.getTagTypeHex(), tag.getTagName(), shorten(tag.getDescription())));
			}
			if (directory instanceof XmpDirectory xmp) {
				// The XMP directory exposes only a few tags; the full property list holds the real content
				Map<String, String> properties = new LinkedHashMap<>(xmp.getXmpProperties());
				properties.forEach((path, value) -> entries.add(new MetadataEntry(path, xmpLabel(path), shorten(value))));
			}
			List<String> errors = new ArrayList<>();
			directory.getErrors().forEach(errors::add);
			if (entries.isEmpty() && errors.isEmpty()) {
				continue;
			}
			groups.add(new MetadataGroup(directory.getName(), anchor(directory.getName(), anchorCounts), entries, errors));
		}
		return groups;
	}

	private List<SummaryItem> summary(Metadata metadata) {
		List<SummaryItem> items = new ArrayList<>();
		ExifIFD0Directory ifd0 = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
		ExifSubIFDDirectory sub = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory.class);

		String make = describe(ifd0, ExifIFD0Directory.TAG_MAKE);
		String model = describe(ifd0, ExifIFD0Directory.TAG_MODEL);
		String camera = model != null && make != null && !model.toLowerCase(Locale.ROOT).startsWith(make.toLowerCase(Locale.ROOT))
				? make + " " + model
				: (model != null ? model : make);
		add(items, "Camera", camera);
		add(items, "Lens", describe(sub, ExifSubIFDDirectory.TAG_LENS_MODEL));
		String captured = describe(sub, ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL);
		add(items, "Captured", captured != null ? captured : describe(ifd0, ExifIFD0Directory.TAG_DATETIME));
		add(items, "Exposure", describe(sub, ExifSubIFDDirectory.TAG_EXPOSURE_TIME));
		add(items, "Aperture", describe(sub, ExifSubIFDDirectory.TAG_FNUMBER));
		add(items, "ISO", describe(sub, ExifSubIFDDirectory.TAG_ISO_EQUIVALENT));
		add(items, "Focal Length", describe(sub, ExifSubIFDDirectory.TAG_FOCAL_LENGTH));
		add(items, "Orientation", describe(ifd0, ExifIFD0Directory.TAG_ORIENTATION));
		add(items, "Author", describe(ifd0, ExifIFD0Directory.TAG_ARTIST));
		add(items, "Copyright", describe(ifd0, ExifIFD0Directory.TAG_COPYRIGHT));
		add(items, "Description", describe(ifd0, ExifIFD0Directory.TAG_IMAGE_DESCRIPTION));
		add(items, "Software", describe(ifd0, ExifIFD0Directory.TAG_SOFTWARE));
		return items;
	}

	private static GpsCoordinates location(Metadata metadata) {
		for (GpsDirectory gps : metadata.getDirectoriesOfType(GpsDirectory.class)) {
			GeoLocation geo = gps.getGeoLocation();
			if (geo != null && !geo.isZero()) {
				return new GpsCoordinates(geo.getLatitude(), geo.getLongitude());
			}
		}
		return null;
	}

	private static Dimension imageSize(byte[] data) {
		try {
			return Imaging.getImageSize(data);
		}
		catch (Exception e) {
			return null;
		}
	}

	private static String xmpXml(StoredImage image) {
		try {
			String xml = FormatHandler.of(image.format()).xmp(image.data());
			return StringUtils.hasText(xml) ? xml.trim() : null;
		}
		catch (RuntimeException e) {
			return null;
		}
	}

	private static String describe(Directory directory, int tag) {
		if (directory == null || !directory.containsTag(tag)) {
			return null;
		}
		String description = directory.getDescription(tag);
		return StringUtils.hasText(description) ? description.trim() : null;
	}

	private static void add(List<SummaryItem> items, String label, String value) {
		if (StringUtils.hasText(value)) {
			items.add(new SummaryItem(label, value));
		}
	}

	/** Turns an XMP path like "dc:creator[1]" into a readable label. */
	private static String xmpLabel(String path) {
		int colon = path.lastIndexOf(':');
		String label = colon >= 0 ? path.substring(colon + 1) : path;
		return label.isEmpty() ? path : label;
	}

	private static String anchor(String name, Map<String, Integer> counts) {
		String base = "group-" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
		int count = counts.merge(base, 1, Integer::sum);
		return count == 1 ? base : base + "-" + count;
	}

	private static String shorten(String value) {
		if (value == null) {
			return "";
		}
		return value.length() > MAX_VALUE_LENGTH
				? value.substring(0, MAX_VALUE_LENGTH) + " … (" + value.length() + " characters in total)"
				: value;
	}
}
