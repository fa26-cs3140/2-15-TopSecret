package org.managers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.model.*;
import java.nio.file.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class AccountConsistencyIntegrationTest {
    @TempDir Path directory;
    private Cipher cipher() {
        String key = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:";
        return new Cipher(new CipherKey(key + "\n" + key.substring(1) + key.charAt(0)));
    }
    @Test
    void failedFirstPasswordWriteLeavesBootstrapAvailableForRetry() {
        String url = "jdbc:sqlite:" + directory.resolve("db.sqlite");
        FileHandler failing = new FileHandler(directory.toString()) {
            @Override public boolean writeFileAtomically(String name, String value, boolean replace) { return false; }
        };
        var failed = new UserAccountManager(url, failing, cipher());
        assertThrows(IllegalStateException.class, () -> failed.createFirstUser("admin", "Secret1"));
        assertFalse(failed.hasUsers());
        var retry = new UserAccountManager(url, new FileHandler(directory.toString()), cipher());
        retry.createFirstUser("admin", "Secret1");
        assertTrue(retry.verifyLogin("admin", "Secret1"));
    }
    @Test
    void separateStoresCannotInsertCaseDuplicateAccounts() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("db.sqlite");
        var first = new SqliteUserAccountStore(url);
        var second = new SqliteUserAccountStore(url);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> first.addUser(new UserAccount("Ghost", false)));
            var b = workers.submit(() -> second.addUser(new UserAccount("ghost", false)));
            assertNotEquals(a.get(), b.get());
        }
        assertEquals(1, first.getUsers().size());
    }
    @Test
    void credentialCleanupIsIdempotentAndReportsAnUndeletableDirectory() throws Exception {
        var files = new FileHandler(directory.toString());
        Files.writeString(directory.resolve("partial.cip"), "partial");
        assertTrue(files.deleteFile("partial.cip"));
        assertTrue(files.deleteFile("partial.cip"));
        Files.createDirectories(directory.resolve("nonempty"));
        Files.writeString(directory.resolve("nonempty/child"), "data");
        assertFalse(files.deleteFile("nonempty"));
    }
    @Test
    void simultaneousInitialLoginsPublishExactlyOnePassword() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("pending.db");
        var owner = new UserAccountManager(url, new FileHandler(directory.toString()), cipher());
        owner.createFirstUser("Admin", "AdminSecret1");
        owner.createUser("Ghost", false);
        var gate = new CyclicBarrier(2);
        FileHandler racing = new FileHandler(directory.toString()) {
            @Override public boolean writeFileAtomically(String name, String value, boolean replace) {
                try { gate.await(5, TimeUnit.SECONDS); }
                catch (Exception failure) { throw new AssertionError(failure); }
                return super.writeFileAtomically(name, value, replace);
            }
        };
        var first = new UserAccountManager(url, racing, cipher());
        var second = new UserAccountManager(url, racing, cipher());
        try (var workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> first.setInitialPassword("Ghost", "FirstSecret1"));
            var b = workers.submit(() -> second.setInitialPassword("Ghost", "SecondSecret2"));
            boolean firstWon = a.get(10, TimeUnit.SECONDS);
            assertNotEquals(firstWon, b.get(10, TimeUnit.SECONDS));
            assertTrue(owner.verifyLogin("Ghost", firstWon ? "FirstSecret1" : "SecondSecret2"));
            assertFalse(owner.verifyLogin("Ghost", firstWon ? "SecondSecret2" : "FirstSecret1"));
        }
        assertTrue(owner.verifyLogin("Admin", "AdminSecret1"));
        assertTrue(new FileHandler(directory.toString()).getAvailableFiles().stream()
                .noneMatch(name -> name.endsWith(".tmp")));
    }

    @Test
    void concurrentBootstrapCreatesOneAdminAndDoesNotDeleteTheWinningCredential() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("bootstrap.db");
        var gate = new CyclicBarrier(2);
        FileHandler racing = new FileHandler(directory.toString()) {
            @Override public boolean writeFileAtomically(String name, String value, boolean replace) {
                try { gate.await(5, TimeUnit.SECONDS); }
                catch (Exception failure) { throw new AssertionError(failure); }
                return super.writeFileAtomically(name, value, replace);
            }
        };
        var first = new UserAccountManager(url, racing, cipher());
        var second = new UserAccountManager(url, racing, cipher());
        try (var workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> {
                try { first.createFirstUser("AdminOne", "FirstSecret1"); return true; }
                catch (IllegalStateException exists) { return false; }
            });
            var b = workers.submit(() -> {
                try { second.createFirstUser("AdminTwo", "SecondSecret2"); return true; }
                catch (IllegalStateException exists) { return false; }
            });
            boolean firstWon = a.get(10, TimeUnit.SECONDS);
            assertNotEquals(firstWon, b.get(10, TimeUnit.SECONDS));
            assertEquals(1, first.getUsers().size());
            assertTrue(first.getUsers().getFirst().isAdmin());
            assertTrue(first.verifyLogin(firstWon ? "AdminOne" : "AdminTwo",
                    firstWon ? "FirstSecret1" : "SecondSecret2"));
        }
        assertEquals(1, new FileHandler(directory.toString()).getAvailableFiles().stream()
                .filter(name -> name.startsWith("credentials-") && name.endsWith(".cip")).count());
    }

    @Test
    void bootstrapFailureCannotDeleteAnExistingCredentialFile() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("orphan.db");
        var path = directory.resolve("credentials-41646d696e.cip");
        Files.writeString(path, "existing bytes");
        var accounts = new UserAccountManager(url, new FileHandler(directory.toString()), cipher());
        assertThrows(IllegalStateException.class, () -> accounts.createFirstUser("Admin", "OtherSecret1"));
        assertEquals("existing bytes", Files.readString(path));
        assertFalse(accounts.hasUsers());
    }

    @Test
    void longValidUsernamesKeepSeparatePasswordsWithoutExceedingFilenameLimits() {
        String url = "jdbc:sqlite:" + directory.resolve("long.db");
        var accounts = new UserAccountManager(url, new FileHandler(directory.toString()), cipher());
        String first = "A".repeat(300);
        String second = "B".repeat(300);
        accounts.createFirstUser(first, " FirstSecret1 ");
        accounts.createUser(second, false);
        assertTrue(accounts.setInitialPassword(second, "SecondSecret2"));
        assertTrue(accounts.verifyLogin(first, " FirstSecret1 "));
        assertFalse(accounts.verifyLogin(first, "FirstSecret1"));
        assertTrue(accounts.verifyLogin(second, "SecondSecret2"));
        assertFalse(accounts.verifyLogin(second, " FirstSecret1 "));
        assertEquals(2, new FileHandler(directory.toString()).getAvailableFiles().stream()
                .filter(name -> name.startsWith("credentials-sha256-") && name.endsWith(".cip")).count());
    }

}
