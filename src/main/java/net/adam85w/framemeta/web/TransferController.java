package net.adam85w.framemeta.web;

import java.util.List;

import net.adam85w.framemeta.metadata.MetadataReaderService;
import net.adam85w.framemeta.metadata.MetadataWriteException;
import net.adam85w.framemeta.metadata.TransferOptions;
import net.adam85w.framemeta.metadata.TransferResult;
import net.adam85w.framemeta.storage.ImageNotFoundException;
import net.adam85w.framemeta.storage.ImageWorkspace;
import net.adam85w.framemeta.storage.StoredImage;
import net.adam85w.framemeta.storage.UnsupportedImageException;
import net.adam85w.framemeta.metadata.MetadataTransferService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Copies the metadata of one image (source) onto another image (target).
 */
@Controller
@RequestMapping("/transfer")
public class TransferController {

	private final ImageWorkspace workspace;
	private final MetadataTransferService transferService;
	private final MetadataReaderService reader;

	public TransferController(ImageWorkspace workspace, MetadataTransferService transferService,
			MetadataReaderService reader) {
		this.workspace = workspace;
		this.transferService = transferService;
		this.reader = reader;
	}

	@GetMapping
	public String form(@RequestParam(required = false) String source, @RequestParam(required = false) String target,
			Model model) {
		model.addAttribute("page", "transfer");
		model.addAttribute("source", find(source));
		model.addAttribute("target", find(target));
		if (!model.containsAttribute("options")) {
			model.addAttribute("options", new TransferOptions());
		}
		return "transfer/form";
	}

	@PostMapping
	public String transfer(@RequestParam(name = "sourceFile", required = false) MultipartFile sourceFile,
			@RequestParam(name = "targetFile", required = false) MultipartFile targetFile,
			@RequestParam(required = false) String sourceId, @RequestParam(required = false) String targetId,
			@ModelAttribute TransferOptions options, RedirectAttributes redirect) {
		StoredImage source = null;
		StoredImage target = null;
		try {
			source = resolve(sourceFile, sourceId, "source");
			target = resolve(targetFile, targetId, "target");
			TransferResult result = transferService.transfer(source, target, options);
			workspace.add(result.result());
			redirect.addFlashAttribute("actions", result.actions());
			return "redirect:" + UriComponentsBuilder.fromPath("/transfer/result/{id}")
					.queryParam("source", source.id())
					.queryParam("target", target.id())
					.buildAndExpand(result.result().id())
					.toUriString();
		}
		catch (UnsupportedImageException | MetadataWriteException | ImageNotFoundException e) {
			redirect.addFlashAttribute("error", e.getMessage());
			redirect.addFlashAttribute("options", options);
			UriComponentsBuilder back = UriComponentsBuilder.fromPath("/transfer");
			if (source != null) {
				back.queryParam("source", source.id());
			}
			if (target != null) {
				back.queryParam("target", target.id());
			}
			return "redirect:" + back.toUriString();
		}
	}

	@GetMapping("/result/{id}")
	public String result(@PathVariable String id, @RequestParam(required = false) String source,
			@RequestParam(required = false) String target, Model model) {
		StoredImage result = workspace.get(id);
		StoredImage sourceImage = find(source);
		StoredImage targetImage = find(target);
		model.addAttribute("page", "transfer");
		model.addAttribute("result", result);
		model.addAttribute("resultReport", reader.read(result));
		model.addAttribute("source", sourceImage);
		model.addAttribute("sourceReport", sourceImage != null ? reader.read(sourceImage) : null);
		model.addAttribute("target", targetImage);
		model.addAttribute("targetReport", targetImage != null ? reader.read(targetImage) : null);
		model.addAttribute("comparedFields", List.of("Camera", "Lens", "Captured", "Exposure", "Aperture", "ISO",
				"Focal Length", "Orientation", "Author", "Copyright", "Description", "Software", "Location", "Dimensions"));
		return "transfer/result";
	}

	/** Uses the uploaded file if present, otherwise a previously stored image. */
	private StoredImage resolve(MultipartFile file, String id, String role) {
		if (file != null && !file.isEmpty()) {
			return workspace.upload(file);
		}
		if (StringUtils.hasText(id)) {
			return workspace.get(id);
		}
		throw new UnsupportedImageException("Please choose the " + role + " image.");
	}

	private StoredImage find(String id) {
		if (!StringUtils.hasText(id)) {
			return null;
		}
		try {
			return workspace.get(id);
		}
		catch (ImageNotFoundException e) {
			return null;
		}
	}
}
