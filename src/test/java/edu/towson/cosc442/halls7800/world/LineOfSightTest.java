package edu.towson.cosc442.halls7800.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class LineOfSightTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource("paths")
    void tracesExactOrderedPathIncludingBothEndpoints(String scenario, List<Position> expected) {
        assertEquals(expected, LineOfSight.line(expected.get(0), expected.get(expected.size() - 1)), scenario);
    }

    private static Stream<Arguments> paths() {
        return Stream.of(
                Arguments.of("horizontal", List.of(new Position(1, 2), new Position(2, 2),
                        new Position(3, 2), new Position(4, 2))),
                Arguments.of("vertical", List.of(new Position(2, 1), new Position(2, 2),
                        new Position(2, 3), new Position(2, 4))),
                Arguments.of("diagonal", List.of(new Position(1, 1), new Position(2, 2),
                        new Position(3, 3), new Position(4, 4))),
                Arguments.of("oblique", List.of(new Position(1, 1), new Position(2, 1),
                        new Position(3, 2), new Position(4, 2), new Position(5, 3), new Position(6, 3))),
                Arguments.of("reverse oblique", List.of(new Position(6, 3), new Position(5, 3),
                        new Position(4, 2), new Position(3, 2), new Position(2, 1), new Position(1, 1))),
                Arguments.of("same tile", List.of(new Position(2, 2))));
    }

    @Test
    void sightCanReachOpaqueEndpointButNotPassTheLastIntermediateTile() {
        Floor floor = openFloor();
        Position from = new Position(1, 1);
        Position to = new Position(5, 1);
        floor.setTerrain(to, Terrain.WALL);

        assertTrue(LineOfSight.isClear(floor, from, to));

        floor.setTerrain(new Position(4, 1), Terrain.TALL_GRASS);
        assertFalse(LineOfSight.isClear(floor, from, to));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 3, 4, 5})
    void projectileExcludesOriginAndStopsAtRangeOrTarget(int maxRange) {
        List<Position> path = List.of(new Position(2, 1), new Position(3, 1),
                new Position(4, 1), new Position(5, 1));

        assertEquals(path.subList(0, Math.min(maxRange, path.size())),
                LineOfSight.trajectory(openFloor(), new Position(1, 1), new Position(5, 1), maxRange));
    }

    @Test
    void projectileCrossesPassableGrassButStopsBeforeClosedDoor() {
        Floor floor = openFloor();
        Position grass = new Position(3, 1);
        Position door = new Position(4, 1);
        floor.setTerrain(grass, Terrain.TALL_GRASS);
        floor.setTerrain(door, Terrain.DOOR_CLOSED);

        assertEquals(List.of(new Position(2, 1), grass),
                LineOfSight.trajectory(floor, new Position(1, 1), new Position(5, 1), 5));
    }

    private Floor openFloor() {
        Floor floor = new Floor(7, 5, 0, "Room");
        floor.fill(Terrain.FLOOR);
        return floor;
    }
}
