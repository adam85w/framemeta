package net.adam85w.framemeta.storage;

/**
 * Thrown when an uploaded file is missing or is not a recognised image.
 */
public class UnsupportedImageException extends RuntimeException {

	public UnsupportedImageException(String message) {
		super(message);
	}
}
