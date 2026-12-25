package net.adam85w.framemeta.metadata;

import java.util.Locale;

/**
 * GPS coordinates in decimal degrees.
 */
public record GpsCoordinates(double latitude, double longitude) {

	/** Coordinates formatted for display. */
	public String display() {
		return String.format(Locale.ROOT, "%.6f, %.6f", latitude, longitude);
	}

	/** Link to the location on OpenStreetMap. */
	public String mapUrl() {
		return String.format(Locale.ROOT, "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=15/%.6f/%.6f",
				latitude, longitude, latitude, longitude);
	}
}
