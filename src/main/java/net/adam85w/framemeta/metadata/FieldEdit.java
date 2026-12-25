package net.adam85w.framemeta.metadata;

/**
 * A change of a single EXIF field submitted from the editor form.
 */
public class FieldEdit {

	/** Field key "directoryType:tag". */
	private String key;

	/** New value as text. */
	private String value;

	/** Whether the field should be removed. */
	private boolean delete;

	public FieldEdit() {
	}

	public FieldEdit(String key, String value, boolean delete) {
		this.key = key;
		this.value = value;
		this.delete = delete;
	}

	public String getKey() {
		return key;
	}

	public void setKey(String key) {
		this.key = key;
	}

	public String getValue() {
		return value;
	}

	public void setValue(String value) {
		this.value = value;
	}

	public boolean isDelete() {
		return delete;
	}

	public void setDelete(boolean delete) {
		this.delete = delete;
	}
}
