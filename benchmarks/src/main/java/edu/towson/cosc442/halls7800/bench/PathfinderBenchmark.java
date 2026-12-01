package edu.towson.cosc442.halls7800.bench;

import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.FloorParser;
import edu.towson.cosc442.halls7800.world.Pathfinder;
import edu.towson.cosc442.halls7800.world.Position;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Thread)
public class PathfinderBenchmark {
    @Param({"OPEN_ROOM", "CLOSED_DOOR", "UNREACHABLE"})
    public String scenario;

    private Floor floor;
    private Position start;
    private Position goal;
    private boolean allowClosedDoors;
    private Predicate<Position> blocked;

    @Setup(Level.Trial)
    public void setUp() {
        switch (scenario) {
            case "OPEN_ROOM" -> {
                floor = FloorParser.parse("Open room", 1,
                        "###############",
                        "#@............#",
                        "#.............#",
                        "#............>#",
                        "###############");
                allowClosedDoors = false;
                blocked = Set.<Position>of()::contains;
            }
            case "CLOSED_DOOR", "UNREACHABLE" -> {
                floor = FloorParser.parse("Connected rooms", 1,
                        "#################",
                        "#......###......#",
                        "#@.....+.......>#",
                        "#......###......#",
                        "#################");
                allowClosedDoors = scenario.equals("CLOSED_DOOR");
                blocked = Set.of(new Position(4, 2))::contains;
            }
            default -> throw new IllegalArgumentException("Unknown scenario: " + scenario);
        }
        start = floor.entrance();
        goal = floor.exit();

        List<Position> path = Pathfinder.findPath(floor, start, goal, allowClosedDoors, blocked);
        if (scenario.equals("UNREACHABLE")) {
            if (!path.isEmpty()) {
                throw new IllegalStateException("Closed door should make the goal unreachable");
            }
        } else if (path.isEmpty() || !path.get(path.size() - 1).equals(goal)
                || (allowClosedDoors && !path.contains(new Position(7, 2)))) {
            throw new IllegalStateException("Expected a path to the goal in " + scenario);
        }
    }

    @Benchmark
    public List<Position> findPath() {
        return Pathfinder.findPath(floor, start, goal, allowClosedDoors, blocked);
    }
}
