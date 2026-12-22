package dev.cmwang.mibandpulse;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Crash-recovery backup for the one-time plaintext-to-SQLCipher database conversion.
 *
 * The snapshot lives under noBackupFilesDir: it is private to this app and excluded
 * from Android cloud backup/device transfer. It is retained until JS verifies that
 * the encrypted database opens and passes integrity/schema/data-count checks.
 */
@CapacitorPlugin(name = "MiDatabaseBackup")
public class MiDatabaseBackupPlugin extends Plugin {
    private static final String DATABASE_FILE_NAME = "miband_pulseSQLite.db";
    private static final String BACKUP_DIR_NAME = "miband-pulse-sqlite-migration";
    private static final String STAGING_DIR_NAME = "miband-pulse-sqlite-migration.tmp";
    private static final String[] SIDECAR_SUFFIXES = {"", "-wal", "-shm", "-journal"};
    private static final String COMPLETE_MARKER = "complete";

    private File getDatabaseFile() {
        return getContext().getDatabasePath(DATABASE_FILE_NAME);
    }

    private File getBackupDir() {
        return new File(getContext().getNoBackupFilesDir(), BACKUP_DIR_NAME);
    }

    private boolean isCompleteBackup() {
        File dir = getBackupDir();
        return new File(dir, COMPLETE_MARKER).isFile() &&
            new File(dir, "database").isFile();
    }

    private static void copyFile(File source, File destination) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Unable to create private migration directory");
        }
        try (InputStream input = new FileInputStream(source);
             FileOutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[32 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            output.flush();
            output.getFD().sync();
        }
    }

    private static boolean deleteRecursively(File file) {
        if (file == null || !file.exists()) return true;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!deleteRecursively(child)) return false;
                }
            }
        }
        return file.delete() || !file.exists();
    }

    private static void writeCompleteMarker(File dir) throws IOException {
        File marker = new File(dir, COMPLETE_MARKER);
        try (FileOutputStream output = new FileOutputStream(marker)) {
            output.write("v1\n".getBytes("UTF-8"));
            output.flush();
            output.getFD().sync();
        }
    }

    private static File backupEntry(File dir, String suffix) {
        return new File(dir, "database" + suffix);
    }

    private static File liveEntry(File database, String suffix) {
        return new File(database.getParentFile(), database.getName() + suffix);
    }

    private void resolveValue(PluginCall call, boolean value, boolean reused) {
        JSObject result = new JSObject();
        result.put("value", value);
        result.put("reused", reused);
        call.resolve(result);
    }

    @PluginMethod
    public synchronized void hasBackup(PluginCall call) {
        resolveValue(call, isCompleteBackup(), false);
    }

    /**
     * Snapshot the closed plaintext database and its possible journal sidecars.
     * An existing complete backup is never overwritten by a later/possibly damaged DB.
     */
    @PluginMethod
    public synchronized void createBackup(PluginCall call) {
        if (isCompleteBackup()) {
            resolveValue(call, true, true);
            return;
        }

        File database = getDatabaseFile();
        if (!database.isFile()) {
            call.reject("The existing health database was not found; migration backup refused.");
            return;
        }

        File staging = new File(getContext().getNoBackupFilesDir(), STAGING_DIR_NAME);
        File backup = getBackupDir();
        try {
            if (!deleteRecursively(staging)) {
                throw new IOException("Unable to clear incomplete migration staging data");
            }
            if (!staging.mkdirs() && !staging.isDirectory()) {
                throw new IOException("Unable to create migration staging directory");
            }

            for (String suffix : SIDECAR_SUFFIXES) {
                File source = liveEntry(database, suffix);
                if (source.isFile()) {
                    copyFile(source, backupEntry(staging, suffix));
                }
            }

            if (!backupEntry(staging, "").isFile()) {
                throw new IOException("Migration snapshot did not contain the database file");
            }
            writeCompleteMarker(staging);

            if (!deleteRecursively(backup)) {
                throw new IOException("Unable to replace incomplete migration backup");
            }
            if (!staging.renameTo(backup)) {
                throw new IOException("Unable to finalize migration backup");
            }
            resolveValue(call, true, false);
        } catch (Exception error) {
            deleteRecursively(staging);
            call.reject("Database migration backup failed: " + error.getMessage(), error);
        }
    }

    /**
     * Restore a complete snapshot. The snapshot remains available so interrupted
     * restores can safely be retried on the next process start.
     */
    @PluginMethod
    public synchronized void restoreBackup(PluginCall call) {
        if (!isCompleteBackup()) {
            call.reject("No complete database migration backup is available.");
            return;
        }

        File database = getDatabaseFile();
        File backup = getBackupDir();
        File[] stagedFiles = new File[SIDECAR_SUFFIXES.length];
        try {
            File parent = database.getParentFile();
            if (parent == null || (!parent.exists() && !parent.mkdirs())) {
                throw new IOException("Unable to access the app database directory");
            }

            // Stage every available snapshot file before touching the live database.
            for (int i = 0; i < SIDECAR_SUFFIXES.length; i++) {
                String suffix = SIDECAR_SUFFIXES[i];
                File source = backupEntry(backup, suffix);
                File target = liveEntry(database, suffix);
                File staged = new File(parent, target.getName() + ".privacy-restore");
                if (staged.exists() && !staged.delete()) {
                    throw new IOException("Unable to clear a previous restore staging file");
                }
                if (source.isFile()) {
                    copyFile(source, staged);
                    stagedFiles[i] = staged;
                }
            }

            // Replace the live DB and remove stale WAL/SHM/journal files not in the snapshot.
            for (int i = 0; i < SIDECAR_SUFFIXES.length; i++) {
                String suffix = SIDECAR_SUFFIXES[i];
                File target = liveEntry(database, suffix);
                if (target.exists() && !target.delete()) {
                    throw new IOException("Unable to replace the current database files");
                }
                File staged = stagedFiles[i];
                if (staged != null && !staged.renameTo(target)) {
                    throw new IOException("Unable to restore a database snapshot file");
                }
            }

            if (!getDatabaseFile().isFile()) {
                throw new IOException("Database file is missing after restore");
            }
            resolveValue(call, true, false);
        } catch (Exception error) {
            call.reject("Database migration restore failed: " + error.getMessage(), error);
        }
    }

    @PluginMethod
    public synchronized void deleteBackup(PluginCall call) {
        File backup = getBackupDir();
        File staging = new File(getContext().getNoBackupFilesDir(), STAGING_DIR_NAME);
        if (!deleteRecursively(backup) || !deleteRecursively(staging)) {
            call.reject("Unable to remove the temporary database migration backup.");
            return;
        }
        resolveValue(call, true, false);
    }
}
