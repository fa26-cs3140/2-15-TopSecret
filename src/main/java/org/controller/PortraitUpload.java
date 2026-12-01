package org.controller;

import org.managers.AgentPortraitStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Bounded single-file multipart parsing. Uploaded filenames are never used as paths. */
public final class PortraitUpload {
    private static final Pattern CONTENT_TYPE = Pattern.compile(
            "multipart/form-data\\s*;\\s*boundary=(?:\"([A-Za-z0-9'()+_,./:=?-]{1,70})\"|([A-Za-z0-9'()+_,./:=?-]{1,70}))",
            Pattern.CASE_INSENSITIVE);

    private PortraitUpload() {
    }

    public static byte[] read(String contentType, InputStream input) throws IOException {
        var match = CONTENT_TYPE.matcher(contentType == null ? "" : contentType);
        if (!match.matches()) {
            throw new IllegalArgumentException("Submit one image using the portrait upload form.");
        }
        String boundary = match.group(1) == null ? match.group(2) : match.group(1);
        int limit = AgentPortraitStore.MAX_UPLOAD_BYTES + 16_384;
        byte[] bytes = input.readNBytes(limit + 1);
        if (bytes.length > limit) {
            throw new IllegalArgumentException("Portrait upload exceeds the 2 MiB limit.");
        }
        String body = new String(bytes, StandardCharsets.ISO_8859_1);
        String opening = "--" + boundary + "\r\n";
        String closing = "\r\n--" + boundary + "--";
        if (body.endsWith("\r\n")) {
            body = body.substring(0, body.length() - 2);
        }
        int headerEnd = body.indexOf("\r\n\r\n");
        if (!body.startsWith(opening) || !body.endsWith(closing)
                || headerEnd < opening.length() || headerEnd > 8192) {
            throw new IllegalArgumentException("Malformed portrait upload.");
        }
        String headers = body.substring(opening.length(), headerEnd);
        String disposition = headers.lines().filter(line -> line.regionMatches(true, 0,
                "Content-Disposition:", 0, 20)).findFirst().orElse("");
        if (!disposition.matches("(?i)Content-Disposition:\\s*form-data;.*")
                || !Pattern.compile("(?:^|;)\\s*name=\"portrait\"(?:;|$)").matcher(disposition).find()
                || !Pattern.compile("(?:^|;)\\s*filename=\"[^\"\\r\\n]+\"(?:;|$)").matcher(disposition).find()) {
            throw new IllegalArgumentException("Choose a portrait image file.");
        }
        int start = headerEnd + 4;
        int end = body.length() - closing.length();
        if (end < start || body.indexOf("\r\n--" + boundary, start) != end) {
            throw new IllegalArgumentException("Upload exactly one portrait file.");
        }
        return body.substring(start, end).getBytes(StandardCharsets.ISO_8859_1);
    }
}
