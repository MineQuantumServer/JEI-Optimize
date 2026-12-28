package com.tonywww.jeioptimize.index;

import mezz.jei.api.search.ISearchStorage;
import mezz.jei.common.search.LuceneSearchStorageBuilder;
import java.util.ArrayList;
import java.util.BitSet;

/** Use the same JEI index and case-sensitive substring semantics as the installed client. */
public final class TooltipSearchBackend {
    private LuceneSearchStorageBuilder<Integer> builder = new LuceneSearchStorageBuilder<>();
    private ISearchStorage<Integer> storage;
    private final ArrayList<Integer> ordinals = new ArrayList<>();

    public TooltipSearchBackend(boolean modern) throws ReflectiveOperationException {}

    public void put(String text, int ordinal) {
        while (ordinals.size() <= ordinal) ordinals.add(ordinals.size());
        if (storage == null) builder.put(text, ordinals.get(ordinal));
        else storage.put(text, ordinals.get(ordinal));
    }

    public BitSet search(String token) {
        BitSet result = new BitSet();
        if (token.isEmpty()) return result;
        if (storage == null) {
            storage = builder.build();
            builder = null;
        }
        storage.getSearchResults(token, values -> values.forEach(result::set));
        return result;
    }

    static RuntimeException propagate(Throwable failure) {
        if (failure instanceof Error error) throw error;
        return failure instanceof RuntimeException runtime ? runtime : new IllegalStateException(failure);
    }
}
