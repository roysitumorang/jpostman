package id.sadia.jpostman.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Gatherer;

/** Stream gatherers (JEP 485) that the JDK's {@link java.util.stream.Gatherers} doesn't provide. */
public final class MoreGatherers {
    private MoreGatherers() {
    }

    /** A run of consecutive elements that share the same key. */
    public record Run<K, T>(K key, List<T> items) {
    }

    /**
     * Groups <em>consecutive</em> elements with an equal key, keeping stream order: {@code a a b a}
     * by identity gives {@code [a a] [b] [a]}. Unlike {@code Collectors.groupingBy}, it streams and
     * never merges runs that are apart, which fits lists that are already sorted by the key.
     */
    public static <T, K> Gatherer<T, ?, Run<K, T>> groupConsecutiveBy(Function<? super T, ? extends K> key) {
        Objects.requireNonNull(key, "key");
        class State {
            K current;
            List<T> items;
        }
        return Gatherer.ofSequential(
                State::new,
                Gatherer.Integrator.ofGreedy((state, element, downstream) -> {
                    K k = key.apply(element);
                    if (state.items != null && Objects.equals(state.current, k)) {
                        state.items.add(element);
                        return true;
                    }
                    boolean more = state.items == null || downstream.push(new Run<>(state.current, List.copyOf(state.items)));
                    state.current = k;
                    state.items = new ArrayList<>();
                    state.items.add(element);
                    return more;
                }),
                (state, downstream) -> {
                    if (state.items != null) {
                        downstream.push(new Run<>(state.current, List.copyOf(state.items)));
                    }
                });
    }
}
