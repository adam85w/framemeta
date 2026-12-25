package net.adam85w.framemeta.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;
import org.springframework.web.multipart.MultipartFile;

/**
 * Images of the current user, kept in memory for the duration of the HTTP session.
 * <p>
 * Nothing is written to disk: the workspace disappears together with the session (on logout, timeout or restart).
 * When the configured limits are exceeded, the oldest images are dropped first.
 */
@Component
@SessionScope
public class ImageWorkspace {

	private final WorkspaceProperties properties;
	private final Map<String, StoredImage> images = new LinkedHashMap<>();

	public ImageWorkspace(WorkspaceProperties properties) {
		this.properties = properties;
	}

	/**
	 * Adds an uploaded file to the workspace.
	 *
	 * @throws UnsupportedImageException when the file is empty or not a supported image
	 */
	public StoredImage upload(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new UnsupportedImageException("Please choose an image file to upload.");
		}
		try {
			return add(StoredImage.create(file.getBytes(), file.getOriginalFilename(), 1));
		}
		catch (IOException e) {
			throw new UncheckedIOException("Could not read the uploaded file", e);
		}
	}

	/** Adds an image, e.g. a new revision created by an edit. */
	public synchronized StoredImage add(StoredImage image) {
		images.put(image.id(), image);
		evictOldest();
		return image;
	}

	/**
	 * Returns an image of the workspace.
	 *
	 * @throws ImageNotFoundException when the id is unknown, e.g. because the session has expired
	 */
	public synchronized StoredImage get(String id) {
		StoredImage image = id == null ? null : images.get(id);
		if (image == null) {
			throw new ImageNotFoundException(id);
		}
		return image;
	}

	/** Returns the image or {@code null} if it is not (or no longer) in the workspace. */
	public synchronized StoredImage find(String id) {
		return id == null ? null : images.get(id);
	}

	/** Number of images currently held. */
	public synchronized int size() {
		return images.size();
	}

	private void evictOldest() {
		long totalSize = images.values().stream().mapToLong(StoredImage::size).sum();
		Iterator<StoredImage> oldestFirst = images.values().iterator();
		// The newest image is always kept, even if it exceeds the limits on its own
		while (images.size() > 1 && (images.size() > properties.maxImages() || totalSize > properties.maxSize().toBytes())) {
			StoredImage oldest = oldestFirst.next();
			totalSize -= oldest.size();
			oldestFirst.remove();
		}
	}
}
