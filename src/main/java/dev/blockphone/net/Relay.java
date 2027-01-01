package dev.blockphone.net;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

/** One WebSocket connection to the relay. */
final class Relay implements WebSocket.Listener {
    private final Consumer<String> text;
    private final Consumer<byte[]> sound;
    private final StringBuilder partialText = new StringBuilder();
    private final ByteArrayOutputStream partialBytes = new ByteArrayOutputStream();
    private CompletableFuture<?> sending = CompletableFuture.completedFuture(null);
    private volatile WebSocket socket;
    private volatile boolean closed;

    Relay(URI address, Consumer<String> text, Consumer<byte[]> sound) {
        this.text = text;
        this.sound = sound;
        HttpClient.newHttpClient().newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10))
                .buildAsync(address, this).whenComplete((ws, error) -> {
                    if (error != null) closed = true;
                    else if (closed) ws.abort();
                });
    }

    boolean open() { return socket != null && !closed; }
    boolean closed() { return closed; }

    synchronized void send(String message) {
        WebSocket ws = socket;
        if (ws == null || closed) return;
        sending = sending.thenCompose(v -> ws.sendText(message, true)).exceptionally(e -> null);
    }

    synchronized void send(byte[] data) {
        WebSocket ws = socket;
        if (ws == null || closed) return;
        sending = sending.thenCompose(v -> ws.sendBinary(ByteBuffer.wrap(data), true)).exceptionally(e -> null);
    }

    void close() {
        closed = true;
        if (socket != null) socket.abort();
    }

    @Override
    public void onOpen(WebSocket ws) {
        socket = ws;
        ws.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
        partialText.append(data);
        if (partialText.length() > 20_000) ws.abort();
        if (last) {
            text.accept(partialText.toString());
            partialText.setLength(0);
        }
        ws.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onBinary(WebSocket ws, ByteBuffer data, boolean last) {
        byte[] bytes = new byte[data.remaining()];
        data.get(bytes);
        partialBytes.writeBytes(bytes);
        if (partialBytes.size() > 8192) ws.abort();
        if (last) {
            sound.accept(partialBytes.toByteArray());
            partialBytes.reset();
        }
        ws.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket ws, int status, String reason) {
        closed = true;
        return null;
    }

    @Override
    public void onError(WebSocket ws, Throwable error) {
        closed = true;
    }

    static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.US_ASCII);
    }
}
