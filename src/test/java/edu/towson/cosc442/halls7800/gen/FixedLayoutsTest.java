package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class FixedLayoutsTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("layouts")
    void changingReturnedRowsDoesNotChangeFutureReads(String name, Supplier<String[]> layout) {
        String[] returned = layout.get();
        String[] expected = returned.clone();

        returned[0] = null;
        returned[returned.length - 1] = "";

        String[] later = layout.get();
        assertNotSame(returned, later);
        assertArrayEquals(expected, later);
    }

    private static Stream<Arguments> layouts() {
        return Stream.of(
                Arguments.of("Atrium", (Supplier<String[]>) FixedLayouts::atrium),
                Arguments.of("Sanctum", (Supplier<String[]>) FixedLayouts::sanctum),
                Arguments.of("Orientation", (Supplier<String[]>) FixedLayouts::orientation));
    }
}
