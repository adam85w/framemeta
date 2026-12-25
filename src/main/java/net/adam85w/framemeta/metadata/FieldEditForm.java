package net.adam85w.framemeta.metadata;

import java.util.ArrayList;
import java.util.List;

/**
 * Form backing object holding all field changes submitted from the editor.
 */
public class FieldEditForm {

	private List<FieldEdit> fields = new ArrayList<>();

	public List<FieldEdit> getFields() {
		return fields;
	}

	public void setFields(List<FieldEdit> fields) {
		this.fields = fields;
	}
}
