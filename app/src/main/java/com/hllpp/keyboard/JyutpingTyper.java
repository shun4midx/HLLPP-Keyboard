
package com.hllpp.keyboard;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class JyutpingTyper {

    private final Map<String, List<String>> dictionary = new HashMap<>();
    private final Map<String, Long> wordFreq = new HashMap<>();
    private final Set<String> dictionaryPrefixes = new HashSet<>();

    private static class Syllable {
        final String text;
        final int end;

        Syllable(String text, int end) {
            this.text = text;
            this.end = end;
        }
    }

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

            for (String key : dictionary.keySet()) {
                for (int i = 1; i <= key.length(); ++i) {
                    dictionaryPrefixes.add(key.substring(0, i));
                }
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

    private List<Syllable> splitSyllables(String input) {
        List<Syllable> result = new ArrayList<>();
        int i = 0;

        while (i < input.length()) {
            while (i < input.length() && input.charAt(i) == ' ') {
                ++i;
            }

            if (i == input.length()) {
                break;
            }

            int start = i;
            while (i < input.length() && input.charAt(i) != ' ' && !isTone(input.charAt(i))) {
                ++i;
            }

            if (i < input.length() && isTone(input.charAt(i))) {
                ++i;
            }

            String text = input.substring(start, i);

            while (i < input.length() && input.charAt(i) == ' ') {
                ++i;
            }

            result.add(new Syllable(text, i));
        }

        return result;
    }

    private void collectCandidates(List<Syllable> syllables, int idx, String prefix, Map<String, Integer> candidates) {

        if (idx >= syllables.size()) {
            return;
        }

        Syllable syllable = syllables.get(idx);

        for (String key : getPossibleKeys(syllable.text)) {
            String combined = prefix.isEmpty() ? key : prefix + " " + key;
            if (!dictionaryPrefixes.contains(combined)) {
                continue;
            }

            List<String> words = dictionary.get(combined);
            if (words != null) {
                for (String word : words) {
                    candidates.merge(word, syllable.end, Math::max);
                }
            }

            collectCandidates(syllables, idx + 1, combined, candidates);
        }
    }

    private List<String> getPossibleKeys(String syllable) {
        List<String> keys = new ArrayList<>();

        if (syllable.isEmpty()) return keys;

        char last = syllable.charAt(syllable.length() - 1);

        if (isTone(last)) {
            keys.add(syllable);
        } else {
            for (char tone = '1'; tone <= '6'; ++tone) {
                keys.add(syllable + tone);
            }
        }

        return keys;
    }

    public String[][] suggest(String rawInput) {
        if (rawInput == null || rawInput.isEmpty()) {
            return new String[0][2];
        }

        String input = rawInput.toLowerCase(Locale.ROOT);

        List<Syllable> syllables = splitSyllables(input);

        Map<String, Integer> candidates = new HashMap<>();

        collectCandidates(syllables, 0, "", candidates);

        List<String> ranked = new ArrayList<>(candidates.keySet());

        ranked.sort((a, b) -> {
            // Prioritize candidates consuming more input
            int cmp = Integer.compare(candidates.get(b), candidates.get(a));
            if (cmp != 0) {
                return cmp;
            }

            // Within the same consumption length, prioritize more frequent words
            cmp = Long.compare(wordFreq.getOrDefault(b, 0L), wordFreq.getOrDefault(a, 0L));
            if (cmp != 0) {
                return cmp;
            }

            return a.compareTo(b); // tie-break
        });

        int count = Math.min(ranked.size(), 150);
        String[][] results = new String[count][2];

        for (int i = 0; i < count; ++i) {
            String word = ranked.get(i);
            results[i][0] = word;
            results[i][1] = String.valueOf(candidates.get(word));
        }

        return results;
    }
}
