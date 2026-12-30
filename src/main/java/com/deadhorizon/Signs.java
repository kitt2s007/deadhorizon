package com.deadhorizon;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The five leaders and the trail each of them leaves, from data/deadhorizon/signs.txt. */
public final class Signs {
    /** kind: vatly (seen), mui (smelled), amthanh (heard), congdong (left by people), moitruong (felt) */
    public record Sign(String kind, String title, String text) {
        public String label() {
            return switch (kind) {
                case "vatly" -> "Vật lý";
                case "mui" -> "Mùi, nhiệt";
                case "amthanh" -> "Âm thanh";
                case "congdong" -> "Cộng đồng";
                default -> "Môi trường";
            };
        }
    }

    public record Leader(String id, ZombieType type, String name, String code, String lair, String gene, int mist, String sound, float pitch, float soft, List<Sign> signs, Map<Integer, String> notes) {}

    public static final Map<String, Leader> ALL = new LinkedHashMap<>();

    static {
        try (InputStream in = DeadHorizon.class.getResourceAsStream("/data/deadhorizon/signs.txt")) {
            if (in == null) throw new IOException("signs.txt is missing");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            Leader now = null;
            for (String l; (l = r.readLine()) != null; ) {
                l = l.strip();
                if (l.isEmpty() || l.startsWith("#")) continue;
                boolean head = l.startsWith("==");
                String[] p = (head ? l.substring(2) : l).split(" \\| ");
                for (int i = 0; i < p.length; i++) p[i] = p[i].strip();
                if (head) {
                    String[] s = p[7].split(" ");
                    now = new Leader(p[0], ZombieType.valueOf(p[1].toUpperCase(java.util.Locale.ROOT)), p[2], p[3], p[4], p[5], Integer.parseInt(p[6]), s[0], Float.parseFloat(s[1]), Float.parseFloat(p[8]), new ArrayList<>(), new LinkedHashMap<>());
                    ALL.put(now.id, now);
                } else if (Character.isDigit(l.charAt(0))) now.notes.put(Integer.parseInt(p[0]), p[1]);
                else now.signs.add(new Sign(p[0], p[1], p[2]));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Dead Horizon signs", e);
        }
    }

    private Signs() {}
}
