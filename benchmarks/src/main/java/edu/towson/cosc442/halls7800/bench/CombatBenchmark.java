package edu.towson.cosc442.halls7800.bench;

import edu.towson.cosc442.halls7800.combat.AttackProfile;
import edu.towson.cosc442.halls7800.combat.AttackResult;
import edu.towson.cosc442.halls7800.combat.Combat;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.entity.Monster;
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
public class CombatBenchmark {
    public enum Scenario {
        NONLETHAL_MELEE, LETHAL_MELEE
    }

    private static final Position ADJACENT = new Position(2, 1);
    private static final AttackProfile ATTACK = AttackProfile.basic(10, 3, 3, 0, "hit");
    private static final long COMBAT_SEED = 42L;

    @Param
    public Scenario scenario;

    private GameSession session;
    private Monster defender;

    @Setup(Level.Invocation)
    public void reset() {
        session = GameplayFixture.newSession("#@.....#");
        defender = new Monster(MonsterType.GIANT_RAT, ADJACENT, false);
        if (scenario == Scenario.LETHAL_MELEE) {
            defender.takeDamage(defender.hp() - 1);
        }
        session.addMonster(defender);
        session.setRng(RandomStream.COMBAT, new SplitMixRng(COMBAT_SEED));
    }

    @Setup(Level.Trial)
    public void validateScenario() {
        reset();
        int startingHp = defender.hp();
        AttackResult result = attackWith();
        boolean lethal = scenario == Scenario.LETHAL_MELEE;
        boolean stillOnFloor = session.monsterAt(ADJACENT) == defender;
        boolean stillScheduled = session.scheduler().contains(defender);
        boolean valid = result.hit() && !result.critical() && result.killed() == lethal
                && defender.hp() == Math.max(0, startingHp - ATTACK.minDamage())
                && session.stats().damageDealt() == result.damage()
                && stillOnFloor == !lethal && stillScheduled == !lethal
                && session.stats().totalKills() == (lethal ? 1 : 0);
        if (!valid) {
            throw new IllegalStateException("Unexpected attack outcome for " + scenario + ": " + result);
        }
    }

    @Benchmark
    public AttackResult attackWith() {
        return Combat.attackWith(session, session.player(), defender, ATTACK, false);
    }
}
