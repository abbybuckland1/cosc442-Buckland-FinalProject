package edu.towson.cosc442.halls7800.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DirectionTest {
    @ParameterizedTest
    @CsvSource({"0,-1,NORTH", "1,-1,NORTH_EAST", "1,0,EAST", "1,1,SOUTH_EAST",
        "0,1,SOUTH", "-1,1,SOUTH_WEST", "-1,0,WEST", "-1,-1,NORTH_WEST"})
    void usesBothAxisSignsForUnitAndLargerDeltas(int dx, int dy, Direction expected) {
        Position start = new Position(3, 5);
        assertEquals(Optional.of(expected), Direction.fromDelta(dx, dy));
        assertEquals(Optional.of(expected), Direction.fromDelta(dx * 7, dy * 4));
        assertEquals(Optional.of(expected),
                Direction.toward(start, new Position(3 + dx * 7, 5 + dy * 4)));
    }

    @Test
    void zeroDisplacementHasNoDirection() {
        assertTrue(Direction.fromDelta(0, 0).isEmpty());
        assertTrue(Direction.toward(new Position(3, 5), new Position(3, 5)).isEmpty());
    }
}
