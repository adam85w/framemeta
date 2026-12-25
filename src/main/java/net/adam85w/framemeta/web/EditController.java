package net.adam85w.framemeta.web;

import java.util.function.Supplier;

import net.adam85w.framemeta.metadata.CommonTag;
import net.adam85w.framemeta.metadata.EditResult;
import net.adam85w.framemeta.metadata.FieldEditForm;
import net.adam85w.framemeta.metadata.MetadataEditorService;
import net.adam85w.framemeta.metadata.MetadataWriteException;
import net.adam85w.framemeta.storage.ImageWorkspace;
import net.adam85w.framemeta.storage.StoredImage;
import net.adam85w.framemeta.storage.UnsupportedImageException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Edits the metadata of a JPEG, PNG or TIFF image. Every saved change creates a new revision that can be downloaded.
 */
@Controller
@RequestMapping("/edit")
public class EditController {

	private final ImageWorkspace workspace;
	private final MetadataEditorService editor;

	public EditController(ImageWorkspace workspace, MetadataEditorService editor) {
		this.workspace = workspace;
		this.editor = editor;
	}

	/** EXIF directories may hold more fields than Spring's default collection limit of 256. */
	@InitBinder("fieldEditForm")
	void initBinder(WebDataBinder binder) {
		binder.setAutoGrowCollectionLimit(4096);
	}

	@GetMapping
	public String uploadForm(Model model) {
		model.addAttribute("page", "edit");
		return "edit/upload";
	}

	@PostMapping
	public String upload(@RequestParam(name = "file", required = false) MultipartFile file, RedirectAttributes redirect) {
		try {
			StoredImage image = workspace.upload(file);
			return "redirect:/edit/" + image.id();
		}
		catch (UnsupportedImageException e) {
			redirect.addFlashAttribute("error", e.getMessage());
			return "redirect:/edit";
		}
	}

	@GetMapping("/{id}")
	public String editor(@PathVariable String id, Model model) {
		StoredImage image = workspace.get(id);
		model.addAttribute("page", "edit");
		model.addAttribute("image", image);
		model.addAttribute("document", editor.load(image));
		model.addAttribute("commonTags", CommonTag.values());
		return "edit/editor";
	}

	@PostMapping("/{id}/fields")
	public String saveFields(@PathVariable String id, @ModelAttribute FieldEditForm form, RedirectAttributes redirect) {
		StoredImage image = workspace.get(id);
		return apply(image, redirect, "exif", () -> editor.applyFieldEdits(image, form.getFields()),
				"EXIF fields saved");
	}

	@PostMapping("/{id}/tag")
	public String setTag(@PathVariable String id, @RequestParam(required = false) CommonTag tag,
			@RequestParam(defaultValue = "") String value, RedirectAttributes redirect) {
		StoredImage image = workspace.get(id);
		return apply(image, redirect, "add-tag", () -> editor.setTag(image, tag, value),
				tag != null ? "'" + tag.getLabel() + "' set" : "Tag set");
	}

	@PostMapping("/{id}/gps")
	public String setGps(@PathVariable String id, @RequestParam(required = false) Double latitude,
			@RequestParam(required = false) Double longitude, RedirectAttributes redirect) {
		StoredImage image = workspace.get(id);
		return apply(image, redirect, "gps", () -> {
			if (latitude == null || longitude == null) {
				throw new MetadataWriteException("Please enter both latitude and longitude.");
			}
			return editor.setGps(image, latitude, longitude);
		}, "GPS position saved");
	}

	@PostMapping("/{id}/gps/remove")
	public String removeGps(@PathVariable String id, RedirectAttributes redirect) {
		StoredImage image = workspace.get(id);
		return apply(image, redirect, "gps", () -> editor.removeGps(image), "GPS position removed");
	}

	@PostMapping("/{id}/xmp")
	public String saveXmp(@PathVariable String id, @RequestParam(defaultValue = "") String xmp, RedirectAttributes redirect) {
		StoredImage image = workspace.get(id);
		return apply(image, redirect, "xmp", () -> editor.updateXmp(image, xmp), "XMP data saved");
	}

	@PostMapping("/{id}/strip")
	public String strip(@PathVariable String id, @RequestParam(defaultValue = "false") boolean exif,
			@RequestParam(defaultValue = "false") boolean xmp, @RequestParam(defaultValue = "false") boolean iptc,
			RedirectAttributes redirect) {
		StoredImage image = workspace.get(id);
		return apply(image, redirect, "strip", () -> editor.strip(image, exif, xmp, iptc), "Metadata removed");
	}

	/**
	 * Runs a change and redirects to the editor of the resulting revision, reporting the outcome as a flash message.
	 */
	private String apply(StoredImage image, RedirectAttributes redirect, String section, Supplier<EditResult> change,
			String successMessage) {
		try {
			EditResult result = change.get();
			if (result.changes() == 0) {
				redirect.addFlashAttribute("info", "Nothing has changed.");
				return "redirect:/edit/" + image.id() + "#" + section;
			}
			workspace.add(result.image());
			redirect.addFlashAttribute("success", successMessage + " (" + result.changes() + " change"
					+ (result.changes() == 1 ? "" : "s") + "). Revision " + result.image().revision()
					+ " is ready to download.");
			redirect.addFlashAttribute("downloadId", result.image().id());
			return "redirect:/edit/" + result.image().id() + "#" + section;
		}
		catch (MetadataWriteException e) {
			redirect.addFlashAttribute("error", e.getMessage());
			return "redirect:/edit/" + image.id() + "#" + section;
		}
	}
}
