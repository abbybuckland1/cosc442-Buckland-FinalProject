package edu.towson.cosc442.halls7800.bench;

import edu.towson.cosc442.halls7800.world.FieldOfView;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.FloorParser;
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

import java.util.Set;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Thread)
public class FieldOfViewBenchmark {
    @Param({"OPEN_ROOM", "WALL_HEAVY"})
    public String layout;

    // Blinded and default sight radii from gameplay.
    @Param({"1", "8"})
    public int radius;

    private Floor floor;
    private Position origin;

    @Setup(Level.Trial)
    public void setUp() {
        floor = switch (layout) {
            case "OPEN_ROOM" -> FloorParser.parse("Open room", 1,
                    "###################",
                    "#.................#",
                    "#.................#",
                    "#.................#",
                    "#.................#",
                    "#.................#",
                    "#........@........#",
                    "#.................#",
                    "#.................#",
                    "#.................#",
                    "#.................#",
                    "#.................#",
                    "###################");
            case "WALL_HEAVY" -> FloorParser.parse("Rooms and corridors", 1,
                    "###################",
                    "#.....#.....#.....#",
                    "#.....#.....#.....#",
                    "#.....+.....#.....#",
                    "#.....###.###.....#",
                    "#####.#.....#.#####",
                    "#........@.#......#",
                    "#####.#.....#.#####",
                    "#.....###.###.....#",
                    "#.....#.....+.....#",
                    "#.....#.....#.....#",
                    "#.....#.....#.....#",
                    "###################");
            default -> throw new IllegalArgumentException("Unknown layout: " + layout);
        };
        origin = floor.entrance();
    }

    @Benchmark
    public Set<Position> compute() {
        return FieldOfView.compute(floor, origin, radius);
    }
}
