package net.adam85w.framemeta.metadata;

import net.adam85w.framemeta.storage.StoredImage;

/**
 * Outcome of a metadata change.
 *
 * @param image   the new revision of the image (the original one when nothing changed)
 * @param changes number of changed values
 */
public record EditResult(StoredImage image, int changes) {
}
