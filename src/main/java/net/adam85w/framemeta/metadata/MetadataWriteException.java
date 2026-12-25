package net.adam85w.framemeta.metadata;

/**
 * Thrown when metadata cannot be changed, e.g. because of an invalid value or an unsupported file format.
 * The message is meant to be shown to the user.
 */
public class MetadataWriteException extends RuntimeException {

	public MetadataWriteException(String message) {
		super(message);
	}

	public MetadataWriteException(String message, Throwable cause) {
		super(message, cause);
	}
}
