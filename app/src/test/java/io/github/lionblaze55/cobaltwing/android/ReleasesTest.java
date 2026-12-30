package io.github.lionblaze55.cobaltwing.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import io.github.lionblaze55.cobaltwing.game.Update;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The updater against a small web server that stands in for GitHub. */
public class ReleasesTest {
    private ServerSocket server;
    private String base;
    private final Map<String, byte[]> files = new HashMap<>();
    private final byte[] apk = new byte[100000];

    @Before
    public void start() throws Exception {
        server = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
        base = "http://127.0.0.1:" + server.getLocalPort();
        new Thread(() -> {
                    while (!server.isClosed()) {
                        try (Socket s = server.accept()) {
                            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
                            String path = in.readLine().split(" ")[1];
                            for (String l = in.readLine(); l != null && !l.isEmpty(); ) l = in.readLine();
                            byte[] body = files.get(path);
                            String head = body == null
                                    ? "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n"
                                    : "HTTP/1.1 200 OK\r\nContent-Length: " + body.length + "\r\n";
                            ByteArrayOutputStream out = new ByteArrayOutputStream();
                            out.write((head + "Connection: close\r\n\r\n").getBytes());
                            if (body != null) out.write(body);
                            s.getOutputStream().write(out.toByteArray());
                        } catch (IOException e) {
                            /* Closed. */
                        }
                    }
                })
                .start();
        for (int i = 0; i < apk.length; i++) apk[i] = (byte) (i * 31);
        files.put(
                "/latest",
                ("{\"tag_name\":\"v1.10.0\",\"body\":\"- **New ship.** It is\\n"
                                + "  fast.\\n"
                                + "\\n"
                                + "**Install:** open it\",\"assets\":["
                                + "{\"name\":\"g.apk.sha256\",\"browser_download_url\":\"" + base + "/g.apk.sha256\"},"
                                + "{\"name\":\"g.apk\",\"browser_download_url\":\"" + base
                                + "/g.apk\",\"size\":100000}]}")
                        .getBytes());
        files.put("/g.apk", apk);
        StringBuilder sum = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(apk)) sum.append(String.format("%02x", b));
        files.put("/g.apk.sha256", (sum + "  g.apk\n").getBytes());
    }

    @After
    public void stop() throws Exception {
        server.close();
    }

    @Test
    public void findsAndDownloadsANewerRelease() throws Exception {
        Update u = new Update();
        Releases r = new Releases(base + "/latest");
        r.check("1.9.2", u);
        assertEquals(Update.State.AVAILABLE, u.state);
        assertEquals("1.10.0", u.version);
        assertEquals("- New ship. It is fast.", u.notes);
        File to = File.createTempFile("update", ".apk");
        r.download(to, u);
        assertEquals(1, u.progress, 0);
        org.junit.Assert.assertArrayEquals(apk, Files.readAllBytes(to.toPath()));
    }

    @Test
    public void theSameVersionIsCurrent() throws Exception {
        Update u = new Update();
        new Releases(base + "/latest").check("1.10.0", u);
        assertEquals(Update.State.CURRENT, u.state);
    }

    @Test
    public void refusesADownloadThatDoesNotMatchItsChecksum() throws Exception {
        files.put("/g.apk.sha256", "0000  g.apk\n".getBytes());
        Update u = new Update();
        Releases r = new Releases(base + "/latest");
        r.check("1.0.0", u);
        File to = File.createTempFile("update", ".apk");
        try {
            r.download(to, u);
            fail("accepted a bad download");
        } catch (IOException e) {
            assertFalse(to.exists());
        }
    }

    @Test
    public void comparesVersionsByNumber() {
        assertTrue(Update.isNewer("v1.10.0", "1.9.2"));
        assertTrue(Update.isNewer("1.0.1", "1.0"));
        assertFalse(Update.isNewer("0.8.0", "0.8.0"));
        assertFalse(Update.isNewer("0.7.9", "0.8.0"));
    }
}
