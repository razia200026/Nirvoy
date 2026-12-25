package com.example.safetyapp.voice;

import android.annotation.SuppressLint;
import android.content.Context;

import androidx.annotation.VisibleForTesting;

import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * The files the engine needs to understand a language. They are loaded from the internet, once and only
 * if the user turns Voice SOS on: inside the app, they would make it many times as big for everyone.
 */
final class VoiceFiles {

    interface Progress {
        void onPercent(int percent);
    }

    static final class NoSpaceException extends IOException {
    }

    @VisibleForTesting
    static String place = "https://github.com/humayun2000444/Nirvoy/releases/download/voice-files-1/";

    private static final int TIMEOUT_MS = 20_000;
    /** In a row, without anything new. A mobile connection can break many times during one file. */
    private static final int MAX_FAILURES = 4;
    private static final int PAUSE_MS = 2_000;

    private VoiceFiles() {
    }

    static File folder(Context context, CallLanguage language) {
        return new File(home(context), language.file);
    }

    static boolean isReady(Context context, CallLanguage language) {
        return folder(context, language).isDirectory();
    }

    /** What to listen for. This is part of the app, but the engine can only read files. */
    static File calls(Context context, CallLanguage language) throws IOException {
        File file = new File(home(context), "calls.txt");
        try (InputStream in = context.getAssets().open(language.calls); OutputStream out = new FileOutputStream(file)) {
            copy(in, out);
        }
        return file;
    }

    static void load(Context context, CallLanguage language, Progress progress) throws IOException {
        load(place, home(context), language.file, language.bytes, language.sha256, progress);
    }

    /** Goes on where it was interrupted the last time. The folder only appears when everything in it is complete. */
    @SuppressLint("UsableSpace") // Android could free some more, but a phone this full has other problems.
    static void load(String place, File home, String name, long bytes, String sha256, Progress progress)
            throws IOException {
        File zip = new File(home, name + ".zip");
        // The packed file, and everything unpacked while the packed one is still there.
        if (home.getUsableSpace() < 3 * bytes - zip.length()) throw new NoSpaceException();
        download(new URL(place + zip.getName()), zip, bytes, progress);
        if (!sha256.equals(sha256(zip))) {
            delete(zip); // The next attempt starts anew.
            throw new IOException("Not the right file");
        }
        File unpacked = new File(home, name + ".new");
        delete(unpacked);
        unpack(zip, unpacked);
        if (!unpacked.renameTo(new File(home, name))) throw new IOException("Cannot rename " + unpacked);
        delete(zip);
    }

    private static void download(URL url, File file, long bytes, Progress progress) throws IOException {
        if (file.length() > bytes) delete(file);
        for (int failures = 0; file.length() < bytes; ) {
            long before = file.length();
            try {
                continueDownload(url, file, bytes, progress);
            } catch (InterruptedIOException e) {
                if (Thread.currentThread().isInterrupted()) throw e;
                failures = failuresAfter(failures, before, file, e); // Only a timeout.
            } catch (IOException e) {
                failures = failuresAfter(failures, before, file, e);
            }
        }
    }

    private static int failuresAfter(int failures, long before, File file, IOException e) throws IOException {
        int now = file.length() > before ? 1 : failures + 1;
        if (now == MAX_FAILURES) throw e;
        try {
            Thread.sleep(PAUSE_MS);
        } catch (InterruptedException interrupted) {
            throw interrupted();
        }
        return now;
    }

    private static void continueDownload(URL url, File file, long bytes, Progress progress) throws IOException {
        long done = file.length();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("User-Agent", "Nirvoy"); // Android would name the model of the phone.
            connection.setRequestProperty("Accept-Encoding", "identity");
            if (done > 0) connection.setRequestProperty("Range", "bytes=" + done + "-");
            int answer = connection.getResponseCode();
            boolean goesOn = answer == HttpURLConnection.HTTP_PARTIAL;
            if (!goesOn && answer != HttpURLConnection.HTTP_OK) throw new IOException("The server says " + answer);
            if (!goesOn) done = 0;
            try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(file, goesOn)) {
                byte[] buffer = new byte[32 * 1024];
                for (int count; (count = in.read(buffer)) != -1; ) {
                    if (Thread.currentThread().isInterrupted()) throw interrupted();
                    out.write(buffer, 0, count);
                    done += count;
                    progress.onPercent((int) Math.min(100, done * 100 / bytes));
                }
            }
        } finally {
            connection.disconnect();
        }
        if (done < bytes) throw new EOFException("The connection has ended too early");
    }

    private static InterruptedIOException interrupted() {
        Thread.currentThread().interrupt();
        return new InterruptedIOException();
    }

    private static void unpack(File zip, File folder) throws IOException {
        if (!folder.mkdirs()) throw new IOException("Cannot create " + folder);
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip))) {
            for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
                String name = new File(entry.getName()).getName(); // Never outside of the folder.
                try (OutputStream out = new FileOutputStream(new File(folder, name))) {
                    copy(in, out);
                }
            }
        }
    }

    private static String sha256(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[32 * 1024];
            for (int count; (count = in.read(buffer)) != -1; ) digest.update(buffer, 0, count);
            StringBuilder text = new StringBuilder();
            for (byte b : digest.digest()) text.append(String.format(Locale.ROOT, "%02x", b));
            return text.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // Every Android phone has it.
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[32 * 1024];
        for (int count; (count = in.read(buffer)) != -1; ) out.write(buffer, 0, count);
    }

    private static void delete(File file) throws IOException {
        File[] content = file.listFiles();
        if (content != null) for (File child : content) delete(child);
        if (file.exists() && !file.delete()) throw new IOException("Cannot delete " + file);
    }

    /** These files are not worth a place in the user's backup. */
    private static File home(Context context) {
        File home = new File(context.getNoBackupFilesDir(), "voice");
        home.mkdirs();
        return home;
    }
}
