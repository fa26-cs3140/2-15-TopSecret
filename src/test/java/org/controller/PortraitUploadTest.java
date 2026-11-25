package org.controller;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

@org.junit.jupiter.api.Disabled("Acceptance contract pending implementation")
class PortraitUploadTest {
    static byte[] multipart(byte[] image, String filename) {
        String header = "--test-boundary\r\nContent-Disposition: form-data; name=\"portrait\"; filename=\""
                + filename + "\"\r\nContent-Type: image/png\r\n\r\n";
        byte[] first = header.getBytes(StandardCharsets.ISO_8859_1);
        byte[] last = "\r\n--test-boundary--\r\n".getBytes(StandardCharsets.ISO_8859_1);
        var out = new java.io.ByteArrayOutputStream();
        out.writeBytes(first);
        out.writeBytes(image);
        out.writeBytes(last);
        return out.toByteArray();
    }

    @Test
    void binaryFileBytesArePreservedAndFilenameIsNotAPath() throws Exception {
        byte[] bytes = {0, -1, 10, 13, -128};
        assertArrayEquals(bytes, PortraitUpload.read("multipart/form-data; boundary=\"test-boundary\"",
                new ByteArrayInputStream(multipart(bytes, "../../key.txt"))));
    }

    @Test
    void malformedAndMultiplePartsAreRejected() {
        for (String contentType : new String[]{"", "text/plain", "multipart/form-data", "multipart/form-data; boundary="}) {
            assertThrows(IllegalArgumentException.class,
                    () -> PortraitUpload.read(contentType, new ByteArrayInputStream(new byte[0])));
        }
        for (String body : new String[]{"", "--test-boundary\r\n", new String(multipart(new byte[0], ""),
                StandardCharsets.ISO_8859_1), new String(multipart("\r\n--test-boundary\r\nextra".getBytes(), "x.png"),
                StandardCharsets.ISO_8859_1)}) {
            assertThrows(IllegalArgumentException.class, () -> PortraitUpload.read(
                    "multipart/form-data; boundary=test-boundary", new ByteArrayInputStream(body.getBytes())));
        }
        assertThrows(IllegalArgumentException.class, () -> PortraitUpload.read(
                "multipart/form-data; boundary=test-boundary", new ByteArrayInputStream(new byte[2_200_000])));
    }
}
