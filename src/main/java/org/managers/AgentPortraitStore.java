package org.managers;
import java.io.IOException;
import java.nio.file.Path;
/** Disk-only portrait persistence contract. */
public final class AgentPortraitStore {
    public static final int MAX_UPLOAD_BYTES = 2 * 1024 * 1024;
    public AgentPortraitStore(Path directory) { throw new UnsupportedOperationException(); }
    public boolean exists(int id) { throw new UnsupportedOperationException(); }
    public byte[] read(int id) throws IOException { throw new UnsupportedOperationException(); }
    public void save(int id, byte[] image) throws IOException { throw new UnsupportedOperationException(); }
}
