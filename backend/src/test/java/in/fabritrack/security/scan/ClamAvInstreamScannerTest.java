package in.fabritrack.security.scan;

import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ClamAvInstreamScannerTest {

    @Test
    void returnsCleanOnlyForExplicitClamAvOkResponse() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread responder = respond(server, "stream: OK");
            ClamAvInstreamScanner scanner = scanner(server);
            assertEquals(VirusScanResult.CLEAN,
                    scanner.scan(new java.io.ByteArrayInputStream(new byte[] {1, 2, 3}), 10));
            responder.join(2000);
            assertFalse(responder.isAlive());
        }
    }

    @Test
    void returnsInfectedForFoundResponse() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread responder = respond(server, "stream: Eicar-Test-Signature FOUND");
            ClamAvInstreamScanner scanner = scanner(server);
            assertEquals(VirusScanResult.INFECTED,
                    scanner.scan(new java.io.ByteArrayInputStream(new byte[] {1}), 10));
            responder.join(2000);
            assertFalse(responder.isAlive());
        }
    }

    @Test
    void rejectsUnknownScannerResponseInsteadOfFailingOpen() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread responder = respond(server, "stream: ERROR");
            ClamAvInstreamScanner scanner = scanner(server);
            assertThrows(IOException.class,
                    () -> scanner.scan(new java.io.ByteArrayInputStream(new byte[] {1}), 10));
            responder.join(2000);
            assertFalse(responder.isAlive());
        }
    }

    @Test
    void rejectsContentAboveConfiguredLimit() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread responder = new Thread(() -> {
                try (Socket ignored = server.accept()) {
                    // Client must close without sending the terminal zero-length chunk.
                } catch (IOException ignored) { }
            });
            responder.start();
            ClamAvInstreamScanner scanner = scanner(server);
            assertThrows(IOException.class,
                    () -> scanner.scan(new java.io.ByteArrayInputStream(new byte[11]), 10));
            responder.join(2000);
            assertFalse(responder.isAlive());
        }
    }

    private ClamAvInstreamScanner scanner(ServerSocket server) {
        return new ClamAvInstreamScanner("127.0.0.1", server.getLocalPort(), 1000, 1000);
    }

    private Thread respond(ServerSocket server, String response) {
        Thread thread = new Thread(() -> {
            try (Socket socket = server.accept();
                 DataInputStream input = new DataInputStream(socket.getInputStream());
                 DataOutputStream output = new DataOutputStream(socket.getOutputStream())) {
                byte[] command = new byte[("zINSTREAM" + (char) 0).length()];
                input.readFully(command);
                assertEquals("zINSTREAM" + (char) 0, new String(command, StandardCharsets.US_ASCII));
                while (true) {
                    int length = input.readInt();
                    if (length == 0) break;
                    input.skipNBytes(length);
                }
                output.write(response.getBytes(StandardCharsets.US_ASCII));
                output.writeByte(0);
                output.flush();
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        });
        thread.start();
        return thread;
    }
}
