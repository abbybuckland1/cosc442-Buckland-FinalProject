package edu.towson.cosc442.halls7800.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PositionTest {

    @Test
    /**
     * Verifies that stepping east from a position increments the column value by one.
     */
    void stepEastIncreasesColumn() {
        assertEquals(new Position(4, 2), new Position(3, 2).step(Direction.EAST));
    }

    @Test
    /**
     * Verifies that stepping north from a position decrements the row value by one.
     */
    void stepNorthDecreasesRow() {
        assertEquals(new Position(3, 1), new Position(3, 2).step(Direction.NORTH));
    }

    @ParameterizedTest
    @CsvSource({"0,-1,NORTH", "1,-1,NORTH_EAST", "1,0,EAST", "1,1,SOUTH_EAST",
        "0,1,SOUTH", "-1,1,SOUTH_WEST", "-1,0,WEST", "-1,-1,NORTH_WEST"})
    /**
     * Checks that stepping from a position in any specified direction moves the position exactly one tile accordingly.
     * @param dx Expected change in the x (column) coordinate after stepping.
     * @param dy Expected change in the y (row) coordinate after stepping.
     * @param direction The direction in which to step.
     */
    void stepsOneTileInEveryDirection(int dx, int dy, Direction direction) {
        assertEquals(new Position(3 + dx, 5 + dy), new Position(3, 5).step(direction));
    }

    @ParameterizedTest
    @CsvSource({"0,0,0,0,0,false", "-1,0,1,1,1,true", "1,-1,1,2,2,true",
        "-2,1,2,3,5,false", "1,2,2,3,5,false"})
    /**
     * Validates that the distance calculations and adjacency checks correctly distinguish between the same tile, neighbors, and further tiles.
     * @param dx Horizontal offset of the target position from the start position.
     * @param dy Vertical offset of the target position from the start position.
     * @param chebyshev Expected Chebyshev distance from the start to the target position.
     * @param manhattan Expected Manhattan distance from the start to the target position.
     * @param squared Expected squared Euclidean distance from the start to the target position.
     * @param adjacent Expected boolean indicating whether the target position is adjacent to the start position.
     */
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
