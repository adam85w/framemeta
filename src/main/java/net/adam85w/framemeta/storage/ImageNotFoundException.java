package net.adam85w.framemeta.storage;

/**
 * Thrown when an image id is unknown, e.g. because the session has expired.
 */
public class ImageNotFoundException extends RuntimeException {

	public ImageNotFoundException(String id) {
		super("Image '" + id + "' was not found. Images are kept in memory only during your browser session - please upload it again.");
	}
}
