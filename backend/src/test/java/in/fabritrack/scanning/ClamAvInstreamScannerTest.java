package in.fabritrack.scanning;

import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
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

    private ScanVerdict scanWithReply(String response) throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<?> peer = executor.submit(() -> {
                try (Socket socket = server.accept()) {
                    DataInputStream input = new DataInputStream(socket.getInputStream());
                    byte[] command = input.readNBytes(10); // zINSTREAM + NUL
                    assertEquals("zINSTREAM" + (char) 0, new String(command, StandardCharsets.US_ASCII));
                    int size = input.readInt();
                    input.readNBytes(size);
                    assertEquals(0, input.readInt());
                    DataOutputStream output = new DataOutputStream(socket.getOutputStream());
                    output.write((response + (char) 0).getBytes(StandardCharsets.UTF_8));
                    output.flush();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
            ClamAvInstreamScanner scanner = new ClamAvInstreamScanner(
                    "127.0.0.1", server.getLocalPort(), 1000, 1000, 100);
            ScanVerdict verdict = scanner.scan(new ByteArrayInputStream(new byte[] {1, 2, 3}), 3);
            peer.get();
            executor.shutdownNow();
            return verdict;
        }
    }
}
