package org.managers;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/** Validated portraits live on disk, keyed only by existing agent identifiers. */
public final class AgentPortraitStore {
    public static final int MAX_UPLOAD_BYTES = 2 * 1024 * 1024;
    private final Path directory;

    public AgentPortraitStore(Path directory) {
        this.directory = Objects.requireNonNull(directory).toAbsolutePath().normalize();
    }

    public boolean exists(int agentId) {
        return Files.isRegularFile(path(agentId), LinkOption.NOFOLLOW_LINKS);
    }

    public byte[] read(int agentId) throws IOException {
        return exists(agentId) ? Files.readAllBytes(path(agentId)) : null;
    }

    public void save(int agentId, byte[] uploadedImage) throws IOException {
        Path target = path(agentId);
        BufferedImage image = decode(uploadedImage);
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "portrait-", ".tmp");
        try {
            if (!ImageIO.write(image, "png", temporary.toFile())) {
                throw new IOException("PNG image writer is unavailable.");
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private Path path(int agentId) {
        if (agentId <= 0) {
            throw new IllegalArgumentException("Agent ID must be positive.");
        }
        return directory.resolve(agentId + ".png");
    }

    private static BufferedImage decode(byte[] uploaded) {
        if (uploaded == null || uploaded.length == 0 || uploaded.length > MAX_UPLOAD_BYTES) {
            throw new IllegalArgumentException("Choose a PNG or JPEG image no larger than 2 MiB.");
        }
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(uploaded))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("The file is not a valid PNG or JPEG image.");
            }
            var reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("png") && !format.equalsIgnoreCase("jpeg")) {
                    throw new IllegalArgumentException("Only PNG and JPEG images are supported.");
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 4096 || height > 4096
                        || (long) width * height > 4_000_000) {
                    throw new IllegalArgumentException("Portraits must have at most 4 million pixels and 4096 pixels per side.");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException invalid) {
            throw new IllegalArgumentException("Unable to decode this image.", invalid);
        }
    }
}
