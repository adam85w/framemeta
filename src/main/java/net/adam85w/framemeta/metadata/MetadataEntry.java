package net.adam85w.framemeta.metadata;

/**
 * A single metadata value as displayed to the user.
 *
 * @param tag   tag identifier, e.g. "0x010f" or an XMP property path
 * @param name  human readable tag name
 * @param value human readable value
 */
public record MetadataEntry(String tag, String name, String value) {
}
