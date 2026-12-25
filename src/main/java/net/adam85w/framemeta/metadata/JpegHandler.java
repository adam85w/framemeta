package net.adam85w.framemeta.metadata;

import java.io.IOException;

import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.common.ImageMetadata;
import org.apache.commons.imaging.formats.jpeg.JpegImageMetadata;
import org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter;
import org.apache.commons.imaging.formats.jpeg.iptc.JpegIptcRewriter;
import org.apache.commons.imaging.formats.jpeg.iptc.PhotoshopApp13Data;
import org.apache.commons.imaging.formats.jpeg.xmp.JpegXmpRewriter;
import org.apache.commons.imaging.formats.tiff.TiffImageMetadata;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;
import org.springframework.util.StringUtils;

/**
 * JPEG: EXIF lives in an APP1 segment, XMP in another APP1 segment and IPTC in the Photoshop APP13 segment.
 * Segments are replaced without touching the compressed image data.
 */
final class JpegHandler implements FormatHandler {

	static final JpegHandler INSTANCE = new JpegHandler();

	private JpegHandler() {
	}

	@Override
	public TiffImageMetadata exif(byte[] data) {
		JpegImageMetadata metadata = metadata(data);
		return metadata == null ? null : metadata.getExif();
	}

	@Override
	public byte[] writeExif(byte[] data, TiffOutputSet outputSet) {
		if (outputSet.getDirectories().isEmpty()) {
			return removeExif(data);
		}
		return ExifSupport.rewrite("EXIF", out -> new ExifRewriter().updateExifMetadataLossless(data, out, outputSet));
	}

	@Override
	public byte[] removeExif(byte[] data) {
		return ExifSupport.rewrite("EXIF", out -> new ExifRewriter().removeExifMetadata(data, out));
	}

	@Override
	public byte[] writeXmp(byte[] data, String xmpXml) {
		return ExifSupport.rewrite("XMP", out -> {
			if (StringUtils.hasText(xmpXml)) {
				new JpegXmpRewriter().updateXmpXml(data, out, xmpXml);
			}
			else {
				new JpegXmpRewriter().removeXmpXml(data, out);
			}
		});
	}

	@Override
	public boolean supportsIptc() {
		return true;
	}

	@Override
	public PhotoshopApp13Data iptc(byte[] data) {
		JpegImageMetadata metadata = metadata(data);
		return metadata == null || metadata.getPhotoshop() == null ? null : metadata.getPhotoshop().photoshopApp13Data;
	}

	@Override
	public byte[] writeIptc(byte[] data, PhotoshopApp13Data iptc) {
		return ExifSupport.rewrite("IPTC", out -> {
			if (iptc != null) {
				new JpegIptcRewriter().writeIptc(data, out, iptc);
			}
			else {
				new JpegIptcRewriter().removeIptc(data, out);
			}
		});
	}

	private static JpegImageMetadata metadata(byte[] data) {
		try {
			ImageMetadata metadata = Imaging.getMetadata(data);
			return metadata instanceof JpegImageMetadata jpegMetadata ? jpegMetadata : null;
		}
		catch (IOException | RuntimeException e) {
			throw new MetadataWriteException("The JPEG metadata could not be parsed: " + e.getMessage(), e);
		}
	}
}
