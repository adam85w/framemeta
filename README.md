# FrameMeta

A Spring Boot web application for reading, editing and transferring photo metadata.

## Features

| Page         | What it does |
|--------------|--------------|
| **Home**     | Describes the application, supported formats and metadata types. |
| **Inspect**  | Reads *all* metadata of an image (EXIF, GPS, IPTC, XMP, ICC, JFIF, PNG text chunks, maker notes, ...), shows a summary, searchable tables per directory and the raw XMP packet. |
| **Edit**     | Edit or delete any text/numeric EXIF field, add common tags (author, copyright, title, dates, rating, ...), set/remove GPS, edit XMP as XML, strip EXIF/XMP (and IPTC in JPEG). Every save creates a new downloadable revision. |
| **Transfer** | Copies EXIF, XMP and (JPEG only) IPTC from a source image to a target image of the same format, optionally skipping GPS and the embedded thumbnail and keeping the target's orientation and pixel dimensions. |

## Supported formats

| Format | Read         | Write |
|--------|--------------|-------|
| JPEG   | all metadata | EXIF, GPS, XMP, IPTC |
| PNG    | all metadata | EXIF (`eXIf` chunk), GPS, XMP (`iTXt` chunk) |
| TIFF   | all metadata | EXIF, GPS, XMP (tag 700) |

Metadata is rewritten losslessly - the image data is copied byte for byte and never converted between formats.
In TIFF files the tags describing the image data (size, compression, colour layout, ...) are protected.

## Storage

Images are **never written to disk**. They live in the user's HTTP session (server memory) and disappear when
the session ends. Uploads are buffered in memory, and session persistence is disabled.

## Libraries

* [metadata-extractor](https://github.com/drewnoakes/metadata-extractor) - reads all metadata.
* [Apache Commons Imaging](https://commons.apache.org/proper/commons-imaging/) - writes EXIF/XMP/IPTC to JPEG and EXIF/XMP to TIFF (lossless writer). PNG chunks are written by FrameMeta itself.
* Spring Boot (Web MVC, Thymeleaf, Actuator).

## Running

```bash
./mvnw spring-boot:run
```

Then open <http://localhost:8080>.

## Configuration

| Property | Default | Description |
|----------|---------|-------------|
| `framemeta.workspace.max-images` | `12` | Images (uploads and revisions) kept per session; oldest are dropped first |
| `framemeta.workspace.max-size` | `256MB` | Total size of images kept per session |
| `server.servlet.session.timeout` | `30m` | Session (and therefore image) lifetime after the last request |
| `spring.servlet.multipart.max-file-size` | `50MB` | Maximum size of one uploaded image |

## Tests

```bash
./mvnw test
```

## License

Released under the [MIT License](LICENSE).
