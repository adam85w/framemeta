package net.adam85w.framemeta.metadata;

import org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants;
import org.apache.commons.imaging.formats.tiff.constants.MicrosoftTagConstants;
import org.apache.commons.imaging.formats.tiff.constants.TiffDirectoryConstants;
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants;
import org.apache.commons.imaging.formats.tiff.taginfos.TagInfo;

/**
 * Frequently used EXIF tags that can be added to an image from the editor.
 */
public enum CommonTag {

	IMAGE_DESCRIPTION("Image description", TiffTagConstants.TIFF_TAG_IMAGE_DESCRIPTION, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "A short caption"),
	ARTIST("Artist (author)", TiffTagConstants.TIFF_TAG_ARTIST, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "Jane Doe"),
	COPYRIGHT("Copyright", TiffTagConstants.TIFF_TAG_COPYRIGHT, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "© 2026 Jane Doe"),
	MAKE("Camera make", TiffTagConstants.TIFF_TAG_MAKE, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "Canon"),
	MODEL("Camera model", TiffTagConstants.TIFF_TAG_MODEL, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "EOS R6"),
	SOFTWARE("Software", TiffTagConstants.TIFF_TAG_SOFTWARE, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "FrameMeta"),
	DATE_TIME("Date/time modified", TiffTagConstants.TIFF_TAG_DATE_TIME, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.DATE_TIME, "2026:05:17 14:30:00"),
	ORIENTATION("Orientation (1-8)", TiffTagConstants.TIFF_TAG_ORIENTATION, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.NUMBER, "1"),
	RATING("Rating (0-5)", MicrosoftTagConstants.EXIF_TAG_RATING, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.NUMBER, "5"),
	XP_TITLE("Windows title", MicrosoftTagConstants.EXIF_TAG_XPTITLE, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "Any Unicode text"),
	XP_SUBJECT("Windows subject", MicrosoftTagConstants.EXIF_TAG_XPSUBJECT, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "Any Unicode text"),
	XP_COMMENT("Windows comment", MicrosoftTagConstants.EXIF_TAG_XPCOMMENT, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "Any Unicode text"),
	XP_AUTHOR("Windows authors", MicrosoftTagConstants.EXIF_TAG_XPAUTHOR, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "Jane Doe; John Doe"),
	XP_KEYWORDS("Windows keywords", MicrosoftTagConstants.EXIF_TAG_XPKEYWORDS, TiffDirectoryConstants.DIRECTORY_TYPE_ROOT, Kind.TEXT, "holiday; beach"),
	DATE_TIME_ORIGINAL("Date/time original (capture)", ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL, TiffDirectoryConstants.DIRECTORY_TYPE_EXIF, Kind.DATE_TIME, "2026:05:17 14:30:00"),
	DATE_TIME_DIGITIZED("Date/time digitized", ExifTagConstants.EXIF_TAG_DATE_TIME_DIGITIZED, TiffDirectoryConstants.DIRECTORY_TYPE_EXIF, Kind.DATE_TIME, "2026:05:17 14:30:00"),
	USER_COMMENT("User comment", ExifTagConstants.EXIF_TAG_USER_COMMENT, TiffDirectoryConstants.DIRECTORY_TYPE_EXIF, Kind.TEXT, "Any Unicode text"),
	LENS_MAKE("Lens make", ExifTagConstants.EXIF_TAG_LENS_MAKE, TiffDirectoryConstants.DIRECTORY_TYPE_EXIF, Kind.TEXT, "Sigma"),
	LENS_MODEL("Lens model", ExifTagConstants.EXIF_TAG_LENS_MODEL, TiffDirectoryConstants.DIRECTORY_TYPE_EXIF, Kind.TEXT, "24-70mm F2.8 DG DN"),
	CAMERA_OWNER("Camera owner name", ExifTagConstants.EXIF_TAG_CAMERA_OWNER_NAME, TiffDirectoryConstants.DIRECTORY_TYPE_EXIF, Kind.TEXT, "Jane Doe");

	/** How a value is entered and validated. */
	public enum Kind {
		TEXT, NUMBER, DATE_TIME
	}

	private final String label;
	private final TagInfo tagInfo;
	private final int directoryType;
	private final Kind kind;
	private final String example;

	CommonTag(String label, TagInfo tagInfo, int directoryType, Kind kind, String example) {
		this.label = label;
		this.tagInfo = tagInfo;
		this.directoryType = directoryType;
		this.kind = kind;
		this.example = example;
	}

	public String getLabel() {
		return label;
	}

	public TagInfo getTagInfo() {
		return tagInfo;
	}

	public int getDirectoryType() {
		return directoryType;
	}

	public Kind getKind() {
		return kind;
	}

	public String getExample() {
		return example;
	}

	/** Name of the directory the tag is written to. */
	public String getDirectoryName() {
		return ExifSupport.directoryName(directoryType);
	}
}
