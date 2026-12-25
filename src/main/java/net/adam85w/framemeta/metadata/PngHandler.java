package net.adam85w.framemeta.metadata;

import java.io.IOException;

import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.common.ImageMetadata;
import org.apache.commons.imaging.formats.png.PngImageMetadata;
import org.apache.commons.imaging.formats.tiff.TiffImageMetadata;
import org.apache.commons.imaging.formats.tiff.write.TiffImageWriterLossy;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;
import org.springframework.util.StringUtils;

/**
 * PNG: EXIF lives in the eXIf chunk (a TIFF structure without image data), XMP in an iTXt chunk with the keyword
 * "XML:com.adobe.xmp". Only these chunks are replaced; all other chunks are copied unchanged.
 */
final class PngHandler implements FormatHandler {

	static final PngHandler INSTANCE = new PngHandler();

	private PngHandler() {
	}

	@Override
	public TiffImageMetadata exif(byte[] data) {
		try {
			ImageMetadata metadata = Imaging.getMetadata(data);
			return metadata instanceof PngImageMetadata pngMetadata ? pngMetadata.getExif() : null;
		}
		catch (IOException | RuntimeException e) {
			throw new MetadataWriteException("The PNG metadata could not be parsed: " + e.getMessage(), e);
		}
	}

	@Override
	public byte[] writeExif(byte[] data, TiffOutputSet outputSet) {
		if (outputSet.getDirectories().isEmpty()) {
			return removeExif(data);
		}
		byte[] exif = ExifSupport.rewrite("EXIF", out -> new TiffImageWriterLossy(outputSet.byteOrder).write(out, outputSet));
		return PngChunks.replace(data, chunk -> chunk.type().equals("eXIf"), new PngChunks.Chunk("eXIf", exif));
	}

	@Override
	public byte[] removeExif(byte[] data) {
		return PngChunks.replace(data, chunk -> chunk.type().equals("eXIf"), null);
	}

	@Override
	public String xmp(byte[] data) {
		return PngChunks.read(data).stream()
				.filter(PngChunks.Chunk::isXmp)
				.map(PngChunks::itxtText)
				.filter(StringUtils::hasText)
				.findFirst()
				.orElse(null);
	}

	@Override
	public byte[] writeXmp(byte[] data, String xmpXml) {
		PngChunks.Chunk replacement = StringUtils.hasText(xmpXml) ? PngChunks.itxt(PngChunks.XMP_KEYWORD, xmpXml) : null;
		return PngChunks.replace(data, PngChunks.Chunk::isXmp, replacement);
	}
}
