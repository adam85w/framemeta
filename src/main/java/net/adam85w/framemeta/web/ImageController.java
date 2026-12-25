package net.adam85w.framemeta.web;

import java.nio.charset.StandardCharsets;

import net.adam85w.framemeta.storage.ImageWorkspace;
import net.adam85w.framemeta.storage.StoredImage;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Serves images of the current session for previews and downloads.
 */
@Controller
@RequestMapping("/images/{id}")
public class ImageController {

	private final ImageWorkspace workspace;

	public ImageController(ImageWorkspace workspace) {
		this.workspace = workspace;
	}

	/** Returns the image for display in the browser (JPEG and PNG only; TIFF is not shown by most browsers). */
	@GetMapping("/preview")
	public ResponseEntity<byte[]> preview(@PathVariable String id) {
		StoredImage image = workspace.get(id);
		if (!image.isPreviewable()) {
			return ResponseEntity.notFound().build();
		}
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(image.mimeType()))
				.cacheControl(CacheControl.noStore())
				.body(image.data());
	}

	/** Downloads the image under its original file name. */
	@GetMapping("/download")
	public ResponseEntity<byte[]> download(@PathVariable String id) {
		StoredImage image = workspace.get(id);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(image.mimeType()))
				.cacheControl(CacheControl.noStore())
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
						.filename(image.originalFilename(), StandardCharsets.UTF_8)
						.build()
						.toString())
				.body(image.data());
	}
}
