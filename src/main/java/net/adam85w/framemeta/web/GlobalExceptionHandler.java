package net.adam85w.framemeta.web;

import net.adam85w.framemeta.metadata.MetadataWriteException;
import net.adam85w.framemeta.storage.ImageNotFoundException;
import net.adam85w.framemeta.storage.UnsupportedImageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.util.unit.DataSize;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Turns expected errors into friendly error pages.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final DataSize maxFileSize;

	public GlobalExceptionHandler(@Value("${spring.servlet.multipart.max-file-size:1MB}") DataSize maxFileSize) {
		this.maxFileSize = maxFileSize;
	}

	@ExceptionHandler(ImageNotFoundException.class)
	public ModelAndView notFound(ImageNotFoundException e, HttpServletResponse response) {
		return error(HttpStatus.NOT_FOUND, "Image not available", e.getMessage(), response);
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ModelAndView tooLarge(MaxUploadSizeExceededException e, HttpServletResponse response) {
		return error(HttpStatus.CONTENT_TOO_LARGE, "File too large",
				"The uploaded file is too large. The maximum size is " + maxFileSize.toMegabytes() + " MB per image.",
				response);
	}

	@ExceptionHandler({ MetadataWriteException.class, UnsupportedImageException.class })
	public ModelAndView badRequest(RuntimeException e, HttpServletResponse response) {
		log.debug("Rejected request", e);
		return error(HttpStatus.BAD_REQUEST, "Request could not be completed", e.getMessage(), response);
	}

	private static ModelAndView error(HttpStatus status, String title, String message, HttpServletResponse response) {
		response.setStatus(status.value());
		ModelAndView view = new ModelAndView("error");
		view.addObject("status", status.value());
		view.addObject("error", title);
		view.addObject("message", message);
		return view;
	}
}
