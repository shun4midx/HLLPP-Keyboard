
package com.hllpp.keyboard;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class JyutpingTyper {

    private final Map<String, List<String>> dictionary =
            new HashMap<>();

    private final Map<String, Long> wordFreq =
            new HashMap<>();

    public JyutpingTyper(Context context) {
        loadDictionary(context);
        loadWordFreq(context);
    }

    private JSONObject loadJSON(Context context, String filename)
            throws Exception {

        try (
                InputStream input = context.getAssets().open(filename);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(input, StandardCharsets.UTF_8)
                )
        ) {
            StringBuilder json = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                json.append(line);
            }

            return new JSONObject(json.toString());
        }
    }

    private void loadDictionary(Context context) {
        try {
            JSONObject root = loadJSON(context, "jyutping_grouped.json");

            Iterator<String> keys = root.keys();

            while (keys.hasNext()) {
                String key = keys.next();
                JSONArray array = root.getJSONArray(key);
                List<String> candidates = new ArrayList<>();

                for (int i = 0; i < array.length(); ++i) {
                    candidates.add(array.getString(i));
                }

                dictionary.put(key, candidates);
            }
        } catch (Exception e) {
            Log.e("JyutpingTyper", "Dictionary load failed", e);
        }
    }

    private void loadWordFreq(Context context) {
        try {
            JSONObject root = loadJSON(context, "canto_word_freq.json");
            Iterator<String> keys = root.keys();

            while (keys.hasNext()) {
                String word = keys.next();
                wordFreq.put(word, root.getLong(word));
            }
        } catch (Exception e) {
            Log.e("JyutpingTyper", "Frequency load failed", e);
        }
    }

    private boolean isTone(char c) {
        return c >= '1' && c <= '6';
    }

    private List<String> getPossibleKeys(String syllable) {
        List<String> keys = new ArrayList<>();

        if (syllable.isEmpty()) return keys;

        char last = syllable.charAt(syllable.length() - 1);

        if (isTone(last)) {
            if (dictionary.containsKey(syllable)) {
                keys.add(syllable);
            }
        } else {
            for (char tone = '1'; tone <= '6'; ++tone) {
                String key = syllable + tone;
                if (dictionary.containsKey(key)) {
                    keys.add(key);
                }
            }
        }

        return keys;
    }

    public String[][] suggest(String rawInput) {
        if (rawInput.isEmpty()) {
            return new String[0][];
        }

        String input = rawInput.toLowerCase(Locale.ROOT);

        int end = 0;

        // Extract the first syllable
        while (end < input.length()) {
            char c = input.charAt(end);

            if (c == ' ') {
                break;
            }

            ++end;

            if (isTone(c)) {
                break;
            }
        }

        String syllable = input.substring(0, end);
        Set<String> unique = new LinkedHashSet<>();
        for (String key : getPossibleKeys(syllable)) {
            unique.addAll(dictionary.get(key));
        }

        List<String> candidates = new ArrayList<>(unique);

        // Rank by canto freq
        candidates.sort((a, b) -> Long.compare(
                wordFreq.getOrDefault(b, 0L),
                wordFreq.getOrDefault(a, 0L)
        ));

        int consumed = end;

        while (consumed < input.length() && input.charAt(consumed) == ' ') {
            ++consumed;
        }

        List<String[]> results = new ArrayList<>();

        for (String word : candidates) {
            results.add(new String[]{word, String.valueOf(consumed)});
            if (results.size() >= 150) {
                break;
            }
        }

        return results.toArray(new String[0][]);
    }
}
