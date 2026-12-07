package id.sadia.jpostman.util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MoreGatherersTest {
    @Test
    void groupsConsecutiveRunsInOrder() {
        List<MoreGatherers.Run<Character, String>> runs = Stream.of("apple", "avocado", "banana", "apricot")
                .gather(MoreGatherers.groupConsecutiveBy((String s) -> s.charAt(0)))
                .toList();
        assertEquals(3, runs.size());
        assertEquals('a', runs.get(0).key());
        assertEquals(List.of("apple", "avocado"), runs.get(0).items());
        assertEquals(List.of("banana"), runs.get(1).items());
        assertEquals(List.of("apricot"), runs.get(2).items());
    }

    @Test
    void handlesEmptyAndShortCircuitingStreams() {
        assertEquals(List.of(), Stream.<String>empty().gather(MoreGatherers.groupConsecutiveBy(String::length)).toList());
        var first = Stream.of("a", "b", "cc", "dd", "e")
                .gather(MoreGatherers.groupConsecutiveBy(String::length))
                .findFirst().orElseThrow();
        assertEquals(List.of("a", "b"), first.items());
    }
}
