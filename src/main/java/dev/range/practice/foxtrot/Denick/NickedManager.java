package dev.range.practice.foxtrot.Denick;


import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class NickedManager {
    public static final NickedManager instance = new NickedManager();

    private static final Map<String, String> resolvedNicks = new ConcurrentHashMap<>();

    public static void addNicked(String nick, String realName) {
        if (nick == null || realName == null) return;
        resolvedNicks.put(nick.toLowerCase(), realName);
    }

    public static void updateNicked(String nick, String realName) {
        if (nick == null || realName == null) return;
        resolvedNicks.put(nick.toLowerCase(), realName);
    }

    public static String getResolvedIGN(String nick) {
        if (nick == null) return null;
        return resolvedNicks.get(nick.toLowerCase());
    }

    public static boolean isResolved(String nick) {
        return resolvedNicks.containsKey(nick.toLowerCase());
    }

    public static Map<String, String> getAllNicks() {
        return resolvedNicks;
    }

    public static void clear() {
        resolvedNicks.clear();
    }


}
