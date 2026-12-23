package dev.cmwang.mibandpulse;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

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
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Crash-recovery backup for the one-time plaintext-to-SQLCipher conversion.
 *
 * Snapshot files are AES-256-GCM encrypted with a separate Android Keystore key.
 * The encrypted snapshot lives under noBackupFilesDir and is excluded from Android
 * cloud backup/device transfer. It is retained until JS verifies the SQLCipher DB.
 */
@CapacitorPlugin(name = "MiDatabaseBackup")
public class MiDatabaseBackupPlugin extends Plugin {
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "miband_pulse_migration_backup_aes256_gcm_v1";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_LEN = 12;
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
            new File(dir, backupFileName("")).isFile();
    }

    private static String backupFileName(String suffix) {
        return "database" + suffix + ".enc";
    }

    private static File backupEntry(File dir, String suffix) {
        return new File(dir, backupFileName(suffix));
    }

    private static File liveEntry(File database, String suffix) {
        return new File(database.getParentFile(), database.getName() + suffix);
    }

    private SecretKey getOrCreateBackupKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            java.security.Key key = keyStore.getKey(KEY_ALIAS, null);
            if (key instanceof SecretKey) return (SecretKey) key;
            throw new IOException("The database migration backup key is unavailable");
        }

        KeyGenerator keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        );
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build();
        keyGenerator.init(spec);
        return keyGenerator.generateKey();
    }

    private static void writeCipherBytes(FileOutputStream output, byte[] bytes) throws IOException {
        if (bytes != null && bytes.length > 0) output.write(bytes);
    }

    private void encryptFile(File source, File destination) throws Exception {
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Unable to create private migration directory");
        }

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateBackupKey());
        byte[] iv = cipher.getIV();
        if (iv == null || iv.length != GCM_IV_LEN) {
            throw new IOException("Unexpected AES-GCM initialization vector length");
        }

        try (InputStream input = new FileInputStream(source);
             FileOutputStream output = new FileOutputStream(destination)) {
            output.write(iv.length);
            output.write(iv);
            byte[] buffer = new byte[32 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                writeCipherBytes(output, cipher.update(buffer, 0, read));
            }
            writeCipherBytes(output, cipher.doFinal());
            output.flush();
            output.getFD().sync();
        }
    }

    private void decryptFile(File source, File destination) throws Exception {
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Unable to create database restore staging directory");
        }

        try (InputStream input = new FileInputStream(source);
             FileOutputStream output = new FileOutputStream(destination)) {
            int ivLength = input.read();
            if (ivLength != GCM_IV_LEN) {
                throw new IOException("Invalid encrypted migration snapshot header");
            }
            byte[] iv = new byte[ivLength];
            int offset = 0;
            while (offset < iv.length) {
                int read = input.read(iv, offset, iv.length - offset);
                if (read < 0) throw new IOException("Truncated encrypted migration snapshot");
                offset += read;
            }

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateBackupKey(),
                new GCMParameterSpec(GCM_TAG_BITS, iv)
            );

            byte[] buffer = new byte[32 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                writeCipherBytes(output, cipher.update(buffer, 0, read));
            }
            // GCM authentication is verified by doFinal(); a bad snapshot never gets promoted.
            writeCipherBytes(output, cipher.doFinal());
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
            output.write("v2\n".getBytes("UTF-8"));
            output.flush();
            output.getFD().sync();
        }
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

    /** Snapshot the closed database and journal sidecars using authenticated encryption. */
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
                    encryptFile(source, backupEntry(staging, suffix));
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
     * Restore a complete authenticated snapshot. The source snapshot remains available
     * so interrupted restores can safely be retried on the next process start.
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

            // Decrypt and authenticate all snapshot files before touching the live database.
            for (int i = 0; i < SIDECAR_SUFFIXES.length; i++) {
                String suffix = SIDECAR_SUFFIXES[i];
                File source = backupEntry(backup, suffix);
                File target = liveEntry(database, suffix);
                File staged = new File(parent, target.getName() + ".privacy-restore");
                if (staged.exists() && !staged.delete()) {
                    throw new IOException("Unable to clear a previous restore staging file");
                }
                if (source.isFile()) {
                    // Register the staging path before decryption so a failed GCM tag
                    // check can still remove any partially written plaintext.
                    stagedFiles[i] = staged;
                    decryptFile(source, staged);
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
            boolean stagingCleaned = true;
            for (File staged : stagedFiles) {
                if (staged != null && !deleteRecursively(staged)) {
                    stagingCleaned = false;
                }
            }
            String message = "Database migration restore failed: " + error.getMessage();
            if (!stagingCleaned) {
                message += " One or more temporary restore files could not be removed.";
            }
            call.reject(message, error);
        }
    }

    private void deleteBackupEncryptionKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            keyStore.deleteEntry(KEY_ALIAS);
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
        try {
            // Once all encrypted snapshots are gone, remove their dedicated Keystore key too.
            // A later migration will generate a fresh, independent key.
            deleteBackupEncryptionKey();
            resolveValue(call, true, false);
        } catch (Exception error) {
            call.reject("Unable to remove the migration backup encryption key.", error);
        }
    }
}
