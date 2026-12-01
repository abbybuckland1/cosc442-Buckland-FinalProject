package edu.towson.cosc442.halls7800.bench;

import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterAi;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.SplitMixRng;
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

import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Thread)
public class MonsterAiBenchmark {
    public enum Scenario {
        SLEEPING, WANDERING, PURSUIT, BLOCKED_PURSUIT
    }

    private static final Position NEARBY = new Position(5, 1);
    private static final Position DISTANT = new Position(11, 1);
    private static final Position WANDER_DESTINATION = new Position(13, 1);
    private static final long AI_SEED = 1L;

    @Param
    public Scenario scenario;

    private GameSession session;
    private Monster monster;

    @Setup(Level.Invocation)
    public void reset() {
        String corridor = scenario == Scenario.BLOCKED_PURSUIT ? "#@.#..........#" : "#@............#";
        session = GameplayFixture.newSession(corridor);
        Position start = scenario == Scenario.WANDERING ? DISTANT : NEARBY;
        monster = new Monster(MonsterType.GIANT_RAT, start, scenario == Scenario.SLEEPING);
        session.addMonster(monster);
        session.setRng(RandomStream.AI, new SplitMixRng(AI_SEED));

        if (scenario == Scenario.WANDERING) {
            monster.setWanderTarget(WANDER_DESTINATION);
        } else if (scenario == Scenario.PURSUIT || scenario == Scenario.BLOCKED_PURSUIT) {
            monster.setState(Monster.State.HUNTING);
            monster.setLastKnownPlayerPosition(session.player().position());
        }
    }

    @Setup(Level.Trial)
    public void validateScenario() {
        reset();
        boolean seesPlayer = MonsterAi.canSee(monster, session.player(), session.floor());
        int expectedCost = monster.actionCost();
        int cost = takeTurn();
        Position position = monster.position();
        boolean valid = switch (scenario) {
            case SLEEPING -> seesPlayer && monster.isAsleep() && position.equals(NEARBY);
            case WANDERING -> !seesPlayer && monster.state() == Monster.State.WANDERING
                    && position.equals(new Position(12, 1));
            case PURSUIT -> seesPlayer && monster.state() == Monster.State.HUNTING
                    && position.equals(new Position(4, 1));
            case BLOCKED_PURSUIT -> !seesPlayer && monster.state() == Monster.State.HUNTING
                    && position.equals(NEARBY);
        };
        if (!valid || cost != expectedCost) {
            throw new IllegalStateException("Unexpected monster turn for " + scenario + " at " + position);
        }
    }

    @Benchmark
    public int takeTurn() {
        return MonsterAi.takeTurn(monster, session);
    }
}
