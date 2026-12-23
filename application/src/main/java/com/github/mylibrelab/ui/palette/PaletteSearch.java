/*
 * Copyright (C) 2020 MyLibreLab
 * Based on MyOpenLab by Carmelo Salafia www.myopenlab.de
 * Copyright (C) 2004 Carmelo Salafia cswi@gmx.de
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 */

package com.github.mylibrelab.ui.palette;

import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.tinylog.Logger;

/**
 * Finds elements by their name, the name of their category and by other words for the same thing,
 * such as the names
 * which are used in LabVIEW.
 */
public final class PaletteSearch {

    private static final String SYNONYMS_FILE = "palette-synonyms.properties";
    private static final int SYNONYM_PENALTY = 45;
    private static final int PHRASE_BONUS = 10;
    private static final int NO_MATCH = -1000;
    private static final int OUTDATED_PENALTY = 30;
    private static final int MIN_SYNONYM_LENGTH = 3;
    private static final int JOINED_SCORE = 80;
    private static final int EXACT_BONUS = 1000;

    private static final Map<String, List<String>> SYNONYMS = loadSynonyms();

    private final List<Item> items;

    private static final class Item {
        private final PaletteEntry entry;
        private final List<String> name;
        private final String joinedName;
        private final String id;
        private final List<String> categories;
        private final boolean outdated;

        private Item(final PaletteEntry entry) {
            this.entry = entry;
            name = words(entry.getName());
            joinedName = String.join("", name);
            id = normalize(entry.getId());
            categories = words(String.join(" ", entry.getCategoryNames()));
            // Kept for existing VMs, or only of use in programs for microcontrollers.
            outdated = entry.getPath().contains("/MCU/") || entry.getPath().contains("/old")
                    || entry.getPath().contains("/jmr-") || entry.getPath().contains("/user-defined")
                    || entry.getId().toLowerCase(Locale.ROOT).contains("old") || entry.getId().startsWith("_");
        }
    }

    private static final class Hit {
        private final PaletteEntry entry;
        private final int score;

        private Hit(final PaletteEntry entry, final int score) {
            this.entry = entry;
            this.score = score;
        }
    }

    /**
     * @param root the elements to search.
     */
    public PaletteSearch(@NotNull final PaletteEntry root) {
        items = root.elements().map(Item::new).collect(Collectors.toList());
    }

    /**
     * Finds the elements which match all words of the query.
     *
     * @param query the words, upper and lower case and accents do not matter.
     * @return the elements, the best ones first. The list is empty if the query is empty.
     */
    @NotNull
    public List<PaletteEntry> find(@NotNull final String query) {
        String text = String.join(" ", words(query));
        if (text.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> alternatives = alternatives(text);
        // Terms like "while loop" are listed because exactly these elements are meant.
        int penalty = text.contains(" ") && SYNONYMS.containsKey(text) ? -PHRASE_BONUS : SYNONYM_PENALTY;
        List<Hit> hits = new ArrayList<>();
        for (Item item : items) {
            int score = Math.max(Math.max(score(item, words(text)), scoreJoined(item, text)),
                    scoreAlternatives(item, alternatives) - penalty);
            if (score <= 0) {
                score = scoreWithSynonyms(item, words(text)) - SYNONYM_PENALTY;
            }
            if (score > 0) {
                hits.add(new Hit(item.entry,
                        (item.outdated ? score - OUTDATED_PENALTY : score) + exactBonus(item, query.trim())));
            }
        }
        hits.sort(Comparator.comparingInt((Hit h) -> -h.score).thenComparingInt(h -> h.entry.getName().length())
                .thenComparing(h -> h.entry.getName()));
        return hits.stream().map(h -> h.entry).collect(Collectors.toList());
    }

    /**
     * An element comes first for its own name. The elements for microcontrollers are called "AND" or
     * "ADD", so they only do so if the case is the same, too: who types "add" needs the usual element.
     */
    private static int exactBonus(final Item item, final String query) {
        if (item.entry.getName().equals(query)) {
            return 2 * EXACT_BONUS;
        }
        return !item.outdated && item.name.equals(words(query)) ? EXACT_BONUS : 0;
    }

    /**
     * Returns the other words for a term, also while it is still being typed.
     */
    private static List<String> alternatives(final String text) {
        if (text.length() < MIN_SYNONYM_LENGTH) {
            return Collections.emptyList();
        }
        List<String> exact = SYNONYMS.get(text);
        if (exact != null) {
            return exact;
        }
        return SYNONYMS.entrySet().stream().filter(e -> e.getKey().startsWith(text))
                .flatMap(e -> e.getValue().stream()).distinct().collect(Collectors.toList());
    }

    static Map<String, List<String>> getSynonyms() {
        return Collections.unmodifiableMap(SYNONYMS);
    }

    /** The mean score of the words or 0 if a word does not match at all. */
    private static int score(final Item item, final List<String> words) {
        int sum = 0;
        for (String word : words) {
            int score = score(item, word);
            if (score == 0) {
                return 0;
            }
            sum += score;
        }
        return words.isEmpty() ? 0 : sum / words.size();
    }

    /** The best score or a very low number if nothing matches. */
    private static int scoreAlternatives(final Item item, final List<String> alternatives) {
        return alternatives.stream().mapToInt(alternative -> score(item, words(alternative))).filter(s -> s > 0).max()
                .orElse(NO_MATCH);
    }

    /** "constant double" also has to find "Constant (dbl)". */
    private static int scoreWithSynonyms(final Item item, final List<String> words) {
        int sum = 0;
        for (String word : words) {
            int score = score(item, word);
            for (String alternative : SYNONYMS.getOrDefault(word, Collections.emptyList())) {
                score = Math.max(score, score(item, words(alternative)));
            }
            if (score == 0) {
                return 0;
            }
            sum += score;
        }
        return words.isEmpty() ? 0 : sum / words.size();
    }

    /** "flip flop" also has to find "FlipFlop". */
    private static int scoreJoined(final Item item, final String text) {
        String joined = text.replace(" ", "");
        return joined.length() < text.length() && item.joinedName.contains(joined) ? JOINED_SCORE : 0;
    }

    private static int score(final Item item, final String word) {
        int best = 0;
        for (int i = 0; i < item.name.size(); i++) {
            String part = item.name.get(i);
            int position = i == 0 ? 0 : 5;
            if (part.equals(word)) {
                best = Math.max(best, 100 - position);
            } else if (part.startsWith(word)) {
                best = Math.max(best, 85 - position);
            } else if (word.length() > 1 && part.contains(word)) {
                best = Math.max(best, 65);
            }
        }
        if (best == 0 && item.id.startsWith(word)) {
            best = 60;
        }
        if (best == 0 && word.length() > 2 && item.id.contains(word)) {
            best = 55;
        }
        if (best == 0 && item.categories.stream().anyMatch(c -> c.startsWith(word))) {
            best = 50;
        }
        return best;
    }

    private static List<String> words(final String text) {
        return Arrays.stream(normalize(text).split("[^\\p{L}\\p{N}+-]+|(?<=\\w)-(?=\\w)")).filter(w -> !w.isEmpty())
                .collect(Collectors.toList());
    }

    private static String normalize(final String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private static Map<String, List<String>> loadSynonyms() {
        Properties properties = new Properties();
        try (InputStream in = PaletteSearch.class.getResourceAsStream(SYNONYMS_FILE)) {
            properties.load(in);
        } catch (final IOException e) {
            Logger.error(e);
        }
        Map<String, List<String>> synonyms = new TreeMap<>();
        for (String term : properties.stringPropertyNames()) {
            synonyms.put(String.join(" ", words(term)), Arrays.stream(properties.getProperty(term).split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList()));
        }
        return synonyms;
    }
}
