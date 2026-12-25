package net.adam85w.framemeta.metadata;

import java.util.List;

/**
 * A group of metadata values that belong to the same metadata directory (e.g. "Exif IFD0", "GPS", "XMP").
 *
 * @param name    directory name
 * @param anchor  HTML anchor used for in-page navigation
 * @param entries values of the directory
 * @param errors  problems reported while parsing the directory
 */
public record MetadataGroup(String name, String anchor, List<MetadataEntry> entries, List<String> errors) {
}
