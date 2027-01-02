package com.hllpp.keyboard;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class JyutpingTyper {

    private final Map<String, Long> wordFreq = new HashMap<>();
    private final TrieNode root = new TrieNode();

    private final Map<String, Map<String, FuzzyCost>> baseVariantsCache = new LinkedHashMap<String, Map<String, FuzzyCost>>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Map<String, FuzzyCost>> eldest) {
            return size() > 256;
        }
    };

    private final Map<String, Map<String, FuzzyCost>> possibleKeysCache = new LinkedHashMap<String, Map<String, FuzzyCost>>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Map<String, FuzzyCost>> eldest) {
            return size() > 64;
        }
    };

    private long maxWordFreq = 1;

    private static class TrieNode {
        final Map<String, TrieNode> children = new HashMap<>();
        String key;
        List<String> words;
    }

    private static class Syllable {
        final String text;
        final int end;

        Syllable(String text, int end) {
            this.text = text;
            this.end = end;
        }
    }

    private static class FuzzyCost {
        final int phonetic;
        final int keyboard;
        final int changedSyllables;
        final int nasalChanges;

        FuzzyCost(int phonetic, int keyboard) {
            this(phonetic, keyboard, phonetic > 0 ? 1 : 0, 0);
        }

        FuzzyCost(int phonetic, int keyboard, int changedSyllables, int nasalChanges) {
            this.phonetic = phonetic;
            this.keyboard = keyboard;
            this.changedSyllables = changedSyllables;
            this.nasalChanges = nasalChanges;
        }

        double penalty() {
            return PHONETIC_PENALTY * changedSyllables + NASAL_PENALTY * nasalChanges + KEYBOARD_PENALTY * keyboard;
        }

        FuzzyCost add(FuzzyCost other) {
            return new FuzzyCost(phonetic + other.phonetic, keyboard + other.keyboard, changedSyllables + other.changedSyllables, nasalChanges + other.nasalChanges);
        }
    }

    private static class SoundBucket {
        final String key;
        final int consumed;
        final int syllableCount;
        final FuzzyCost cost;
        final List<String> words;

        int rank;

        SoundBucket(String key, int consumed, int syllableCount, FuzzyCost cost, List<String> words) {
            this.key = key;
            this.consumed = consumed;
            this.syllableCount = syllableCount;
            this.cost = cost;
            this.words = words;
        }
    }

    private static class Candidate {
        final String word;
        final SoundBucket bucket;
        final int localIdx;
        final int mergeRank;

        Candidate(String word, SoundBucket bucket, int localIdx) {
            this.word = word;
            this.bucket = bucket;
            this.localIdx = localIdx;
            this.mergeRank = bucket.rank + localIdx;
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
            {"sh", "s"},
            {"gw", "gu"},
            {"kw", "kw"}
    };

    private static final String[][] FUZZY_CODAS = {
            {"ng", "n"},
            {"n", "ng"},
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
            {"aa", "a"},
            {"yu", "ue"}
    };

    private static final String[][] FUZZY_SYLLABLES = {
            {"ng", "m"}
    };

    private static final String[] INITIALS = {
            "ng", "gw", "kw", "ts", "ch", "zh", "sh",
            "b", "p", "m", "f", "d", "t", "n", "l",
            "g", "k", "h", "w", "z", "c", "s", "j", "y"
    };

    private static final String[] CODAS = { // technically i and u are not codas but they work as such so ignore the weird naming
            "ng", "m", "n", "p", "t", "k", "i", "u"
    };

    private static final int KEYBOARD_THRESHOLD = 3;

    private static final double PHONETIC_PENALTY = 0.15;
    private static final double NASAL_PENALTY = 0.5;

    private static final double KEYBOARD_PENALTY = 0.35;

    private static final String[] QWERTY_LAYOUT = {
            "qwertyuiop",
            "asdfghjkl",
            " zxcvbnm"
    };

    private final Map<Character, int[]> keyPositions = new HashMap<>();
    private final Set<String> validSyllables = new HashSet<>();
    private int[][] keyboardDp = new int[3][8];

    private void buildKeyPositions() {
        for (int r = 0; r < QWERTY_LAYOUT.length; ++r) {
            for (int c = 0; c < QWERTY_LAYOUT[r].length(); ++c) {
                keyPositions.put(QWERTY_LAYOUT[r].charAt(c), new int[]{r, c});
            }
        }
    }

    private int keyDistance(char a, char b) {
        int[] pa = keyPositions.get(a);
        int[] pb = keyPositions.get(b);

        if (pa == null || pb == null) {
            return 999;
        }
        return Math.abs(pa[0] - pb[0]) + Math.abs(pa[1] - pb[1]);
    }

    private int fuzzyKeyboardDistance(String a, String b, int threshold) {
        int n = a.length();
        int m = b.length();

        if (2 * Math.abs(n - m) > threshold) {
            return threshold + 1;
        }

        if (m + 1 > keyboardDp[0].length) {
            keyboardDp = new int[3][m + 1];
        }

        int[] prevPrev = keyboardDp[0];
        int[] prev = keyboardDp[1];
        int[] curr = keyboardDp[2];

        for (int j = 0; j <= m; ++j) {
            prev[j] = 2 * j;
        }

        for (int i = 1; i <= n; ++i) {
            curr[0] = 2 * i;

            for (int j = 1; j <= m; ++j) {
                char ca = a.charAt(i - 1);
                char cb = b.charAt(j - 1);

                int substitutionCost;
                if (ca == cb) {
                    substitutionCost = 0;
                } else if (keyDistance(ca, cb) <= 1) {
                    substitutionCost = 1;
                } else {
                    substitutionCost = 2;
                }

                curr[j] = Math.min(prev[j] + 2, curr[j - 1] + 2);
                curr[j] = Math.min(curr[j], prev[j - 1] + substitutionCost);

                // Adjacent transposition
                if (i >= 2 && j >= 2 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    curr[j] = Math.min(curr[j], prevPrev[j - 2] + 1);
                }
            }

            int[] temp = prevPrev;
            prevPrev = prev;
            prev = curr;
            curr = temp;
        }

        return Math.min(prev[m], threshold + 1);
    }

    public JyutpingTyper(Context context) {
        buildKeyPositions();
        loadWordFreq(context);
        loadDictionary(context);
    }

    private Comparator<SoundBucket> soundBucketComparator() {
        return (a, b) -> {
            int cmp = Double.compare(
                    a.cost.penalty(),
                    b.cost.penalty()
            );

            if (cmp != 0) {
                return cmp;
            }

            cmp = Integer.compare(a.cost.phonetic, b.cost.phonetic);
            if (cmp != 0) {
                return cmp;
            }

            cmp = Long.compare(
                    wordFreq.getOrDefault(b.words.get(0), 0L),
                    wordFreq.getOrDefault(a.words.get(0), 0L)
            );

            if (cmp != 0) {
                return cmp;
            }

            return a.key.compareTo(b.key);
        };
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
            JSONObject json = loadJSON(context, "jyutping_grouped.json");

            Iterator<String> keys = json.keys();

            while (keys.hasNext()) {
                String key = keys.next();
                JSONArray array = json.getJSONArray(key);
                List<String> candidates = new ArrayList<>();

                for (int i = 0; i < array.length(); ++i) {
                    candidates.add(array.getString(i));
                }

                candidates.sort((a, b) -> {
                    int cmp = Long.compare(
                            wordFreq.getOrDefault(b, 0L),
                            wordFreq.getOrDefault(a, 0L)
                    );

                    if (cmp != 0) {
                        return cmp;
                    }

                    return a.compareTo(b);
                });

                TrieNode node = root;

                for (String syllable : key.split(" ")) {
                    if (syllable.isEmpty()) {
                        continue;
                    }

                    node = node.children.computeIfAbsent(syllable, k -> new TrieNode());

                    char last = syllable.charAt(syllable.length() - 1);
                    String base = isTone(last) ? syllable.substring(0, syllable.length() - 1) : syllable;
                    if (!base.isEmpty()) {
                        validSyllables.add(base);
                    }
                }

                node.key = key;
                node.words = candidates;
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

    private double candidateScore(String word, FuzzyCost cost) {
        long freq = wordFreq.getOrDefault(word, 0L);
        double freqScore = Math.log1p(freq) / Math.log1p(maxWordFreq);
        return 0.6 * freqScore - cost.penalty();
    }

    private boolean isTone(char c) {
        return c >= '1' && c <= '6';
    }

    private boolean hasNasalChange(String a, String b) {
        String ca = getCoda(a.substring(getInitial(a).length()));
        String cb = getCoda(b.substring(getInitial(b).length()));

        return (ca.equals("n") && cb.equals("ng")) || (ca.equals("ng") && cb.equals("n"));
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

    private Map<String, Integer> getPhoneticVariants(String base) {
        Map<String, Integer> variants = new HashMap<>();

        if (base.isEmpty()) {
            return variants;
        }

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

        return variants;
    }

    private int compareCosts(FuzzyCost a, FuzzyCost b) {
        int cmp = Integer.compare(a.keyboard, b.keyboard);
        if (cmp != 0) {
            return cmp;
        }
        return Boolean.compare(a.phonetic > 0, b.phonetic > 0);
    }

    private FuzzyCost betterCost(FuzzyCost a, FuzzyCost b) {
        int cmp = Double.compare(a.penalty(), b.penalty());
        if (cmp != 0) {
            return cmp < 0 ? a : b;
        }
        return a.keyboard <= b.keyboard ? a : b;
    }

    private Map<String, FuzzyCost> getBaseVariants(String base) {
        Map<String, FuzzyCost> variants = new HashMap<>();

        // First generate pronunciation variants
        Map<String, Integer> phoneticVariants = getPhoneticVariants(base);
        for (Map.Entry<String, Integer> entry : phoneticVariants.entrySet()) {
            String phonetic = entry.getKey();
            int phoneticCost = entry.getValue();

            // Compare against valid dictionary syllables
            for (String target : validSyllables) {
                int remainingBudget = KEYBOARD_THRESHOLD - phoneticCost;
                if (remainingBudget < 0) {
                    continue;
                }

                int keyboardCost = fuzzyKeyboardDistance(phonetic, target, remainingBudget);
                if (keyboardCost > remainingBudget) {
                    continue;
                }
                FuzzyCost cost = new FuzzyCost(phoneticCost, keyboardCost, phoneticCost > 0 ? 1 : 0, hasNasalChange(base, target) ? 1 : 0);
                variants.merge(target, cost, this::betterCost);
            }
        }

        return variants;
    }

    private Map<String, FuzzyCost> getPossibleKeys(String syllable) {
        Map<String, FuzzyCost> keys = new HashMap<>();

        if (syllable.isEmpty()) {
            return keys;
        }

        char last = syllable.charAt(syllable.length() - 1);
        boolean explicitTone = isTone(last);
        String base = explicitTone ? syllable.substring(0, syllable.length() - 1) : syllable;

        if (base.isEmpty()) {
            return keys;
        }

        Map<String, FuzzyCost> variants = baseVariantsCache.computeIfAbsent(base, this::getBaseVariants);

        // Restore explicit tones or expand omitted tones
        for (Map.Entry<String, FuzzyCost> entry : variants.entrySet()) {
            String variant = entry.getKey();
            FuzzyCost cost = entry.getValue();

            if (explicitTone) {
                keys.merge(variant + last, cost, this::betterCost);
            } else {
                for (char tone = '1'; tone <= '6'; ++tone) {
                    keys.merge(variant + tone, cost, this::betterCost);
                }
            }
        }

        return keys;
    }

    private void collectCandidates(List<Syllable> syllables, List<Map<String, FuzzyCost>> possibleKeys, int idx, TrieNode node, FuzzyCost totalCost, List<SoundBucket> buckets) {
        if (idx >= syllables.size() || node.children.isEmpty()) {
            return;
        }

        Syllable syllable = syllables.get(idx);

        Map<String, FuzzyCost> keys = possibleKeys.get(idx);

        // Only iterate over the smaller of the two sets
        Set<String> smaller = node.children.size() < keys.size() ? node.children.keySet() : keys.keySet();

        for (String key : smaller) {
            TrieNode child = node.children.get(key);
            FuzzyCost keyCost = keys.get(key);

            if (child == null || keyCost == null) {
                continue;
            }

            if (keyCost.phonetic + keyCost.keyboard > KEYBOARD_THRESHOLD) {
                continue;
            }

            FuzzyCost cost = totalCost.add(keyCost);
            if (child.words != null && !child.words.isEmpty()) {
                buckets.add(new SoundBucket(child.key, syllable.end, idx + 1, cost, child.words));
            }

            collectCandidates(syllables, possibleKeys, idx + 1, child, cost, buckets);
        }
    }

    private List<Candidate> interleaveCandidates(List<SoundBucket> buckets) {
        buckets.sort(soundBucketComparator());

        List<Candidate> flattened = new ArrayList<>();

        for (int i = 0; i < buckets.size(); ++i) {
            SoundBucket bucket = buckets.get(i);
            bucket.rank = i;

            for (int j = 0; j < bucket.words.size(); ++j) {
                flattened.add(new Candidate(bucket.words.get(j), bucket, j));
            }
        }

        flattened.sort(Comparator.comparingInt((Candidate a) -> a.mergeRank).thenComparingInt(a -> a.bucket.rank).thenComparingInt(a -> a.localIdx));

        // Re-rank by frequency and fuzzy penalty
        flattened.sort((a, b) -> {
            int cmp = Double.compare(
                    candidateScore(b.word, b.bucket.cost),
                    candidateScore(a.word, a.bucket.cost)
            );

            if (cmp != 0) {
                return cmp;
            }

            return Integer.compare(a.mergeRank, b.mergeRank);
        });

        return flattened;
    }

    public String[][] suggest(String rawInput) {
        return suggest(rawInput, false);
    }

    public String[][] suggest(String rawInput, boolean singleCharOnly) {
        if (rawInput == null || rawInput.isEmpty()) {
            return new String[0][2];
        }

        String input = rawInput.toLowerCase(Locale.ROOT);

        List<Syllable> syllables = splitSyllables(input);
        if (singleCharOnly && syllables.size() > 1) {
            syllables = syllables.subList(0, 1);
        }

        List<Map<String, FuzzyCost>> possibleKeys = new ArrayList<>();

        for (Syllable syllable : syllables) {
            possibleKeys.add(possibleKeysCache.computeIfAbsent(syllable.text, this::getPossibleKeys));
        }

        List<SoundBucket> buckets = new ArrayList<>();
        collectCandidates(syllables, possibleKeys, 0, root, new FuzzyCost(0, 0), buckets);

        // Separate compounds from single-syllable candidates
        Map<Integer, List<SoundBucket>> groups = new TreeMap<>(
                Collections.reverseOrder()
        );

        for (SoundBucket bucket : buckets) {
            int groupKey = bucket.syllableCount >= 2 ? 2 : 1;
            groups.computeIfAbsent(groupKey, k -> new ArrayList<>()).add(bucket);
        }

        List<List<Candidate>> rankedGroups = new ArrayList<>();

        for (List<SoundBucket> group : groups.values()) {
            rankedGroups.add(interleaveCandidates(group));
        }

        List<String[]> results = new ArrayList<>();
        Set<String> alreadyAdded = new HashSet<>();

        final int maxResults = 500;
        final int maxKeyboardFuzzyCompounds = 30;

        for (List<Candidate> group : rankedGroups) {
            if (group.isEmpty()) {
                continue;
            }

            boolean singleSyllable = group.get(0).bucket.syllableCount == 1;
            int keyboardFuzzyAdded = 0;

            for (Candidate candidate : group) {
                if (singleCharOnly && candidate.word.codePointCount(0, candidate.word.length()) != 1) {
                    continue;
                }
                boolean keyboardFuzzy = candidate.bucket.cost.keyboard > 0;
                if (!singleSyllable && keyboardFuzzy && keyboardFuzzyAdded >= maxKeyboardFuzzyCompounds) {
                    continue;
                }

                if (!alreadyAdded.add(candidate.word)) {
                    continue;
                }

                results.add(new String[]{candidate.word, String.valueOf(candidate.bucket.consumed)});

                if (!singleSyllable && keyboardFuzzy) {
                    ++keyboardFuzzyAdded;
                }

                if (results.size() >= maxResults) {
                    return results.toArray(new String[0][]);
                }
            }
        }

        return results.toArray(new String[0][]);
    }
}