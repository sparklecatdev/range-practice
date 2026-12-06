package dev.range.practice;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class UpdateChecker {
    private static final String REPOSITORY = "sparklecatdev/range-practice";
    private static final String LATEST_RELEASE = "https://api.github.com/repos/" + REPOSITORY + "/releases/latest";
    private static final Pattern VERSION_TAG = Pattern.compile("v([0-9]{1,9})\\.([0-9]{1,9})\\.([0-9]{1,9})");
    private static final Result CHECKING = new Result("Checking…", null);
    private volatile Result result = new Result("Not checked yet", null);

    Result result() {
        return result;
    }

    void check() {
        if (result == CHECKING) return;
        result = CHECKING;
        Thread worker = new Thread(this::checkLatest, "Range Practice Update Check");
        worker.setDaemon(true);
        worker.start();
    }

    private void checkLatest() {
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(LATEST_RELEASE).openConnection();
            try {
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("User-Agent", "RangePractice/" + RangePractice.VERSION);
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw new IOException("GitHub could not return the latest release");
                }
                try (Reader body = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                    result = readRelease(body, RangePractice.VERSION);
                }
            } finally {
                connection.disconnect();
            }
        } catch (IOException | JsonParseException | IllegalArgumentException error) {
            result = new Result("Couldn't check GitHub. Try again.", null);
        }
    }

    static Result readRelease(Reader body, String installed) {
        JsonElement release = new JsonParser().parse(body);
        JsonElement field = release.isJsonObject() ? release.getAsJsonObject().get("tag_name") : null;
        if (field == null || !field.isJsonPrimitive() || !field.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Missing release tag");
        }
        String tag = field.getAsString();
        Matcher remote = VERSION_TAG.matcher(tag);
        Matcher local = VERSION_TAG.matcher("v" + installed);
        if (!remote.matches() || !local.matches()) {
            throw new IllegalArgumentException("Invalid release version");
        }
        for (int part = 1; part <= remote.groupCount(); part++) {
            int diff = Integer.compare(Integer.parseInt(remote.group(part)), Integer.parseInt(local.group(part)));
            if (diff > 0) return new Result(tag + " available", tag);
            if (diff < 0) break;
        }
        return new Result("Up to date", null);
    }

    static final class Result {
        final String message;
        final String tag;

        private Result(String message, String tag) {
            this.message = message;
            this.tag = tag;
        }

        boolean checking() {
            return this == CHECKING;
        }

        String releaseUrl() {
            return "https://github.com/" + REPOSITORY + "/releases/tag/" + tag;
        }
    }
}
