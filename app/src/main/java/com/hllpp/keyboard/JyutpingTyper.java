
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

    private long maxWordFreq = 1;

    private static class Syllable {
        final String text;
        final int end;

        Syllable(String text, int end) {
            this.text = text;
            this.end = end;
        }
    }

    private static class Candidate {
        final int consumed;
        final int cost;

        Candidate(int consumed, int cost) {
            this.consumed = consumed;
            this.cost = cost;
        }
    }

    private static final String[][] FUZZY_INITIALS = {
            {"n", "l"},
            {"ng", ""},
            {"gw", "g"},
            {"kw", "k"}
    };

    private static final String[][] INITIAL_ALIASES = {
            {"y", "j"},
            {"ts", "c"},
            {"ch", "c"},
            {"zh", "z"},
            {"j", "z"},
            {"sh", "s"}
    };

    private static final String[][] FUZZY_CODAS = {
            {"ng", "n"},
            {"k", "t"}
    };

    private static final String[][] FUZZY_FINALS = {
            {"eoi", "ui"},
            {"eon", "un"},
            {"eot", "ut"},
            {"eo", "u"},
            {"yu", "u"},
            {"ung", "ong"},
            {"uk", "ok"},
            {"ou", "o"},
            {"at", "ut"},
            {"an", "un"},
            {"am", "um"},
            {"ak", "uk"},
            {"ang", "ung"},
            {"ap", "up"}
    };

    private static final String[][] FUZZY_NUCLEI = {
            {"oe", "eo"},
            {"oe", "eu"},
            {"aa", "a"}
    };

    private static final String[][] FUZZY_SYLLABLES = {
            {"ng", "m"}
    };

    private static final String[] INITIALS = {
            "ng", "gw", "kw", "ts", "ch", "zh", "sh",
            "b", "p", "m", "f", "d", "t", "n", "l",
            "g", "k", "h", "w", "z", "c", "s", "j", "y"
    };

    private static final String[] CODAS = {
            "ng", "m", "n", "p", "t", "k"
    };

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
                long freq = root.getLong(word);
                wordFreq.put(word, freq);
                maxWordFreq = Math.max(maxWordFreq, freq);
            }
        } catch (Exception e) {
            Log.e("JyutpingTyper", "Frequency load failed", e);
        }
    }

    private double candidateScore(String word, int cost) {
        long freq = wordFreq.getOrDefault(word, 0L);
        double freqScore = Math.log1p(freq) / Math.log1p(maxWordFreq);
        return freqScore - 0.10 * cost;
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

    private Map<String, Integer> getVariants(String text, String[][] rules) {
        Map<String, Integer> variants = new HashMap<>();
        variants.put(text, 0);

        for (String[] rule : rules) {
            if (text.equals(rule[0])) {
                variants.put(rule[1], 1);
            } else if (text.equals(rule[1])) {
                variants.put(rule[0], 1);
            }
        }

        return variants;
    }

    private String getInitial(String syllable) {
        for (String initial : INITIALS) {
            if (syllable.startsWith(initial) && syllable.length() > initial.length()) {
                return initial;
            }
        }

        return "";
    }

    private String getCoda(String fin) {
        for (String coda : CODAS) {
            if (fin.endsWith(coda) && fin.length() > coda.length()) {
                return coda;
            }
        }

        return "";
    }

    private Map<String, Integer> getInitialVariants(String initial) {
        Map<String, Integer> variants = getVariants(initial, FUZZY_INITIALS);
        for (String[] alias : INITIAL_ALIASES) {
            if (initial.equals(alias[0])) {
                variants.merge(alias[1], 1, Math::min);
            }
        }

        return variants;
    }

    private Map<String, Integer> getFinalVariants(String fin) {
        Map<String, Integer> variants = getVariants(fin, FUZZY_FINALS);
        String coda = getCoda(fin);
        String nucleus = fin.substring(0, fin.length() - coda.length());

        Map<String, Integer> nuclei = getVariants(nucleus, FUZZY_NUCLEI);
        Map<String, Integer> codas = getVariants(coda, FUZZY_CODAS);

        for (Map.Entry<String, Integer> n : nuclei.entrySet()) {
            for (Map.Entry<String, Integer> c : codas.entrySet()) {
                String variant = n.getKey() + c.getKey();
                int cost = n.getValue() + c.getValue();
                variants.merge(variant, cost, Math::min);
            }
        }

        return variants;
    }

    private Map<String, Integer> getPossibleKeys(String syllable) {
        Map<String, Integer> keys = new HashMap<>();

        if (syllable.isEmpty()) {
            return keys;
        }

        char last = syllable.charAt(syllable.length() - 1);
        boolean explicitTone = isTone(last);

        String base = explicitTone ? syllable.substring(0, syllable.length() - 1) : syllable;

        if (base.isEmpty()) {
            return keys;
        }

        Map<String, Integer> variants = new HashMap<>();

        // Standalone ng/m
        if (base.equals("ng") || base.equals("m")) {
            variants.putAll(getVariants(base, FUZZY_SYLLABLES));
        } else {
            String initial = getInitial(base);
            String fin = base.substring(initial.length());
            Map<String, Integer> initials = getInitialVariants(initial);
            Map<String, Integer> finals = getFinalVariants(fin);

            for (Map.Entry<String, Integer> i : initials.entrySet()) {
                for (Map.Entry<String, Integer> f : finals.entrySet()) {
                    String variant = i.getKey() + f.getKey();
                    int cost = i.getValue() + f.getValue();
                    variants.merge(variant, cost, Math::min);
                }
            }
        }

        // Expand tones after generating fuzzy variants
        for (Map.Entry<String, Integer> entry : variants.entrySet()) {
            String variant = entry.getKey();
            int cost = entry.getValue();

            if (explicitTone) {
                keys.merge(variant + last, cost, Math::min);
            } else {
                for (char tone = '1'; tone <= '6'; ++tone) {
                    keys.merge(variant + tone, cost, Math::min);
                }
            }
        }

        return keys;
    }

    private void collectCandidates(List<Syllable> syllables, List<Map<String, Integer>> possibleKeys, int idx, String prefix, int totalCost, Map<String, Candidate> candidates) {
        if (idx >= syllables.size()) {
            return;
        }

        Syllable syllable = syllables.get(idx);

        for (Map.Entry<String, Integer> entry : possibleKeys.get(idx).entrySet()) {
            String key = entry.getKey();
            int cost = totalCost + entry.getValue();

            String combined = prefix.isEmpty() ? key : prefix + " " + key;

            if (!dictionaryPrefixes.contains(combined)) {
                continue;
            }

            List<String> words = dictionary.get(combined);

            if (words != null) {
                for (String word : words) {
                    Candidate old = candidates.get(word);

                    if (old == null || syllable.end > old.consumed || (syllable.end == old.consumed && cost < old.cost)) {
                        candidates.put(word, new Candidate(syllable.end, cost));
                    }
                }
            }

            collectCandidates(syllables, possibleKeys, idx + 1, combined, cost, candidates);
        }
    }

    public String[][] suggest(String rawInput) {
        if (rawInput == null || rawInput.isEmpty()) {
            return new String[0][2];
        }

        String input = rawInput.toLowerCase(Locale.ROOT);

        List<Syllable> syllables = splitSyllables(input);

        // Generate variants once per syllable
        List<Map<String, Integer>> possibleKeys = new ArrayList<>();

        for (Syllable syllable : syllables) {
            possibleKeys.add(getPossibleKeys(syllable.text));
        }

        Map<String, Candidate> candidates = new HashMap<>();
        collectCandidates(syllables, possibleKeys, 0, "", 0, candidates);
        List<String> ranked = new ArrayList<>(candidates.keySet());

        ranked.sort((a, b) -> {
            Candidate ca = candidates.get(a);
            Candidate cb = candidates.get(b);

            // 1. Prefer longer matches
            int cmp = Integer.compare(cb.consumed, ca.consumed);
            if (cmp != 0) {
                return cmp;
            }

            // 2. Balance freq and fuzzy cost
            cmp = Double.compare(
                    candidateScore(b, cb.cost),
                    candidateScore(a, ca.cost)
            );
            if (cmp != 0) {
                return cmp;
            }

            // 3. Prefer lower fuzzy cost if scores are equal
            cmp = Integer.compare(ca.cost, cb.cost);
            if (cmp != 0) {
                return cmp;
            }

            // 4. Prefer higher freq
            cmp = Long.compare(
                    wordFreq.getOrDefault(b, 0L),
                    wordFreq.getOrDefault(a, 0L)
            );

            if (cmp != 0) return cmp;

            // 5. Tie-break
            return a.compareTo(b);
        });

        int count = Math.min(ranked.size(), 150);
        String[][] results = new String[count][2];

        for (int i = 0; i < count; ++i) {
            String word = ranked.get(i);
            results[i][0] = word;
            results[i][1] = String.valueOf(candidates.get(word).consumed);
        }

        return results;
    }
}
