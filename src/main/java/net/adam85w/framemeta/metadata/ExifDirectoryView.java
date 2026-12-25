package net.adam85w.framemeta.metadata;

import java.util.List;

/**
 * An EXIF directory (IFD) as presented in the editor.
 *
 * @param type   Commons Imaging directory type
 * @param name   human readable name
 * @param note   optional explanation shown under the heading
 * @param fields fields of the directory
 */
public record ExifDirectoryView(int type, String name, String note, List<ExifField> fields) {
}
