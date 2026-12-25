package net.adam85w.framemeta.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;

import net.adam85w.framemeta.support.TestImages;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

class ImageWorkspaceTest {

	@Test
	void dropsOldestImagesWhenCountLimitIsExceeded() throws Exception {
		ImageWorkspace workspace = new ImageWorkspace(new WorkspaceProperties(2, DataSize.ofMegabytes(100)));
		byte[] jpeg = TestImages.jpeg(10, 10, Color.RED);

		StoredImage first = workspace.add(StoredImage.create(jpeg, "1.jpg", 1));
		StoredImage second = workspace.add(StoredImage.create(jpeg, "2.jpg", 1));
		StoredImage third = workspace.add(StoredImage.create(jpeg, "3.jpg", 1));

		assertThat(workspace.size()).isEqualTo(2);
		assertThat(workspace.find(first.id())).isNull();
		assertThat(workspace.get(second.id())).isEqualTo(second);
		assertThat(workspace.get(third.id())).isEqualTo(third);
		assertThatThrownBy(() -> workspace.get(first.id())).isInstanceOf(ImageNotFoundException.class);
	}

	@Test
	void dropsOldestImagesWhenSizeLimitIsExceededButKeepsNewest() throws Exception {
		byte[] jpeg = TestImages.jpeg(200, 200, Color.RED);
		ImageWorkspace workspace = new ImageWorkspace(new WorkspaceProperties(100, DataSize.ofBytes(jpeg.length + 1)));

		StoredImage first = workspace.add(StoredImage.create(jpeg, "1.jpg", 1));
		StoredImage second = workspace.add(StoredImage.create(jpeg, "2.jpg", 1));

		assertThat(workspace.find(first.id())).isNull();
		assertThat(workspace.find(second.id())).isNotNull();
	}

	@Test
	void acceptsOnlyJpegPngAndTiff() throws Exception {
		assertThat(StoredImage.create(TestImages.jpeg(5, 5, Color.RED), "a.jpg", 1).format()).isEqualTo(ImageFormat.JPEG);
		assertThat(StoredImage.create(TestImages.png(5, 5), "a.png", 1).format()).isEqualTo(ImageFormat.PNG);
		assertThat(StoredImage.create(TestImages.tiff(5, 5), "a.tif", 1).format()).isEqualTo(ImageFormat.TIFF);

		assertThatThrownBy(() -> StoredImage.create(TestImages.gif(5, 5), "a.gif", 1))
				.isInstanceOf(UnsupportedImageException.class);
		assertThatThrownBy(() -> StoredImage.create("hello".getBytes(), "a.txt", 1))
				.isInstanceOf(UnsupportedImageException.class);
		assertThatThrownBy(() -> StoredImage.create(TestImages.tiff(5, 5), "photo.NEF", 1))
				.isInstanceOf(UnsupportedImageException.class)
				.hasMessageContaining("RAW");
	}

	@Test
	void sanitizesFileNames() throws Exception {
		StoredImage image = StoredImage.create(TestImages.png(5, 5), "../../etc/pass\"wd.png", 1);
		assertThat(image.originalFilename()).isEqualTo("passwd.png");
	}
}
