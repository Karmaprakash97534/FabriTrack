package in.fabritrack.scanning;

import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.DataOutputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class ClamAvInstreamScannerTest {
    @Test
    void acceptsOnlyExplicitCleanResponse() throws Exception {
        assertEquals(ScanVerdict.CLEAN, scanWithReply("stream: OK"));
    }

    @Test
    void reportsExplicitInfectedResponse() throws Exception {
        assertEquals(ScanVerdict.INFECTED, scanWithReply("stream: Eicar-Test-Signature FOUND"));
    }

    @Test
    void rejectsUnknownEngineResponse() throws Exception {
        assertThrows(IOException.class, () -> scanWithReply("stream: ERROR"));
    }

    @Test
    void rejectsInfectedResponseWithoutSignatureName() throws Exception {
        assertThrows(IOException.class, () -> scanWithReply("stream:  FOUND"));
    }

    @Test
    void rejectsResponseWithoutNullTerminator() throws Exception {
        assertThrows(IOException.class, () -> scanWithRawReply("stream: OK".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void rejectsOversizedEngineResponse() throws Exception {
        byte[] response = new byte[4097];
        java.util.Arrays.fill(response, (byte) 'A');
        response[response.length - 1] = 0;
        assertThrows(IOException.class, () -> scanWithRawReply(response));
    }

    @Test
    void rejectsDeclaredSizeAboveLimitBeforeConnecting() {
        ClamAvInstreamScanner scanner = new ClamAvInstreamScanner("127.0.0.1", 3310, 100, 100, 4);
        assertThrows(IOException.class, () -> scanner.scan(new ByteArrayInputStream(new byte[5]), 5));
    }

    @Test
    void rejectsStreamLongerThanDeclared() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<?> peer = executor.submit(() -> {
                try (Socket socket = server.accept()) {
                    socket.getInputStream().readNBytes(10);
                } catch (IOException ignored) { }
            });
            ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                    "127.0.0.1", server.getLocalPort(), 1000, 1000, 100);
            assertThrows(IOException.class,
                    () -> scanner.scan(new ByteArrayInputStream(new byte[8]), 4));
            peer.get();
            executor.shutdownNow();
        }
    }

    @Test
    void rejectsStreamShorterThanDeclared() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<?> peer = executor.submit(() -> {
                try (Socket socket = server.accept()) {
                    DataInputStream input = new DataInputStream(socket.getInputStream());
                    assertEquals("zINSTREAM" + (char) 0,
                            new String(input.readNBytes(10), StandardCharsets.US_ASCII));
                    int chunkSize = input.readInt();
                    assertEquals(2, chunkSize);
                    assertEquals(2, input.readNBytes(chunkSize).length);
                    assertThrows(EOFException.class, input::readInt);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
            ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                    "127.0.0.1", server.getLocalPort(), 1000, 1000, 100);
            try {
                assertThrows(EOFException.class,
                        () -> scanner.scan(new ByteArrayInputStream(new byte[] {1, 2}), 3));
                peer.get();
            } finally {
                executor.shutdownNow();
            }
        }
    }

    @Test
    void connectionFailurePropagatesWithoutReturningCleanVerdict() throws Exception {
        int unusedPort;
        try (ServerSocket server = new ServerSocket(0)) {
            unusedPort = server.getLocalPort();
        }
        ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                "127.0.0.1", unusedPort, 200, 200, 100);
        assertThrows(IOException.class,
                () -> scanner.scan(new ByteArrayInputStream(new byte[] {1}), 1));
    }

    @Test
    void rejectsScannerReadTimeoutWithoutReturningVerdict() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<?> peer = executor.submit(() -> {
                try (Socket socket = server.accept()) {
                    DataInputStream input = new DataInputStream(socket.getInputStream());
                    input.readNBytes(10);
                    int size = input.readInt();
                    input.readNBytes(size);
                    input.readInt();
                    // Deliberately withhold the ClamAV reply until the client read timeout fires.
                    Thread.sleep(500);
                } catch (Exception ignored) { }
            });
            ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                    "127.0.0.1", server.getLocalPort(), 1000, 100, 100);
            try {
                assertThrows(java.net.SocketTimeoutException.class,
                        () -> scanner.scan(new ByteArrayInputStream(new byte[] {1, 2, 3}), 3));
            } finally {
                peer.get();
                executor.shutdownNow();
            }
        }
    }

    @Test
    void handlesZeroLengthBulkReadsWithoutStalling() throws Exception {
        InputStream unusualStream = new InputStream() {
            private final byte[] bytes = new byte[] {1, 2, 3};
            private int position;

            @Override
            public int read() {
                return position < bytes.length ? bytes[position++] & 0xFF : -1;
            }

            @Override
            public int read(byte[] buffer, int offset, int length) {
                return 0;
            }
        };
        assertEquals(ScanVerdict.CLEAN, scanWithReply("stream: OK", unusualStream, 3));
    }

    @Test
    void rejectsNullContentStream() {
        ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                "127.0.0.1", 3310, 100, 100, 100);
        assertThrows(IllegalArgumentException.class, () -> scanner.scan(null, 1));
    }

    @Test
    void rejectsZeroLengthDocumentBeforeConnecting() {
        ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                "127.0.0.1", 3310, 100, 100, 100);
        assertThrows(IOException.class,
                () -> scanner.scan(new ByteArrayInputStream(new byte[0]), 0));
    }

    @Test
    void rejectsInvalidScannerConfiguration() {
        assertThrows(IllegalArgumentException.class,
                () -> new ClamAvInstreamScanner(" ", 3310, 100, 100, 100));
        assertThrows(IllegalArgumentException.class,
                () -> new ClamAvInstreamScanner("127.0.0.1", 0, 100, 100, 100));
        assertThrows(IllegalArgumentException.class,
                () -> new ClamAvInstreamScanner("127.0.0.1", 3310, 0, 100, 100));
    }

    private ScanVerdict scanWithRawReply(byte[] response) throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<?> peer = executor.submit(() -> {
                try (Socket socket = server.accept()) {
                    DataInputStream input = new DataInputStream(socket.getInputStream());
                    input.readNBytes(10);
                    int size = input.readInt();
                    input.readNBytes(size);
                    input.readInt();
                    socket.getOutputStream().write(response);
                    socket.getOutputStream().flush();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
            ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                    "127.0.0.1", server.getLocalPort(), 1000, 1000, 100);
            try {
                return scanner.scan(new ByteArrayInputStream(new byte[] {1, 2, 3}), 3);
            } finally {
                peer.get();
                executor.shutdownNow();
            }
        }
    }

    private ScanVerdict scanWithReply(String response) throws Exception {
        return scanWithReply(response, new ByteArrayInputStream(new byte[] {1, 2, 3}), 3);
    }

    private ScanVerdict scanWithReply(String response, InputStream content, long contentLength) throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<?> peer = executor.submit(() -> {
                try (Socket socket = server.accept()) {
                    DataInputStream input = new DataInputStream(socket.getInputStream());
                    byte[] command = input.readNBytes(10); // zINSTREAM + NUL
                    assertEquals("zINSTREAM" + (char) 0, new String(command, StandardCharsets.US_ASCII));
                    int size;
                    while ((size = input.readInt()) != 0) {
                        assertEquals(size, input.readNBytes(size).length);
                    }
                    DataOutputStream output = new DataOutputStream(socket.getOutputStream());
                    output.write((response + (char) 0).getBytes(StandardCharsets.UTF_8));
                    output.flush();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
            ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                    "127.0.0.1", server.getLocalPort(), 1000, 1000, 100);
            ScanVerdict verdict = scanner.scan(content, contentLength);
            peer.get();
            executor.shutdownNow();
            return verdict;
        }
    }
}
