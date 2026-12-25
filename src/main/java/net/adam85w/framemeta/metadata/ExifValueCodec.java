package net.adam85w.framemeta.metadata;

import java.lang.reflect.Array;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.apache.commons.imaging.ImagingException;
import org.apache.commons.imaging.common.RationalNumber;
import org.apache.commons.imaging.formats.tiff.TiffField;
import org.apache.commons.imaging.formats.tiff.fieldtypes.AbstractFieldType;
import org.apache.commons.imaging.formats.tiff.taginfos.TagInfo;
import org.apache.commons.imaging.formats.tiff.taginfos.TagInfoGpsText;
import org.apache.commons.imaging.formats.tiff.taginfos.TagInfoXpString;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputField;

/**
 * Converts EXIF (TIFF) field values between their binary representation and the text shown in the editor.
 */
final class ExifValueCodec {

	/** TIFF field type codes, see the TIFF 6.0 specification. */
	private static final int BYTE = 1;
	private static final int ASCII = 2;
	private static final int SHORT = 3;
	private static final int LONG = 4;
	private static final int RATIONAL = 5;
	private static final int SBYTE = 6;
	private static final int SSHORT = 8;
	private static final int SLONG = 9;
	private static final int SRATIONAL = 10;
	private static final int FLOAT = 11;
	private static final int DOUBLE = 12;

	private static final Set<Integer> NUMERIC_TYPES = Set.of(BYTE, SHORT, LONG, RATIONAL, SBYTE, SSHORT, SLONG,
			SRATIONAL, FLOAT, DOUBLE);

	/** Numeric fields with more values than this are tables and are not offered for editing. */
	private static final int MAX_EDITABLE_VALUES = 16;

	/**
	 * Tags that describe the structure of the file (pointers to other directories or to image data) or how the
	 * image data has to be decoded (essential in TIFF files). Changing them would corrupt the file, so they are
	 * never editable or deletable.
	 */
	private static final Set<Integer> STRUCTURAL_TAGS = Set.of(
			0x8769, // ExifOffset
			0x8825, // GPSInfo
			0xA005, // InteroperabilityOffset
			0x0201, // JPEGInterchangeFormat
			0x0202, // JPEGInterchangeFormatLength
			0x0111, // StripOffsets
			0x0117, // StripByteCounts
			0x0144, // TileOffsets
			0x0145, // TileByteCounts
			0x014A, // SubIFDs
			0x00FE, // NewSubfileType
			0x00FF, // SubfileType
			0x0100, // ImageWidth
			0x0101, // ImageLength
			0x0102, // BitsPerSample
			0x0103, // Compression
			0x0106, // PhotometricInterpretation
			0x010A, // FillOrder
			0x0115, // SamplesPerPixel
			0x0116, // RowsPerStrip
			0x011C, // PlanarConfiguration
			0x013D, // Predictor
			0x0140, // ColorMap
			0x0142, // TileWidth
			0x0143, // TileLength
			0x0152, // ExtraSamples
			0x0153, // SampleFormat
			0x015B, // JPEGTables
			0x0211, // YCbCrCoefficients
			0x0212, // YCbCrSubSampling
			0x0213  // YCbCrPositioning
	);

	private ExifValueCodec() {
	}

	/** Whether the tag must never be modified. */
	static boolean isStructural(TiffField field) {
		return STRUCTURAL_TAGS.contains(field.getTag()) || field.getTagInfo().isOffset();
	}

	/** Whether the value is text (ASCII, Windows XP strings or EXIF "UserComment"-style text). */
	static boolean isText(TagInfo tagInfo, AbstractFieldType fieldType) {
		return tagInfo instanceof TagInfoXpString
				|| tagInfo instanceof TagInfoGpsText
				|| fieldType.getType() == ASCII;
	}

	/** Whether the field can be changed in the editor. */
	static boolean isEditable(TiffField field) {
		if (isStructural(field)) {
			return false;
		}
		if (isText(field.getTagInfo(), field.getFieldType())) {
			return true;
		}
		return NUMERIC_TYPES.contains(field.getFieldType().getType()) && field.getCount() <= MAX_EDITABLE_VALUES;
	}

	/** Whether a field type stores a numeric value. */
	static boolean isNumeric(AbstractFieldType fieldType) {
		return NUMERIC_TYPES.contains(fieldType.getType());
	}

	/** Returns the value of a field as editable text. */
	static String format(TiffField field) {
		try {
			Object value = field.getTagInfo().getValue(field);
			if (value instanceof String text) {
				return trimTrailingNulls(text);
			}
			if (value instanceof String[] texts) {
				return trimTrailingNulls(String.join("\n", texts));
			}
			return formatNumbers(value, field.getFieldType().getType());
		}
		catch (ImagingException | RuntimeException e) {
			return field.getValueDescription();
		}
	}

	/**
	 * Encodes text entered by the user as a new output field.
	 *
	 * @throws MetadataWriteException when the text is not a valid value for the tag
	 */
	static TiffOutputField encode(TagInfo tagInfo, AbstractFieldType fieldType, String text, ByteOrder byteOrder) {
		String value = normalize(text);
		Object parsed;
		if (isText(tagInfo, fieldType)) {
			parsed = value;
		}
		else if (isNumeric(fieldType)) {
			parsed = parseNumbers(tagInfo, fieldType, value);
		}
		else {
			throw new MetadataWriteException("Tag '" + tagInfo.name + "' has a binary value that cannot be edited.");
		}
		try {
			byte[] data = tagInfo.encodeValue(fieldType, parsed, byteOrder);
			return new TiffOutputField(tagInfo.tag, tagInfo, fieldType, data.length / fieldType.getSize(), data);
		}
		catch (ImagingException | RuntimeException e) {
			throw new MetadataWriteException("Invalid value for tag '" + tagInfo.name + "': " + e.getMessage(), e);
		}
	}

	/** Unifies line endings and removes surrounding whitespace so values can be compared. */
	static String normalize(String text) {
		return text == null ? "" : text.replace("\r\n", "\n").strip();
	}

	private static Object parseNumbers(TagInfo tagInfo, AbstractFieldType fieldType, String value) {
		if (value.isEmpty()) {
			throw new MetadataWriteException("Tag '" + tagInfo.name + "' needs a value. Tick 'Delete' to remove it instead.");
		}
		String[] tokens = value.split("[,;\\s]+");
		if (tagInfo.length > 0 && tokens.length != tagInfo.length) {
			throw new MetadataWriteException("Tag '" + tagInfo.name + "' expects " + tagInfo.length
					+ " value(s) separated by commas, but " + tokens.length + " were given.");
		}
		int type = fieldType.getType();
		try {
			return switch (type) {
				case BYTE, SBYTE -> {
					byte[] result = new byte[tokens.length];
					for (int i = 0; i < tokens.length; i++) {
						result[i] = (byte) parseInteger(tokens[i], type == BYTE ? 0 : Byte.MIN_VALUE, type == BYTE ? 0xFF : Byte.MAX_VALUE);
					}
					yield result;
				}
				case SHORT, SSHORT -> {
					short[] result = new short[tokens.length];
					for (int i = 0; i < tokens.length; i++) {
						result[i] = (short) parseInteger(tokens[i], type == SHORT ? 0 : Short.MIN_VALUE, type == SHORT ? 0xFFFF : Short.MAX_VALUE);
					}
					yield result;
				}
				case LONG, SLONG -> {
					int[] result = new int[tokens.length];
					for (int i = 0; i < tokens.length; i++) {
						result[i] = (int) parseInteger(tokens[i], type == LONG ? 0 : Integer.MIN_VALUE, type == LONG ? 0xFFFFFFFFL : Integer.MAX_VALUE);
					}
					yield result;
				}
				case RATIONAL, SRATIONAL -> {
					RationalNumber[] result = new RationalNumber[tokens.length];
					for (int i = 0; i < tokens.length; i++) {
						result[i] = parseRational(tokens[i], type == SRATIONAL);
					}
					yield result;
				}
				case FLOAT -> {
					float[] result = new float[tokens.length];
					for (int i = 0; i < tokens.length; i++) {
						result[i] = Float.parseFloat(tokens[i]);
					}
					yield result;
				}
				case DOUBLE -> {
					double[] result = new double[tokens.length];
					for (int i = 0; i < tokens.length; i++) {
						result[i] = Double.parseDouble(tokens[i]);
					}
					yield result;
				}
				default -> throw new MetadataWriteException("Unsupported field type " + fieldType.getName());
			};
		}
		catch (NumberFormatException e) {
			throw new MetadataWriteException("Tag '" + tagInfo.name + "' expects numbers, but got '" + value + "'.");
		}
		catch (IllegalArgumentException e) {
			throw new MetadataWriteException("Tag '" + tagInfo.name + "': " + e.getMessage());
		}
	}

	private static long parseInteger(String token, long min, long max) {
		long value = Long.parseLong(token);
		if (value < min || value > max) {
			throw new IllegalArgumentException("value " + value + " is outside the allowed range " + min + " to " + max + ".");
		}
		return value;
	}

	private static RationalNumber parseRational(String token, boolean signed) {
		RationalNumber result;
		int slash = token.indexOf('/');
		if (slash > 0) {
			long numerator = Long.parseLong(token.substring(0, slash));
			long divisor = Long.parseLong(token.substring(slash + 1));
			if (divisor == 0) {
				throw new IllegalArgumentException("the divisor of a fraction must not be zero.");
			}
			result = new RationalNumber(Math.toIntExact(numerator), Math.toIntExact(divisor));
		}
		else {
			result = RationalNumber.valueOf(Double.parseDouble(token));
		}
		if (!signed && result.doubleValue() < 0) {
			throw new IllegalArgumentException("negative values are not allowed.");
		}
		return result;
	}

	private static String formatNumbers(Object value, int type) {
		if (value == null) {
			return "";
		}
		List<String> parts = new ArrayList<>();
		if (value.getClass().isArray()) {
			for (int i = 0; i < Array.getLength(value); i++) {
				parts.add(formatNumber(Array.get(value, i), type));
			}
		}
		else {
			parts.add(formatNumber(value, type));
		}
		return String.join(", ", parts);
	}

	private static String formatNumber(Object value, int type) {
		return switch (value) {
			case RationalNumber rational -> rational.divisor == 1
					? Long.toString(rational.numerator)
					: rational.numerator + "/" + rational.divisor;
			// Unsigned TIFF types are delivered as signed Java numbers
			case Byte b when type == BYTE -> Integer.toString(Byte.toUnsignedInt(b));
			case Short s when type == SHORT -> Integer.toString(Short.toUnsignedInt(s));
			case Integer i when type == LONG -> Long.toString(Integer.toUnsignedLong(i));
			default -> String.valueOf(value);
		};
	}

	private static String trimTrailingNulls(String text) {
		int end = text.length();
		while (end > 0 && text.charAt(end - 1) == '\0') {
			end--;
		}
		return text.substring(0, end);
	}
}
