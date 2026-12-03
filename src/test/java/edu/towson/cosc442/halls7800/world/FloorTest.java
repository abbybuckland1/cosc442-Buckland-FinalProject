package edu.towson.cosc442.halls7800.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class FloorTest {
    @ParameterizedTest
    @CsvSource({"-1,1,false,false", "0,1,true,false", "1,1,true,true",
        "3,1,true,true", "4,1,true,false", "5,1,false,false",
        "2,-1,false,false", "2,0,true,false", "2,1,true,true",
        "2,2,true,true", "2,3,true,false", "2,4,false,false"})
    /**
     * Tests whether positions at given coordinates are inside bounds and interior, and verifies their terrain and passability.
     * @param x The x-coordinate of the position to test.
     * @param y The y-coordinate of the position to test.
     * @param inBounds Expected boolean indicating if the position is within the floor boundaries.
     * @param interior Expected boolean indicating if the position is considered interior.
     */
    void distinguishesInteriorEdgesAndOutside(int x, int y, boolean inBounds, boolean interior) {
        Floor floor = openFloor();
        Position position = new Position(x, y);

        assertEquals(inBounds, floor.isInBounds(position));
        assertEquals(interior, floor.isInterior(position));
        assertEquals(inBounds, floor.isPassable(position));
        assertEquals(inBounds ? Terrain.FLOOR : Terrain.WALL, floor.terrainAt(position));
        assertEquals(!inBounds, floor.blocksSight(position));
    }

    @ParameterizedTest
    @CsvSource({"2,1,NORTH", "2,2,SOUTH", "1,1,WEST", "3,1,EAST"})
    /**
     * Verifies that stepping onto a passable edge position is allowed but crossing beyond it is not.
     * @param x The x-coordinate of the starting position.
     * @param y The y-coordinate of the starting position.
     * @param direction The direction of movement to test.
     */
    void entersPassableEdgeButCannotCrossIt(int x, int y, Direction direction) {
        Floor floor = openFloor();
        Position start = new Position(x, y);

        assertTrue(floor.canStep(start, direction, false));
        assertFalse(floor.canStep(start.step(direction), direction, false));
    }

    @ParameterizedTest
    @CsvSource({"FLOOR,FLOOR,true", "WALL,FLOOR,false", "FLOOR,PILLAR,false",
        "WALL,PILLAR,false", "SECRET_DOOR,FLOOR,false", "CHASM,FLOOR,true"})
    /**
     * Checks that diagonal movement is allowed only when both adjacent flanking terrains are non-solid.
     * @param horizontal The terrain type at the horizontal flank adjacent to the diagonal move.
     * @param vertical The terrain type at the vertical flank adjacent to the diagonal move.
     * @param allowed Expected boolean indicating whether the diagonal step should be allowed based on the flank terrains.
     */
    void diagonalRequiresBothFlanksToBeNonSolid(Terrain horizontal, Terrain vertical, boolean allowed) {
        Floor floor = openFloor();
        floor.setTerrain(new Position(2, 1), horizontal);
        floor.setTerrain(new Position(1, 2), vertical);

        assertEquals(allowed, floor.canStep(new Position(1, 1), Direction.SOUTH_EAST, false));
    }

    @ParameterizedTest
    @EnumSource(value = Terrain.class,
            names = {"WALL", "PILLAR", "SECRET_DOOR", "CHASM", "DOOR_LOCKED"})
    /**
     * Ensures that destination positions with blocked terrain remain impassable regardless of path planning mode.
     * @param terrain The terrain type set at the destination which should block movement.
     */
    void blockedDestinationsStayBlockedDuringPathPlanning(Terrain terrain) {
        Floor floor = openFloor();
        floor.setTerrain(new Position(2, 1), terrain);

        assertFalse(floor.canStep(new Position(1, 1), Direction.EAST, false));
        assertFalse(floor.canStep(new Position(1, 1), Direction.EAST, true));
    }

    @ParameterizedTest
    @CsvSource({"DOOR_CLOSED,false,false", "DOOR_CLOSED,true,true",
        "DOOR_OPEN,false,true", "DOOR_OPEN,true,true"})
    /**
     * Tests that entry through a doorway terrain depends on movement direction and whether closed doors are allowed in planning.
     * @param door The terrain type of the door at the destination position.
     * @param allowClosedDoors Flag indicating if closed doors are permitted for stepping.
     * @param orthogonalEntry Expected boolean whether an orthogonal entry to the door is allowed under given conditions.
     */
    void doorwayEntryDependsOnApproachAndPlanningPolicy(
            Terrain door, boolean allowClosedDoors, boolean orthogonalEntry) {
        Floor floor = openFloor();
        floor.setTerrain(new Position(2, 2), door);

        assertEquals(orthogonalEntry,
                floor.canStep(new Position(2, 1), Direction.SOUTH, allowClosedDoors));
        assertFalse(floor.canStep(new Position(1, 1), Direction.SOUTH_EAST, allowClosedDoors));
    }

    @Test
    /**
     * Confirms that movement from an open doorway position is only permitted orthogonally, not diagonally.
     */
    void openDoorwayCanOnlyBeLeftOrthogonally() {
        Floor floor = openFloor();
        Position doorway = new Position(2, 2);
        floor.setTerrain(doorway, Terrain.DOOR_OPEN);

        assertTrue(floor.canStep(doorway, Direction.NORTH, false));
        assertFalse(floor.canStep(doorway, Direction.NORTH_EAST, false));
    }

    @Test
    /**
     * Validates that the Floor constructor enforces minimum size and non-negative hub depth constraints.
     */
    void acceptsMinimumSizeAndHubDepth() {
        Floor floor = new Floor(3, 3, 0, "Hub");

        assertEquals(Terrain.WALL, floor.terrainAt(new Position(1, 1)));
        assertTrue(floor.isInterior(new Position(1, 1)));
        assertThrows(IllegalArgumentException.class, () -> new Floor(2, 3, 0, "Hub"));
        assertThrows(IllegalArgumentException.class, () -> new Floor(3, 2, 0, "Hub"));
        assertThrows(IllegalArgumentException.class, () -> new Floor(3, 3, -1, "Hub"));
    }

    /**
     * Creates and returns a Floor instance pre-filled with floor terrain for testing purposes.
     * @return A Floor object of size 5x4 filled entirely with FLOOR terrain.
     */
    private Floor openFloor() {
        Floor floor = new Floor(5, 4, 0, "Room");
        floor.fill(Terrain.FLOOR);
        return floor;
    }
}
