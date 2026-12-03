package edu.towson.cosc442.halls7800.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PositionTest {

    @Test
    void stepEastIncreasesColumn() {
        assertEquals(new Position(4, 2), new Position(3, 2).step(Direction.EAST));
    }

    @Test
    void stepNorthDecreasesRow() {
        assertEquals(new Position(3, 1), new Position(3, 2).step(Direction.NORTH));
    }

    @ParameterizedTest
    @CsvSource({"0,-1,NORTH", "1,-1,NORTH_EAST", "1,0,EAST", "1,1,SOUTH_EAST",
        "0,1,SOUTH", "-1,1,SOUTH_WEST", "-1,0,WEST", "-1,-1,NORTH_WEST"})
    void stepsOneTileInEveryDirection(int dx, int dy, Direction direction) {
        assertEquals(new Position(3 + dx, 5 + dy), new Position(3, 5).step(direction));
    }

    @ParameterizedTest
    @CsvSource({"0,0,0,0,0,false", "-1,0,1,1,1,true", "1,-1,1,2,2,true",
        "-2,1,2,3,5,false", "1,2,2,3,5,false"})
    void distancesAndAdjacencyDistinguishSameTileNeighborsAndFurtherTiles(
            int dx, int dy, int chebyshev, int manhattan, int squared, boolean adjacent) {
        Position start = new Position(3, 5);
        Position target = new Position(3 + dx, 5 + dy);

        assertEquals(chebyshev, start.distanceTo(target));
        assertEquals(manhattan, start.manhattanDistanceTo(target));
        assertEquals(squared, start.squaredDistanceTo(target));
        assertEquals(adjacent, start.isAdjacentTo(target));
    }
}
