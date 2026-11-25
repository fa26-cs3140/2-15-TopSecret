package org.managers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@org.junit.jupiter.api.Disabled("Acceptance contract pending implementation")
class AgentPortraitStoreTest {
    @TempDir Path directory;

    @Test
    void portraitsRemainSeparateAndInvalidReplacementPreservesOldImage() throws Exception {
        var store = new AgentPortraitStore(directory);
        var buffer = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB), "png", buffer);
        store.save(1, buffer.toByteArray());
        byte[] saved = store.read(1);
        assertNotNull(saved);
        assertNull(store.read(2));
        store.save(2, buffer.toByteArray());
        assertArrayEquals(saved, store.read(1));
        assertNotNull(store.read(2));
        assertThrows(IllegalArgumentException.class, () -> store.save(1, new byte[]{1, 2, 3}));
        assertArrayEquals(saved, new AgentPortraitStore(directory).read(1));
    }

    @Test
    void validatesInputsFormatsDimensionsAndDiskFailures() throws Exception {
        assertThrows(NullPointerException.class, () -> new AgentPortraitStore(null));
        var store = new AgentPortraitStore(directory);
        assertFalse(store.exists(1));
        assertThrows(IllegalArgumentException.class, () -> store.read(0));
        assertThrows(IllegalArgumentException.class, () -> store.save(-1, new byte[0]));
        for (byte[] invalid : new byte[][]{null, new byte[0], new byte[2_100_000], new byte[]{-119,80,78,71,13,10,26,10}}) {
            assertThrows(IllegalArgumentException.class, () -> store.save(1, invalid));
        }
        for (String format : new String[]{"png", "jpg", "gif"}) {
            var buffer = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(3, 4, BufferedImage.TYPE_INT_RGB), format, buffer);
            if (format.equals("gif")) {
                assertThrows(IllegalArgumentException.class, () -> store.save(1, buffer.toByteArray()));
            } else {
                store.save(1, buffer.toByteArray());
                assertEquals(4, ImageIO.read(new java.io.ByteArrayInputStream(store.read(1))).getHeight());
            }
        }
        for (int[] size : new int[][]{{4097, 1}, {2001, 2001}}) {
            var buffer = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB), "png", buffer);
            assertThrows(IllegalArgumentException.class, () -> store.save(1, buffer.toByteArray()));
        }
        Path blocked = directory.resolve("not-a-directory");
        java.nio.file.Files.writeString(blocked, "Keep this");
        var buffer = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", buffer);
        assertThrows(java.io.IOException.class, () -> new AgentPortraitStore(blocked).save(1, buffer.toByteArray()));
        assertEquals("Keep this", java.nio.file.Files.readString(blocked));
    }
}
