package net.adam85w.framemeta.metadata;

import java.util.List;

/**
 * The editable metadata of a JPEG image.
 *
 * @param directories EXIF directories with their fields
 * @param xmpXml      raw XMP packet, or {@code null}
 * @param hasIptc     whether the file contains IPTC data
 * @param gps         current GPS position, or {@code null}
 */
public record EditorDocument(List<ExifDirectoryView> directories, String xmpXml, boolean hasIptc, GpsCoordinates gps) {

	/** Whether the file contains any EXIF fields. */
	public boolean hasExif() {
		return directories.stream().anyMatch(directory -> !directory.fields().isEmpty());
	}

	/** Total number of EXIF fields. */
	public int fieldCount() {
		return directories.stream().mapToInt(directory -> directory.fields().size()).sum();
	}
}
