package net.adam85w.framemeta.support;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter;
import org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants;
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;

/**
 * Generates small images for tests.
 */
public final class TestImages {

	private TestImages() {
	}

	/** A plain JPEG without any metadata. */
	public static byte[] jpeg(int width, int height, Color color) throws IOException {
		return encode(width, height, color, "jpg");
	}

	/** A plain PNG without any metadata. */
	public static byte[] png(int width, int height) throws IOException {
		return encode(width, height, Color.GREEN, "png");
	}

	/** A plain TIFF without any metadata (except the fields describing the image). */
	public static byte[] tiff(int width, int height) throws IOException {
		return encode(width, height, Color.MAGENTA, "tiff");
	}

	/** A plain GIF - an unsupported format. */
	public static byte[] gif(int width, int height) throws IOException {
		return encode(width, height, Color.RED, "gif");
	}

	/** A JPEG with a few typical camera EXIF fields and a GPS position. */
	public static byte[] jpegWithExif(int width, int height) throws Exception {
		byte[] plain = jpeg(width, height, Color.ORANGE);
		TiffOutputSet outputSet = new TiffOutputSet();
		TiffOutputDirectory root = outputSet.getOrCreateRootDirectory();
		root.add(TiffTagConstants.TIFF_TAG_MAKE, "TestMake");
		root.add(TiffTagConstants.TIFF_TAG_MODEL, "TestModel 1");
		root.add(TiffTagConstants.TIFF_TAG_ARTIST, "Original Artist");
		root.add(TiffTagConstants.TIFF_TAG_COPYRIGHT, "Original Copyright");
		root.add(TiffTagConstants.TIFF_TAG_ORIENTATION, (short) 6);
		TiffOutputDirectory exif = outputSet.getOrCreateExifDirectory();
		exif.add(ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL, "2024:05:17 14:30:00");
		exif.add(ExifTagConstants.EXIF_TAG_ISO, (short) 400);
		exif.add(ExifTagConstants.EXIF_TAG_EXIF_IMAGE_WIDTH, (short) width);
		exif.add(ExifTagConstants.EXIF_TAG_EXIF_IMAGE_LENGTH, (short) height);
		outputSet.setGpsInDegrees(21.0122, 52.2297);

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		new ExifRewriter().updateExifMetadataLossless(plain, out, outputSet);
		return out.toByteArray();
	}

	private static byte[] encode(int width, int height, Color color, String format) throws IOException {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, width, height);
		graphics.setColor(Color.BLACK);
		graphics.drawLine(0, 0, width - 1, height - 1); // some detail so pixel comparisons are meaningful
		graphics.dispose();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, format, out);
		return out.toByteArray();
	}
}
