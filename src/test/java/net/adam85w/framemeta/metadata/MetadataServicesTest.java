package net.adam85w.framemeta.metadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.List;

import javax.imageio.ImageIO;

import net.adam85w.framemeta.storage.StoredImage;
import net.adam85w.framemeta.support.TestImages;
import org.junit.jupiter.api.Test;

class MetadataServicesTest {

	private static final String ROOT = "0:";
	private static final String EXIF = "-2:";

	private final MetadataReaderService reader = new MetadataReaderService();
	private final MetadataEditorService editor = new MetadataEditorService();
	private final MetadataTransferService transfer = new MetadataTransferService();

	@Test
	void readsExifSummaryAndGroups() throws Exception {
		StoredImage image = StoredImage.create(TestImages.jpegWithExif(64, 48), "photo.jpg", 1);

		MetadataReport report = reader.read(image);

		assertThat(report.summaryValue("Camera")).isEqualTo("TestMake TestModel 1");
		assertThat(report.summaryValue("Author")).isEqualTo("Original Artist");
		assertThat(report.summaryValue("Dimensions")).isEqualTo("64 × 48 px");
		assertThat(report.location()).isNotNull();
		assertThat(report.location().latitude()).isCloseTo(52.2297, org.assertj.core.data.Offset.offset(0.0001));
		assertThat(report.groups()).extracting(MetadataGroup::name).contains("File", "Exif IFD0", "Exif SubIFD", "GPS");
		assertThat(report.totalEntries()).isGreaterThan(10);
	}

	@Test
	void readsPngWithoutExif() throws Exception {
		StoredImage image = StoredImage.create(TestImages.png(10, 10), "picture.png", 1);

		MetadataReport report = reader.read(image);

		assertThat(image.isJpeg()).isFalse();
		assertThat(report.summaryValue("Format")).startsWith("PNG");
		assertThat(report.groups()).extracting(MetadataGroup::name).contains("PNG-IHDR");
	}

	@Test
	void editsTextNumericFieldsAndDeletes() throws Exception {
		StoredImage image = StoredImage.create(TestImages.jpegWithExif(64, 48), "photo.jpg", 1);
		String artistKey = ROOT + 0x013B;
		String copyrightKey = ROOT + 0x8298;
		String orientationKey = ROOT + 0x0112;
		String isoKey = EXIF + 0x8827;

		EditResult result = editor.applyFieldEdits(image, List.of(
				new FieldEdit(artistKey, "New Artist", false),
				new FieldEdit(copyrightKey, "ignored", true),
				new FieldEdit(orientationKey, "1", false),
				new FieldEdit(isoKey, "400", false))); // unchanged value must not count

		assertThat(result.changes()).isEqualTo(3);
		assertThat(result.image().revision()).isEqualTo(2);
		EditorDocument document = editor.load(result.image());
		assertThat(field(document, artistKey).value()).isEqualTo("New Artist");
		assertThat(field(document, orientationKey).value()).isEqualTo("1");
		assertThat(field(document, isoKey).value()).isEqualTo("400");
		assertThat(document.directories().stream().flatMap(d -> d.fields().stream()))
				.noneMatch(f -> f.key().equals(copyrightKey));
	}

	@Test
	void rejectsInvalidNumbers() throws Exception {
		StoredImage image = StoredImage.create(TestImages.jpegWithExif(64, 48), "photo.jpg", 1);

		assertThatThrownBy(() -> editor.applyFieldEdits(image, List.of(new FieldEdit(ROOT + 0x0112, "abc", false))))
				.isInstanceOf(MetadataWriteException.class)
				.hasMessageContaining("expects numbers");
		assertThatThrownBy(() -> editor.applyFieldEdits(image, List.of(new FieldEdit(ROOT + 0x0112, "70000", false))))
				.isInstanceOf(MetadataWriteException.class)
				.hasMessageContaining("outside the allowed range");
	}

	@Test
	void addsCommonTagsIncludingUnicodeAndDates() throws Exception {
		StoredImage image = StoredImage.create(TestImages.jpeg(32, 32, Color.BLUE), "plain.jpg", 1);

		StoredImage withTitle = editor.setTag(image, CommonTag.XP_TITLE, "Zażółć gęślą jaźń").image();
		StoredImage withComment = editor.setTag(withTitle, CommonTag.USER_COMMENT, "Ünïcödé comment").image();
		StoredImage withDate = editor.setTag(withComment, CommonTag.DATE_TIME_ORIGINAL, "2025-01-02T03:04").image();
		StoredImage withRating = editor.setTag(withDate, CommonTag.RATING, "5").image();

		EditorDocument document = editor.load(withRating);
		assertThat(field(document, ROOT + 0x9C9B).value()).isEqualTo("Zażółć gęślą jaźń");
		assertThat(field(document, EXIF + 0x9286).value()).isEqualTo("Ünïcödé comment");
		assertThat(field(document, EXIF + 0x9003).value()).isEqualTo("2025:01:02 03:04:00");
		assertThat(field(document, ROOT + 0x4746).value()).isEqualTo("5");
		assertThat(reader.read(withRating).groups()).extracting(MetadataGroup::name).contains("Exif IFD0", "Exif SubIFD");

		assertThatThrownBy(() -> editor.setTag(image, CommonTag.DATE_TIME, "yesterday"))
				.isInstanceOf(MetadataWriteException.class);
	}

	@Test
	void asciiTagsKeepNonAsciiCharacters() throws Exception {
		StoredImage image = StoredImage.create(TestImages.jpeg(32, 32, Color.BLUE), "plain.jpg", 1);

		StoredImage edited = editor.setTag(image, CommonTag.ARTIST, "Paweł Żółć").image();

		assertThat(field(editor.load(edited), ROOT + 0x013B).value()).isEqualTo("Paweł Żółć");
	}

	@Test
	void editsRationalValues() throws Exception {
		StoredImage image = StoredImage.create(TestImages.jpegWithExif(64, 48), "photo.jpg", 1);
		StoredImage gps = editor.setGps(image, -33.8568, 151.2153).image();
		EditorDocument document = editor.load(gps);

		ExifField latitude = field(document, "-3:" + 0x0002);
		assertThat(latitude.editable()).isTrue();
		StoredImage edited = editor.applyFieldEdits(gps, List.of(new FieldEdit(latitude.key(), "10, 30, 0", false))).image();

		assertThat(editor.load(edited).gps().latitude()).isCloseTo(-10.5, org.assertj.core.data.Offset.offset(0.0001));
		assertThatThrownBy(() -> editor.applyFieldEdits(gps, List.of(new FieldEdit(latitude.key(), "10, 30", false))))
				.hasMessageContaining("expects 3 value(s)");
	}

	@Test
	void setsAndRemovesGps() throws Exception {
		StoredImage image = StoredImage.create(TestImages.jpeg(32, 32, Color.RED), "plain.jpg", 1);

		StoredImage withGps = editor.setGps(image, 48.8584, 2.2945).image();
		assertThat(editor.load(withGps).gps().longitude()).isCloseTo(2.2945, org.assertj.core.data.Offset.offset(0.0001));

		StoredImage withoutGps = editor.removeGps(withGps).image();
		assertThat(editor.load(withoutGps).gps()).isNull();
		assertThat(reader.read(withoutGps).location()).isNull();
	}

	@Test
	void updatesAndStripsXmp() throws Exception {
		StoredImage image = StoredImage.create(TestImages.jpegWithExif(32, 32), "photo.jpg", 1);
		String xmp = """
				<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
				<rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:creator><rdf:Seq><rdf:li>XMP Author</rdf:li></rdf:Seq></dc:creator></rdf:Description>
				</rdf:RDF></x:xmpmeta>""";

		StoredImage withXmp = editor.updateXmp(image, xmp).image();
		assertThat(editor.load(withXmp).xmpXml()).contains("XMP Author");
		assertThat(reader.read(withXmp).groups().stream().flatMap(g -> g.entries().stream()))
				.anyMatch(e -> e.value().equals("XMP Author"));

		assertThatThrownBy(() -> editor.updateXmp(image, "<broken"))
				.isInstanceOf(MetadataWriteException.class);

		EditResult stripped = editor.strip(withXmp, true, true, true);
		assertThat(stripped.changes()).isEqualTo(2);
		EditorDocument document = editor.load(stripped.image());
		assertThat(document.hasExif()).isFalse();
		assertThat(document.xmpXml()).isNull();
	}

	@Test
	void transfersMetadataKeepingTargetGeometry() throws Exception {
		StoredImage source = StoredImage.create(TestImages.jpegWithExif(64, 48), "source.jpg", 1);
		StoredImage target = StoredImage.create(TestImages.jpeg(20, 10, Color.CYAN), "target.jpg", 1);
		TransferOptions options = new TransferOptions();
		options.setExcludeGps(true);

		TransferResult result = transfer.transfer(source, target, options);

		assertThat(result.result().originalFilename()).isEqualTo("target.jpg");
		MetadataReport report = reader.read(result.result());
		assertThat(report.summaryValue("Author")).isEqualTo("Original Artist");
		assertThat(report.summaryValue("Captured")).isEqualTo("2024:05:17 14:30:00");
		assertThat(report.summaryValue("Dimensions")).isEqualTo("20 × 10 px");
		assertThat(report.summaryValue("Orientation")).isNull(); // target had no orientation
		assertThat(report.location()).isNull();
		EditorDocument document = editor.load(result.result());
		assertThat(field(document, EXIF + 0xA002).value()).isEqualTo("20");
		assertThat(field(document, EXIF + 0xA003).value()).isEqualTo("10");
		assertThat(result.actions()).isNotEmpty();
	}

	@Test
	void transferCopiesEverythingWhenRequested() throws Exception {
		StoredImage source = StoredImage.create(TestImages.jpegWithExif(64, 48), "source.jpg", 1);
		StoredImage target = StoredImage.create(TestImages.jpeg(20, 10, Color.CYAN), "target.jpg", 1);
		TransferOptions options = new TransferOptions();
		options.setKeepTargetGeometry(false);

		MetadataReport report = reader.read(transfer.transfer(source, target, options).result());

		assertThat(report.location()).isNotNull();
		assertThat(report.summaryValue("Orientation")).contains("Rotate 90");
	}

	@Test
	void editsPngMetadataWithoutTouchingPixels() throws Exception {
		byte[] original = TestImages.png(30, 20);
		StoredImage image = StoredImage.create(original, "picture.png", 1);

		StoredImage withArtist = editor.setTag(image, CommonTag.ARTIST, "PNG Artist").image();
		StoredImage withGps = editor.setGps(withArtist, 50.0614, 19.9372).image();
		StoredImage withXmp = editor.updateXmp(withGps, XMP).image();

		assertThat(withXmp.format()).isEqualTo(net.adam85w.framemeta.storage.ImageFormat.PNG);
		EditorDocument document = editor.load(withXmp);
		assertThat(field(document, ROOT + 0x013B).value()).isEqualTo("PNG Artist");
		assertThat(document.gps().latitude()).isCloseTo(50.0614, org.assertj.core.data.Offset.offset(0.0001));
		assertThat(document.xmpXml()).contains("XMP Author");
		MetadataReport report = reader.read(withXmp);
		assertThat(report.summaryValue("Author")).isEqualTo("PNG Artist");
		assertThat(report.location()).isNotNull();
		assertSamePixels(original, withXmp.data());

		EditResult changed = editor.applyFieldEdits(withXmp, List.of(new FieldEdit(ROOT + 0x013B, "Changed", false)));
		assertThat(editor.load(changed.image()).directories()).isNotEmpty();
		assertThat(field(editor.load(changed.image()), ROOT + 0x013B).value()).isEqualTo("Changed");

		EditResult stripped = editor.strip(changed.image(), true, true, true);
		assertThat(stripped.changes()).isEqualTo(2);
		assertThat(editor.load(stripped.image()).hasExif()).isFalse();
		assertThat(editor.load(stripped.image()).xmpXml()).isNull();
		assertSamePixels(original, stripped.image().data());
	}

	@Test
	void editsTiffMetadataWithoutTouchingPixels() throws Exception {
		byte[] original = TestImages.tiff(30, 20);
		StoredImage image = StoredImage.create(original, "scan.tif", 1);

		StoredImage withArtist = editor.setTag(image, CommonTag.ARTIST, "TIFF Artist").image();
		StoredImage withDate = editor.setTag(withArtist, CommonTag.DATE_TIME_ORIGINAL, "2025:03:04 05:06:07").image();
		StoredImage withGps = editor.setGps(withDate, 10.5, -20.25).image();
		StoredImage withXmp = editor.updateXmp(withGps, XMP).image();

		EditorDocument document = editor.load(withXmp);
		assertThat(field(document, ROOT + 0x013B).value()).isEqualTo("TIFF Artist");
		assertThat(field(document, EXIF + 0x9003).value()).isEqualTo("2025:03:04 05:06:07");
		assertThat(document.gps().longitude()).isCloseTo(-20.25, org.assertj.core.data.Offset.offset(0.0001));
		assertThat(document.xmpXml()).contains("XMP Author");
		ExifField width = field(document, ROOT + 0x0100);
		assertThat(width.editable()).isFalse();
		assertThat(width.deletable()).isFalse();
		assertThat(reader.read(withXmp).summaryValue("Author")).isEqualTo("TIFF Artist");
		assertSamePixels(original, withXmp.data());

		StoredImage stripped = editor.strip(withXmp, true, true, false).image();
		EditorDocument strippedDocument = editor.load(stripped);
		assertThat(strippedDocument.gps()).isNull();
		assertThat(strippedDocument.xmpXml()).isNull();
		assertThat(strippedDocument.directories().stream().flatMap(d -> d.fields().stream()))
				.noneMatch(f -> f.key().equals(ROOT + 0x013B))
				.anyMatch(f -> f.key().equals(ROOT + 0x0100));
		assertSamePixels(original, stripped.data());
	}

	@Test
	void transfersPngMetadata() throws Exception {
		StoredImage source = editor.setTag(StoredImage.create(TestImages.png(30, 20), "source.png", 1), CommonTag.COPYRIGHT, "© Source").image();
		source = editor.updateXmp(source, XMP).image();
		byte[] targetData = TestImages.png(12, 8);
		StoredImage target = StoredImage.create(targetData, "target.png", 1);

		TransferResult result = transfer.transfer(source, target, new TransferOptions());

		assertThat(reader.read(result.result()).summaryValue("Copyright")).isEqualTo("© Source");
		assertThat(editor.load(result.result()).xmpXml()).contains("XMP Author");
		assertThat(result.actions()).anyMatch(action -> action.contains("IPTC is supported for JPEG images only"));
		assertSamePixels(targetData, result.result().data());
	}

	@Test
	void transfersTiffMetadataKeepingTargetImageStructure() throws Exception {
		StoredImage source = StoredImage.create(TestImages.tiff(30, 20), "source.tif", 1);
		source = editor.setTag(source, CommonTag.ARTIST, "Source Artist").image();
		source = editor.setTag(source, CommonTag.LENS_MODEL, "Source Lens").image();
		source = editor.setGps(source, 1.5, 2.5).image();
		byte[] targetData = TestImages.tiff(12, 8);
		StoredImage target = StoredImage.create(targetData, "target.tif", 1);
		TransferOptions options = new TransferOptions();
		options.setExcludeGps(true);

		TransferResult result = transfer.transfer(source, target, options);

		MetadataReport report = reader.read(result.result());
		assertThat(report.summaryValue("Author")).isEqualTo("Source Artist");
		assertThat(report.summaryValue("Lens")).isEqualTo("Source Lens");
		assertThat(report.summaryValue("Dimensions")).isEqualTo("12 × 8 px");
		assertThat(report.location()).isNull();
		assertSamePixels(targetData, result.result().data());
	}

	@Test
	void transferRequiresSameFormat() throws Exception {
		StoredImage jpeg = StoredImage.create(TestImages.jpegWithExif(20, 20), "a.jpg", 1);
		StoredImage png = StoredImage.create(TestImages.png(20, 20), "b.png", 1);

		assertThatThrownBy(() -> transfer.transfer(jpeg, png, new TransferOptions()))
				.isInstanceOf(MetadataWriteException.class)
				.hasMessageContaining("same format");
	}

	private static final String XMP = """
			<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
			<rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:creator><rdf:Seq><rdf:li>XMP Author</rdf:li></rdf:Seq></dc:creator></rdf:Description>
			</rdf:RDF></x:xmpmeta>""";

	/** Asserts that two files decode to identical pixels, i.e. only metadata was changed. */
	private static void assertSamePixels(byte[] expected, byte[] actual) throws Exception {
		BufferedImage a = ImageIO.read(new ByteArrayInputStream(expected));
		BufferedImage b = ImageIO.read(new ByteArrayInputStream(actual));
		assertThat(b).as("rewritten image must still be decodable").isNotNull();
		assertThat(b.getWidth()).isEqualTo(a.getWidth());
		assertThat(b.getHeight()).isEqualTo(a.getHeight());
		for (int y = 0; y < a.getHeight(); y++) {
			for (int x = 0; x < a.getWidth(); x++) {
				assertThat(b.getRGB(x, y)).as("pixel %d,%d", x, y).isEqualTo(a.getRGB(x, y));
			}
		}
	}

	private static ExifField field(EditorDocument document, String key) {
		return document.directories().stream()
				.flatMap(directory -> directory.fields().stream())
				.filter(field -> field.key().equals(key))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Field " + key + " not found"));
	}
}
