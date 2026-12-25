package net.adam85w.framemeta.metadata;

/**
 * An EXIF field as presented in the editor.
 *
 * @param index       position of the field in the editor form
 * @param key         unique key "directoryType:tag" identifying the field
 * @param tagHex      tag number in hexadecimal notation
 * @param name        tag name
 * @param type        TIFF field type, e.g. "ASCII" or "Rational"
 * @param value       current value as editable text
 * @param description human readable interpretation of the value
 * @param editable    whether the value can be changed
 * @param deletable   whether the field can be removed
 * @param multiline   whether a multi-line input fits the value better
 */
public record ExifField(
		int index,
		String key,
		String tagHex,
		String name,
		String type,
		String value,
		String description,
		boolean editable,
		boolean deletable,
		boolean multiline) {
}
