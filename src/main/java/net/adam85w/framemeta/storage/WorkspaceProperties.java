package net.adam85w.framemeta.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Limits of the in-memory image workspace of a single user session.
 *
 * @param maxImages maximum number of images (uploads and revisions) kept per session
 * @param maxSize   maximum total size of the images kept per session
 */
@ConfigurationProperties("framemeta.workspace")
public record WorkspaceProperties(
		@DefaultValue("12") int maxImages,
		@DefaultValue("256MB") DataSize maxSize) {
}
