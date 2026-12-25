package net.adam85w.framemeta.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;

import net.adam85w.framemeta.metadata.MetadataReaderService;
import net.adam85w.framemeta.storage.StoredImage;
import net.adam85w.framemeta.support.TestImages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class WebFlowTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	MetadataReaderService reader;

	/** Images live in the HTTP session, so every test works within one session. */
	MockHttpSession session;

	@BeforeEach
	void newSession() {
		session = new MockHttpSession();
	}

	@Test
	void pagesRender() throws Exception {
		for (String path : new String[] {"/", "/inspect", "/edit", "/transfer"}) {
			mvc.perform(get(path).session(session))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("Frame<strong>Meta</strong>")));
		}
	}

	@Test
	void inspectShowsMetadata() throws Exception {
		String location = upload("/inspect", "file", TestImages.jpegWithExif(40, 30), "camera.jpg");
		assertThat(location).startsWith("/inspect/");

		mvc.perform(get(location).session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("TestMake TestModel 1")))
				.andExpect(content().string(containsString("Exif SubIFD")))
				.andExpect(content().string(containsString("openstreetmap.org")));
	}

	@Test
	void uploadingNonImageShowsError() throws Exception {
		mvc.perform(multipart("/inspect").session(session).file(new MockMultipartFile("file", "a.txt", "text/plain", "hello".getBytes())))
				.andExpect(status().is3xxRedirection())
				.andExpect(header().string("Location", "/inspect"))
				.andExpect(flash().attribute("error", containsString("not a supported image")));
	}

	@Test
	void pngAndTiffOpenInEditor() throws Exception {
		for (byte[] data : new byte[][] {TestImages.png(10, 10), TestImages.tiff(10, 10)}) {
			String location = upload("/edit", "file", data, "picture");
			assertThat(location).startsWith("/edit/");
			mvc.perform(get(location).session(session))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("Metadata editor")));
		}
	}

	@Test
	void gifIsRejected() throws Exception {
		mvc.perform(multipart("/inspect").file(new MockMultipartFile("file", "a.gif", "image/gif", TestImages.gif(5, 5))).session(session))
				.andExpect(flash().attribute("error", containsString("not a supported image")));
	}

	@Test
	void imagesAreNotSharedBetweenSessions() throws Exception {
		String location = upload("/inspect", "file", TestImages.png(10, 10), "picture.png");
		mvc.perform(get(location).session(new MockHttpSession()))
				.andExpect(status().isNotFound());
	}

	@Test
	void editorSavesFieldsAndCreatesRevision() throws Exception {
		String location = upload("/edit", "file", TestImages.jpegWithExif(40, 30), "camera.jpg");
		String id = location.substring("/edit/".length());

		mvc.perform(get(location).session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Original Artist")))
				.andExpect(content().string(containsString("name=\"fields[")));

		// Field indexes follow the editor's order; find the index of the Artist field from the rendered page
		String page = mvc.perform(get(location).session(session)).andReturn().getResponse().getContentAsString();
		String marker = "value=\"0:315\"";
		int keyPosition = page.indexOf(marker);
		assertThat(keyPosition).isPositive();
		String nameAttribute = page.substring(page.lastIndexOf("name=\"fields[", keyPosition), keyPosition);
		String index = nameAttribute.replaceAll("\\D+", " ").trim().split(" ")[0];

		MvcResult result = mvc.perform(post("/edit/" + id + "/fields").session(session)
						.param("fields[" + index + "].key", "0:315")
						.param("fields[" + index + "].value", "Edited Artist"))
				.andExpect(status().is3xxRedirection())
				.andExpect(flash().attribute("success", containsString("Revision 2")))
				.andReturn();

		String newId = result.getResponse().getRedirectedUrl().replaceAll("^/edit/|#.*$", "");
		assertThat(newId).isNotEqualTo(id);
		byte[] downloaded = mvc.perform(get("/images/" + newId + "/download").session(session))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Disposition", containsString("camera.jpg")))
				.andExpect(content().contentType("image/jpeg"))
				.andReturn().getResponse().getContentAsByteArray();
		assertThat(reader.read(StoredImage.create(downloaded, "camera.jpg", 1)).summaryValue("Author")).isEqualTo("Edited Artist");
	}

	@Test
	void editorReportsInvalidValues() throws Exception {
		String id = upload("/edit", "file", TestImages.jpeg(20, 20, Color.BLACK), "plain.jpg").substring("/edit/".length());

		mvc.perform(post("/edit/" + id + "/tag").session(session).param("tag", "DATE_TIME_ORIGINAL").param("value", "not a date"))
				.andExpect(status().is3xxRedirection())
				.andExpect(header().string("Location", "/edit/" + id + "#add-tag"))
				.andExpect(flash().attribute("error", containsString("not a valid date")));

		mvc.perform(post("/edit/" + id + "/gps").session(session).param("latitude", "95").param("longitude", "10"))
				.andExpect(flash().attribute("error", containsString("Latitude")));
	}

	@Test
	void transferCopiesMetadata() throws Exception {
		MvcResult result = mvc.perform(multipart("/transfer").session(session)
						.file(new MockMultipartFile("sourceFile", "source.jpg", "image/jpeg", TestImages.jpegWithExif(40, 30)))
						.file(new MockMultipartFile("targetFile", "target.jpg", "image/jpeg", TestImages.jpeg(16, 8, Color.WHITE)))
						.param("copyExif", "on").param("_copyExif", "on")
						.param("_copyXmp", "on")
						.param("_copyIptc", "on")
						.param("excludeGps", "on").param("_excludeGps", "on")
						.param("excludeThumbnail", "on").param("_excludeThumbnail", "on")
						.param("keepTargetGeometry", "on").param("_keepTargetGeometry", "on"))
				.andExpect(status().is3xxRedirection())
				.andReturn();
		String location = result.getResponse().getRedirectedUrl();
		assertThat(location).startsWith("/transfer/result/");

		mvc.perform(get(location).session(session).flashAttrs(result.getFlashMap()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Transfer complete")))
				.andExpect(content().string(containsString("Original Artist")))
				.andExpect(content().string(containsString("GPS position of the source skipped")));
	}

	@Test
	void transferWithoutFilesShowsError() throws Exception {
		mvc.perform(multipart("/transfer").session(session))
				.andExpect(status().is3xxRedirection())
				.andExpect(flash().attribute("error", containsString("source image")));
	}

	@Test
	void unknownImageShowsFriendlyNotFoundPage() throws Exception {
		mvc.perform(get("/inspect/does-not-exist").session(session))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("upload it again")));
	}

	private String upload(String path, String name, byte[] data, String filename) throws Exception {
		return mvc.perform(multipart(path).session(session).file(new MockMultipartFile(name, filename, "application/octet-stream", data)))
				.andExpect(status().is3xxRedirection())
				.andReturn()
				.getResponse()
				.getRedirectedUrl();
	}
}
