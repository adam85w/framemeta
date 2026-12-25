package net.adam85w.framemeta.web;

import net.adam85w.framemeta.metadata.MetadataReaderService;
import net.adam85w.framemeta.storage.ImageWorkspace;
import net.adam85w.framemeta.storage.StoredImage;
import net.adam85w.framemeta.storage.UnsupportedImageException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Shows all metadata of an uploaded image.
 */
@Controller
@RequestMapping("/inspect")
public class InspectController {

	private final ImageWorkspace workspace;
	private final MetadataReaderService reader;

	public InspectController(ImageWorkspace workspace, MetadataReaderService reader) {
		this.workspace = workspace;
		this.reader = reader;
	}

	@GetMapping
	public String uploadForm(Model model) {
		model.addAttribute("page", "inspect");
		return "inspect/upload";
	}

	@PostMapping
	public String upload(@RequestParam(name = "file", required = false) MultipartFile file, RedirectAttributes redirect) {
		try {
			StoredImage image = workspace.upload(file);
			return "redirect:/inspect/" + image.id();
		}
		catch (UnsupportedImageException e) {
			redirect.addFlashAttribute("error", e.getMessage());
			return "redirect:/inspect";
		}
	}

	@GetMapping("/{id}")
	public String report(@PathVariable String id, Model model) {
		StoredImage image = workspace.get(id);
		model.addAttribute("page", "inspect");
		model.addAttribute("image", image);
		model.addAttribute("report", reader.read(image));
		return "inspect/report";
	}
}
