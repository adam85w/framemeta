package net.adam85w.framemeta.metadata;

import java.util.List;

import net.adam85w.framemeta.storage.StoredImage;

/**
 * Outcome of a metadata transfer.
 *
 * @param result  the target image carrying the metadata of the source
 * @param actions what has been done, in plain words
 */
public record TransferResult(StoredImage result, List<String> actions) {
}
