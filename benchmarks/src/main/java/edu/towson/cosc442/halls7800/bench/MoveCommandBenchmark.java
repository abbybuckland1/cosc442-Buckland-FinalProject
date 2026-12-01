package edu.towson.cosc442.halls7800.bench;

import edu.towson.cosc442.halls7800.engine.CommandResult;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MoveCommand;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.SplitMixRng;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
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

import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Thread)
public class MoveCommandBenchmark {
    public enum Scenario {
        OPEN_STEP, BLOCKED_STEP, OPEN_DOOR, BUMP_ATTACK
    }

    private static final Position START = new Position(1, 1);
    private static final Position TARGET = new Position(2, 1);
    private static final MoveCommand COMMAND = new MoveCommand(Direction.EAST);
    private static final long COMBAT_SEED = 42L;

    @Param
    public Scenario scenario;

    private GameSession session;
    private Monster target;

    @Setup(Level.Invocation)
    public void reset() {
        String corridor = switch (scenario) {
            case BLOCKED_STEP -> "#@#....#";
            case OPEN_DOOR -> "#@+....#";
            case OPEN_STEP, BUMP_ATTACK -> "#@.....#";
        };
        session = GameplayFixture.newSession(corridor);
        target = null;
        if (scenario == Scenario.BUMP_ATTACK) {
            target = new Monster(MonsterType.GIANT_RAT, TARGET, false);
            session.addMonster(target);
            session.setRng(RandomStream.COMBAT, new SplitMixRng(COMBAT_SEED));
        }
    }

    @Setup(Level.Trial)
    public void validateScenario() {
        reset();
        int startingHp = target == null ? 0 : target.hp();
        CommandResult result = execute();
        Position position = session.player().position();
        boolean valid = switch (scenario) {
            case OPEN_STEP -> result.performed() && result.timeCost() == session.player().actionCost()
                    && position.equals(TARGET);
            case BLOCKED_STEP -> !result.performed() && result.timeCost() == 0 && position.equals(START);
            case OPEN_DOOR -> result.performed() && result.timeCost() == session.player().actionCost()
                    && position.equals(START) && session.floor().terrainAt(TARGET) == Terrain.DOOR_OPEN;
            case BUMP_ATTACK -> result.performed() && result.timeCost() == session.player().attackCost()
                    && position.equals(START) && target.hp() < startingHp && target.isAlive();
        };
        if (!valid) {
            throw new IllegalStateException("Unexpected move outcome for " + scenario + ": " + result);
        }
    }

    @Benchmark
    public CommandResult execute() {
        return COMMAND.execute(session);
    }
}
