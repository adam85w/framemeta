package net.adam85w.framemeta.metadata;

/**
 * Options of a metadata transfer from a source image to a target image.
 */
public class TransferOptions implements java.io.Serializable {

	/** Replace the EXIF block of the target with the one of the source. */
	private boolean copyExif = true;

	/** Replace the XMP packet of the target with the one of the source. */
	private boolean copyXmp = true;

	/** Replace the IPTC block of the target with the one of the source. */
	private boolean copyIptc = true;

	/** Do not copy the GPS position of the source. */
	private boolean excludeGps;

	/** Do not copy the embedded thumbnail of the source - it shows the source picture, not the target. */
	private boolean excludeThumbnail = true;

	/** Keep orientation and pixel dimensions of the target so it is still displayed correctly. */
	private boolean keepTargetGeometry = true;

	public boolean isCopyExif() {
		return copyExif;
	}

	public void setCopyExif(boolean copyExif) {
		this.copyExif = copyExif;
	}

	public boolean isCopyXmp() {
		return copyXmp;
	}

	public void setCopyXmp(boolean copyXmp) {
		this.copyXmp = copyXmp;
	}

	public boolean isCopyIptc() {
		return copyIptc;
	}

	public void setCopyIptc(boolean copyIptc) {
		this.copyIptc = copyIptc;
	}

	public boolean isExcludeGps() {
		return excludeGps;
	}

	public void setExcludeGps(boolean excludeGps) {
		this.excludeGps = excludeGps;
	}

	public boolean isExcludeThumbnail() {
		return excludeThumbnail;
	}

	public void setExcludeThumbnail(boolean excludeThumbnail) {
		this.excludeThumbnail = excludeThumbnail;
	}

	public boolean isKeepTargetGeometry() {
		return keepTargetGeometry;
	}

	public void setKeepTargetGeometry(boolean keepTargetGeometry) {
		this.keepTargetGeometry = keepTargetGeometry;
	}

	/** Whether at least one metadata block is selected. */
	public boolean hasAnythingToCopy() {
		return copyExif || copyXmp || copyIptc;
	}
}
