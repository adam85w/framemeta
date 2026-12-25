package net.adam85w.framemeta.metadata;

import java.util.List;

/**
 * Everything FrameMeta could read from an image file.
 *
 * @param summary  the most interesting facts (camera, date, exposure, ...)
 * @param location GPS location or {@code null}
 * @param groups   all metadata grouped by directory
 * @param xmpXml   raw XMP packet or {@code null}
 * @param errors   problems that prevented parts of the metadata from being read
 */
public record MetadataReport(
		List<SummaryItem> summary,
		GpsCoordinates location,
		List<MetadataGroup> groups,
		String xmpXml,
		List<String> errors) {

	/** Total number of values across all groups. */
	public int totalEntries() {
		return groups.stream().mapToInt(group -> group.entries().size()).sum();
	}

	/** Looks up a summary value by its label. */
	public String summaryValue(String label) {
		return summary.stream()
				.filter(item -> item.label().equals(label))
				.map(SummaryItem::value)
				.findFirst()
				.orElse(null);
	}
}
