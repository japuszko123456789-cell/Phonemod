package dev.blockphone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.blockphone.Others;
import dev.blockphone.Phone;
import dev.blockphone.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Messages, calls and who else is around. Apart from sound, everything runs on the game thread. */
public final class Social {
    public record Line(boolean mine, String text) {}
    public enum Call { NONE, CALLING, RINGING, TALKING }

    private static final Map<UUID, String> PEERS = new LinkedHashMap<>();
    private static final Map<UUID, List<Line>> CHATS = new HashMap<>();
    private static final Map<UUID, Integer> UNREAD = new HashMap<>();

    private static Relay relay;
    private static String connectedTo = "";
    private static int retry;
    private static Others.Look sent;

    private static Call call = Call.NONE;
    private static UUID with;
    private static int callTicks;
    private static volatile Voice voice;

    private Social() {}

    public static Map<UUID, String> peers() { return PEERS; }
    public static List<Line> chat(UUID id) { return CHATS.getOrDefault(id, List.of()); }
    public static int unread(UUID id) { return UNREAD.getOrDefault(id, 0); }
    public static int unread() { return UNREAD.values().stream().mapToInt(Integer::intValue).sum(); }
    public static void read(UUID id) { UNREAD.remove(id); }
    public static Call call() { return call; }
    public static int seconds() { return callTicks / 20; }
    public static String callName() { return with == null ? "" : PEERS.getOrDefault(with, "?"); }
    public static boolean muted() { return voice != null && voice.muted; }
    public static void toggleMute() { if (voice != null) voice.muted = !voice.muted; }

    public static String status() {
        if (Settings.relay().isEmpty()) return "Not set up (see Settings)";
        return relay != null && relay.open() ? "Online" : "Connecting...";
    }

    public static String banner() {
        return switch (call) {
            case NONE -> null;
            case CALLING -> "Calling " + callName() + "...";
            case RINGING -> callName() + " is calling - take out your phone";
            case TALKING -> "On a call with " + callName() + (muted() ? " (muted)" : " (mic on)");
        };
    }

    public static void send(UUID to, String text) {
        String clean = text.strip();
        if (clean.isEmpty() || relay == null || !relay.open()) return;
        if (clean.length() > 256) clean = clean.substring(0, 256);
        JsonObject json = json("msg", to);
        json.addProperty("text", clean);
        relay.send(json.toString());
        add(to, new Line(true, clean));
    }

    public static void startCall(UUID to) {
        if (call != Call.NONE || relay == null || !relay.open()) return;
        call = Call.CALLING;
        with = to;
        callTicks = 0;
        relay.send(json("call", to).toString());
    }

    public static void accept() {
        if (call != Call.RINGING) return;
        relay.send(json("accept", with).toString());
        talk();
    }

    public static void hangUp() {
        if (call == Call.NONE) return;
        if (relay != null) relay.send(json("hangup", with).toString());
        end();
    }

    private static void talk() {
        call = Call.TALKING;
        callTicks = 0;
        Relay line = relay;
        byte[] to = Relay.ascii(with.toString());
        Minecraft mc = Minecraft.getInstance();
        voice = new Voice(sound -> {
            byte[] packet = new byte[to.length + sound.length];
            System.arraycopy(to, 0, packet, 0, to.length);
            System.arraycopy(sound, 0, packet, to.length, sound.length);
            line.send(packet);
        }, () -> mc.execute(() -> Phone.message(mc, "No microphone found. You can still listen.")));
    }

    private static void end() {
        call = Call.NONE;
        with = null;
        if (voice != null) voice.stop();
        voice = null;
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        String link = Settings.relay();
        if (relay != null && (relay.closed() || !link.equals(connectedTo))) disconnect();
        if (relay == null && !link.isEmpty() && --retry <= 0) connect(mc, link);
        if (relay != null && relay.open()) {
            Others.Look now = Others.mine();
            if (!now.equals(sent)) {
                sent = now;
                relay.send(state(null).toString());
            }
        }
        if (call == Call.NONE) return;
        callTicks++;
        if (call != Call.TALKING) {
            if (callTicks % 40 == 1) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(),
                        call == Call.RINGING ? 1.6f : 1.0f));
            }
            if (callTicks > 20 * 30) {
                Phone.message(mc, "No answer");
                hangUp();
            }
        }
    }

    private static void connect(Minecraft mc, String link) {
        retry = 100;
        connectedTo = link;
        try {
            // Players on the same server share a room.
            var server = mc.getCurrentServer();
            String room = server == null ? "local" : server.ip.toLowerCase();
            String address = link.replaceFirst("^http", "ws");
            if (!address.startsWith("ws")) address = "wss://" + address;
            if (address.indexOf('/', address.indexOf("//") + 2) < 0) address = address.replace("?", "/?");
            address += (address.contains("?") ? "&" : "?") + "room=" + encode(room)
                    + "&id=" + mc.player.getUUID() + "&name=" + encode(mc.player.getGameProfile().name());
            Relay[] made = new Relay[1];
            made[0] = new Relay(URI.create(address),
                    text -> mc.execute(() -> { if (relay == made[0]) receive(mc, text); }),
                    sound -> {
                        Voice current = voice;
                        UUID other = with;
                        if (current == null || other == null || sound.length <= 36) return;
                        // Only the person you are talking to gets played.
                        if (new String(sound, 0, 36, StandardCharsets.US_ASCII).equals(other.toString())) current.play(sound, 36);
                    });
            relay = made[0];
        } catch (Exception e) {
            Phone.message(mc, "That relay link does not look right");
            retry = 20 * 30;
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static void receive(Minecraft mc, String text) {
        try {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            String type = json.get("t").getAsString();
            if (type.equals("peers")) {
                Map<UUID, String> before = new HashMap<>(PEERS);
                PEERS.clear();
                for (JsonElement element : json.getAsJsonArray("peers")) {
                    JsonObject peer = element.getAsJsonObject();
                    UUID id = UUID.fromString(peer.get("id").getAsString());
                    if (!id.equals(mc.player.getUUID())) PEERS.put(id, peer.get("name").getAsString());
                }
                before.keySet().stream().filter(id -> !PEERS.containsKey(id)).forEach(Others::forget);
                if (with != null && !PEERS.containsKey(with)) end();
                // Tell newcomers how we look.
                if (!before.keySet().containsAll(PEERS.keySet())) sent = null;
                return;
            }
            UUID from = UUID.fromString(json.get("from").getAsString());
            switch (type) {
                case "msg" -> {
                    String body = json.get("text").getAsString();
                    if (body.length() > 256) return;
                    add(from, new Line(false, body));
                    UNREAD.merge(from, 1, Integer::sum);
                    Phone.message(mc, "Message from " + PEERS.getOrDefault(from, "?"));
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4f));
                }
                case "state" -> Others.put(from, new Others.Look(json.get("holding").getAsBoolean(),
                        json.get("headphones").getAsBoolean(), json.get("locked").getAsBoolean()));
                case "call" -> {
                    if (call != Call.NONE) {
                        relay.send(json("hangup", from).toString());
                    } else {
                        call = Call.RINGING;
                        with = from;
                        callTicks = 0;
                    }
                }
                case "accept" -> { if (call == Call.CALLING && from.equals(with)) talk(); }
                case "hangup" -> {
                    if (from.equals(with)) {
                        end();
                        Phone.message(mc, "Call ended");
                    }
                }
                default -> {
                }
            }
        } catch (RuntimeException ignored) {
            // A broken message from someone else must never crash the game.
        }
    }

    private static void add(UUID id, Line line) {
        List<Line> lines = CHATS.computeIfAbsent(id, k -> new ArrayList<>());
        lines.add(line);
        if (lines.size() > 100) lines.removeFirst();
    }

    private static JsonObject json(String type, UUID to) {
        JsonObject json = new JsonObject();
        json.addProperty("t", type);
        if (to != null) json.addProperty("to", to.toString());
        return json;
    }

    private static JsonObject state(UUID to) {
        Others.Look look = Others.mine();
        JsonObject json = json("state", to);
        json.addProperty("holding", look.holding());
        json.addProperty("headphones", look.headphones());
        json.addProperty("locked", look.locked());
        return json;
    }

    private static void disconnect() {
        end();
        if (relay != null) relay.close();
        relay = null;
        sent = null;
        PEERS.clear();
        Others.clear();
    }

    public static void reset() {
        disconnect();
        CHATS.clear();
        UNREAD.clear();
        retry = 0;
    }
}
