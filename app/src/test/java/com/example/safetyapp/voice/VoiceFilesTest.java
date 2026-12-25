package com.example.safetyapp.voice;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Loads a small voice file from a server on this computer. */
public class VoiceFilesTest {

    private static final String NAME = "voice-1";

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final byte[] encoder = new byte[300_000];
    private final List<Integer> percents = Collections.synchronizedList(new ArrayList<>());
    private final List<String> ranges = Collections.synchronizedList(new ArrayList<>());
    private byte[] zip;
    private String sha256;
    private ServerSocket server;
    /** The server hangs up after so many bytes, as often as given here. */
    private final List<Integer> hangUps = Collections.synchronizedList(new ArrayList<>());
    private boolean canContinue = true;
    private int answer = 200;

    @Before
    public void setUp() throws Exception {
        new Random(1).nextBytes(encoder);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bytes)) {
            out.putNextEntry(new ZipEntry("encoder.onnx"));
            out.write(encoder);
            out.putNextEntry(new ZipEntry("../../tokens.txt"));
            out.write("a 1".getBytes());
        }
        zip = bytes.toByteArray();
        StringBuilder text = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(zip)) text.append(String.format("%02x", b));
        sha256 = text.toString();
        server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread thread = new Thread(this::serve);
        thread.setDaemon(true);
        thread.start();
    }

    @After
    public void stop() throws IOException {
        server.close();
    }

    @Test
    public void loadsChecksAndUnpacks() throws Exception {
        load(sha256);
        File voice = new File(folder.getRoot(), NAME);
        assertArrayEquals(encoder, Files.readAllBytes(new File(voice, "encoder.onnx").toPath()));
        assertTrue(new File(voice, "tokens.txt").exists()); // Never outside of the folder.
        assertEquals(Collections.singletonList(NAME), Arrays.asList(folder.getRoot().list()));
        assertEquals(100, (int) percents.get(percents.size() - 1));
        assertEquals(Collections.singletonList("none"), ranges);
    }

    @Test
    public void goesOnAfterABrokenConnection() throws Exception {
        hangUps.add(100_000);
        hangUps.add(50_000);
        load(sha256);
        assertTrue(new File(folder.getRoot(), NAME).isDirectory());
        assertEquals(Arrays.asList("none", "bytes=100000-", "bytes=150000-"), ranges);
    }

    @Test
    public void goesOnInTheNextAttempt() throws Exception {
        Files.write(new File(folder.getRoot(), NAME + ".zip").toPath(), Arrays.copyOf(zip, 123_456));
        load(sha256);
        assertEquals(Collections.singletonList("bytes=123456-"), ranges);
        assertTrue(new File(folder.getRoot(), NAME).isDirectory());
    }

    @Test
    public void startsAgainIfTheServerCannotContinue() throws Exception {
        canContinue = false;
        hangUps.add(100_000);
        load(sha256);
        assertTrue(new File(folder.getRoot(), NAME).isDirectory());
    }

    @Test
    public void refusesAFileThatIsNotTheRightOne() {
        assertThrows(IOException.class, () -> load(sha256.replace('a', 'b')));
        assertEquals(0, folder.getRoot().list().length); // The next attempt starts anew.
    }

    @Test
    public void givesUpWhenNothingArrives() {
        answer = 404;
        assertThrows(IOException.class, () -> load(sha256));
        assertEquals(4, ranges.size());
        assertFalse(new File(folder.getRoot(), NAME).exists());
    }

    @Test
    public void saysWhenThereIsNoRoom() {
        assertThrows(VoiceFiles.NoSpaceException.class, () -> VoiceFiles.load("http://localhost/",
                folder.getRoot(), NAME, Long.MAX_VALUE / 4, sha256, percents::add));
    }

    @Test
    public void canBeCancelled() throws Exception {
        Thread loader = Thread.currentThread();
        assertThrows(IOException.class, () -> VoiceFiles.load(place(), folder.getRoot(), NAME, zip.length, sha256,
                percent -> loader.interrupt()));
        assertTrue(Thread.interrupted());
        assertEquals(1, ranges.size());
        assertTrue(new File(folder.getRoot(), NAME + ".zip").length() > 0); // Kept for the next attempt.
    }

    private void load(String expected) throws IOException {
        VoiceFiles.load(place(), folder.getRoot(), NAME, zip.length, expected, percents::add);
    }

    private String place() {
        return "http://127.0.0.1:" + server.getLocalPort() + "/files/";
    }

    private void serve() {
        while (!server.isClosed()) {
            try (Socket socket = server.accept()) {
                answer(socket);
            } catch (IOException e) {
                // The client has gone, or the test is over.
            }
        }
    }

    private void answer(Socket socket) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        assertEquals("GET /files/" + NAME + ".zip HTTP/1.1", in.readLine());
        String range = "none";
        for (String line; !(line = in.readLine()).isEmpty(); ) {
            if (line.startsWith("Range: ")) range = line.substring(7);
        }
        ranges.add(range);
        int from = range.equals("none") || !canContinue ? 0 : Integer.parseInt(range.replaceAll("\\D", ""));
        int end = hangUps.isEmpty() ? zip.length : from + hangUps.remove(0);
        String status = answer != 200 ? answer + " No" : from > 0 ? "206 Partial Content" : "200 OK";
        OutputStream out = socket.getOutputStream();
        out.write(("HTTP/1.1 " + status + "\r\nContent-Length: " + (answer == 200 ? zip.length - from : 0)
                + "\r\nConnection: close\r\n\r\n").getBytes());
        if (answer == 200) out.write(zip, from, end - from);
        out.flush();
    }
}
